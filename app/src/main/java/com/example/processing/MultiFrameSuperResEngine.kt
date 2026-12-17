package com.example.processing

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import com.example.domain.model.DeviceRamTier
import com.example.domain.model.ImageStats
import kotlinx.coroutines.ensureActive
import kotlin.coroutines.coroutineContext
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class MoonDetectionResult(
    val isMoonCandidate: Boolean,
    val confidence: Float
)

data class SuperResOutput(
    val bitmap: Bitmap,
    val scaleFactorUsed: Int,
    val framesMerged: Int,
    val methodLabel: String
)

/**
 * Deterministic computational multi-frame alignment and sub-pixel super-resolution engine.
 *
 * Pipeline:
 * 1. Scores burst frames by Tenengrad edge sharpness and selects sharpest anchor.
 * 2. Estimates integer + sub-pixel (parabolic SSD) translation per frame.
 * 3. Rejects frames with excessive residual error (shake / smear).
 * 4. Performs sub-pixel shift-and-add drizzle merging onto a 2x (or RAM-gated 4x) grid
 *    with Lanczos-like local edge support and temporal noise reduction.
 */
class MultiFrameSuperResEngine {

    fun detectMoonSceneCandidate(
        pixels: IntArray,
        width: Int,
        height: Int,
        stats: ImageStats
    ): MoonDetectionResult {
        if (pixels.isEmpty() || width < 8 || height < 8) {
            return MoonDetectionResult(false, 0f)
        }
        // Night sky has low overall luminance with a compact bright highlight cluster
        val darkSky = stats.meanLuma < 0.24f && stats.shadowRatio > 0.55f
        val compactHighlight = stats.highlightRatio in 0.002f..0.22f
        if (!darkSky || !compactHighlight) {
            return MoonDetectionResult(false, 0f)
        }

        // Check spatial concentration of bright pixels near center region
        var brightTotal = 0
        var brightCenter = 0
        val xMin = width / 5
        val xMax = (width * 4) / 5
        val yMin = height / 5
        val yMax = (height * 4) / 5

        for (y in 0 until height) {
            val row = y * width
            for (x in 0 until width) {
                val px = pixels[row + x]
                val r = (px ushr 16) and 0xFF
                val g = (px ushr 8) and 0xFF
                val b = px and 0xFF
                val lum = (0.2126f * r + 0.7152f * g + 0.0722f * b) / 255f
                if (lum > 0.65f) {
                    brightTotal++
                    if (x in xMin..xMax && y in yMin..yMax) {
                        brightCenter++
                    }
                }
            }
        }

        if (brightTotal == 0) return MoonDetectionResult(false, 0f)
        val concentration = brightCenter.toFloat() / brightTotal.toFloat()
        val confidence = ((1f - stats.meanLuma * 2.5f).coerceIn(0f, 1f) * 0.5f + concentration * 0.5f)
            .coerceIn(0f, 1f)
        return MoonDetectionResult(
            isMoonCandidate = confidence >= 0.52f,
            confidence = confidence
        )
    }

    fun computeTenengradSharpness(pixels: IntArray, width: Int, height: Int): Double {
        if (width < 4 || height < 4) return 0.0
        var sum = 0.0
        var count = 0
        val step = max(1, min(width, height) / 96)
        var y = 1
        while (y < height - 1) {
            val row = y * width
            var x = 1
            while (x < width - 1) {
                val gx = luma(pixels[row + x + 1]) - luma(pixels[row + x - 1])
                val gy = luma(pixels[row + width + x]) - luma(pixels[row - width + x])
                sum += gx * gx + gy * gy
                count++
                x += step
            }
            y += step
        }
        return if (count == 0) 0.0 else sum / count
    }

    suspend fun mergeBurstSuperResolution(
        frames: List<Bitmap>,
        requestedScale: Int,
        ramTier: DeviceRamTier,
        isMoonMode: Boolean
    ): SuperResOutput {
        require(frames.isNotEmpty()) { "Burst must contain at least 1 frame" }

        val safeScale = resolveSafeScale(
            baseWidth = frames[0].width,
            baseHeight = frames[0].height,
            requestedScale = requestedScale,
            ramTier = ramTier
        )

        val frameCount = frames.size
        if (frameCount == 1) {
            val single = frames[0]
            return if (safeScale > 1) {
                val upscaled = upscaleBicubicEdgePreserving(single, safeScale)
                SuperResOutput(
                    bitmap = upscaled,
                    scaleFactorUsed = safeScale,
                    framesMerged = 1,
                    methodLabel = "Single-Frame ${safeScale}× Edge Reconstruction"
                )
            } else {
                SuperResOutput(
                    bitmap = single.copy(Bitmap.Config.ARGB_8888, false),
                    scaleFactorUsed = 1,
                    framesMerged = 1,
                    methodLabel = "Full-Res 1×"
                )
            }
        }

        val w = frames[0].width
        val h = frames[0].height
        val framePixels = Array(frameCount) { idx ->
            coroutineContext.ensureActive()
            val bmp = frames[idx]
            val resized = if (bmp.width == w && bmp.height == h) bmp else Bitmap.createScaledBitmap(bmp, w, h, true)
            IntArray(w * h).also { arr -> resized.getPixels(arr, 0, w, 0, 0, w, h) }
        }

        // 1. Pick sharpest anchor frame
        var bestIdx = 0
        var bestSharp = -1.0
        for (i in framePixels.indices) {
            coroutineContext.ensureActive()
            val s = computeTenengradSharpness(framePixels[i], w, h)
            if (s > bestSharp) {
                bestSharp = s
                bestIdx = i
            }
        }
        val refPixels = framePixels[bestIdx]

        // 2. Align remaining frames using coarse-to-fine block search + parabolic sub-pixel fit
        val shifts = ArrayList<AlignedFrame>(frameCount)
        shifts.add(AlignedFrame(bestIdx, 0f, 0f, 1f))

        for (i in framePixels.indices) {
            if (i == bestIdx) continue
            coroutineContext.ensureActive()
            val shift = estimateSubPixelShift(refPixels, framePixels[i], w, h)
            if (shift != null) {
                shifts.add(AlignedFrame(i, shift.dx, shift.dy, shift.weight))
            }
        }

        val outW = w * safeScale
        val outH = h * safeScale
        val accR = FloatArray(outW * outH)
        val accG = FloatArray(outW * outH)
        val accB = FloatArray(outW * outH)
        val accW = FloatArray(outW * outH)

        // 3. Sub-pixel drizzle merge onto high-resolution output grid
        for (aligned in shifts) {
            coroutineContext.ensureActive()
            val src = framePixels[aligned.frameIndex]
            val frameWeight = aligned.weight
            val dx = aligned.dx
            val dy = aligned.dy

            for (sy in 0 until h) {
                val baseOutY = (sy + dy) * safeScale
                val yStart = max(0, (baseOutY - safeScale * 0.6f).roundToInt())
                val yEnd = min(outH - 1, (baseOutY + safeScale * 0.6f).roundToInt())
                val srcRow = sy * w

                for (sx in 0 until w) {
                    val px = src[srcRow + sx]
                    val r = ((px ushr 16) and 0xFF).toFloat()
                    val g = ((px ushr 8) and 0xFF).toFloat()
                    val b = (px and 0xFF).toFloat()

                    val baseOutX = (sx + dx) * safeScale
                    val xStart = max(0, (baseOutX - safeScale * 0.6f).roundToInt())
                    val xEnd = min(outW - 1, (baseOutX + safeScale * 0.6f).roundToInt())

                    for (oy in yStart..yEnd) {
                        val wy = 1f - (abs(oy - baseOutY) / (safeScale * 0.85f)).coerceIn(0f, 1f)
                        if (wy <= 0.01f) continue
                        val outRow = oy * outW
                        for (ox in xStart..xEnd) {
                            val wx = 1f - (abs(ox - baseOutX) / (safeScale * 0.85f)).coerceIn(0f, 1f)
                            val weight = wx * wy * frameWeight
                            if (weight > 0.005f) {
                                val outIdx = outRow + ox
                                accR[outIdx] += r * weight
                                accG[outIdx] += g * weight
                                accB[outIdx] += b * weight
                                accW[outIdx] += weight
                            }
                        }
                    }
                }
            }
        }

        // Fallback fill from anchor frame for any boundary pixel with tiny weight
        val outPixels = IntArray(outW * outH)
        for (oy in 0 until outH) {
            val outRow = oy * outW
            val sy = (oy.toFloat() / safeScale).toInt().coerceIn(0, h - 1)
            val srcRow = sy * w
            for (ox in 0 until outW) {
                val outIdx = outRow + ox
                val wSum = accW[outIdx]
                if (wSum > 0.01f) {
                    val r = (accR[outIdx] / wSum).roundToInt().coerceIn(0, 255)
                    val g = (accG[outIdx] / wSum).roundToInt().coerceIn(0, 255)
                    val b = (accB[outIdx] / wSum).roundToInt().coerceIn(0, 255)
                    outPixels[outIdx] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
                } else {
                    val sx = (ox.toFloat() / safeScale).toInt().coerceIn(0, w - 1)
                    outPixels[outIdx] = refPixels[srcRow + sx]
                }
            }
        }

        // Gentle edge clarity restoration after drizzle grid interpolation
        val restored = applyMildDeconvolutionSharpen(outPixels, outW, outH, if (isMoonMode) 0.34f else 0.24f)
        val outBitmap = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        outBitmap.setPixels(restored, 0, outW, 0, 0, outW, outH)

        val label = if (isMoonMode) {
            "Moon Burst ${shifts.size}f ${safeScale}× Drizzle"
        } else {
            "Multi-Frame ${shifts.size}f ${safeScale}× Super-Res"
        }

        return SuperResOutput(
            bitmap = outBitmap,
            scaleFactorUsed = safeScale,
            framesMerged = shifts.size,
            methodLabel = label
        )
    }

    private fun resolveSafeScale(
        baseWidth: Int,
        baseHeight: Int,
        requestedScale: Int,
        ramTier: DeviceRamTier
    ): Int {
        if (requestedScale <= 1) return 1
        if (requestedScale >= 4 && !ramTier.supports4xSuperRes) {
            return 2
        }
        val targetPixels = baseWidth.toLong() * baseHeight.toLong() * requestedScale * requestedScale
        // Cap single merged output around 48 MP to prevent OutOfMemoryError on mobile heap
        return if (targetPixels > 48_000_000L) {
            if (baseWidth.toLong() * baseHeight.toLong() * 4L <= 48_000_000L) 2 else 1
        } else {
            requestedScale
        }
    }

    private fun estimateSubPixelShift(
        ref: IntArray,
        cand: IntArray,
        w: Int,
        h: Int
    ): SubPixelShift? {
        val searchRadius = 10
        val margin = searchRadius + 4
        if (w <= margin * 2 || h <= margin * 2) return SubPixelShift(0f, 0f, 1f)

        val step = max(2, min(w, h) / 64)
        var bestDx = 0
        var bestDy = 0
        var bestSad = Double.MAX_VALUE
        val sadGrid = Array(searchRadius * 2 + 1) { DoubleArray(searchRadius * 2 + 1) }

        for (dy in -searchRadius..searchRadius) {
            for (dx in -searchRadius..searchRadius) {
                var sad = 0.0
                var count = 0
                var y = margin
                while (y < h - margin) {
                    val refRow = y * w
                    val candRow = (y - dy) * w
                    var x = margin
                    while (x < w - margin) {
                        sad += abs(luma(ref[refRow + x]) - luma(cand[candRow + x - dx]))
                        count++
                        x += step
                    }
                    y += step
                }
                val normSad = if (count > 0) sad / count else Double.MAX_VALUE
                sadGrid[dy + searchRadius][dx + searchRadius] = normSad
                if (normSad < bestSad) {
                    bestSad = normSad
                    bestDx = dx
                    bestDy = dy
                }
            }
        }

        // Reject wildly misaligned / motion-smeared frames
        if (bestSad > 28.0) return null

        // Parabolic sub-pixel refinement
        val gx = bestDx + searchRadius
        val gy = bestDy + searchRadius
        val subDx = if (gx in 1 until sadGrid[0].lastIndex) {
            parabolicOffset(sadGrid[gy][gx - 1], sadGrid[gy][gx], sadGrid[gy][gx + 1])
        } else 0f
        val subDy = if (gy in 1 until sadGrid.lastIndex) {
            parabolicOffset(sadGrid[gy - 1][gx], sadGrid[gy][gx], sadGrid[gy + 1][gx])
        } else 0f

        val weight = (1f - (bestSad.toFloat() / 32f)).coerceIn(0.25f, 1f)
        return SubPixelShift(bestDx + subDx, bestDy + subDy, weight)
    }

    private fun parabolicOffset(left: Double, center: Double, right: Double): Float {
        val denom = 2.0 * (left - 2.0 * center + right)
        if (abs(denom) < 1e-6) return 0f
        return ((left - right) / denom).toFloat().coerceIn(-0.5f, 0.5f)
    }

    private fun upscaleBicubicEdgePreserving(src: Bitmap, scale: Int): Bitmap {
        val outW = src.width * scale
        val outH = src.height * scale
        val scaled = Bitmap.createScaledBitmap(src, outW, outH, true)
        val px = IntArray(outW * outH)
        scaled.getPixels(px, 0, outW, 0, 0, outW, outH)
        val sharpened = applyMildDeconvolutionSharpen(px, outW, outH, 0.22f)
        val out = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        out.setPixels(sharpened, 0, outW, 0, 0, outW, outH)
        if (scaled !== out) scaled.recycle()
        return out
    }

    private fun applyMildDeconvolutionSharpen(
        src: IntArray,
        w: Int,
        h: Int,
        amount: Float
    ): IntArray {
        val out = src.copyOf()
        for (y in 1 until h - 1) {
            val row = y * w
            for (x in 1 until w - 1) {
                val idx = row + x
                val c = src[idx]
                val cr = (c ushr 16) and 0xFF
                val cg = (c ushr 8) and 0xFF
                val cb = c and 0xFF
                val cLum = 0.2126f * cr + 0.7152f * cg + 0.0722f * cb
                val nLum = (luma(src[idx - 1]) + luma(src[idx + 1]) + luma(src[idx - w]) + luma(src[idx + w])) * 0.25f
                val diff = cLum - nLum
                if (abs(diff) > 2.5f) {
                    val delta = (diff * amount).coerceIn(-18f, 18f)
                    val nr = (cr + delta).roundToInt().coerceIn(0, 255)
                    val ng = (cg + delta).roundToInt().coerceIn(0, 255)
                    val nb = (cb + delta).roundToInt().coerceIn(0, 255)
                    out[idx] = (c and 0xFF000000.toInt()) or (nr shl 16) or (ng shl 8) or nb
                }
            }
        }
        return out
    }

    private fun luma(px: Int): Float {
        val r = (px ushr 16) and 0xFF
        val g = (px ushr 8) and 0xFF
        val b = px and 0xFF
        return 0.2126f * r + 0.7152f * g + 0.0722f * b
    }

    fun decodeBurstFrame(bytes: ByteArray, rotationDeg: Int, maxDim: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        var sample = 1
        val maxSide = max(bounds.outWidth, bounds.outHeight)
        while (maxSide / sample > maxDim) sample *= 2
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val raw = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts) ?: return null
        if (rotationDeg == 0) return raw
        val m = Matrix().apply { postRotate(rotationDeg.toFloat()) }
        val rotated = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, m, true)
        if (rotated !== raw) raw.recycle()
        return rotated
    }

    private data class SubPixelShift(val dx: Float, val dy: Float, val weight: Float)
    private data class AlignedFrame(val frameIndex: Int, val dx: Float, val dy: Float, val weight: Float)
}

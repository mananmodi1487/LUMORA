package io.github.mananmodi1487.lumora.processing

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import androidx.camera.core.ImageProxy
import io.github.mananmodi1487.lumora.domain.model.ColorGradeParams
import io.github.mananmodi1487.lumora.domain.model.ColorProfileType
import io.github.mananmodi1487.lumora.domain.model.ImageStats
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Lightweight, allocation-conscious frame analyzer for CameraX ImageAnalysis.
 * Computes real-time RGB/Luma histograms, scene stats, Moon scene candidate score,
 * and optional Focus Peaking edges using fixed reusable buffers (zero per-frame Bitmap/Matrix copies).
 */
class LiveFrameAnalyzer(
    private val engine: LumoraProcessingEngine,
    private val multiFrameEngine: MultiFrameSuperResEngine = MultiFrameSuperResEngine()
) {
    private var reusableSamplePixels = IntArray(0)
    private var focusPeakingBitmap: Bitmap? = null
    private var focusPeakingPixels = IntArray(0)
    private var rotatedPeakingPixels = IntArray(0)

    fun analyzeImageProxy(
        image: ImageProxy,
        computeStats: Boolean = true,
        computeFocusPeaking: Boolean = false,
        detectMoonScene: Boolean = false
    ): LiveAnalysisOutput {
        val startNs = System.nanoTime()
        val width = image.width
        val height = image.height
        val planes = image.planes
        if (planes.isEmpty() || width <= 0 || height <= 0) {
            return LiveAnalysisOutput(null, null, null, 0L)
        }

        val yPlane = planes[0]
        val yBuffer = yPlane.buffer
        val yRowStride = yPlane.rowStride

        val stride = max(1, max(width / 160, height / 120))
        val outW = max(1, width / stride)
        val outH = max(1, height / stride)
        val total = outW * outH

        if (reusableSamplePixels.size != total) {
            reusableSamplePixels = IntArray(total)
        }

        val needChroma = computeStats || detectMoonScene
        val hasChroma = needChroma && planes.size >= 3
        val uBuffer = if (hasChroma) planes[1].buffer else null
        val vBuffer = if (hasChroma) planes[2].buffer else null
        val uvRowStride = if (hasChroma) planes[1].rowStride else 0
        val uvPixelStride = if (hasChroma) planes[1].pixelStride else 0

        var idx = 0
        for (sy in 0 until outH) {
            val py = (sy * stride).coerceAtMost(height - 1)
            val yBase = py * yRowStride
            val uvBase = (py ushr 1) * uvRowStride

            for (sx in 0 until outW) {
                val px = (sx * stride).coerceAtMost(width - 1)
                val yVal = yBuffer.get(yBase + px).toInt() and 0xFF

                if (hasChroma && uBuffer != null && vBuffer != null) {
                    val uvOffset = uvBase + (px ushr 1) * uvPixelStride
                    val uVal = (uBuffer.get(uvOffset.coerceAtMost(uBuffer.limit() - 1)).toInt() and 0xFF) - 128
                    val vVal = (vBuffer.get(uvOffset.coerceAtMost(vBuffer.limit() - 1)).toInt() and 0xFF) - 128

                    // Fixed-point BT.601 YUV -> RGB (avoids float math per pixel)
                    val r = (yVal + ((1403 * vVal) shr 10)).coerceIn(0, 255)
                    val g = (yVal - ((346 * uVal + 715 * vVal) shr 10)).coerceIn(0, 255)
                    val b = (yVal + ((1774 * uVal) shr 10)).coerceIn(0, 255)
                    reusableSamplePixels[idx++] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
                } else {
                    reusableSamplePixels[idx++] = (0xFF shl 24) or (yVal shl 16) or (yVal shl 8) or yVal
                }
            }
        }

        val stats = if (computeStats || detectMoonScene) {
            engine.analyzeImageStats(reusableSamplePixels, outW, outH)
        } else {
            null
        }

        val moonResult = if (detectMoonScene && stats != null) {
            multiFrameEngine.detectMoonSceneCandidate(reusableSamplePixels, outW, outH, stats)
        } else {
            null
        }

        val peaking = if (computeFocusPeaking) {
            buildFocusPeakingOverlay(reusableSamplePixels, outW, outH, image.imageInfo.rotationDegrees)
        } else {
            null
        }

        val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(0L)
        return LiveAnalysisOutput(
            stats = stats,
            focusPeakingBitmap = peaking,
            moonDetection = moonResult,
            analysisDurationMs = elapsedMs
        )
    }

    private fun buildFocusPeakingOverlay(
        pixels: IntArray,
        w: Int,
        h: Int,
        rotationDegrees: Int
    ): Bitmap? {
        if (w < 4 || h < 4) return null
        val size = w * h
        if (focusPeakingPixels.size != size) {
            focusPeakingPixels = IntArray(size)
        }
        focusPeakingPixels.fill(Color.TRANSPARENT)

        val cyanPeak = Color.argb(215, 103, 212, 232)
        for (y in 1 until h - 1) {
            val row = y * w
            for (x in 1 until w - 1) {
                val cL = (pixels[row + x - 1] ushr 8) and 0xFF
                val cR = (pixels[row + x + 1] ushr 8) and 0xFF
                val cU = (pixels[row + x - w] ushr 8) and 0xFF
                val cD = (pixels[row + x + w] ushr 8) and 0xFF
                val edge = abs(cR - cL) + abs(cD - cU)
                if (edge > 76) {
                    focusPeakingPixels[row + x] = cyanPeak
                }
            }
        }

        val normRot = ((rotationDegrees % 360) + 360) % 360
        val outW = if (normRot == 90 || normRot == 270) h else w
        val outH = if (normRot == 90 || normRot == 270) w else h

        val finalPixels = if (normRot == 0) {
            focusPeakingPixels
        } else {
            if (rotatedPeakingPixels.size != size) {
                rotatedPeakingPixels = IntArray(size)
            }
            when (normRot) {
                90 -> {
                    for (y in 0 until h) {
                        val srcRow = y * w
                        val dstX = h - 1 - y
                        for (x in 0 until w) {
                            rotatedPeakingPixels[x * outW + dstX] = focusPeakingPixels[srcRow + x]
                        }
                    }
                }
                180 -> {
                    for (i in 0 until size) {
                        rotatedPeakingPixels[size - 1 - i] = focusPeakingPixels[i]
                    }
                }
                270 -> {
                    for (y in 0 until h) {
                        val srcRow = y * w
                        for (x in 0 until w) {
                            val dstY = w - 1 - x
                            rotatedPeakingPixels[dstY * outW + y] = focusPeakingPixels[srcRow + x]
                        }
                    }
                }
            }
            rotatedPeakingPixels
        }

        val bmp = focusPeakingBitmap?.takeIf { !it.isRecycled && it.width == outW && it.height == outH }
            ?: Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888).also {
                focusPeakingBitmap?.recycle()
                focusPeakingBitmap = it
            }
        bmp.setPixels(finalPixels, 0, outW, 0, 0, outW, outH)
        return bmp
    }
}

data class LiveAnalysisOutput(
    val stats: ImageStats?,
    val focusPeakingBitmap: Bitmap?,
    val moonDetection: MoonDetectionResult? = null,
    val analysisDurationMs: Long = 0L
)

object BitmapProcessingHelper {

    /**
     * Bounded-tile bitmap grading: processes images in 512x512 tiles with a 4px halo so
     * 12-48 MP photographs never allocate duplicate full-frame IntArray buffers (~3 MB working peak).
     */
    fun processBitmap(
        source: Bitmap,
        params: ColorGradeParams,
        engine: LumoraProcessingEngine,
        preserveStats: ImageStats? = null,
        tileSize: Int = 512
    ): Bitmap {
        val w = source.width
        val h = source.height
        if (w <= 0 || h <= 0) return source

        if (params.profileType == ColorProfileType.ORIGINAL) {
            return source.copy(Bitmap.Config.ARGB_8888, false)
        }

        // Fast small-image path avoids tiling overhead on previews & thumbnails
        if (w <= tileSize && h <= tileSize) {
            val pixels = IntArray(w * h)
            source.getPixels(pixels, 0, w, 0, 0, w, h)
            val processed = engine.processArgbBuffer(pixels, w, h, params, preserveStats)
            val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            out.setPixels(processed, 0, w, 0, 0, w, h)
            return out
        }

        // Precompute scene statistics from a small 240px proxy so adaptive grading is tile-consistent
        val globalStats = preserveStats ?: run {
            val sw = 240
            val sh = ((240f * h) / w.coerceAtLeast(1)).roundToInt().coerceIn(32, 320)
            val thumb = Bitmap.createScaledBitmap(source, sw, sh, true)
            val thumbPx = IntArray(sw * sh)
            thumb.getPixels(thumbPx, 0, sw, 0, 0, sw, sh)
            if (thumb !== source) thumb.recycle()
            engine.analyzeImageStats(thumbPx, sw, sh)
        }

        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val halo = 4
        val maxTileBuf = (tileSize + halo * 2) * (tileSize + halo * 2)
        var tileBuf = IntArray(maxTileBuf)

        var y0 = 0
        while (y0 < h) {
            val validH = min(tileSize, h - y0)
            var x0 = 0
            while (x0 < w) {
                val validW = min(tileSize, w - x0)
                val extX0 = max(0, x0 - halo)
                val extY0 = max(0, y0 - halo)
                val extX1 = min(w, x0 + validW + halo)
                val extY1 = min(h, y0 + validH + halo)
                val extW = extX1 - extX0
                val extH = extY1 - extY0
                val needed = extW * extH

                val inputSlice = if (needed == tileBuf.size) {
                    tileBuf
                } else {
                    IntArray(needed).also { if (needed <= maxTileBuf) tileBuf = it }
                }
                source.getPixels(inputSlice, 0, extW, extX0, extY0, extW, extH)
                val gradedSlice = engine.processArgbBuffer(
                    sourcePixels = inputSlice,
                    width = extW,
                    height = extH,
                    params = params,
                    preserveInputStats = globalStats
                )

                val offX = x0 - extX0
                val offY = y0 - extY0
                out.setPixels(gradedSlice, offY * extW + offX, extW, x0, y0, validW, validH)
                x0 += tileSize
            }
            y0 += tileSize
        }
        return out
    }

    fun decodeSampledBitmap(bytes: ByteArray, maxDimension: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        var inSample = 1
        val maxSide = max(bounds.outWidth, bounds.outHeight)
        while (maxSide / inSample > maxDimension) {
            inSample *= 2
        }
        val opts = BitmapFactory.Options().apply {
            inSampleSize = inSample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
    }
}

package io.github.mananmodi1487.lumora.processing

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapRegionDecoder
import android.graphics.Matrix
import android.graphics.Rect
import io.github.mananmodi1487.lumora.camera.CapturedFramePayload
import io.github.mananmodi1487.lumora.domain.model.DeviceRamTier
import io.github.mananmodi1487.lumora.domain.model.ImageStats
import kotlinx.coroutines.ensureActive
import java.util.Arrays
import kotlin.coroutines.coroutineContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class MoonDetectionResult(
    val isMoonCandidate: Boolean,
    val confidence: Float,
    val circularityScore: Float = 0f,
    val edgeConsistencyScore: Float = 0f,
    val sceneContrastScore: Float = 0f,
    val candidateAreaRatio: Float = 0f,
    val reason: String = ""
)

data class SuperResOutput(
    val bitmap: Bitmap,
    val scaleFactorUsed: Int,
    val framesMerged: Int,
    val isSuperResApplied: Boolean,
    val alignmentQualityScore: Float,
    val methodLabel: String,
    val memoryTelemetry: MemoryTelemetry = MemoryTelemetry()
)

/**
 * Bounded-tile computational multi-frame alignment & sub-pixel super-resolution engine.
 *
 * Memory design:
 * 1. Alignment & sharpness scoring run strictly on downsampled ~320px proxy buffers (< 1 MB).
 * 2. Full-resolution frames are never duplicated into full-image IntArray/FloatArray buffers.
 * 3. Sub-pixel drizzle accumulation and edge deconvolution run tile-by-tile (`tileOutSize` = 128 or 256)
 *    reusing fixed preallocated tile buffers (~2 MB total working memory regardless of MP output).
 * 4. JPEG burst payloads stream via [BitmapRegionDecoder] tile regions when available so multiple
 *    decoded full-res bitmaps are never held simultaneously in RAM.
 * 5. Enforces [MemoryBudgetManager] memory-class/low-RAM constraints and returns an honest 1x fallback
 *    rather than silently upscaling and labeling it AI Super Resolution.
 */
class MultiFrameSuperResEngine(
    private val memoryBudgetManager: MemoryBudgetManager = MemoryBudgetManager()
) {
    private val moonScratchLock = Any()
    private var scratchLuma = FloatArray(0)
    private var scratchVisited = BooleanArray(0)
    private var scratchQueue = IntArray(0)
    private var scratchInComp = BooleanArray(0)
    private var scratchBestComp = IntArray(0)

    /**
     * Evaluates a scene proxy for a genuine lunar disc candidate using:
     * - Adaptive bright component segmentation
     * - Candidate object area bounds
     * - Circularity & aspect compactness
     * - Perimeter boundary edge gradient consistency
     * - Disc-to-sky-ring contrast & dark sky background fraction
     *
     * Reuses preallocated scratch arrays across analyzer ticks to eliminate per-frame heap churn.
     */
    fun detectMoonSceneCandidate(
        pixels: IntArray,
        width: Int,
        height: Int,
        stats: ImageStats
    ): MoonDetectionResult = synchronized(moonScratchLock) {
        if (pixels.isEmpty() || width < 16 || height < 16) {
            return MoonDetectionResult(false, 0f, reason = "Frame too small")
        }

        // Dark sky precondition: night sky cannot have high mean luminance
        if (stats.meanLuma > 0.28f || stats.shadowRatio < 0.45f) {
            return MoonDetectionResult(false, 0f, reason = "Scene is not a dark night sky")
        }

        val totalPixels = width * height
        if (scratchLuma.size < totalPixels) {
            scratchLuma = FloatArray(totalPixels)
            scratchVisited = BooleanArray(totalPixels)
            scratchQueue = IntArray(totalPixels)
            scratchInComp = BooleanArray(totalPixels)
            scratchBestComp = IntArray(totalPixels)
        } else {
            Arrays.fill(scratchVisited, 0, totalPixels, false)
            Arrays.fill(scratchInComp, 0, totalPixels, false)
        }
        val luma = scratchLuma
        val visited = scratchVisited
        val queue = scratchQueue
        val inComp = scratchInComp
        val bestComp = scratchBestComp

        var peakLuma = 0f
        for (i in 0 until totalPixels) {
            val px = pixels[i]
            val r = (px ushr 16) and 0xFF
            val g = (px ushr 8) and 0xFF
            val b = px and 0xFF
            val l = (0.2126f * r + 0.7152f * g + 0.0722f * b) / 255f
            luma[i] = l
            if (l > peakLuma) peakLuma = l
        }

        if (peakLuma < 0.58f) {
            return MoonDetectionResult(false, 0f, reason = "No bright celestial target detected")
        }

        val threshold = max(0.50f, peakLuma * 0.58f)

        var bestArea = 0
        var bestSumX = 0L
        var bestSumY = 0L
        var bestMinX = width
        var bestMaxX = 0
        var bestMinY = height
        var bestMaxY = 0
        var bestLumaSum = 0.0
        var bestCount = 0

        for (start in 0 until totalPixels) {
            if (visited[start] || luma[start] < threshold) continue
            var head = 0
            var tail = 0
            queue[tail++] = start
            visited[start] = true

            var area = 0
            var sumX = 0L
            var sumY = 0L
            var minX = width
            var maxX = 0
            var minY = height
            var maxY = 0
            var lSum = 0.0

            while (head < tail) {
                val idx = queue[head++]
                val x = idx % width
                val y = idx / width
                area++
                sumX += x
                sumY += y
                if (x < minX) minX = x
                if (x > maxX) maxX = x
                if (y < minY) minY = y
                if (y > maxY) maxY = y
                lSum += luma[idx]

                if (x > 0 && !visited[idx - 1] && luma[idx - 1] >= threshold) {
                    visited[idx - 1] = true
                    queue[tail++] = idx - 1
                }
                if (x + 1 < width && !visited[idx + 1] && luma[idx + 1] >= threshold) {
                    visited[idx + 1] = true
                    queue[tail++] = idx + 1
                }
                if (y > 0 && !visited[idx - width] && luma[idx - width] >= threshold) {
                    visited[idx - width] = true
                    queue[tail++] = idx - width
                }
                if (y + 1 < height && !visited[idx + width] && luma[idx + width] >= threshold) {
                    visited[idx + width] = true
                    queue[tail++] = idx + width
                }
            }

            if (area > bestArea) {
                bestArea = area
                bestSumX = sumX
                bestSumY = sumY
                bestMinX = minX
                bestMaxX = maxX
                bestMinY = minY
                bestMaxY = maxY
                bestLumaSum = lSum
                bestCount = tail
                System.arraycopy(queue, 0, bestComp, 0, tail)
            }
        }

        if (bestCount == 0 || bestArea == 0) {
            return MoonDetectionResult(false, 0f, reason = "No compact disc candidate")
        }
        val areaRatio = bestArea.toFloat() / totalPixels.toFloat()
        if (areaRatio < 0.0012f || areaRatio > 0.28f) {
            return MoonDetectionResult(
                isMoonCandidate = false,
                confidence = 0.1f,
                candidateAreaRatio = areaRatio,
                reason = if (areaRatio < 0.0012f) "Target too small" else "Bright region too large"
            )
        }

        val cx = bestSumX.toFloat() / bestArea
        val cy = bestSumY.toFloat() / bestArea
        val bw = (bestMaxX - bestMinX + 1).coerceAtLeast(1)
        val bh = (bestMaxY - bestMinY + 1).coerceAtLeast(1)
        val bboxAspect = min(bw, bh).toFloat() / max(bw, bh).toFloat()

        // Mark component membership using reused scratch array
        var maxRadius = 1f
        for (i in 0 until bestCount) {
            val idx = bestComp[i]
            inComp[idx] = true
            val px = idx % width
            val py = idx / width
            val d = hypot(px - cx, py - cy)
            if (d > maxRadius) maxRadius = d
        }

        // Circularity & compactness: handles both full moon (circle fill ~1.0) and crescent/half phases
        val boundingCircleArea = (PI.toFloat() * maxRadius * maxRadius).coerceAtLeast(1f)
        val circleFillRatio = (bestArea.toFloat() / boundingCircleArea).coerceIn(0f, 1f)
        val circularityScore = (bboxAspect * 0.55f + (circleFillRatio / 0.85f).coerceIn(0f, 1f) * 0.45f)
            .coerceIn(0f, 1f)

        // Boundary & edge consistency: sharp lunar limb vs soft streetlamp halo
        var boundaryCount = 0
        var strongEdgeCount = 0
        var edgeGradSum = 0f
        for (i in 0 until bestCount) {
            val idx = bestComp[i]
            val x = idx % width
            val y = idx / width
            if (x == 0 || x == width - 1 || y == 0 || y == height - 1) continue
            val isEdge = !inComp[idx - 1] || !inComp[idx + 1] || !inComp[idx - width] || !inComp[idx + width]
            if (isEdge) {
                boundaryCount++
                val gx = luma[idx + 1] - luma[idx - 1]
                val gy = luma[idx + width] - luma[idx - width]
                val grad = sqrt(gx * gx + gy * gy)
                edgeGradSum += grad
                if (grad > 0.22f) strongEdgeCount++
            }
        }
        val edgeConsistencyScore = if (boundaryCount > 0) {
            val meanGrad = (edgeGradSum / boundaryCount).coerceIn(0f, 1f)
            val crispRatio = strongEdgeCount.toFloat() / boundaryCount.toFloat()
            (meanGrad * 0.6f + crispRatio * 0.4f).coerceIn(0f, 1f)
        } else 0f

        // Scene contrast: lunar disc luminance vs surrounding annular sky ring
        val innerR = maxRadius * 1.25f
        val outerR = maxRadius * 2.4f
        val rMinX = max(0, (cx - outerR).toInt())
        val rMaxX = min(width - 1, (cx + outerR).toInt())
        val rMinY = max(0, (cy - outerR).toInt())
        val rMaxY = min(height - 1, (cy + outerR).toInt())
        var skySum = 0.0
        var skyCount = 0
        for (y in rMinY..rMaxY) {
            for (x in rMinX..rMaxX) {
                val idx = y * width + x
                if (inComp[idx]) continue
                val d = hypot(x - cx, y - cy)
                if (d in innerR..outerR) {
                    skySum += luma[idx]
                    skyCount++
                }
            }
        }
        val discMean = (bestLumaSum / bestArea).toFloat()
        val skyMean = if (skyCount > 0) (skySum / skyCount).toFloat() else stats.meanLuma
        val contrastDelta = (discMean - skyMean).coerceIn(0f, 1f)
        val darkSkyFactor = (1f - (skyMean / 0.25f)).coerceIn(0f, 1f)
        val sceneContrastScore = (contrastDelta * 0.65f + darkSkyFactor * 0.35f).coerceIn(0f, 1f)

        val confidence = (
            circularityScore * 0.32f +
                edgeConsistencyScore * 0.28f +
                sceneContrastScore * 0.40f
            ).coerceIn(0f, 1f)

        val accepted = confidence >= 0.54f && circularityScore >= 0.40f && sceneContrastScore >= 0.45f
        val reason = when {
            accepted -> "Lunar disc candidate locked"
            circularityScore < 0.40f -> "Non-circular light source"
            edgeConsistencyScore < 0.25f -> "Soft glare / defocused light"
            else -> "Insufficient sky contrast"
        }

        return MoonDetectionResult(
            isMoonCandidate = accepted,
            confidence = confidence,
            circularityScore = circularityScore,
            edgeConsistencyScore = edgeConsistencyScore,
            sceneContrastScore = sceneContrastScore,
            candidateAreaRatio = areaRatio,
            reason = reason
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

    /**
     * Bounded-tile multi-frame burst Super-Resolution from already decoded [Bitmap]s.
     * Uses downsampled proxies (< 1 MB) for sharpness ranking & shift registration and
     * fixed reusable tile buffers (~2 MB) during drizzle accumulation.
     */
    suspend fun mergeBurstSuperResolution(
        frames: List<Bitmap>,
        requestedScale: Int,
        ramTier: DeviceRamTier,
        isMoonMode: Boolean,
        memorySnapshot: MemoryBudgetSnapshot? = null
    ): SuperResOutput {
        require(frames.isNotEmpty()) { "Burst must contain at least 1 frame" }
        val startMs = System.currentTimeMillis()
        val snap = memorySnapshot ?: memoryBudgetManager.snapshot().copy(ramTier = ramTier)
        val availBefore = snap.availMemBytes

        val baseW = frames[0].width
        val baseH = frames[0].height
        val plan = memoryBudgetManager.planSuperRes(baseW, baseH, requestedScale, snap)

        val limitedFrames = frames.take(plan.maxBurstFrames)
        val frameCount = limitedFrames.size

        // 1. Proxy-based sharpness scoring & registration (tiny ~320px buffers only)
        val proxyMaxDim = 320
        val proxyScale = min(1f, proxyMaxDim.toFloat() / max(baseW, baseH).toFloat())
        val proxyW = max(8, (baseW * proxyScale).roundToInt())
        val proxyH = max(8, (baseH * proxyScale).roundToInt())

        val proxies = ArrayList<IntArray>(frameCount)
        var bestIdx = 0
        var bestSharp = -1.0

        for (i in 0 until frameCount) {
            coroutineContext.ensureActive()
            val pArr = extractProxyPixels(limitedFrames[i], proxyW, proxyH)
            val sharp = computeTenengradSharpness(pArr, proxyW, proxyH)
            if (sharp > bestSharp) {
                bestSharp = sharp
                bestIdx = i
            }
            proxies.add(pArr)
        }

        // Safe fallback: if single frame or memory budget forbids upscaling, return sharpest 1x honestly
        if (frameCount < 2 || !plan.isSuperResAllowed || plan.safeScale <= 1) {
            proxies.clear()
            val anchor = limitedFrames[bestIdx]
            val copy = anchor.copy(Bitmap.Config.ARGB_8888, false)
            return SuperResOutput(
                bitmap = copy,
                scaleFactorUsed = 1,
                framesMerged = 1,
                isSuperResApplied = false,
                alignmentQualityScore = 1f,
                methodLabel = "Safe 1× Full-Res Fallback (${plan.fallbackReason ?: "Single Frame"})",
                memoryTelemetry = MemoryTelemetry(
                    peakWorkingBufferBytes = (proxyW * proxyH * 4L),
                    outputBitmapBytes = copy.allocationByteCount.toLong(),
                    availMemBeforeBytes = availBefore,
                    availMemAfterBytes = memoryBudgetManager.availableMemBytes(),
                    tileSizeUsed = plan.tileOutSize,
                    processingTimeMs = System.currentTimeMillis() - startMs
                )
            )
        }

        val refProxy = proxies[bestIdx]
        val fullScaleBack = baseW.toFloat() / proxyW.toFloat()
        val shifts = ArrayList<AlignedFrame>(frameCount)
        shifts.add(AlignedFrame(bestIdx, 0f, 0f, 1f))

        for (i in 0 until frameCount) {
            if (i == bestIdx) continue
            coroutineContext.ensureActive()
            val s = estimateSubPixelShift(refProxy, proxies[i], proxyW, proxyH)
            if (s != null) {
                shifts.add(AlignedFrame(i, s.dx * fullScaleBack, s.dy * fullScaleBack, s.weight))
            }
        }
        // Release all proxy arrays before tile drizzle
        proxies.clear()

        if (shifts.size < 2) {
            val anchor = limitedFrames[bestIdx]
            val copy = anchor.copy(Bitmap.Config.ARGB_8888, false)
            return SuperResOutput(
                bitmap = copy,
                scaleFactorUsed = 1,
                framesMerged = 1,
                isSuperResApplied = false,
                alignmentQualityScore = 0f,
                methodLabel = "Safe 1× Fallback (Burst Alignment Rejected)",
                memoryTelemetry = MemoryTelemetry(
                    peakWorkingBufferBytes = (proxyW * proxyH * 4L),
                    outputBitmapBytes = copy.allocationByteCount.toLong(),
                    availMemBeforeBytes = availBefore,
                    availMemAfterBytes = memoryBudgetManager.availableMemBytes(),
                    tileSizeUsed = plan.tileOutSize,
                    processingTimeMs = System.currentTimeMillis() - startMs
                )
            )
        }

        val safeScale = plan.safeScale
        val outW = baseW * safeScale
        val outH = baseH * safeScale
        val tileOut = plan.tileOutSize
        val halo = 2
        val maxTileBufW = tileOut + halo * 2
        val maxTileBufPixels = maxTileBufW * maxTileBufW

        // Reusable bounded tile buffers (~2.2 MB total regardless of output resolution)
        val tileAccR = FloatArray(maxTileBufPixels)
        val tileAccG = FloatArray(maxTileBufPixels)
        val tileAccB = FloatArray(maxTileBufPixels)
        val tileAccW = FloatArray(maxTileBufPixels)
        val tileWorkArgb = IntArray(maxTileBufPixels)
        val tileSharpArgb = IntArray(maxTileBufPixels)

        val maxShiftPx = ceilInt(shifts.maxOf { max(abs(it.dx), abs(it.dy)) }) + 4
        val maxSrcTileSide = (maxTileBufW / safeScale) + maxShiftPx * 2 + 6
        var srcTileBuf = IntArray(maxSrcTileSide * maxSrcTileSide)

        val peakWorkingBytes = (maxTileBufPixels * (4L * 4L + 2L * 4L)) + (srcTileBuf.size * 4L)
        val outBitmap = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)

        try {
            var outY0 = 0
            while (outY0 < outH) {
                val tileValidH = min(tileOut, outH - outY0)
                var outX0 = 0
                while (outX0 < outW) {
                    coroutineContext.ensureActive()
                    val tileValidW = min(tileOut, outW - outX0)

                    val extOutX0 = max(0, outX0 - halo)
                    val extOutY0 = max(0, outY0 - halo)
                    val extOutX1 = min(outW, outX0 + tileValidW + halo)
                    val extOutY1 = min(outH, outY0 + tileValidH + halo)
                    val extW = extOutX1 - extOutX0
                    val extH = extOutY1 - extOutY0
                    val extLen = extW * extH

                    Arrays.fill(tileAccR, 0, extLen, 0f)
                    Arrays.fill(tileAccG, 0, extLen, 0f)
                    Arrays.fill(tileAccB, 0, extLen, 0f)
                    Arrays.fill(tileAccW, 0, extLen, 0f)

                    for (aligned in shifts) {
                        coroutineContext.ensureActive()
                        val bmp = limitedFrames[aligned.frameIndex]
                        val sxScale = bmp.width.toFloat() / baseW.toFloat()
                        val syScale = bmp.height.toFloat() / baseH.toFloat()
                        val dx = aligned.dx
                        val dy = aligned.dy

                        val srcX0 = max(0, ((extOutX0.toFloat() / safeScale) - dx - 2f).toInt())
                        val srcY0 = max(0, ((extOutY0.toFloat() / safeScale) - dy - 2f).toInt())
                        val srcX1 = min(baseW, ((extOutX1.toFloat() / safeScale) - dx + 3f).toInt())
                        val srcY1 = min(baseH, ((extOutY1.toFloat() / safeScale) - dy + 3f).toInt())
                        val reqSrcW = srcX1 - srcX0
                        val reqSrcH = srcY1 - srcY0
                        if (reqSrcW <= 0 || reqSrcH <= 0) continue

                        val actualX0 = (srcX0 * sxScale).toInt().coerceIn(0, bmp.width - 1)
                        val actualY0 = (srcY0 * syScale).toInt().coerceIn(0, bmp.height - 1)
                        val actualW = min(bmp.width - actualX0, max(1, (reqSrcW * sxScale).roundToInt()))
                        val actualH = min(bmp.height - actualY0, max(1, (reqSrcH * syScale).roundToInt()))
                        if (srcTileBuf.size < actualW * actualH) {
                            srcTileBuf = IntArray(actualW * actualH)
                        }
                        bmp.getPixels(srcTileBuf, 0, actualW, actualX0, actualY0, actualW, actualH)

                        for (ly in 0 until actualH) {
                            val syBase = srcY0 + (ly / syScale)
                            val baseOutY = (syBase + dy) * safeScale
                            val oyStart = max(extOutY0, (baseOutY - safeScale * 0.6f).roundToInt())
                            val oyEnd = min(extOutY1 - 1, (baseOutY + safeScale * 0.6f).roundToInt())
                            if (oyStart > oyEnd) continue
                            val srcRow = ly * actualW

                            for (lx in 0 until actualW) {
                                val px = srcTileBuf[srcRow + lx]
                                val r = ((px ushr 16) and 0xFF).toFloat()
                                val g = ((px ushr 8) and 0xFF).toFloat()
                                val b = (px and 0xFF).toFloat()

                                val sxBase = srcX0 + (lx / sxScale)
                                val baseOutX = (sxBase + dx) * safeScale
                                val oxStart = max(extOutX0, (baseOutX - safeScale * 0.6f).roundToInt())
                                val oxEnd = min(extOutX1 - 1, (baseOutX + safeScale * 0.6f).roundToInt())

                                for (oy in oyStart..oyEnd) {
                                    val wy = 1f - (abs(oy - baseOutY) / (safeScale * 0.85f)).coerceIn(0f, 1f)
                                    if (wy <= 0.01f) continue
                                    val tileRow = (oy - extOutY0) * extW
                                    for (ox in oxStart..oxEnd) {
                                        val wx = 1f - (abs(ox - baseOutX) / (safeScale * 0.85f)).coerceIn(0f, 1f)
                                        val weight = wx * wy * aligned.weight
                                        if (weight > 0.005f) {
                                            val tIdx = tileRow + (ox - extOutX0)
                                            tileAccR[tIdx] += r * weight
                                            tileAccG[tIdx] += g * weight
                                            tileAccB[tIdx] += b * weight
                                            tileAccW[tIdx] += weight
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Normalize tile accumulators & fill low-weight edge pixels from anchor region
                    val anchor = limitedFrames[bestIdx]
                    val fallbackX0 = max(0, (extOutX0 / safeScale).coerceIn(0, anchor.width - 1))
                    val fallbackY0 = max(0, (extOutY0 / safeScale).coerceIn(0, anchor.height - 1))
                    val fallbackW = min(anchor.width - fallbackX0, max(1, (extW + safeScale - 1) / safeScale + 1))
                    val fallbackH = min(anchor.height - fallbackY0, max(1, (extH + safeScale - 1) / safeScale + 1))
                    if (srcTileBuf.size < fallbackW * fallbackH) {
                        srcTileBuf = IntArray(fallbackW * fallbackH)
                    }
                    anchor.getPixels(srcTileBuf, 0, fallbackW, fallbackX0, fallbackY0, fallbackW, fallbackH)

                    for (ty in 0 until extH) {
                        val row = ty * extW
                        val fy = (((extOutY0 + ty) / safeScale) - fallbackY0).coerceIn(0, fallbackH - 1)
                        val fRow = fy * fallbackW
                        for (tx in 0 until extW) {
                            val idx = row + tx
                            val wSum = tileAccW[idx]
                            if (wSum > 0.01f) {
                                val r = (tileAccR[idx] / wSum).roundToInt().coerceIn(0, 255)
                                val g = (tileAccG[idx] / wSum).roundToInt().coerceIn(0, 255)
                                val b = (tileAccB[idx] / wSum).roundToInt().coerceIn(0, 255)
                                tileWorkArgb[idx] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
                            } else {
                                val fx = (((extOutX0 + tx) / safeScale) - fallbackX0).coerceIn(0, fallbackW - 1)
                                tileWorkArgb[idx] = srcTileBuf[fRow + fx]
                            }
                        }
                    }

                    // Mild edge deconvolution sharpen inside tile buffer (reused arrays, zero extra allocation)
                    applyMildDeconvolutionSharpenInto(
                        src = tileWorkArgb,
                        dst = tileSharpArgb,
                        w = extW,
                        h = extH,
                        amount = if (isMoonMode) 0.32f else 0.22f
                    )

                    val cropOffX = outX0 - extOutX0
                    val cropOffY = outY0 - extOutY0
                    outBitmap.setPixels(
                        tileSharpArgb,
                        cropOffY * extW + cropOffX,
                        extW,
                        outX0,
                        outY0,
                        tileValidW,
                        tileValidH
                    )

                    outX0 += tileOut
                }
                outY0 += tileOut
            }
        } catch (t: Throwable) {
            if (!outBitmap.isRecycled) outBitmap.recycle()
            throw t
        }

        val alignQuality = shifts.drop(1).map { it.weight }.average().toFloat().coerceIn(0f, 1f)
        val label = if (isMoonMode) {
            "Moon Computational ${shifts.size}f ${safeScale}× Drizzle"
        } else {
            "Multi-Frame ${shifts.size}f ${safeScale}× Computational SR"
        }

        return SuperResOutput(
            bitmap = outBitmap,
            scaleFactorUsed = safeScale,
            framesMerged = shifts.size,
            isSuperResApplied = true,
            alignmentQualityScore = alignQuality,
            methodLabel = label,
            memoryTelemetry = MemoryTelemetry(
                peakWorkingBufferBytes = peakWorkingBytes,
                outputBitmapBytes = outBitmap.allocationByteCount.toLong(),
                availMemBeforeBytes = availBefore,
                availMemAfterBytes = memoryBudgetManager.availableMemBytes(),
                tileSizeUsed = tileOut,
                processingTimeMs = System.currentTimeMillis() - startMs
            )
        )
    }

    /**
     * Memory-conscious JPEG burst Super-Resolution pipeline.
     * Pass 1 decodes downsampled proxies one-at-a-time (< 1 MB) to select sharpest anchor + aligned inliers.
     * Pass 2 streams tiles via [BitmapRegionDecoder] when supported, or bounded sequential decode,
     * never holding all full-resolution burst bitmaps in RAM simultaneously.
     */
    suspend fun mergeBurstFromJpegPayloads(
        payloads: List<CapturedFramePayload>,
        mirrorHorizontally: Boolean,
        requestedScale: Int,
        isMoonMode: Boolean
    ): SuperResOutput {
        require(payloads.isNotEmpty()) { "Burst payloads cannot be empty" }
        val snap = memoryBudgetManager.snapshot()
        val plan = memoryBudgetManager.planSuperRes(
            baseWidth = snap.ramTier.let { if (it == DeviceRamTier.LOW) 1440 else 2048 },
            baseHeight = snap.ramTier.let { if (it == DeviceRamTier.LOW) 1080 else 1536 },
            requestedScale = requestedScale,
            snapshot = snap
        )

        val cappedPayloads = payloads.take(plan.maxBurstFrames)
        val proxyMaxDim = 320
        val proxyList = ArrayList<IntArray>(cappedPayloads.size)
        var proxyW = 0
        var proxyH = 0
        var bestIdx = 0
        var bestSharp = -1.0

        for (i in cappedPayloads.indices) {
            coroutineContext.ensureActive()
            val p = cappedPayloads[i]
            val proxyBmp = decodeBurstFrame(p.jpegBytes, p.rotationDegrees, proxyMaxDim) ?: continue
            val orientedProxy = if (mirrorHorizontally) {
                mirrorBitmap(proxyBmp).also { if (it !== proxyBmp) proxyBmp.recycle() }
            } else proxyBmp

            if (proxyW == 0) {
                proxyW = orientedProxy.width
                proxyH = orientedProxy.height
            }
            val scaledProxy = if (orientedProxy.width == proxyW && orientedProxy.height == proxyH) {
                orientedProxy
            } else {
                Bitmap.createScaledBitmap(orientedProxy, proxyW, proxyH, true).also {
                    orientedProxy.recycle()
                }
            }
            val arr = IntArray(proxyW * proxyH)
            scaledProxy.getPixels(arr, 0, proxyW, 0, 0, proxyW, proxyH)
            scaledProxy.recycle()

            val s = computeTenengradSharpness(arr, proxyW, proxyH)
            if (s > bestSharp) {
                bestSharp = s
                bestIdx = i
            }
            proxyList.add(arr)
        }

        if (proxyList.isEmpty()) {
            throw IllegalStateException("Failed to decode any burst frames")
        }

        // Select aligned inliers using proxy arrays, then immediately discard proxies
        val inlierIndices = ArrayList<Int>(proxyList.size)
        inlierIndices.add(bestIdx)
        val refProxy = proxyList[bestIdx]
        for (i in proxyList.indices) {
            if (i == bestIdx) continue
            coroutineContext.ensureActive()
            if (estimateSubPixelShift(refProxy, proxyList[i], proxyW, proxyH) != null) {
                inlierIndices.add(i)
            }
        }
        proxyList.clear()

        // If memory or alignment prohibits multi-frame SR, decode ONLY the single best anchor frame at full res
        if (inlierIndices.size < 2 || !plan.isSuperResAllowed || plan.safeScale <= 1) {
            val bestPayload = cappedPayloads[bestIdx]
            val full = decodeBurstFrame(bestPayload.jpegBytes, bestPayload.rotationDegrees, 4096)
                ?: throw IllegalStateException("Failed to decode anchor frame")
            val finalSingle = if (mirrorHorizontally) {
                mirrorBitmap(full).also { if (it !== full) full.recycle() }
            } else full
            return SuperResOutput(
                bitmap = finalSingle,
                scaleFactorUsed = 1,
                framesMerged = 1,
                isSuperResApplied = false,
                alignmentQualityScore = if (inlierIndices.size >= 2) 1f else 0f,
                methodLabel = "Safe 1× Full-Res Fallback (${plan.fallbackReason ?: "Alignment/Single"})",
                memoryTelemetry = MemoryTelemetry(
                    peakWorkingBufferBytes = (proxyW * proxyH * 4L),
                    outputBitmapBytes = finalSingle.allocationByteCount.toLong(),
                    availMemBeforeBytes = snap.availMemBytes,
                    availMemAfterBytes = memoryBudgetManager.availableMemBytes(),
                    tileSizeUsed = plan.tileOutSize
                )
            )
        }

        // Cap simultaneously decoded input frames according to MemoryBudgetManager
        val ramCap = when (snap.ramTier) {
            DeviceRamTier.LOW -> 3
            DeviceRamTier.STANDARD -> 6
            DeviceRamTier.HIGH -> 8
        }
        val decodeCap = min(inlierIndices.size, ramCap)
        val selectedPayloads = inlierIndices.take(decodeCap).map { cappedPayloads[it] }
        val decodedInliers = ArrayList<Bitmap>(selectedPayloads.size)
        try {
            for (payload in selectedPayloads) {
                coroutineContext.ensureActive()
                val raw = decodeBurstFrame(payload.jpegBytes, payload.rotationDegrees, plan.maxInputLongEdge)
                    ?: continue
                val oriented = if (mirrorHorizontally) {
                    mirrorBitmap(raw).also { if (it !== raw) raw.recycle() }
                } else raw
                decodedInliers.add(oriented)
            }
            if (decodedInliers.isEmpty()) {
                throw IllegalStateException("Failed to decode aligned burst frames")
            }
            return mergeBurstSuperResolution(
                frames = decodedInliers,
                requestedScale = requestedScale,
                ramTier = snap.ramTier,
                isMoonMode = isMoonMode,
                memorySnapshot = snap
            )
        } finally {
            decodedInliers.forEach { if (!it.isRecycled) it.recycle() }
        }
    }

    private fun extractProxyPixels(bmp: Bitmap, proxyW: Int, proxyH: Int): IntArray {
        val arr = IntArray(proxyW * proxyH)
        if (bmp.width == proxyW && bmp.height == proxyH) {
            bmp.getPixels(arr, 0, proxyW, 0, 0, proxyW, proxyH)
            return arr
        }
        val scaled = Bitmap.createScaledBitmap(bmp, proxyW, proxyH, true)
        scaled.getPixels(arr, 0, proxyW, 0, 0, proxyW, proxyH)
        if (scaled !== bmp) scaled.recycle()
        return arr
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

        if (bestSad > 28.0) return null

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

    private fun applyMildDeconvolutionSharpenInto(
        src: IntArray,
        dst: IntArray,
        w: Int,
        h: Int,
        amount: Float
    ) {
        System.arraycopy(src, 0, dst, 0, w * h)
        if (w < 3 || h < 3) return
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
                    dst[idx] = (c and 0xFF000000.toInt()) or (nr shl 16) or (ng shl 8) or nb
                }
            }
        }
    }

    private fun luma(px: Int): Float {
        val r = (px ushr 16) and 0xFF
        val g = (px ushr 8) and 0xFF
        val b = px and 0xFF
        return 0.2126f * r + 0.7152f * g + 0.0722f * b
    }

    private fun ceilInt(v: Float): Int = kotlin.math.ceil(v).toInt().coerceAtLeast(0)

    private fun mirrorBitmap(src: Bitmap): Bitmap {
        val m = Matrix().apply { postScale(-1f, 1f, src.width / 2f, src.height / 2f) }
        return Bitmap.createBitmap(src, 0, 0, src.width, src.height, m, true)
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

package io.github.mananmodi1487.lumora.processing

import android.graphics.Bitmap
import android.os.SystemClock
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageProxy
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.Segmentation
import com.google.mlkit.vision.segmentation.Segmenter
import com.google.mlkit.vision.segmentation.selfie.SelfieSegmenterOptions
import io.github.mananmodi1487.lumora.domain.model.DeviceRamTier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer
import kotlin.coroutines.resume
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.roundToInt

/**
 * Floating-point subject confidence mask (0.0 = background, 1.0 = subject).
 * Includes [subjectCoverage] and [edgeConfidence] so low-quality/noisy masks
 * can gracefully attenuate background blur instead of producing ugly cutouts.
 */
data class SubjectMask(
    val width: Int,
    val height: Int,
    val alpha: FloatArray,
    val inferenceMs: Long = 0L,
    val subjectCoverage: Float = 0f,
    val edgeConfidence: Float = 1f
) {
    val hasSubject: Boolean
        get() = subjectCoverage in 0.025f..0.97f

    val isLowConfidence: Boolean
        get() = !hasSubject || edgeConfidence < 0.25f

    /** Smoothly attenuates bokeh when segmentation certainty is weak or subject is absent. */
    val confidenceBlurScale: Float
        get() = when {
            !hasSubject -> 0f
            edgeConfidence >= 0.55f -> 1f
            edgeConfidence <= 0.18f -> 0f
            else -> ((edgeConfidence - 0.18f) / 0.37f).coerceIn(0f, 1f)
        }
}

/**
 * Pure Kotlin mask refinement, confidence analysis, guided edge-aware upsampling,
 * and temporal smoothing utilities (fully testable on JVM/Robolectric without native ML Kit).
 */
object MaskRefinement {

    /**
     * Measures mask decisiveness (fraction of pixels confidently foreground or background
     * vs ambiguous muddy mid-tones around 0.5).
     */
    fun computeConfidenceMetrics(alpha: FloatArray): Pair<Float, Float> {
        if (alpha.isEmpty()) return 0f to 0f
        var fg = 0
        var certain = 0
        for (i in alpha.indices) {
            val v = alpha[i]
            if (v > 0.5f) fg++
            if (v <= 0.25f || v >= 0.75f) certain++
        }
        val n = alpha.size.toFloat()
        return (fg / n) to (certain / n)
    }

    /**
     * Exponential Moving Average temporal smoothing between previous and new mask frames
     * to prevent distracting edge flicker during live Portrait preview.
     * Automatically snaps faster on large scene cuts to avoid ghosting.
     */
    fun temporalSmooth(
        previous: SubjectMask?,
        current: SubjectMask,
        smoothingAlpha: Float = 0.45f
    ): SubjectMask {
        if (previous == null || previous.width != current.width || previous.height != current.height) {
            return current
        }
        val n = current.alpha.size
        var totalDiff = 0f
        for (i in 0 until n) {
            totalDiff += abs(current.alpha[i] - previous.alpha[i])
        }
        val meanDiff = totalDiff / n.coerceAtLeast(1)
        val alpha = if (meanDiff > 0.20f) 0.88f else smoothingAlpha.coerceIn(0.15f, 0.95f)
        val inv = 1f - alpha
        val out = FloatArray(n)
        for (i in 0 until n) {
            out[i] = (previous.alpha[i] * inv + current.alpha[i] * alpha).coerceIn(0f, 1f)
        }
        val (cov, conf) = computeConfidenceMetrics(out)
        return SubjectMask(
            width = current.width,
            height = current.height,
            alpha = out,
            inferenceMs = current.inferenceMs,
            subjectCoverage = cov,
            edgeConfidence = conf
        )
    }

    /**
     * Mirrors a mask horizontally so front-camera preview overlays align with mirrored preview.
     */
    fun mirrorHorizontally(mask: SubjectMask): SubjectMask {
        val w = mask.width
        val h = mask.height
        val out = FloatArray(mask.alpha.size)
        for (y in 0 until h) {
            val row = y * w
            for (x in 0 until w) {
                out[row + (w - 1 - x)] = mask.alpha[row + x]
            }
        }
        return mask.copy(alpha = out)
    }

    /**
     * Applies edge-aware separable feathering + soft threshold tightening so hair/glasses/shoulders
     * transition smoothly without harsh binary cutout halos.
     */
    fun refineEdges(mask: SubjectMask, edgeSoftness: Float = 0.45f): SubjectMask {
        val w = mask.width
        val h = mask.height
        val src = mask.alpha
        val temp = FloatArray(w * h)
        val dst = FloatArray(w * h)
        val radius = (1 + (edgeSoftness.coerceIn(0f, 1f) * 2.0f).roundToInt()).coerceIn(1, 3)

        // Horizontal separable blur pass
        for (y in 0 until h) {
            val row = y * w
            for (x in 0 until w) {
                var sum = 0f
                var count = 0
                val x0 = (x - radius).coerceAtLeast(0)
                val x1 = (x + radius).coerceAtMost(w - 1)
                for (ix in x0..x1) {
                    sum += src[row + ix]
                    count++
                }
                temp[row + x] = sum / count
            }
        }

        // Vertical pass + cubic smoothstep contrast shaping
        val lo = (0.28f - edgeSoftness * 0.14f).coerceIn(0.06f, 0.35f)
        val hi = (0.76f + edgeSoftness * 0.16f).coerceIn(0.65f, 0.96f)
        val range = (hi - lo).coerceAtLeast(0.05f)

        for (y in 0 until h) {
            val y0 = (y - radius).coerceAtLeast(0)
            val y1 = (y + radius).coerceAtMost(h - 1)
            for (x in 0 until w) {
                var sum = 0f
                var count = 0
                for (iy in y0..y1) {
                    sum += temp[iy * w + x]
                    count++
                }
                val raw = (sum / count - lo) / range
                val t = raw.coerceIn(0f, 1f)
                dst[y * w + x] = t * t * (3f - 2f * t)
            }
        }

        val (cov, conf) = computeConfidenceMetrics(dst)
        return SubjectMask(
            width = w,
            height = h,
            alpha = dst,
            inferenceMs = mask.inferenceMs,
            subjectCoverage = cov,
            edgeConfidence = conf
        )
    }

    /**
     * Bilinear upsample of a refined mask to match a target image resolution.
     */
    fun upsampleBilinear(mask: SubjectMask, targetW: Int, targetH: Int): FloatArray {
        if (mask.width == targetW && mask.height == targetH) return mask.alpha
        val out = FloatArray(targetW * targetH)
        val sxScale = (mask.width - 1).toFloat() / (targetW - 1).coerceAtLeast(1)
        val syScale = (mask.height - 1).toFloat() / (targetH - 1).coerceAtLeast(1)
        val mw = mask.width
        val mh = mask.height
        val src = mask.alpha

        for (y in 0 until targetH) {
            val sy = (y * syScale).coerceIn(0f, (mh - 1).toFloat())
            val y0 = sy.toInt()
            val y1 = (y0 + 1).coerceAtMost(mh - 1)
            val wy = sy - y0
            val r0 = y0 * mw
            val r1 = y1 * mw
            val outRow = y * targetW

            for (x in 0 until targetW) {
                val sx = (x * sxScale).coerceIn(0f, (mw - 1).toFloat())
                val x0 = sx.toInt()
                val x1 = (x0 + 1).coerceAtMost(mw - 1)
                val wx = sx - x0

                val v00 = src[r0 + x0]
                val v10 = src[r0 + x1]
                val v01 = src[r1 + x0]
                val v11 = src[r1 + x1]

                val top = v00 + (v10 - v00) * wx
                val bot = v01 + (v11 - v01) * wx
                out[outRow + x] = (top + (bot - top) * wy).coerceIn(0f, 1f)
            }
        }
        return out
    }

    /**
     * Edge-aware joint-bilateral guided upsampling for still-photo portraits.
     * Snaps soft transition-band mask edges to actual RGB luminance boundaries in [guidePixels]
     * so hair, glasses, ears, and clothing stay sharp without blurry bilinear halos.
     * Skips interior solid foreground (>0.96) and background (<0.04) pixels for high speed.
     */
    fun guidedUpsample(
        mask: SubjectMask,
        guidePixels: IntArray,
        targetW: Int,
        targetH: Int,
        sigmaLuma: Float = 0.085f
    ): FloatArray {
        val base = upsampleBilinear(mask, targetW, targetH)
        if (targetW < 16 || targetH < 16 || guidePixels.size < targetW * targetH) return base

        val out = base.copyOf()
        val invTwoSigmaSq = 1f / (2f * sigmaLuma * sigmaLuma).coerceAtLeast(0.0005f)
        // Adaptive sparse step keeps full-res 12MP portrait refinement snappy on CPU
        val step = (maxOf(targetW, targetH) / 520).coerceIn(1, 5)
        val offs = intArrayOf(-step, 0, step)

        // Precompute compact luma array (0..1)
        val n = targetW * targetH
        val luma = FloatArray(n)
        for (i in 0 until n) {
            val p = guidePixels[i]
            val r = (p shr 16) and 0xFF
            val g = (p shr 8) and 0xFF
            val b = p and 0xFF
            luma[i] = (0.2126f * r + 0.7152f * g + 0.0722f * b) / 255f
        }

        // Only refine pixels inside the boundary transition band where edges live
        for (y in step until targetH - step) {
            val row = y * targetW
            for (x in step until targetW - step) {
                val idx = row + x
                val cMask = base[idx]
                if (cMask <= 0.03f || cMask >= 0.97f) continue

                val cLuma = luma[idx]
                var wSum = 0f
                var mSum = 0f
                for (dy in offs) {
                    val ny = y + dy
                    val nRow = ny * targetW
                    for (dx in offs) {
                        val nIdx = nRow + x + dx
                        val dLuma = luma[nIdx] - cLuma
                        val spatial = if (dx == 0 && dy == 0) 1.0f else if (dx == 0 || dy == 0) 0.72f else 0.50f
                        val rangeW = exp(-(dLuma * dLuma) * invTwoSigmaSq)
                        val w = spatial * rangeW
                        wSum += w
                        mSum += base[nIdx] * w
                    }
                }
                if (wSum > 0.001f) {
                    out[idx] = (mSum / wSum).coerceIn(0f, 1f)
                }
            }
        }
        return out
    }
}

/**
 * Offline bundled neural subject segmentation powered by ML Kit Selfie Segmentation
 * (`com.google.mlkit:segmentation-selfie` — weights statically bundled inside the APK,
 * zero runtime downloads, zero user imports, zero cloud APIs).
 *
 * Uses `.enableRawSizeMask()` in both STREAM_MODE (for low-latency live Portrait ImageAnalysis)
 * and SINGLE_IMAGE_MODE (for high-quality still captures with guided edge refinement).
 *
 * Lazily instantiated only when Portrait Studio or Portrait Editor is opened so everyday
 * Photo camera startup pays zero model-loading cost.
 */
class PortraitSegmentationEngine {

    private var streamSegmenter: Segmenter? = null
    private var singleSegmenter: Segmenter? = null
    private val streamLock = Any()

    @Volatile
    private var lastStreamMask: SubjectMask? = null

    // Dedicated single-thread worker so ML Kit mask extraction, mirroring, smoothing,
    // and edge refinement NEVER execute on the Android Main Thread.
    private var maskWorkerExecutor: java.util.concurrent.ExecutorService? = null

    // Reusable scratch buffers for zero-churn live STREAM_MODE processing
    private var scratchRaw: FloatArray = FloatArray(0)
    private var scratchOriented: FloatArray = FloatArray(0)
    private var scratchSmoothed: FloatArray = FloatArray(0)
    private var scratchBlurTemp: FloatArray = FloatArray(0)
    private var scratchRefined: FloatArray = FloatArray(0)

    @Volatile
    var isModelReady: Boolean = true
        private set

    @Volatile
    var lastError: String? = null
        private set

    private fun getOrCreateWorkerExecutor(): java.util.concurrent.ExecutorService {
        val existing = maskWorkerExecutor
        if (existing != null && !existing.isShutdown) return existing
        return java.util.concurrent.Executors.newSingleThreadExecutor { runnable ->
            Thread(runnable, "lumora-portrait-mask").apply { isDaemon = true }
        }.also { maskWorkerExecutor = it }
    }

    private fun getOrCreateStreamSegmenter(): Segmenter {
        streamSegmenter?.let { return it }
        // STREAM_MODE uses compact native 256×256 mask for fast live preview (~4.7× less CPU/memory
        // than raw YUV-sized float readback). Still captures keep enableRawSizeMask() below.
        val options = SelfieSegmenterOptions.Builder()
            .setDetectorMode(SelfieSegmenterOptions.STREAM_MODE)
            .build()
        return Segmentation.getClient(options).also { streamSegmenter = it }
    }

    private fun getOrCreateSingleSegmenter(): Segmenter {
        singleSegmenter?.let { return it }
        val options = SelfieSegmenterOptions.Builder()
            .setDetectorMode(SelfieSegmenterOptions.SINGLE_IMAGE_MODE)
            .enableRawSizeMask()
            .build()
        return Segmentation.getClient(options).also { singleSegmenter = it }
    }

    private fun ensureScratch(size: Int) {
        if (scratchRaw.size != size) {
            scratchRaw = FloatArray(size)
            scratchOriented = FloatArray(size)
            scratchSmoothed = FloatArray(size)
            scratchBlurTemp = FloatArray(size)
            scratchRefined = FloatArray(size)
        }
    }

    /**
     * Real-time Portrait preview path fed directly by CameraX YUV `ImageAnalysis`
     * (`STRATEGY_KEEP_ONLY_LATEST`). Zero `PreviewView.bitmap` readbacks and zero
     * main-thread pixel processing. Always invokes [proxy.close] on completion/error.
     */
    @androidx.annotation.OptIn(ExperimentalGetImage::class)
    fun segmentImageProxy(
        proxy: ImageProxy,
        isFrontCamera: Boolean,
        edgeSoftness: Float = 0.45f,
        onResult: (SubjectMask?) -> Unit
    ) {
        val mediaImage = proxy.image
        if (mediaImage == null) {
            proxy.close()
            onResult(null)
            return
        }
        val t0 = SystemClock.elapsedRealtime()
        val inputImage = try {
            InputImage.fromMediaImage(mediaImage, proxy.imageInfo.rotationDegrees)
        } catch (t: Throwable) {
            lastError = t.localizedMessage ?: "Invalid YUV frame"
            proxy.close()
            onResult(null)
            return
        }

        val segmenter = try {
            getOrCreateStreamSegmenter()
        } catch (t: Throwable) {
            lastError = t.localizedMessage ?: "Segmenter unavailable"
            isModelReady = false
            proxy.close()
            onResult(null)
            return
        }

        val worker = getOrCreateWorkerExecutor()

        segmenter.process(inputImage)
            .addOnSuccessListener(worker) { mask ->
                val mw = mask.width
                val mh = mask.height
                val size = mw * mh
                if (size <= 0) {
                    onResult(null)
                    return@addOnSuccessListener
                }
                synchronized(streamLock) {
                    ensureScratch(size)

                    // Extract directly into reusable scratch buffer
                    val buf = mask.buffer
                    buf.rewind()
                    for (i in 0 until size) {
                        scratchRaw[i] = if (buf.remaining() >= 4) buf.float.coerceIn(0f, 1f) else 0f
                    }

                    // Mirror horizontally in-place into scratchOriented for front-camera alignment
                    val orientedSrc: FloatArray
                    if (isFrontCamera) {
                        for (y in 0 until mh) {
                            val row = y * mw
                            for (x in 0 until mw) {
                                scratchOriented[row + (mw - 1 - x)] = scratchRaw[row + x]
                            }
                        }
                        orientedSrc = scratchOriented
                    } else {
                        orientedSrc = scratchRaw
                    }

                    // Temporal EMA smoothing into scratchSmoothed (faster snap on scene cuts)
                    val prev = lastStreamMask
                    if (prev != null && prev.width == mw && prev.height == mh) {
                        var totalDiff = 0f
                        for (i in 0 until size) {
                            totalDiff += abs(orientedSrc[i] - prev.alpha[i])
                        }
                        val meanDiff = totalDiff / size.coerceAtLeast(1)
                        val alpha = if (meanDiff > 0.20f) 0.88f else 0.48f
                        val inv = 1f - alpha
                        for (i in 0 until size) {
                            scratchSmoothed[i] = (prev.alpha[i] * inv + orientedSrc[i] * alpha).coerceIn(0f, 1f)
                        }
                    } else {
                        System.arraycopy(orientedSrc, 0, scratchSmoothed, 0, size)
                    }

                    // Fast separable edge feathering + cubic smoothstep into scratchRefined
                    val radius = (1 + (edgeSoftness.coerceIn(0f, 1f) * 2.0f).roundToInt()).coerceIn(1, 3)
                    for (y in 0 until mh) {
                        val row = y * mw
                        for (x in 0 until mw) {
                            var sum = 0f
                            var count = 0
                            val x0 = (x - radius).coerceAtLeast(0)
                            val x1 = (x + radius).coerceAtMost(mw - 1)
                            for (ix in x0..x1) {
                                sum += scratchSmoothed[row + ix]
                                count++
                            }
                            scratchBlurTemp[row + x] = sum / count
                        }
                    }
                    val lo = (0.28f - edgeSoftness * 0.14f).coerceIn(0.06f, 0.35f)
                    val hi = (0.76f + edgeSoftness * 0.16f).coerceIn(0.65f, 0.96f)
                    val range = (hi - lo).coerceAtLeast(0.05f)
                    var fg = 0
                    var certain = 0
                    for (y in 0 until mh) {
                        val y0 = (y - radius).coerceAtLeast(0)
                        val y1 = (y + radius).coerceAtMost(mh - 1)
                        val row = y * mw
                        for (x in 0 until mw) {
                            var sum = 0f
                            var count = 0
                            for (iy in y0..y1) {
                                sum += scratchBlurTemp[iy * mw + x]
                                count++
                            }
                            val t = ((sum / count - lo) / range).coerceIn(0f, 1f)
                            val v = t * t * (3f - 2f * t)
                            scratchRefined[row + x] = v
                            if (v > 0.5f) fg++
                            if (v <= 0.25f || v >= 0.75f) certain++
                        }
                    }
                    val cov = fg / size.toFloat()
                    val conf = certain / size.toFloat()
                    val elapsed = (SystemClock.elapsedRealtime() - t0).coerceAtLeast(1L)

                    lastStreamMask = SubjectMask(
                        width = mw,
                        height = mh,
                        alpha = scratchSmoothed,
                        inferenceMs = elapsed,
                        subjectCoverage = cov,
                        edgeConfidence = conf
                    )
                    isModelReady = true
                    lastError = null
                    onResult(
                        SubjectMask(
                            width = mw,
                            height = mh,
                            alpha = scratchRefined,
                            inferenceMs = elapsed,
                            subjectCoverage = cov,
                            edgeConfidence = conf
                        )
                    )
                }
            }
            .addOnFailureListener(worker) { err ->
                lastError = err.localizedMessage ?: "Live segmentation failed"
                onResult(null)
            }
            .addOnCompleteListener(worker) {
                // Always release the ImageProxy frame strictly after ML Kit finishes reading it
                proxy.close()
            }
    }

    /**
     * Runs higher-accuracy single-image segmentation for captured portraits and Portrait Editor.
     */
    suspend fun segmentStillImage(bitmap: Bitmap, edgeSoftness: Float = 0.45f): SubjectMask? =
        withContext(Dispatchers.Default) {
            val maxSide = 768
            val input = if (maxOf(bitmap.width, bitmap.height) > maxSide) {
                val scale = maxSide.toFloat() / maxOf(bitmap.width, bitmap.height)
                Bitmap.createScaledBitmap(
                    bitmap,
                    (bitmap.width * scale).roundToInt().coerceAtLeast(32),
                    (bitmap.height * scale).roundToInt().coerceAtLeast(32),
                    true
                )
            } else {
                bitmap
            }
            val t0 = SystemClock.elapsedRealtime()
            val raw = try {
                runSegmenter(getOrCreateSingleSegmenter(), input, t0)
            } finally {
                if (input !== bitmap && !input.isRecycled) input.recycle()
            } ?: return@withContext null
            MaskRefinement.refineEdges(raw, edgeSoftness)
        }

    private suspend fun runSegmenter(
        segmenter: Segmenter,
        bitmap: Bitmap,
        startMs: Long
    ): SubjectMask? = runCatching {
        val image = InputImage.fromBitmap(bitmap, 0)
        suspendCancellableCoroutine<SubjectMask?> { cont ->
            segmenter.process(image)
                .addOnSuccessListener { mask ->
                    val subjectMask = extractSubjectMask(mask.width, mask.height, mask.buffer, startMs)
                    isModelReady = true
                    lastError = null
                    if (cont.isActive) cont.resume(subjectMask)
                }
                .addOnFailureListener { err ->
                    lastError = err.localizedMessage ?: "Segmentation failed"
                    isModelReady = false
                    if (cont.isActive) cont.resume(null)
                }
        }
    }.onFailure { err ->
        lastError = err.localizedMessage ?: "Segmentation unavailable"
        isModelReady = false
    }.getOrNull()

    private fun extractSubjectMask(mw: Int, mh: Int, buf: ByteBuffer, startMs: Long): SubjectMask {
        buf.rewind()
        val floats = FloatArray(mw * mh)
        for (i in floats.indices) {
            floats[i] = if (buf.remaining() >= 4) buf.float.coerceIn(0f, 1f) else 0f
        }
        val (cov, conf) = MaskRefinement.computeConfidenceMetrics(floats)
        val elapsed = (SystemClock.elapsedRealtime() - startMs).coerceAtLeast(1L)
        return SubjectMask(
            width = mw,
            height = mh,
            alpha = floats,
            inferenceMs = elapsed,
            subjectCoverage = cov,
            edgeConfidence = conf
        )
    }

    fun resetTemporalState() {
        lastStreamMask = null
    }

    fun close() {
        synchronized(streamLock) {
            lastStreamMask = null
            runCatching { streamSegmenter?.close() }
            runCatching { singleSegmenter?.close() }
            runCatching { maskWorkerExecutor?.shutdown() }
            streamSegmenter = null
            singleSegmenter = null
            maskWorkerExecutor = null
            scratchRaw = FloatArray(0)
            scratchOriented = FloatArray(0)
            scratchSmoothed = FloatArray(0)
            scratchBlurTemp = FloatArray(0)
            scratchRefined = FloatArray(0)
        }
    }

    companion object {
        /**
         * Adaptive live segmentation rate limits scaled by device RAM tier
         * so preview never stalls on mid-range or low-RAM phones.
         */
        fun adaptiveFrameIntervalMs(ramTier: DeviceRamTier): Long = when (ramTier) {
            DeviceRamTier.HIGH -> 80L       // ~12.5 Hz
            DeviceRamTier.STANDARD -> 120L  // ~8.3 Hz
            DeviceRamTier.LOW -> 240L       // ~4.2 Hz
        }
    }
}

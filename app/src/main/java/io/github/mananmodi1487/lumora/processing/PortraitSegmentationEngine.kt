package io.github.mananmodi1487.lumora.processing

import android.graphics.Bitmap
import android.os.SystemClock
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.Segmentation
import com.google.mlkit.vision.segmentation.Segmenter
import com.google.mlkit.vision.segmentation.selfie.SelfieSegmenterOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer
import kotlin.coroutines.resume
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Raw floating-point subject confidence mask (0.0 = background, 1.0 = subject).
 */
data class SubjectMask(
    val width: Int,
    val height: Int,
    val alpha: FloatArray,
    val inferenceMs: Long = 0L,
    val subjectCoverage: Float = 0f
) {
    val hasSubject: Boolean
        get() = subjectCoverage >= 0.025f
}

/**
 * Pure Kotlin mask refinement & temporal smoothing utilities (fully testable on JVM/Robolectric
 * without requiring native ML Kit TFLite binaries).
 */
object MaskRefinement {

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
        // Scene cut / fast movement -> adapt immediately instead of lagging
        val alpha = if (meanDiff > 0.22f) 0.88f else smoothingAlpha.coerceIn(0.15f, 0.95f)
        val inv = 1f - alpha
        val out = FloatArray(n)
        var fgSum = 0f
        for (i in 0 until n) {
            val v = (previous.alpha[i] * inv + current.alpha[i] * alpha).coerceIn(0f, 1f)
            out[i] = v
            if (v > 0.5f) fgSum += 1f
        }
        return SubjectMask(
            width = current.width,
            height = current.height,
            alpha = out,
            inferenceMs = current.inferenceMs,
            subjectCoverage = fgSum / n.coerceAtLeast(1)
        )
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
        val radius = (1 + (edgeSoftness.coerceIn(0f, 1f) * 2.2f).roundToInt()).coerceIn(1, 3)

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

        // Vertical pass + smoothstep contrast shaping to preserve crisp subject interior
        val lo = (0.28f - edgeSoftness * 0.14f).coerceIn(0.06f, 0.35f)
        val hi = (0.76f + edgeSoftness * 0.16f).coerceIn(0.65f, 0.96f)
        val range = (hi - lo).coerceAtLeast(0.05f)
        var fgSum = 0f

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
                // Cubic smoothstep keeps hair feather natural while preventing translucent body holes
                val shaped = t * t * (3f - 2f * t)
                dst[y * w + x] = shaped
                if (shaped > 0.5f) fgSum += 1f
            }
        }

        return SubjectMask(
            width = w,
            height = h,
            alpha = dst,
            inferenceMs = mask.inferenceMs,
            subjectCoverage = fgSum / (w * h).coerceAtLeast(1)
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
}

/**
 * Offline bundled neural subject segmentation powered by ML Kit Selfie Segmentation
 * (`com.google.mlkit:segmentation-selfie` — weights statically bundled inside the APK,
 * zero runtime downloads, zero user imports, zero cloud APIs).
 *
 * Lazily instantiated only when Portrait Studio or Portrait Editor is opened so everyday
 * Photo camera startup pays zero model-loading cost.
 */
class PortraitSegmentationEngine {

    private var streamSegmenter: Segmenter? = null
    private var singleSegmenter: Segmenter? = null
    private var lastStreamMask: SubjectMask? = null

    @Volatile
    var isModelReady: Boolean = true
        private set

    @Volatile
    var lastError: String? = null
        private set

    private fun getOrCreateStreamSegmenter(): Segmenter {
        streamSegmenter?.let { return it }
        val options = SelfieSegmenterOptions.Builder()
            .setDetectorMode(SelfieSegmenterOptions.STREAM_MODE)
            .build()
        return Segmentation.getClient(options).also { streamSegmenter = it }
    }

    private fun getOrCreateSingleSegmenter(): Segmenter {
        singleSegmenter?.let { return it }
        val options = SelfieSegmenterOptions.Builder()
            .setDetectorMode(SelfieSegmenterOptions.SINGLE_IMAGE_MODE)
            .build()
        return Segmentation.getClient(options).also { singleSegmenter = it }
    }

    /**
     * Runs fast stream-mode segmentation for live Portrait Studio preview with temporal smoothing.
     * Caller should pass an appropriately downsampled bitmap (e.g. max side <= 256px).
     */
    suspend fun segmentLiveFrame(bitmap: Bitmap, edgeSoftness: Float = 0.45f): SubjectMask? =
        withContext(Dispatchers.Default) {
            val t0 = SystemClock.elapsedRealtime()
            val raw = runSegmenter(getOrCreateStreamSegmenter(), bitmap, t0) ?: return@withContext null
            val smoothed = MaskRefinement.temporalSmooth(lastStreamMask, raw, smoothingAlpha = 0.48f)
            lastStreamMask = smoothed
            MaskRefinement.refineEdges(smoothed, edgeSoftness)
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
                    val mw = mask.width
                    val mh = mask.height
                    val buf: ByteBuffer = mask.buffer
                    buf.rewind()
                    val floats = FloatArray(mw * mh)
                    var fgCount = 0
                    for (i in floats.indices) {
                        val v = if (buf.remaining() >= 4) buf.float.coerceIn(0f, 1f) else 0f
                        floats[i] = v
                        if (v > 0.5f) fgCount++
                    }
                    isModelReady = true
                    lastError = null
                    val elapsed = (SystemClock.elapsedRealtime() - startMs).coerceAtLeast(1L)
                    if (cont.isActive) {
                        cont.resume(
                            SubjectMask(
                                width = mw,
                                height = mh,
                                alpha = floats,
                                inferenceMs = elapsed,
                                subjectCoverage = fgCount.toFloat() / floats.size.coerceAtLeast(1)
                            )
                        )
                    }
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

    fun resetTemporalState() {
        lastStreamMask = null
    }

    fun close() {
        lastStreamMask = null
        runCatching { streamSegmenter?.close() }
        runCatching { singleSegmenter?.close() }
        streamSegmenter = null
        singleSegmenter = null
    }
}

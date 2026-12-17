package com.example.processing

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Matrix
import androidx.camera.core.ImageProxy
import com.example.domain.model.ColorGradeParams
import com.example.domain.model.ImageStats
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Lightweight, allocation-conscious frame analyzer for CameraX ImageAnalysis.
 * Computes real-time RGB/Luma histograms, scene stats, Moon scene candidate score,
 * and optional Focus Peaking edges without modifying or blurring the PreviewView surface.
 */
class LiveFrameAnalyzer(
    private val engine: LumoraProcessingEngine,
    private val multiFrameEngine: MultiFrameSuperResEngine = MultiFrameSuperResEngine()
) {
    private var reusableSamplePixels = IntArray(0)
    private var focusPeakingBitmap: Bitmap? = null
    private var focusPeakingPixels = IntArray(0)

    fun analyzeImageProxy(
        image: ImageProxy,
        computeFocusPeaking: Boolean,
        detectMoonScene: Boolean = false
    ): LiveAnalysisOutput {
        val width = image.width
        val height = image.height
        val planes = image.planes
        if (planes.isEmpty() || width <= 0 || height <= 0) {
            return LiveAnalysisOutput(ImageStats(), null, MoonDetectionResult(false, 0f))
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

        val hasChroma = planes.size >= 3
        val uBuffer = if (hasChroma) planes[1].buffer else null
        val vBuffer = if (hasChroma) planes[2].buffer else null
        val uvRowStride = if (hasChroma) planes[1].rowStride else 0
        val uvPixelStride = if (hasChroma) planes[1].pixelStride else 0

        var idx = 0
        for (sy in 0 until outH) {
            val py = (sy * stride).coerceAtMost(height - 1)
            val yBase = py * yRowStride
            val uvBase = (py / 2) * uvRowStride

            for (sx in 0 until outW) {
                val px = (sx * stride).coerceAtMost(width - 1)
                val yVal = (yBuffer.get(yBase + px).toInt() and 0xFF)

                if (hasChroma && uBuffer != null && vBuffer != null) {
                    val uvOffset = uvBase + (px / 2) * uvPixelStride
                    val uVal = (uBuffer.get(uvOffset.coerceAtMost(uBuffer.limit() - 1)).toInt() and 0xFF) - 128
                    val vVal = (vBuffer.get(uvOffset.coerceAtMost(vBuffer.limit() - 1)).toInt() and 0xFF) - 128

                    val r = (yVal + (1.370705f * vVal)).roundToInt().coerceIn(0, 255)
                    val g = (yVal - (0.337633f * uVal) - (0.698001f * vVal)).roundToInt().coerceIn(0, 255)
                    val b = (yVal + (1.732446f * uVal)).roundToInt().coerceIn(0, 255)
                    reusableSamplePixels[idx++] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
                } else {
                    reusableSamplePixels[idx++] = (0xFF shl 24) or (yVal shl 16) or (yVal shl 8) or yVal
                }
            }
        }

        val stats = engine.analyzeImageStats(reusableSamplePixels, outW, outH)
        val moonResult = if (detectMoonScene) {
            multiFrameEngine.detectMoonSceneCandidate(reusableSamplePixels, outW, outH, stats)
        } else {
            MoonDetectionResult(false, 0f)
        }

        val peaking = if (computeFocusPeaking) {
            buildFocusPeakingOverlay(reusableSamplePixels, outW, outH, image.imageInfo.rotationDegrees)
        } else {
            null
        }

        return LiveAnalysisOutput(
            stats = stats,
            focusPeakingBitmap = peaking,
            moonDetection = moonResult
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

        val bmp = focusPeakingBitmap?.takeIf { it.width == w && it.height == h }
            ?: Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { focusPeakingBitmap = it }
        bmp.setPixels(focusPeakingPixels, 0, w, 0, 0, w, h)

        return if (rotationDegrees != 0) {
            val matrix = Matrix().apply { postRotate(rotationDegrees.toFloat()) }
            Bitmap.createBitmap(bmp, 0, 0, w, h, matrix, false)
        } else {
            bmp
        }
    }
}

data class LiveAnalysisOutput(
    val stats: ImageStats,
    val focusPeakingBitmap: Bitmap?,
    val moonDetection: MoonDetectionResult = MoonDetectionResult(false, 0f)
)

object BitmapProcessingHelper {

    fun processBitmap(
        source: Bitmap,
        params: ColorGradeParams,
        engine: LumoraProcessingEngine,
        preserveStats: ImageStats? = null
    ): Bitmap {
        val w = source.width
        val h = source.height
        val pixels = IntArray(w * h)
        source.getPixels(pixels, 0, w, 0, 0, w, h)
        val processed = engine.processArgbBuffer(pixels, w, h, params, preserveStats)
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(processed, 0, w, 0, 0, w, h)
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

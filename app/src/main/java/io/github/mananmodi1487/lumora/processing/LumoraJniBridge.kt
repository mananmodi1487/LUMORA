package io.github.mananmodi1487.lumora.processing

import io.github.mananmodi1487.lumora.domain.model.ColorGradeParams
import io.github.mananmodi1487.lumora.domain.model.ColorProfileType
import io.github.mananmodi1487.lumora.domain.model.CurvePoint
import io.github.mananmodi1487.lumora.domain.model.HslChannel
import io.github.mananmodi1487.lumora.domain.model.ImageStats
import io.github.mananmodi1487.lumora.domain.model.RgbCurves

/**
 * JNI bridge to the Rust `lumora_engine` shared library (`liblumora_engine.so`).
 *
 * Truthfulness contract:
 * [isNativeLoaded] is true ONLY when `System.loadLibrary("lumora_engine")` actually
 * succeeds at runtime (i.e. native `.so` binaries built via Android NDK + cargo-ndk are
 * packaged in `jniLibs/`). When `.so` binaries are absent, [isNativeLoaded] stays false
 * and [nativeLoadError] explains why.
 */
object LumoraJniBridge {

    val isNativeLoaded: Boolean
    val nativeLoadError: String?

    init {
        var loaded = false
        var errMsg: String? = null
        try {
            System.loadLibrary("lumora_engine")
            loaded = true
        } catch (t: UnsatisfiedLinkError) {
            errMsg = t.message ?: "liblumora_engine.so not packaged"
        } catch (t: SecurityException) {
            errMsg = t.message ?: "SecurityException loading liblumora_engine.so"
        }
        isNativeLoaded = loaded
        nativeLoadError = errMsg
    }

    external fun nativeGetVersion(): String
    external fun nativeAnalyzeImageStats(argbPixels: IntArray, width: Int, height: Int): FloatArray
    external fun nativeComputeAdaptiveParams(
        statsScalars: FloatArray,
        intensity: Float,
        isNight: Boolean,
        isPortrait: Boolean,
        isHdr: Boolean
    ): FloatArray

    external fun nativeProcessArgbBuffer(
        srcPixels: IntArray,
        width: Int,
        height: Int,
        paramsArray: FloatArray,
        hslArray: FloatArray,
        curvesArray: FloatArray,
        optionalStats: FloatArray
    ): IntArray

    external fun nativeComputePreviewColorMatrix(
        paramsArray: FloatArray,
        optionalStats: FloatArray
    ): FloatArray

    fun packStatsScalars(stats: ImageStats): FloatArray = floatArrayOf(
        stats.meanLuma,
        stats.shadowRatio,
        stats.highlightRatio,
        stats.dynamicRangeEstimate,
        stats.colorCastR,
        stats.colorCastG,
        stats.colorCastB,
        stats.saturationMean,
        stats.skinToneRatio
    )

    fun unpackStats(packed: FloatArray): ImageStats {
        if (packed.size < 9 + 256) return ImageStats()
        val histL = IntArray(64) { i -> packed[9 + i].toInt() }
        val histR = IntArray(64) { i -> packed[9 + 64 + i].toInt() }
        val histG = IntArray(64) { i -> packed[9 + 128 + i].toInt() }
        val histB = IntArray(64) { i -> packed[9 + 192 + i].toInt() }
        return ImageStats(
            meanLuma = packed[0],
            shadowRatio = packed[1],
            highlightRatio = packed[2],
            dynamicRangeEstimate = packed[3],
            colorCastR = packed[4],
            colorCastG = packed[5],
            colorCastB = packed[6],
            saturationMean = packed[7],
            skinToneRatio = packed[8],
            histogramLuma = histL,
            histogramR = histR,
            histogramG = histG,
            histogramB = histB
        )
    }

    fun packParams(params: ColorGradeParams): FloatArray {
        val code = when (params.profileType) {
            ColorProfileType.ORIGINAL -> 0f
            ColorProfileType.ADAPTIVE_NATURAL -> 1f
            ColorProfileType.CINEMATIC_PREMIUM -> 2f
            ColorProfileType.ULTRA_VIBRANT -> 3f
            ColorProfileType.CUSTOM -> 4f
        }
        return floatArrayOf(
            code,
            params.intensity,
            params.exposureEv,
            params.contrast,
            params.highlights,
            params.shadows,
            params.whites,
            params.blacks,
            params.temperature,
            params.tint,
            params.vibrance,
            params.saturation,
            params.sharpness,
            params.noiseReduction,
            params.grain,
            params.vignette,
            params.shadowTintCool,
            params.highlightTintWarm
        )
    }

    fun packHsl(params: ColorGradeParams): FloatArray {
        val channels = HslChannel.entries
        val out = FloatArray(channels.size * 3)
        for (i in channels.indices) {
            val adj = params.hsl[channels[i]]
            if (adj != null) {
                out[i * 3] = adj.hueShift
                out[i * 3 + 1] = adj.saturation
                out[i * 3 + 2] = adj.luminance
            }
        }
        return out
    }

    fun packCurves(curves: RgbCurves): FloatArray {
        val totalPts = curves.master.size + curves.red.size + curves.green.size + curves.blue.size
        val out = FloatArray(4 + totalPts * 2)
        out[0] = curves.master.size.toFloat()
        out[1] = curves.red.size.toFloat()
        out[2] = curves.green.size.toFloat()
        out[3] = curves.blue.size.toFloat()
        var idx = 4
        fun writeList(list: List<CurvePoint>) {
            for (pt in list) {
                out[idx++] = pt.x
                out[idx++] = pt.y
            }
        }
        writeList(curves.master)
        writeList(curves.red)
        writeList(curves.green)
        writeList(curves.blue)
        return out
    }
}

package io.github.mananmodi1487.lumora.processing

import io.github.mananmodi1487.lumora.domain.model.ColorGradeParams
import io.github.mananmodi1487.lumora.domain.model.ColorProfileType
import io.github.mananmodi1487.lumora.domain.model.ImageStats

/**
 * Primary [LumoraProcessingEngine] implementation wired to the `lumora_engine` Rust JNI library.
 *
 * When `liblumora_engine.so` is compiled and packaged for the active ABI, all color grading,
 * RGB curves, HSL, histogram, and image statistics run in native Rust via JNI.
 * When `.so` binaries have not been built (e.g. JVM unit test host or NDK-less build environment),
 * it delegates transparently to [KotlinLumoraProcessingEngine] and reports that status honestly.
 */
class RustLumoraProcessingEngine(
    private val kotlinFallback: KotlinLumoraProcessingEngine = KotlinLumoraProcessingEngine()
) : LumoraProcessingEngine {

    val isNativeRustActive: Boolean
        get() = LumoraJniBridge.isNativeLoaded

    override val engineName: String
        get() = if (LumoraJniBridge.isNativeLoaded) {
            runCatching { LumoraJniBridge.nativeGetVersion() }
                .getOrDefault("lumora_engine Rust JNI v0.2.0")
        } else {
            "Kotlin Deterministic Fallback (${LumoraJniBridge.nativeLoadError ?: "Rust .so not built"})"
        }

    override fun analyzeImageStats(
        argbPixels: IntArray,
        width: Int,
        height: Int
    ): ImageStats {
        if (!LumoraJniBridge.isNativeLoaded) {
            return kotlinFallback.analyzeImageStats(argbPixels, width, height)
        }
        val packed = LumoraJniBridge.nativeAnalyzeImageStats(argbPixels, width, height)
        return LumoraJniBridge.unpackStats(packed)
    }

    override fun computeAdaptiveNaturalParams(
        stats: ImageStats,
        intensity: Float,
        isNightMode: Boolean,
        isPortraitMode: Boolean,
        isHdrScene: Boolean
    ): ColorGradeParams {
        if (!LumoraJniBridge.isNativeLoaded) {
            return kotlinFallback.computeAdaptiveNaturalParams(
                stats, intensity, isNightMode, isPortraitMode, isHdrScene
            )
        }
        val out = LumoraJniBridge.nativeComputeAdaptiveParams(
            statsScalars = LumoraJniBridge.packStatsScalars(stats),
            intensity = intensity,
            isNight = isNightMode,
            isPortrait = isPortraitMode,
            isHdr = isHdrScene
        )
        if (out.size < 18) {
            return kotlinFallback.computeAdaptiveNaturalParams(
                stats, intensity, isNightMode, isPortraitMode, isHdrScene
            )
        }
        return ColorGradeParams(
            profileId = "preset_adaptive_natural",
            name = "Adaptive Natural",
            profileType = ColorProfileType.ADAPTIVE_NATURAL,
            intensity = out[1],
            exposureEv = out[2],
            contrast = out[3],
            highlights = out[4],
            shadows = out[5],
            whites = out[6],
            blacks = out[7],
            temperature = out[8],
            tint = out[9],
            vibrance = out[10],
            saturation = out[11],
            sharpness = out[12],
            noiseReduction = out[13],
            isBuiltIn = true
        )
    }

    override fun processArgbBuffer(
        sourcePixels: IntArray,
        width: Int,
        height: Int,
        params: ColorGradeParams,
        preserveInputStats: ImageStats?
    ): IntArray {
        if (!LumoraJniBridge.isNativeLoaded) {
            return kotlinFallback.processArgbBuffer(
                sourcePixels, width, height, params, preserveInputStats
            )
        }
        return LumoraJniBridge.nativeProcessArgbBuffer(
            srcPixels = sourcePixels,
            width = width,
            height = height,
            paramsArray = LumoraJniBridge.packParams(params),
            hslArray = LumoraJniBridge.packHsl(params),
            curvesArray = LumoraJniBridge.packCurves(params.curves),
            optionalStats = preserveInputStats?.let { LumoraJniBridge.packStatsScalars(it) }
                ?: FloatArray(0)
        )
    }

    override fun computePreviewColorMatrix(
        params: ColorGradeParams,
        liveStats: ImageStats?
    ): FloatArray {
        if (!LumoraJniBridge.isNativeLoaded || params.isMonochrome) {
            return kotlinFallback.computePreviewColorMatrix(params, liveStats)
        }
        return LumoraJniBridge.nativeComputePreviewColorMatrix(
            paramsArray = LumoraJniBridge.packParams(params),
            optionalStats = liveStats?.let { LumoraJniBridge.packStatsScalars(it) } ?: FloatArray(0)
        )
    }
}

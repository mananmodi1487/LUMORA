package io.github.mananmodi1487.lumora.processing

import io.github.mananmodi1487.lumora.domain.model.ColorGradeParams
import io.github.mananmodi1487.lumora.domain.model.ImageStats

/**
 * Isolated computational photography & color-grading engine contract.
 *
 * Designed as a clean FFI boundary so a future Android NDK / Rust library
 * (via JNI or UniFFI) can replace [KotlinLumoraProcessingEngine] without
 * touching CameraX capture, UI, or persistence layers.
 */
interface LumoraProcessingEngine {

    val engineName: String

    fun analyzeImageStats(
        argbPixels: IntArray,
        width: Int,
        height: Int
    ): ImageStats

    fun computeAdaptiveNaturalParams(
        stats: ImageStats,
        intensity: Float,
        isNightMode: Boolean = false,
        isPortraitMode: Boolean = false,
        isHdrScene: Boolean = false
    ): ColorGradeParams

    fun processArgbBuffer(
        sourcePixels: IntArray,
        width: Int,
        height: Int,
        params: ColorGradeParams,
        preserveInputStats: ImageStats? = null
    ): IntArray

    fun computePreviewColorMatrix(
        params: ColorGradeParams,
        liveStats: ImageStats? = null
    ): FloatArray
}

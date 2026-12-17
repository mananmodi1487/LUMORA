package io.github.mananmodi1487.lumora.domain.model

import androidx.compose.runtime.Immutable

enum class ColorProfileType(val displayName: String, val shortCode: String, val description: String) {
    ADAPTIVE_NATURAL(
        displayName = "Adaptive Natural",
        shortCode = "NATURAL",
        description = "Deterministic scene-aware tone, highlight recovery, and lifelike skin preservation."
    ),
    CINEMATIC_PREMIUM(
        displayName = "Cinematic Premium",
        shortCode = "CINEMA",
        description = "Filmic highlight roll-off, rich matte shadow depth, and refined warm-cool balance."
    ),
    ULTRA_VIBRANT(
        displayName = "Ultra Vibrant",
        shortCode = "VIBRANT",
        description = "Expressive color brilliance and deep micro-contrast with highlight clipping guard."
    ),
    CUSTOM(
        displayName = "Custom Profile",
        shortCode = "CUSTOM",
        description = "User-authored RGB curves, 8-channel HSL, and custom optical grading."
    ),
    ORIGINAL(
        displayName = "Original Sensor",
        shortCode = "RAW/ORIG",
        description = "Unprocessed sensor JPEG output preserved before Lumora grading."
    )
}

enum class HslChannel(val label: String, val centerHueDeg: Float) {
    RED("Red", 0f),
    ORANGE("Orange", 30f),
    YELLOW("Yellow", 60f),
    GREEN("Green", 120f),
    AQUA("Aqua", 180f),
    BLUE("Blue", 235f),
    PURPLE("Purple", 280f),
    MAGENTA("Magenta", 325f)
}

@Immutable
data class HslAdjustment(
    val hueShift: Float = 0f,     // -30f .. +30f degrees
    val saturation: Float = 0f,   // -1f .. +1f
    val luminance: Float = 0f     // -1f .. +1f
)

@Immutable
data class CurvePoint(
    val x: Float, // 0f .. 1f
    val y: Float  // 0f .. 1f
)

@Immutable
data class RgbCurves(
    val master: List<CurvePoint> = defaultCurve(),
    val red: List<CurvePoint> = defaultCurve(),
    val green: List<CurvePoint> = defaultCurve(),
    val blue: List<CurvePoint> = defaultCurve()
) {
    companion object {
        fun defaultCurve(): List<CurvePoint> = listOf(
            CurvePoint(0f, 0f),
            CurvePoint(0.25f, 0.25f),
            CurvePoint(0.5f, 0.5f),
            CurvePoint(0.75f, 0.75f),
            CurvePoint(1f, 1f)
        )
    }
}

@Immutable
data class ColorGradeParams(
    val profileId: String = "preset_adaptive_natural",
    val name: String = "Adaptive Natural",
    val profileType: ColorProfileType = ColorProfileType.ADAPTIVE_NATURAL,
    val intensity: Float = 0.85f,       // 0f .. 1f
    val exposureEv: Float = 0f,         // -2f .. +2f
    val contrast: Float = 0f,           // -1f .. +1f
    val highlights: Float = 0f,         // -1f .. +1f (negative recovers highlights)
    val shadows: Float = 0f,            // -1f .. +1f (positive lifts shadows)
    val whites: Float = 0f,             // -1f .. +1f
    val blacks: Float = 0f,             // -1f .. +1f
    val temperature: Float = 0f,        // -1f .. +1f (cool to warm)
    val tint: Float = 0f,               // -1f .. +1f (green to magenta)
    val vibrance: Float = 0f,           // -1f .. +1f
    val saturation: Float = 0f,         // -1f .. +1f
    val sharpness: Float = 0.15f,       // 0f .. 1f
    val grain: Float = 0f,              // 0f .. 1f
    val vignette: Float = 0f,           // 0f .. 1f
    val noiseReduction: Float = 0f,     // 0f .. 1f
    val shadowTintCool: Float = 0f,     // 0f .. 1f (cinematic shadow split)
    val highlightTintWarm: Float = 0f,  // 0f .. 1f (cinematic highlight split)
    val hsl: Map<HslChannel, HslAdjustment> = emptyMap(),
    val curves: RgbCurves = RgbCurves(),
    val isBuiltIn: Boolean = true,
    val updatedAtMs: Long = 0L
) {
    companion object {
        fun presetFor(type: ColorProfileType, intensity: Float = 0.85f): ColorGradeParams = when (type) {
            ColorProfileType.ADAPTIVE_NATURAL -> ColorGradeParams(
                profileId = "preset_adaptive_natural",
                name = "Adaptive Natural",
                profileType = ColorProfileType.ADAPTIVE_NATURAL,
                intensity = intensity,
                contrast = 0.06f,
                highlights = -0.22f,
                shadows = 0.18f,
                vibrance = 0.14f,
                saturation = 0.03f,
                sharpness = 0.22f,
                isBuiltIn = true
            )
            ColorProfileType.CINEMATIC_PREMIUM -> ColorGradeParams(
                profileId = "preset_cinematic_premium",
                name = "Cinematic Premium",
                profileType = ColorProfileType.CINEMATIC_PREMIUM,
                intensity = intensity,
                contrast = 0.22f,
                highlights = -0.35f,
                shadows = 0.10f,
                blacks = 0.08f,
                temperature = 0.07f,
                vibrance = 0.10f,
                saturation = -0.06f,
                sharpness = 0.16f,
                grain = 0.10f,
                vignette = 0.22f,
                shadowTintCool = 0.24f,
                highlightTintWarm = 0.22f,
                isBuiltIn = true
            )
            ColorProfileType.ULTRA_VIBRANT -> ColorGradeParams(
                profileId = "preset_ultra_vibrant",
                name = "Ultra Vibrant",
                profileType = ColorProfileType.ULTRA_VIBRANT,
                intensity = intensity,
                contrast = 0.24f,
                highlights = -0.28f,
                shadows = 0.20f,
                whites = 0.10f,
                vibrance = 0.44f,
                saturation = 0.16f,
                sharpness = 0.28f,
                hsl = mapOf(
                    HslChannel.GREEN to HslAdjustment(saturation = 0.18f, luminance = -0.05f),
                    HslChannel.BLUE to HslAdjustment(saturation = 0.22f, luminance = -0.06f),
                    HslChannel.AQUA to HslAdjustment(saturation = 0.16f)
                ),
                isBuiltIn = true
            )
            ColorProfileType.CUSTOM -> ColorGradeParams(
                profileId = "custom_default",
                name = "Custom Look",
                profileType = ColorProfileType.CUSTOM,
                intensity = intensity,
                isBuiltIn = false
            )
            ColorProfileType.ORIGINAL -> ColorGradeParams(
                profileId = "preset_original",
                name = "Original Sensor",
                profileType = ColorProfileType.ORIGINAL,
                intensity = 0f,
                sharpness = 0f,
                isBuiltIn = true
            )
        }
    }
}

@Immutable
data class ImageStats(
    val meanLuma: Float = 0.5f,
    val shadowRatio: Float = 0f,
    val highlightRatio: Float = 0f,
    val dynamicRangeEstimate: Float = 1f,
    val colorCastR: Float = 1f,
    val colorCastG: Float = 1f,
    val colorCastB: Float = 1f,
    val saturationMean: Float = 0.3f,
    val skinToneRatio: Float = 0f,
    val histogramLuma: IntArray = IntArray(64),
    val histogramR: IntArray = IntArray(64),
    val histogramG: IntArray = IntArray(64),
    val histogramB: IntArray = IntArray(64)
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ImageStats) return false
        return meanLuma == other.meanLuma &&
            shadowRatio == other.shadowRatio &&
            highlightRatio == other.highlightRatio &&
            histogramLuma.contentEquals(other.histogramLuma)
    }

    override fun hashCode(): Int {
        var result = meanLuma.hashCode()
        result = 31 * result + histogramLuma.contentHashCode()
        return result
    }
}

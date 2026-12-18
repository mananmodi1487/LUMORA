package io.github.mananmodi1487.lumora.domain.model

import androidx.compose.runtime.Immutable

enum class ColorProfileType(val displayName: String, val shortCode: String, val description: String) {
    ORIGINAL(
        displayName = "Original",
        shortCode = "ORIG",
        description = "Untouched sensor output with zero grading applied."
    ),
    ADAPTIVE_NATURAL(
        displayName = "Natural",
        shortCode = "NAT",
        description = "Accurate color, balanced exposure, and believable skin tones."
    ),
    CINEMATIC_PREMIUM(
        displayName = "Cinematic",
        shortCode = "CINE",
        description = "Controlled contrast, filmic shadows, and natural skin."
    ),
    ULTRA_VIBRANT(
        displayName = "Vivid",
        shortCode = "VIVID",
        description = "Energetic, controlled color brilliance without clipping."
    ),
    CUSTOM(
        displayName = "Custom",
        shortCode = "CUSTOM",
        description = "User-authored curves, HSL, and optical look."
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
    val profileId: String = LumoraLooks.ID_NATURAL,
    val name: String = "Natural",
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
    val sharpness: Float = 0.14f,       // 0f .. 1f
    val grain: Float = 0f,              // 0f .. 1f
    val vignette: Float = 0f,           // 0f .. 1f
    val noiseReduction: Float = 0f,     // 0f .. 1f
    val shadowTintCool: Float = 0f,     // 0f .. 1f (cool shadow split)
    val highlightTintWarm: Float = 0f,  // 0f .. 1f (warm highlight split)
    val hsl: Map<HslChannel, HslAdjustment> = emptyMap(),
    val curves: RgbCurves = RgbCurves(),
    val isBuiltIn: Boolean = true,
    val updatedAtMs: Long = 0L
) {
    val isMonochrome: Boolean
        get() = saturation <= -0.95f && vibrance == 0f

    companion object {
        fun presetFor(type: ColorProfileType, intensity: Float = 0.85f): ColorGradeParams = when (type) {
            ColorProfileType.ORIGINAL -> LumoraLooks.original()
            ColorProfileType.ADAPTIVE_NATURAL -> LumoraLooks.natural(intensity)
            ColorProfileType.CINEMATIC_PREMIUM -> LumoraLooks.cinematic(intensity)
            ColorProfileType.ULTRA_VIBRANT -> LumoraLooks.vivid(intensity)
            ColorProfileType.CUSTOM -> ColorGradeParams(
                profileId = "custom_default",
                name = "Custom Look",
                profileType = ColorProfileType.CUSTOM,
                intensity = intensity,
                isBuiltIn = false
            )
        }
    }
}

/**
 * The 12 coherent built-in LUMORA photographic looks.
 * Every look uses deterministic curves, color transforms, highlight roll-off, shadow treatment,
 * and skin-tone protection shared directly across live preview matrices and full-res Rust/Kotlin export.
 */
object LumoraLooks {
    const val ID_ORIGINAL = "preset_original"
    const val ID_NATURAL = "preset_adaptive_natural"
    const val ID_CLEAN = "look_clean"
    const val ID_WARM_PORTRAIT = "look_warm_portrait"
    const val ID_GOLDEN_HOUR = "look_golden_hour"
    const val ID_SOFT_MATTE = "look_soft_matte"
    const val ID_FILM_400 = "look_film_400"
    const val ID_CINEMATIC = "preset_cinematic_premium"
    const val ID_VIVID = "preset_ultra_vibrant"
    const val ID_COOL_NIGHT = "look_cool_night"
    const val ID_MONOCHROME = "look_monochrome"
    const val ID_NOIR = "look_noir"

    fun allBuiltIn(intensity: Float = 0.85f): List<ColorGradeParams> = listOf(
        original(),
        natural(intensity),
        clean(intensity),
        warmPortrait(intensity),
        goldenHour(intensity),
        softMatte(intensity),
        film400(intensity),
        cinematic(intensity),
        vivid(intensity),
        coolNight(intensity),
        monochrome(if (intensity <= 0.05f) 1f else intensity),
        noir(if (intensity <= 0.05f) 1f else intensity)
    )

    fun byId(id: String, intensity: Float = 0.85f): ColorGradeParams = when (id) {
        ID_ORIGINAL -> original()
        ID_NATURAL -> natural(intensity)
        ID_CLEAN -> clean(intensity)
        ID_WARM_PORTRAIT -> warmPortrait(intensity)
        ID_GOLDEN_HOUR -> goldenHour(intensity)
        ID_SOFT_MATTE -> softMatte(intensity)
        ID_FILM_400 -> film400(intensity)
        ID_CINEMATIC -> cinematic(intensity)
        ID_VIVID -> vivid(intensity)
        ID_COOL_NIGHT -> coolNight(intensity)
        ID_MONOCHROME -> monochrome(intensity)
        ID_NOIR -> noir(intensity)
        else -> natural(intensity)
    }

    fun shortDescription(profileId: String): String = when (profileId) {
        ID_ORIGINAL -> "Untouched sensor image"
        ID_NATURAL -> "Accurate color, balanced light & believable skin"
        ID_CLEAN -> "Bright, fresh, crisp without harsh sharpening"
        ID_WARM_PORTRAIT -> "Flattering natural skin & soft warm tones"
        ID_GOLDEN_HOUR -> "Warm highlights & realistic golden light"
        ID_SOFT_MATTE -> "Gentle contrast with restrained lifted shadows"
        ID_FILM_400 -> "Restrained film color, subtle grain & smooth highlights"
        ID_CINEMATIC -> "Controlled contrast, cool shadows & natural skin"
        ID_VIVID -> "Energetic controlled color with highlight protection"
        ID_COOL_NIGHT -> "Balanced cool tones preserving natural skin"
        ID_MONOCHROME -> "Rich, detailed black and white"
        ID_NOIR -> "High-contrast monochrome with controlled highlights"
        else -> "Custom saved photographic look"
    }

    fun original(): ColorGradeParams = ColorGradeParams(
        profileId = ID_ORIGINAL,
        name = "Original",
        profileType = ColorProfileType.ORIGINAL,
        intensity = 0f,
        sharpness = 0f,
        isBuiltIn = true
    )

    fun natural(intensity: Float = 0.85f): ColorGradeParams = ColorGradeParams(
        profileId = ID_NATURAL,
        name = "Natural",
        profileType = ColorProfileType.ADAPTIVE_NATURAL,
        intensity = intensity.coerceIn(0f, 1f),
        contrast = 0.06f,
        highlights = -0.22f,
        shadows = 0.16f,
        whites = 0.03f,
        vibrance = 0.13f,
        saturation = 0.02f,
        sharpness = 0.18f,
        isBuiltIn = true
    )

    fun clean(intensity: Float = 0.85f): ColorGradeParams = ColorGradeParams(
        profileId = ID_CLEAN,
        name = "Clean",
        profileType = ColorProfileType.CUSTOM,
        intensity = intensity.coerceIn(0f, 1f),
        exposureEv = 0.14f,
        contrast = 0.08f,
        highlights = -0.18f,
        shadows = 0.24f,
        whites = 0.12f,
        blacks = 0.04f,
        temperature = -0.04f,
        tint = 0.02f,
        vibrance = 0.10f,
        saturation = -0.03f,
        sharpness = 0.16f,
        curves = RgbCurves(
            master = listOf(
                CurvePoint(0f, 0.01f),
                CurvePoint(0.25f, 0.27f),
                CurvePoint(0.55f, 0.59f),
                CurvePoint(0.82f, 0.85f),
                CurvePoint(1f, 0.99f)
            )
        ),
        isBuiltIn = true
    )

    fun warmPortrait(intensity: Float = 0.85f): ColorGradeParams = ColorGradeParams(
        profileId = ID_WARM_PORTRAIT,
        name = "Warm Portrait",
        profileType = ColorProfileType.CUSTOM,
        intensity = intensity.coerceIn(0f, 1f),
        exposureEv = 0.06f,
        contrast = -0.04f,
        highlights = -0.26f,
        shadows = 0.20f,
        whites = -0.04f,
        blacks = 0.03f,
        temperature = 0.16f,
        tint = 0.05f,
        vibrance = 0.08f,
        saturation = -0.04f,
        sharpness = 0.08f,
        highlightTintWarm = 0.14f,
        hsl = mapOf(
            HslChannel.ORANGE to HslAdjustment(hueShift = -3f, saturation = 0.06f, luminance = 0.10f),
            HslChannel.RED to HslAdjustment(hueShift = 4f, saturation = -0.04f, luminance = 0.04f),
            HslChannel.YELLOW to HslAdjustment(saturation = -0.08f, luminance = 0.05f)
        ),
        isBuiltIn = true
    )

    fun goldenHour(intensity: Float = 0.85f): ColorGradeParams = ColorGradeParams(
        profileId = ID_GOLDEN_HOUR,
        name = "Golden Hour",
        profileType = ColorProfileType.CUSTOM,
        intensity = intensity.coerceIn(0f, 1f),
        exposureEv = 0.04f,
        contrast = 0.12f,
        highlights = -0.28f,
        shadows = 0.14f,
        whites = 0.06f,
        blacks = -0.04f,
        temperature = 0.30f,
        tint = 0.04f,
        vibrance = 0.16f,
        saturation = 0.04f,
        sharpness = 0.14f,
        vignette = 0.10f,
        highlightTintWarm = 0.36f,
        hsl = mapOf(
            HslChannel.YELLOW to HslAdjustment(hueShift = -8f, saturation = 0.18f, luminance = 0.06f),
            HslChannel.ORANGE to HslAdjustment(saturation = 0.12f, luminance = 0.05f),
            HslChannel.BLUE to HslAdjustment(hueShift = -8f, saturation = -0.14f, luminance = -0.08f)
        ),
        curves = RgbCurves(
            red = listOf(CurvePoint(0f, 0.01f), CurvePoint(0.5f, 0.54f), CurvePoint(1f, 0.99f)),
            blue = listOf(CurvePoint(0f, 0.0f), CurvePoint(0.5f, 0.45f), CurvePoint(1f, 0.92f))
        ),
        isBuiltIn = true
    )

    fun softMatte(intensity: Float = 0.85f): ColorGradeParams = ColorGradeParams(
        profileId = ID_SOFT_MATTE,
        name = "Soft Matte",
        profileType = ColorProfileType.CUSTOM,
        intensity = intensity.coerceIn(0f, 1f),
        contrast = -0.12f,
        highlights = -0.34f,
        shadows = 0.28f,
        whites = -0.10f,
        blacks = 0.16f,
        temperature = 0.04f,
        vibrance = -0.08f,
        saturation = -0.14f,
        sharpness = 0.06f,
        grain = 0.06f,
        curves = RgbCurves(
            master = listOf(
                CurvePoint(0f, 0.09f),
                CurvePoint(0.24f, 0.26f),
                CurvePoint(0.52f, 0.51f),
                CurvePoint(0.80f, 0.77f),
                CurvePoint(1f, 0.93f)
            )
        ),
        isBuiltIn = true
    )

    fun film400(intensity: Float = 0.85f): ColorGradeParams = ColorGradeParams(
        profileId = ID_FILM_400,
        name = "Film 400",
        profileType = ColorProfileType.CUSTOM,
        intensity = intensity.coerceIn(0f, 1f),
        contrast = 0.14f,
        highlights = -0.36f,
        shadows = 0.18f,
        whites = -0.05f,
        blacks = 0.10f,
        temperature = 0.08f,
        tint = -0.04f,
        vibrance = 0.08f,
        saturation = -0.08f,
        sharpness = 0.10f,
        grain = 0.22f,
        vignette = 0.14f,
        shadowTintCool = 0.10f,
        highlightTintWarm = 0.16f,
        hsl = mapOf(
            HslChannel.GREEN to HslAdjustment(hueShift = 10f, saturation = -0.18f, luminance = -0.06f),
            HslChannel.YELLOW to HslAdjustment(hueShift = -6f, saturation = -0.10f, luminance = 0.04f),
            HslChannel.AQUA to HslAdjustment(hueShift = -6f, saturation = -0.12f)
        ),
        curves = RgbCurves(
            master = listOf(
                CurvePoint(0f, 0.05f),
                CurvePoint(0.20f, 0.19f),
                CurvePoint(0.50f, 0.51f),
                CurvePoint(0.80f, 0.81f),
                CurvePoint(1f, 0.96f)
            ),
            green = listOf(CurvePoint(0f, 0.02f), CurvePoint(0.5f, 0.50f), CurvePoint(1f, 0.97f))
        ),
        isBuiltIn = true
    )

    fun cinematic(intensity: Float = 0.85f): ColorGradeParams = ColorGradeParams(
        profileId = ID_CINEMATIC,
        name = "Cinematic",
        profileType = ColorProfileType.CINEMATIC_PREMIUM,
        intensity = intensity.coerceIn(0f, 1f),
        contrast = 0.22f,
        highlights = -0.34f,
        shadows = 0.12f,
        whites = -0.04f,
        blacks = 0.05f,
        temperature = 0.05f,
        tint = -0.02f,
        vibrance = 0.10f,
        saturation = -0.08f,
        sharpness = 0.16f,
        grain = 0.10f,
        vignette = 0.20f,
        shadowTintCool = 0.28f,
        highlightTintWarm = 0.20f,
        hsl = mapOf(
            HslChannel.BLUE to HslAdjustment(hueShift = -10f, saturation = 0.08f, luminance = -0.10f),
            HslChannel.ORANGE to HslAdjustment(saturation = 0.06f, luminance = 0.02f),
            HslChannel.GREEN to HslAdjustment(saturation = -0.16f, luminance = -0.06f)
        ),
        curves = RgbCurves(
            master = listOf(
                CurvePoint(0f, 0.03f),
                CurvePoint(0.22f, 0.19f),
                CurvePoint(0.50f, 0.50f),
                CurvePoint(0.78f, 0.81f),
                CurvePoint(1f, 0.97f)
            )
        ),
        isBuiltIn = true
    )

    fun vivid(intensity: Float = 0.85f): ColorGradeParams = ColorGradeParams(
        profileId = ID_VIVID,
        name = "Vivid",
        profileType = ColorProfileType.ULTRA_VIBRANT,
        intensity = intensity.coerceIn(0f, 1f),
        contrast = 0.20f,
        highlights = -0.30f,
        shadows = 0.18f,
        whites = 0.08f,
        blacks = -0.02f,
        vibrance = 0.40f,
        saturation = 0.14f,
        sharpness = 0.22f,
        hsl = mapOf(
            HslChannel.GREEN to HslAdjustment(saturation = 0.16f, luminance = -0.04f),
            HslChannel.BLUE to HslAdjustment(saturation = 0.20f, luminance = -0.06f),
            HslChannel.AQUA to HslAdjustment(saturation = 0.14f)
        ),
        isBuiltIn = true
    )

    fun coolNight(intensity: Float = 0.85f): ColorGradeParams = ColorGradeParams(
        profileId = ID_COOL_NIGHT,
        name = "Cool Night",
        profileType = ColorProfileType.CUSTOM,
        intensity = intensity.coerceIn(0f, 1f),
        exposureEv = -0.06f,
        contrast = 0.18f,
        highlights = -0.40f,
        shadows = 0.22f,
        whites = -0.02f,
        blacks = -0.06f,
        temperature = -0.26f,
        tint = 0.04f,
        vibrance = 0.12f,
        saturation = -0.06f,
        sharpness = 0.12f,
        noiseReduction = 0.22f,
        shadowTintCool = 0.30f,
        hsl = mapOf(
            HslChannel.ORANGE to HslAdjustment(hueShift = 2f, saturation = 0.08f, luminance = 0.06f),
            HslChannel.BLUE to HslAdjustment(hueShift = -6f, saturation = 0.16f, luminance = -0.04f),
            HslChannel.YELLOW to HslAdjustment(saturation = -0.18f)
        ),
        isBuiltIn = true
    )

    fun monochrome(intensity: Float = 1f): ColorGradeParams = ColorGradeParams(
        profileId = ID_MONOCHROME,
        name = "Monochrome",
        profileType = ColorProfileType.CUSTOM,
        intensity = intensity.coerceIn(0f, 1f),
        contrast = 0.18f,
        highlights = -0.24f,
        shadows = 0.18f,
        whites = 0.06f,
        blacks = -0.04f,
        saturation = -1.0f,
        vibrance = 0f,
        sharpness = 0.20f,
        grain = 0.12f,
        curves = RgbCurves(
            master = listOf(
                CurvePoint(0f, 0.02f),
                CurvePoint(0.24f, 0.22f),
                CurvePoint(0.50f, 0.51f),
                CurvePoint(0.78f, 0.81f),
                CurvePoint(1f, 0.98f)
            )
        ),
        isBuiltIn = true
    )

    fun noir(intensity: Float = 1f): ColorGradeParams = ColorGradeParams(
        profileId = ID_NOIR,
        name = "Noir",
        profileType = ColorProfileType.CUSTOM,
        intensity = intensity.coerceIn(0f, 1f),
        exposureEv = -0.10f,
        contrast = 0.44f,
        highlights = -0.32f,
        shadows = -0.12f,
        whites = 0.12f,
        blacks = -0.14f,
        saturation = -1.0f,
        vibrance = 0f,
        sharpness = 0.24f,
        grain = 0.18f,
        vignette = 0.34f,
        curves = RgbCurves(
            master = listOf(
                CurvePoint(0f, 0.0f),
                CurvePoint(0.22f, 0.13f),
                CurvePoint(0.50f, 0.48f),
                CurvePoint(0.78f, 0.85f),
                CurvePoint(1f, 0.98f)
            )
        ),
        isBuiltIn = true
    )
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

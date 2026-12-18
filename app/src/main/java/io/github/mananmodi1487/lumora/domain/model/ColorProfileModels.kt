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

enum class LookFamily(val label: String, val filterOnly: Boolean = false) {
    ALL("All", filterOnly = true),
    FAVORITES("Favs", filterOnly = true),
    RECENT("Recent", filterOnly = true),
    NATURAL_CLEAN("Natural"),
    FILM("Film"),
    CINEMATIC("Cinema"),
    PORTRAIT("Portrait"),
    STREET("Street"),
    MONOCHROME("Mono");

    companion object {
        val contentFamilies: List<LookFamily> = entries.filterNot { it.filterOnly }
    }
}

@Immutable
data class ColorGradeParams(
    val profileId: String = LumoraLooks.ID_NATURAL,
    val name: String = "Natural",
    val profileType: ColorProfileType = ColorProfileType.ADAPTIVE_NATURAL,
    val family: LookFamily = LookFamily.NATURAL_CLEAN,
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
                family = LookFamily.NATURAL_CLEAN,
                intensity = intensity,
                isBuiltIn = false
            )
        }
    }
}

/**
 * The 36 coherent built-in LUMORA photographic looks organized into 6 families (6 looks each).
 * Every look uses deterministic curves, color transforms, highlight roll-off, shadow treatment,
 * and skin-tone protection shared directly across live preview matrices and full-res Rust/Kotlin export.
 * Zero trademarked film-stock names are used.
 */
object LumoraLooks {
    // Legacy & Family Anchor IDs (preserved for backward compatibility with saved settings/tests)
    const val ID_ORIGINAL = "preset_original"
    const val ID_NATURAL = "preset_adaptive_natural"
    const val ID_CLEAN = "look_clean"
    const val ID_SOFT_SKIN = "look_soft_skin"
    const val ID_BRIGHT_NEUTRAL = "look_bright_neutral"
    const val ID_TRUE_COLOUR = "look_true_colour"

    const val ID_FILM_400 = "look_film_400"
    const val ID_FILM_200_WARM = "look_film_200_warm"
    const val ID_SOFT_PASTEL_FILM = "look_soft_pastel_film"
    const val ID_CLASSIC_NEGATIVE = "look_classic_negative"
    const val ID_FADED_FILM = "look_faded_film"
    const val ID_VINTAGE_PRINT = "look_vintage_print"

    const val ID_CINEMATIC = "preset_cinematic_premium"
    const val ID_TEAL_SHADOW = "look_teal_shadow"
    const val ID_WARM_HIGHLIGHT = "look_warm_highlight"
    const val ID_MOODY_CINEMA = "look_moody_cinema"
    const val ID_COOL_NIGHT = "look_cool_night"
    const val ID_DESATURATED_DRAMA = "look_desaturated_drama"

    const val ID_WARM_PORTRAIT = "look_warm_portrait"
    const val ID_STUDIO_SKIN = "look_studio_skin"
    const val ID_SOFT_MATTE = "look_soft_matte"
    const val ID_GOLDEN_HOUR = "look_golden_hour"
    const val ID_EDITORIAL_PORTRAIT = "look_editorial_portrait"
    const val ID_MONOCHROME_PORTRAIT = "look_monochrome_portrait"

    const val ID_STREET_CONTRAST = "look_street_contrast"
    const val ID_URBAN_CHROME = "look_urban_chrome"
    const val ID_FLASH_STREET = "look_flash_street"
    const val ID_VIVID = "preset_ultra_vibrant"
    const val ID_COOL_URBAN = "look_cool_urban"
    const val ID_TRAVEL_POP = "look_travel_pop"

    const val ID_MONOCHROME = "look_monochrome"
    const val ID_SILVER_GRAIN = "look_silver_grain"
    const val ID_HIGH_CONTRAST_MONO = "look_high_contrast_mono"
    const val ID_SOFT_MONO = "look_soft_mono"
    const val ID_NOIR = "look_noir"
    const val ID_HIGH_KEY_MONO = "look_high_key_mono"

    private fun monoStrength(intensity: Float): Float =
        if (intensity <= 0.05f) 1f else intensity.coerceIn(0f, 1f)

    fun allBuiltIn(intensity: Float = 0.85f): List<ColorGradeParams> {
        val m = monoStrength(intensity)
        return listOf(
            // Family A — Natural & Clean (6)
            original(),
            natural(intensity),
            clean(intensity),
            softSkin(intensity),
            brightNeutral(intensity),
            trueColour(intensity),
            // Family B — Film (6)
            film400(intensity),
            film200Warm(intensity),
            softPastelFilm(intensity),
            classicNegative(intensity),
            fadedFilm(intensity),
            vintagePrint(intensity),
            // Family C — Cinematic (6)
            cinematic(intensity),
            tealShadow(intensity),
            warmHighlight(intensity),
            moodyCinema(intensity),
            coolNight(intensity),
            desaturatedDrama(intensity),
            // Family D — Portrait (6)
            warmPortrait(intensity),
            studioSkin(intensity),
            softMatte(intensity),
            goldenHour(intensity),
            editorialPortrait(intensity),
            monochromePortrait(m),
            // Family E — Street & Everyday (6)
            streetContrast(intensity),
            urbanChrome(intensity),
            flashStreet(intensity),
            vivid(intensity),
            coolUrban(intensity),
            travelPop(intensity),
            // Family F — Monochrome (6)
            monochrome(m),
            silverGrain(m),
            highContrastMono(m),
            softMono(m),
            noir(m),
            highKeyMono(m)
        )
    }

    fun byFamily(family: LookFamily, intensity: Float = 0.85f): List<ColorGradeParams> =
        if (family == LookFamily.ALL) allBuiltIn(intensity)
        else allBuiltIn(intensity).filter { it.family == family }

    fun byId(id: String, intensity: Float = 0.85f): ColorGradeParams = when (id) {
        // Family A
        ID_ORIGINAL -> original()
        ID_NATURAL -> natural(intensity)
        ID_CLEAN -> clean(intensity)
        ID_SOFT_SKIN -> softSkin(intensity)
        ID_BRIGHT_NEUTRAL -> brightNeutral(intensity)
        ID_TRUE_COLOUR -> trueColour(intensity)
        // Family B
        ID_FILM_400 -> film400(intensity)
        ID_FILM_200_WARM -> film200Warm(intensity)
        ID_SOFT_PASTEL_FILM -> softPastelFilm(intensity)
        ID_CLASSIC_NEGATIVE -> classicNegative(intensity)
        ID_FADED_FILM -> fadedFilm(intensity)
        ID_VINTAGE_PRINT -> vintagePrint(intensity)
        // Family C
        ID_CINEMATIC -> cinematic(intensity)
        ID_TEAL_SHADOW -> tealShadow(intensity)
        ID_WARM_HIGHLIGHT -> warmHighlight(intensity)
        ID_MOODY_CINEMA -> moodyCinema(intensity)
        ID_COOL_NIGHT -> coolNight(intensity)
        ID_DESATURATED_DRAMA -> desaturatedDrama(intensity)
        // Family D
        ID_WARM_PORTRAIT -> warmPortrait(intensity)
        ID_STUDIO_SKIN -> studioSkin(intensity)
        ID_SOFT_MATTE -> softMatte(intensity)
        ID_GOLDEN_HOUR -> goldenHour(intensity)
        ID_EDITORIAL_PORTRAIT -> editorialPortrait(intensity)
        ID_MONOCHROME_PORTRAIT -> monochromePortrait(intensity)
        // Family E
        ID_STREET_CONTRAST -> streetContrast(intensity)
        ID_URBAN_CHROME -> urbanChrome(intensity)
        ID_FLASH_STREET -> flashStreet(intensity)
        ID_VIVID -> vivid(intensity)
        ID_COOL_URBAN -> coolUrban(intensity)
        ID_TRAVEL_POP -> travelPop(intensity)
        // Family F
        ID_MONOCHROME -> monochrome(intensity)
        ID_SILVER_GRAIN -> silverGrain(intensity)
        ID_HIGH_CONTRAST_MONO -> highContrastMono(intensity)
        ID_SOFT_MONO -> softMono(intensity)
        ID_NOIR -> noir(intensity)
        ID_HIGH_KEY_MONO -> highKeyMono(intensity)
        else -> natural(intensity)
    }

    fun shortDescription(profileId: String): String = when (profileId) {
        // Family A — Natural & Clean
        ID_ORIGINAL -> "Untouched sensor image"
        ID_NATURAL -> "Accurate color, balanced light & believable skin"
        ID_CLEAN -> "Bright, fresh daylight without harsh sharpening"
        ID_SOFT_SKIN -> "Gentle roll-off with calm, flattering skin"
        ID_BRIGHT_NEUTRAL -> "Airy neutral whites and open shadow detail"
        ID_TRUE_COLOUR -> "Faithful chroma with disciplined highlight control"
        // Family B — Film
        ID_FILM_400 -> "Balanced analog tones, fine grain & smooth highlights"
        ID_FILM_200_WARM -> "Sunlit amber warmth with gentle shadow lift"
        ID_SOFT_PASTEL_FILM -> "Delicate pastel highlights and creamy skin tones"
        ID_CLASSIC_NEGATIVE -> "Deep greens, crisp blacks and rich retro character"
        ID_FADED_FILM -> "Lifted milky shadows and softened analog color"
        ID_VINTAGE_PRINT -> "Aged print warmth with soft vignette and grain"
        // Family C — Cinematic
        ID_CINEMATIC -> "Controlled contrast, cool shadows & natural skin"
        ID_TEAL_SHADOW -> "Cool cyan shadows balanced against amber midtones"
        ID_WARM_HIGHLIGHT -> "Golden highlight sheen over neutral grounded blacks"
        ID_MOODY_CINEMA -> "Deep sculpted shadows and restrained saturation"
        ID_COOL_NIGHT -> "Balanced cool night tones preserving natural skin"
        ID_DESATURATED_DRAMA -> "Low-chroma tension with crisp tonal separation"
        // Family D — Portrait
        ID_WARM_PORTRAIT -> "Flattering warm glow with gentle highlight control"
        ID_STUDIO_SKIN -> "Even neutral contrast tuned for clean skin texture"
        ID_SOFT_MATTE -> "Velvety portrait shadows with restrained saturation"
        ID_GOLDEN_HOUR -> "Warm sunlit portrait highlights and golden depth"
        ID_EDITORIAL_PORTRAIT -> "Sculpted magazine contrast with polished neutrals"
        ID_MONOCHROME_PORTRAIT -> "Soft-skin monochrome with luminous midtones"
        // Family E — Street & Everyday
        ID_STREET_CONTRAST -> "Punchy shadows and crisp micro-contrast for cities"
        ID_URBAN_CHROME -> "Steely cool grays with restrained primary pops"
        ID_FLASH_STREET -> "Crisp direct-flash clarity and snappy highlights"
        ID_VIVID -> "Energetic controlled color with highlight protection"
        ID_COOL_URBAN -> "Clean architectural blues with muted warm clutter"
        ID_TRAVEL_POP -> "Lively skies, lush greens and sunlit clarity"
        // Family F — Monochrome
        ID_MONOCHROME -> "Rich, detailed everyday black and white"
        ID_SILVER_GRAIN -> "Classic silver-halide tone with tactile film grain"
        ID_HIGH_CONTRAST_MONO -> "Bold blacks and crisp whites for graphic light"
        ID_SOFT_MONO -> "Open airy grays with delicate shadow transitions"
        ID_NOIR -> "High-contrast dramatic monochrome with deep vignette"
        ID_HIGH_KEY_MONO -> "Luminous bright monochrome with minimal shadows"
        else -> "Custom saved photographic look"
    }

    // ── Family A: Natural & Clean ────────────────────────────────────────

    fun original(): ColorGradeParams = ColorGradeParams(
        profileId = ID_ORIGINAL,
        name = "Original",
        profileType = ColorProfileType.ORIGINAL,
        family = LookFamily.NATURAL_CLEAN,
        intensity = 0f,
        sharpness = 0f,
        isBuiltIn = true
    )

    fun natural(intensity: Float = 0.85f): ColorGradeParams = ColorGradeParams(
        profileId = ID_NATURAL,
        name = "Natural",
        profileType = ColorProfileType.ADAPTIVE_NATURAL,
        family = LookFamily.NATURAL_CLEAN,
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
        name = "Clean Daylight",
        profileType = ColorProfileType.CUSTOM,
        family = LookFamily.NATURAL_CLEAN,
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

    fun softSkin(intensity: Float = 0.85f): ColorGradeParams = ColorGradeParams(
        profileId = ID_SOFT_SKIN,
        name = "Soft Skin",
        profileType = ColorProfileType.CUSTOM,
        family = LookFamily.NATURAL_CLEAN,
        intensity = intensity.coerceIn(0f, 1f),
        exposureEv = 0.05f,
        contrast = -0.06f,
        highlights = -0.24f,
        shadows = 0.18f,
        whites = 0.02f,
        blacks = 0.03f,
        temperature = 0.05f,
        tint = 0.03f,
        vibrance = 0.05f,
        saturation = -0.04f,
        sharpness = 0.06f,
        noiseReduction = 0.14f,
        hsl = mapOf(
            HslChannel.ORANGE to HslAdjustment(hueShift = -2f, saturation = -0.04f, luminance = 0.10f),
            HslChannel.RED to HslAdjustment(hueShift = 3f, saturation = -0.08f, luminance = 0.05f)
        ),
        isBuiltIn = true
    )

    fun brightNeutral(intensity: Float = 0.85f): ColorGradeParams = ColorGradeParams(
        profileId = ID_BRIGHT_NEUTRAL,
        name = "Bright Neutral",
        profileType = ColorProfileType.CUSTOM,
        family = LookFamily.NATURAL_CLEAN,
        intensity = intensity.coerceIn(0f, 1f),
        exposureEv = 0.22f,
        contrast = 0.04f,
        highlights = -0.20f,
        shadows = 0.26f,
        whites = 0.14f,
        blacks = 0.02f,
        temperature = -0.02f,
        vibrance = 0.06f,
        saturation = -0.05f,
        sharpness = 0.14f,
        isBuiltIn = true
    )

    fun trueColour(intensity: Float = 0.85f): ColorGradeParams = ColorGradeParams(
        profileId = ID_TRUE_COLOUR,
        name = "True Colour",
        profileType = ColorProfileType.CUSTOM,
        family = LookFamily.NATURAL_CLEAN,
        intensity = intensity.coerceIn(0f, 1f),
        contrast = 0.08f,
        highlights = -0.26f,
        shadows = 0.14f,
        whites = 0.04f,
        blacks = -0.02f,
        vibrance = 0.12f,
        saturation = 0.04f,
        sharpness = 0.20f,
        hsl = mapOf(
            HslChannel.GREEN to HslAdjustment(hueShift = 2f, saturation = -0.04f),
            HslChannel.BLUE to HslAdjustment(saturation = 0.06f, luminance = -0.04f)
        ),
        isBuiltIn = true
    )

    // ── Family B: Film ───────────────────────────────────────────────────

    fun film400(intensity: Float = 0.85f): ColorGradeParams = ColorGradeParams(
        profileId = ID_FILM_400,
        name = "Film 400",
        profileType = ColorProfileType.CUSTOM,
        family = LookFamily.FILM,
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

    fun film200Warm(intensity: Float = 0.85f): ColorGradeParams = ColorGradeParams(
        profileId = ID_FILM_200_WARM,
        name = "Film 200 Warm",
        profileType = ColorProfileType.CUSTOM,
        family = LookFamily.FILM,
        intensity = intensity.coerceIn(0f, 1f),
        exposureEv = 0.06f,
        contrast = 0.10f,
        highlights = -0.28f,
        shadows = 0.16f,
        whites = 0.02f,
        blacks = 0.06f,
        temperature = 0.22f,
        tint = 0.02f,
        vibrance = 0.14f,
        saturation = -0.02f,
        sharpness = 0.10f,
        grain = 0.16f,
        vignette = 0.10f,
        highlightTintWarm = 0.24f,
        hsl = mapOf(
            HslChannel.YELLOW to HslAdjustment(hueShift = -8f, saturation = 0.12f, luminance = 0.04f),
            HslChannel.GREEN to HslAdjustment(hueShift = 6f, saturation = -0.12f, luminance = -0.04f)
        ),
        isBuiltIn = true
    )

    fun softPastelFilm(intensity: Float = 0.85f): ColorGradeParams = ColorGradeParams(
        profileId = ID_SOFT_PASTEL_FILM,
        name = "Soft Pastel Film",
        profileType = ColorProfileType.CUSTOM,
        family = LookFamily.FILM,
        intensity = intensity.coerceIn(0f, 1f),
        exposureEv = 0.10f,
        contrast = -0.08f,
        highlights = -0.34f,
        shadows = 0.28f,
        whites = -0.06f,
        blacks = 0.10f,
        temperature = 0.12f,
        tint = 0.06f,
        vibrance = 0.04f,
        saturation = -0.14f,
        sharpness = 0.06f,
        grain = 0.12f,
        highlightTintWarm = 0.18f,
        hsl = mapOf(
            HslChannel.ORANGE to HslAdjustment(hueShift = -4f, saturation = -0.04f, luminance = 0.12f),
            HslChannel.YELLOW to HslAdjustment(hueShift = -5f, saturation = -0.16f, luminance = 0.08f),
            HslChannel.GREEN to HslAdjustment(hueShift = 12f, saturation = -0.24f, luminance = 0.02f),
            HslChannel.BLUE to HslAdjustment(hueShift = -6f, saturation = -0.18f, luminance = 0.06f)
        ),
        curves = RgbCurves(
            master = listOf(
                CurvePoint(0f, 0.04f),
                CurvePoint(0.24f, 0.26f),
                CurvePoint(0.54f, 0.56f),
                CurvePoint(0.84f, 0.83f),
                CurvePoint(1f, 0.96f)
            )
        ),
        isBuiltIn = true
    )

    fun classicNegative(intensity: Float = 0.85f): ColorGradeParams = ColorGradeParams(
        profileId = ID_CLASSIC_NEGATIVE,
        name = "Classic Negative",
        profileType = ColorProfileType.CUSTOM,
        family = LookFamily.FILM,
        intensity = intensity.coerceIn(0f, 1f),
        contrast = 0.24f,
        highlights = -0.30f,
        shadows = 0.08f,
        whites = -0.02f,
        blacks = -0.04f,
        temperature = 0.06f,
        tint = -0.08f,
        vibrance = 0.06f,
        saturation = -0.10f,
        sharpness = 0.14f,
        grain = 0.20f,
        vignette = 0.16f,
        shadowTintCool = 0.22f,
        highlightTintWarm = 0.14f,
        hsl = mapOf(
            HslChannel.RED to HslAdjustment(hueShift = 8f, saturation = 0.14f, luminance = -0.06f),
            HslChannel.GREEN to HslAdjustment(hueShift = 14f, saturation = -0.22f, luminance = -0.12f),
            HslChannel.BLUE to HslAdjustment(hueShift = -10f, saturation = -0.12f, luminance = -0.08f)
        ),
        curves = RgbCurves(
            master = listOf(
                CurvePoint(0f, 0.02f),
                CurvePoint(0.22f, 0.18f),
                CurvePoint(0.50f, 0.49f),
                CurvePoint(0.78f, 0.80f),
                CurvePoint(1f, 0.95f)
            )
        ),
        isBuiltIn = true
    )

    fun fadedFilm(intensity: Float = 0.85f): ColorGradeParams = ColorGradeParams(
        profileId = ID_FADED_FILM,
        name = "Faded Film",
        profileType = ColorProfileType.CUSTOM,
        family = LookFamily.FILM,
        intensity = intensity.coerceIn(0f, 1f),
        contrast = -0.16f,
        highlights = -0.38f,
        shadows = 0.30f,
        whites = -0.12f,
        blacks = 0.20f,
        temperature = 0.06f,
        tint = -0.02f,
        vibrance = -0.10f,
        saturation = -0.20f,
        sharpness = 0.06f,
        grain = 0.24f,
        vignette = 0.12f,
        curves = RgbCurves(
            master = listOf(
                CurvePoint(0f, 0.12f),
                CurvePoint(0.26f, 0.29f),
                CurvePoint(0.52f, 0.52f),
                CurvePoint(0.78f, 0.76f),
                CurvePoint(1f, 0.91f)
            )
        ),
        isBuiltIn = true
    )

    fun vintagePrint(intensity: Float = 0.85f): ColorGradeParams = ColorGradeParams(
        profileId = ID_VINTAGE_PRINT,
        name = "Vintage Print",
        profileType = ColorProfileType.CUSTOM,
        family = LookFamily.FILM,
        intensity = intensity.coerceIn(0f, 1f),
        exposureEv = -0.04f,
        contrast = 0.08f,
        highlights = -0.32f,
        shadows = 0.16f,
        whites = -0.08f,
        blacks = 0.12f,
        temperature = 0.28f,
        tint = 0.06f,
        vibrance = -0.12f,
        saturation = -0.22f,
        sharpness = 0.08f,
        grain = 0.26f,
        vignette = 0.26f,
        highlightTintWarm = 0.32f,
        curves = RgbCurves(
            red = listOf(CurvePoint(0f, 0.03f), CurvePoint(0.5f, 0.53f), CurvePoint(1f, 0.95f)),
            blue = listOf(CurvePoint(0f, 0.02f), CurvePoint(0.5f, 0.44f), CurvePoint(1f, 0.87f))
        ),
        isBuiltIn = true
    )

    // ── Family C: Cinematic ──────────────────────────────────────────────

    fun cinematic(intensity: Float = 0.85f): ColorGradeParams = ColorGradeParams(
        profileId = ID_CINEMATIC,
        name = "Cinematic Neutral",
        profileType = ColorProfileType.CINEMATIC_PREMIUM,
        family = LookFamily.CINEMATIC,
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

    fun tealShadow(intensity: Float = 0.85f): ColorGradeParams = ColorGradeParams(
        profileId = ID_TEAL_SHADOW,
        name = "Teal Shadow",
        profileType = ColorProfileType.CUSTOM,
        family = LookFamily.CINEMATIC,
        intensity = intensity.coerceIn(0f, 1f),
        contrast = 0.24f,
        highlights = -0.30f,
        shadows = 0.10f,
        whites = 0.02f,
        blacks = 0.02f,
        temperature = -0.08f,
        tint = -0.06f,
        vibrance = 0.16f,
        saturation = -0.06f,
        sharpness = 0.18f,
        grain = 0.08f,
        vignette = 0.22f,
        shadowTintCool = 0.52f,
        highlightTintWarm = 0.30f,
        hsl = mapOf(
            HslChannel.AQUA to HslAdjustment(hueShift = -8f, saturation = 0.20f, luminance = -0.08f),
            HslChannel.BLUE to HslAdjustment(hueShift = -14f, saturation = 0.14f, luminance = -0.10f),
            HslChannel.ORANGE to HslAdjustment(hueShift = -4f, saturation = 0.14f, luminance = 0.06f)
        ),
        isBuiltIn = true
    )

    fun warmHighlight(intensity: Float = 0.85f): ColorGradeParams = ColorGradeParams(
        profileId = ID_WARM_HIGHLIGHT,
        name = "Warm Highlight",
        profileType = ColorProfileType.CUSTOM,
        family = LookFamily.CINEMATIC,
        intensity = intensity.coerceIn(0f, 1f),
        exposureEv = 0.04f,
        contrast = 0.18f,
        highlights = -0.26f,
        shadows = 0.14f,
        whites = 0.04f,
        blacks = -0.02f,
        temperature = 0.20f,
        tint = 0.02f,
        vibrance = 0.12f,
        saturation = -0.04f,
        sharpness = 0.14f,
        grain = 0.10f,
        vignette = 0.16f,
        shadowTintCool = 0.12f,
        highlightTintWarm = 0.44f,
        curves = RgbCurves(
            red = listOf(CurvePoint(0f, 0.0f), CurvePoint(0.55f, 0.57f), CurvePoint(1f, 0.99f)),
            blue = listOf(CurvePoint(0f, 0.02f), CurvePoint(0.5f, 0.47f), CurvePoint(1f, 0.91f))
        ),
        isBuiltIn = true
    )

    fun moodyCinema(intensity: Float = 0.85f): ColorGradeParams = ColorGradeParams(
        profileId = ID_MOODY_CINEMA,
        name = "Moody Cinema",
        profileType = ColorProfileType.CUSTOM,
        family = LookFamily.CINEMATIC,
        intensity = intensity.coerceIn(0f, 1f),
        exposureEv = -0.18f,
        contrast = 0.30f,
        highlights = -0.40f,
        shadows = -0.06f,
        whites = -0.04f,
        blacks = -0.08f,
        temperature = -0.10f,
        tint = -0.04f,
        vibrance = -0.06f,
        saturation = -0.24f,
        sharpness = 0.16f,
        grain = 0.14f,
        vignette = 0.30f,
        shadowTintCool = 0.34f,
        hsl = mapOf(
            HslChannel.GREEN to HslAdjustment(hueShift = 10f, saturation = -0.34f, luminance = -0.14f),
            HslChannel.YELLOW to HslAdjustment(saturation = -0.28f, luminance = -0.08f)
        ),
        isBuiltIn = true
    )

    fun coolNight(intensity: Float = 0.85f): ColorGradeParams = ColorGradeParams(
        profileId = ID_COOL_NIGHT,
        name = "Night Cinema",
        profileType = ColorProfileType.CUSTOM,
        family = LookFamily.CINEMATIC,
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

    fun desaturatedDrama(intensity: Float = 0.85f): ColorGradeParams = ColorGradeParams(
        profileId = ID_DESATURATED_DRAMA,
        name = "Desaturated Drama",
        profileType = ColorProfileType.CUSTOM,
        family = LookFamily.CINEMATIC,
        intensity = intensity.coerceIn(0f, 1f),
        exposureEv = -0.08f,
        contrast = 0.34f,
        highlights = -0.34f,
        shadows = 0.02f,
        whites = 0.06f,
        blacks = -0.10f,
        temperature = -0.04f,
        vibrance = -0.18f,
        saturation = -0.48f,
        sharpness = 0.20f,
        grain = 0.16f,
        vignette = 0.24f,
        shadowTintCool = 0.18f,
        isBuiltIn = true
    )

    // ── Family D: Portrait ───────────────────────────────────────────────

    fun warmPortrait(intensity: Float = 0.85f): ColorGradeParams = ColorGradeParams(
        profileId = ID_WARM_PORTRAIT,
        name = "Warm Portrait",
        profileType = ColorProfileType.CUSTOM,
        family = LookFamily.PORTRAIT,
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

    fun studioSkin(intensity: Float = 0.85f): ColorGradeParams = ColorGradeParams(
        profileId = ID_STUDIO_SKIN,
        name = "Studio Skin",
        profileType = ColorProfileType.CUSTOM,
        family = LookFamily.PORTRAIT,
        intensity = intensity.coerceIn(0f, 1f),
        exposureEv = 0.08f,
        contrast = 0.10f,
        highlights = -0.22f,
        shadows = 0.22f,
        whites = 0.06f,
        blacks = 0.01f,
        temperature = 0.02f,
        tint = 0.02f,
        vibrance = 0.06f,
        saturation = -0.06f,
        sharpness = 0.12f,
        noiseReduction = 0.12f,
        hsl = mapOf(
            HslChannel.ORANGE to HslAdjustment(hueShift = -2f, saturation = 0.02f, luminance = 0.12f),
            HslChannel.RED to HslAdjustment(saturation = -0.10f, luminance = 0.04f)
        ),
        isBuiltIn = true
    )

    fun softMatte(intensity: Float = 0.85f): ColorGradeParams = ColorGradeParams(
        profileId = ID_SOFT_MATTE,
        name = "Soft Matte Portrait",
        profileType = ColorProfileType.CUSTOM,
        family = LookFamily.PORTRAIT,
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

    fun goldenHour(intensity: Float = 0.85f): ColorGradeParams = ColorGradeParams(
        profileId = ID_GOLDEN_HOUR,
        name = "Golden Portrait",
        profileType = ColorProfileType.CUSTOM,
        family = LookFamily.PORTRAIT,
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

    fun editorialPortrait(intensity: Float = 0.85f): ColorGradeParams = ColorGradeParams(
        profileId = ID_EDITORIAL_PORTRAIT,
        name = "Editorial Portrait",
        profileType = ColorProfileType.CUSTOM,
        family = LookFamily.PORTRAIT,
        intensity = intensity.coerceIn(0f, 1f),
        contrast = 0.24f,
        highlights = -0.30f,
        shadows = 0.06f,
        whites = 0.04f,
        blacks = -0.04f,
        temperature = -0.02f,
        tint = 0.01f,
        vibrance = -0.04f,
        saturation = -0.18f,
        sharpness = 0.16f,
        grain = 0.08f,
        vignette = 0.18f,
        hsl = mapOf(
            HslChannel.ORANGE to HslAdjustment(saturation = 0.08f, luminance = 0.08f),
            HslChannel.BLUE to HslAdjustment(saturation = -0.18f, luminance = -0.08f)
        ),
        isBuiltIn = true
    )

    fun monochromePortrait(intensity: Float = 1f): ColorGradeParams = ColorGradeParams(
        profileId = ID_MONOCHROME_PORTRAIT,
        name = "Monochrome Portrait",
        profileType = ColorProfileType.CUSTOM,
        family = LookFamily.PORTRAIT,
        intensity = intensity.coerceIn(0f, 1f),
        exposureEv = 0.06f,
        contrast = 0.14f,
        highlights = -0.26f,
        shadows = 0.22f,
        whites = 0.08f,
        blacks = 0.02f,
        saturation = -1.0f,
        vibrance = 0f,
        sharpness = 0.10f,
        grain = 0.08f,
        vignette = 0.16f,
        curves = RgbCurves(
            master = listOf(
                CurvePoint(0f, 0.03f),
                CurvePoint(0.25f, 0.26f),
                CurvePoint(0.55f, 0.58f),
                CurvePoint(0.82f, 0.84f),
                CurvePoint(1f, 0.98f)
            )
        ),
        isBuiltIn = true
    )

    // ── Family E: Street & Everyday ──────────────────────────────────────

    fun streetContrast(intensity: Float = 0.85f): ColorGradeParams = ColorGradeParams(
        profileId = ID_STREET_CONTRAST,
        name = "Street Contrast",
        profileType = ColorProfileType.CUSTOM,
        family = LookFamily.STREET,
        intensity = intensity.coerceIn(0f, 1f),
        contrast = 0.34f,
        highlights = -0.28f,
        shadows = -0.06f,
        whites = 0.08f,
        blacks = -0.10f,
        temperature = 0.02f,
        vibrance = 0.10f,
        saturation = -0.08f,
        sharpness = 0.26f,
        grain = 0.10f,
        vignette = 0.18f,
        isBuiltIn = true
    )

    fun urbanChrome(intensity: Float = 0.85f): ColorGradeParams = ColorGradeParams(
        profileId = ID_URBAN_CHROME,
        name = "Urban Chrome",
        profileType = ColorProfileType.CUSTOM,
        family = LookFamily.STREET,
        intensity = intensity.coerceIn(0f, 1f),
        contrast = 0.22f,
        highlights = -0.32f,
        shadows = 0.12f,
        whites = 0.04f,
        blacks = -0.04f,
        temperature = -0.12f,
        tint = -0.02f,
        vibrance = 0.06f,
        saturation = -0.26f,
        sharpness = 0.22f,
        shadowTintCool = 0.22f,
        hsl = mapOf(
            HslChannel.RED to HslAdjustment(saturation = 0.18f, luminance = -0.04f),
            HslChannel.BLUE to HslAdjustment(hueShift = -6f, saturation = -0.08f, luminance = -0.10f),
            HslChannel.YELLOW to HslAdjustment(saturation = -0.20f)
        ),
        isBuiltIn = true
    )

    fun flashStreet(intensity: Float = 0.85f): ColorGradeParams = ColorGradeParams(
        profileId = ID_FLASH_STREET,
        name = "Flash Street",
        profileType = ColorProfileType.CUSTOM,
        family = LookFamily.STREET,
        intensity = intensity.coerceIn(0f, 1f),
        exposureEv = 0.10f,
        contrast = 0.30f,
        highlights = -0.14f,
        shadows = -0.10f,
        whites = 0.14f,
        blacks = -0.12f,
        temperature = -0.06f,
        vibrance = 0.16f,
        saturation = 0.04f,
        sharpness = 0.28f,
        grain = 0.12f,
        vignette = 0.26f,
        isBuiltIn = true
    )

    fun vivid(intensity: Float = 0.85f): ColorGradeParams = ColorGradeParams(
        profileId = ID_VIVID,
        name = "Summer Vivid",
        profileType = ColorProfileType.ULTRA_VIBRANT,
        family = LookFamily.STREET,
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

    fun coolUrban(intensity: Float = 0.85f): ColorGradeParams = ColorGradeParams(
        profileId = ID_COOL_URBAN,
        name = "Cool Urban",
        profileType = ColorProfileType.CUSTOM,
        family = LookFamily.STREET,
        intensity = intensity.coerceIn(0f, 1f),
        contrast = 0.18f,
        highlights = -0.26f,
        shadows = 0.14f,
        whites = 0.04f,
        blacks = -0.04f,
        temperature = -0.22f,
        tint = 0.02f,
        vibrance = 0.10f,
        saturation = -0.10f,
        sharpness = 0.20f,
        shadowTintCool = 0.24f,
        hsl = mapOf(
            HslChannel.BLUE to HslAdjustment(hueShift = -4f, saturation = 0.16f, luminance = -0.06f),
            HslChannel.YELLOW to HslAdjustment(saturation = -0.24f)
        ),
        isBuiltIn = true
    )

    fun travelPop(intensity: Float = 0.85f): ColorGradeParams = ColorGradeParams(
        profileId = ID_TRAVEL_POP,
        name = "Travel Pop",
        profileType = ColorProfileType.CUSTOM,
        family = LookFamily.STREET,
        intensity = intensity.coerceIn(0f, 1f),
        exposureEv = 0.06f,
        contrast = 0.16f,
        highlights = -0.34f,
        shadows = 0.24f,
        whites = 0.06f,
        blacks = -0.02f,
        temperature = 0.06f,
        vibrance = 0.30f,
        saturation = 0.08f,
        sharpness = 0.24f,
        hsl = mapOf(
            HslChannel.AQUA to HslAdjustment(saturation = 0.22f, luminance = -0.04f),
            HslChannel.BLUE to HslAdjustment(saturation = 0.18f, luminance = -0.08f),
            HslChannel.GREEN to HslAdjustment(saturation = 0.12f, luminance = 0.02f)
        ),
        isBuiltIn = true
    )

    // ── Family F: Monochrome ─────────────────────────────────────────────

    fun monochrome(intensity: Float = 1f): ColorGradeParams = ColorGradeParams(
        profileId = ID_MONOCHROME,
        name = "Pure Monochrome",
        profileType = ColorProfileType.CUSTOM,
        family = LookFamily.MONOCHROME,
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

    fun silverGrain(intensity: Float = 1f): ColorGradeParams = ColorGradeParams(
        profileId = ID_SILVER_GRAIN,
        name = "Silver Grain",
        profileType = ColorProfileType.CUSTOM,
        family = LookFamily.MONOCHROME,
        intensity = intensity.coerceIn(0f, 1f),
        contrast = 0.22f,
        highlights = -0.28f,
        shadows = 0.16f,
        whites = 0.04f,
        blacks = 0.06f,
        saturation = -1.0f,
        vibrance = 0f,
        sharpness = 0.14f,
        grain = 0.34f,
        vignette = 0.18f,
        curves = RgbCurves(
            master = listOf(
                CurvePoint(0f, 0.05f),
                CurvePoint(0.22f, 0.20f),
                CurvePoint(0.50f, 0.50f),
                CurvePoint(0.78f, 0.80f),
                CurvePoint(1f, 0.95f)
            )
        ),
        isBuiltIn = true
    )

    fun highContrastMono(intensity: Float = 1f): ColorGradeParams = ColorGradeParams(
        profileId = ID_HIGH_CONTRAST_MONO,
        name = "High Contrast Mono",
        profileType = ColorProfileType.CUSTOM,
        family = LookFamily.MONOCHROME,
        intensity = intensity.coerceIn(0f, 1f),
        contrast = 0.38f,
        highlights = -0.18f,
        shadows = -0.06f,
        whites = 0.14f,
        blacks = -0.12f,
        saturation = -1.0f,
        vibrance = 0f,
        sharpness = 0.26f,
        grain = 0.10f,
        curves = RgbCurves(
            master = listOf(
                CurvePoint(0f, 0.0f),
                CurvePoint(0.24f, 0.16f),
                CurvePoint(0.50f, 0.50f),
                CurvePoint(0.76f, 0.84f),
                CurvePoint(1f, 0.99f)
            )
        ),
        isBuiltIn = true
    )

    fun softMono(intensity: Float = 1f): ColorGradeParams = ColorGradeParams(
        profileId = ID_SOFT_MONO,
        name = "Soft Mono",
        profileType = ColorProfileType.CUSTOM,
        family = LookFamily.MONOCHROME,
        intensity = intensity.coerceIn(0f, 1f),
        exposureEv = 0.06f,
        contrast = -0.06f,
        highlights = -0.32f,
        shadows = 0.28f,
        whites = -0.04f,
        blacks = 0.12f,
        saturation = -1.0f,
        vibrance = 0f,
        sharpness = 0.08f,
        grain = 0.08f,
        curves = RgbCurves(
            master = listOf(
                CurvePoint(0f, 0.07f),
                CurvePoint(0.25f, 0.28f),
                CurvePoint(0.52f, 0.54f),
                CurvePoint(0.80f, 0.79f),
                CurvePoint(1f, 0.94f)
            )
        ),
        isBuiltIn = true
    )

    fun noir(intensity: Float = 1f): ColorGradeParams = ColorGradeParams(
        profileId = ID_NOIR,
        name = "Noir",
        profileType = ColorProfileType.CUSTOM,
        family = LookFamily.MONOCHROME,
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

    fun highKeyMono(intensity: Float = 1f): ColorGradeParams = ColorGradeParams(
        profileId = ID_HIGH_KEY_MONO,
        name = "High-Key Mono",
        profileType = ColorProfileType.CUSTOM,
        family = LookFamily.MONOCHROME,
        intensity = intensity.coerceIn(0f, 1f),
        exposureEv = 0.34f,
        contrast = 0.14f,
        highlights = -0.14f,
        shadows = 0.34f,
        whites = 0.20f,
        blacks = 0.06f,
        saturation = -1.0f,
        vibrance = 0f,
        sharpness = 0.14f,
        grain = 0.04f,
        curves = RgbCurves(
            master = listOf(
                CurvePoint(0f, 0.06f),
                CurvePoint(0.25f, 0.33f),
                CurvePoint(0.55f, 0.66f),
                CurvePoint(0.82f, 0.90f),
                CurvePoint(1f, 1.0f)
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

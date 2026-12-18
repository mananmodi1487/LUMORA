package io.github.mananmodi1487.lumora.domain.model

import androidx.compose.runtime.Immutable
import org.json.JSONObject

/**
 * The 16 original, individually tuned LUMORA Portrait Lighting presets.
 * Every preset applies distinct subject illumination, background attenuation/treatment,
 * tone curve, colour balance, edge rim, and monochrome logic using a real subject segmentation mask.
 */
enum class PortraitLightingPreset(
    val id: String,
    val displayName: String,
    val shortName: String,
    val description: String,
    val isCore: Boolean,
    val isMonochrome: Boolean,
    val defaultSubjectBrightness: Float,   // -0.5 .. +0.5
    val defaultBackgroundExposure: Float,  // -1.0 .. +1.0 (-1 studio black, +1 high-key white)
    val defaultTemperature: Float,         // -1.0 .. +1.0
    val defaultContrast: Float,            // -0.5 .. +0.5
    val defaultHighlightBalance: Float,    // -0.5 .. +0.5
    val defaultShadowBalance: Float,       // -0.5 .. +0.5
    val defaultSaturation: Float,          // -1.0 .. +0.5
    val defaultRimLight: Float,            // 0.0 .. 1.0
    val defaultDirectionalFalloff: Float,  // -1.0 (left) .. +1.0 (right)
    val defaultGrain: Float,               // 0.0 .. 0.4
    val defaultSoftGlow: Float,            // 0.0 .. 0.6
    val studioBackgroundColor: Long?,      // Optional ARGB solid background target (Stage / High-Key)
    val backgroundDesaturation: Float      // 0.0 .. 1.0
) {
    // ── Core 6 ────────────────────────────────────────────────────────────
    NATURAL_LIGHT(
        id = "portrait_natural",
        displayName = "Natural Light",
        shortName = "Natural",
        description = "Neutral portrait with authentic skin and gentle optical falloff.",
        isCore = true, isMonochrome = false,
        defaultSubjectBrightness = 0.02f, defaultBackgroundExposure = -0.04f,
        defaultTemperature = 0.02f, defaultContrast = 0.05f,
        defaultHighlightBalance = -0.10f, defaultShadowBalance = 0.08f,
        defaultSaturation = 0.0f, defaultRimLight = 0f, defaultDirectionalFalloff = 0f,
        defaultGrain = 0f, defaultSoftGlow = 0f,
        studioBackgroundColor = null, backgroundDesaturation = 0f
    ),
    STUDIO_LIGHT(
        id = "portrait_studio",
        displayName = "Studio Light",
        shortName = "Studio",
        description = "Brighter, cleaner subject key illumination with balanced highlights.",
        isCore = true, isMonochrome = false,
        defaultSubjectBrightness = 0.19f, defaultBackgroundExposure = -0.10f,
        defaultTemperature = 0.0f, defaultContrast = 0.08f,
        defaultHighlightBalance = -0.16f, defaultShadowBalance = 0.22f,
        defaultSaturation = 0.02f, defaultRimLight = 0.10f, defaultDirectionalFalloff = 0f,
        defaultGrain = 0f, defaultSoftGlow = 0.05f,
        studioBackgroundColor = null, backgroundDesaturation = 0f
    ),
    CONTOUR_LIGHT(
        id = "portrait_contour",
        displayName = "Contour Light",
        shortName = "Contour",
        description = "Directional contrast with sculpted shadows and refined facial highlights.",
        isCore = true, isMonochrome = false,
        defaultSubjectBrightness = 0.10f, defaultBackgroundExposure = -0.28f,
        defaultTemperature = -0.02f, defaultContrast = 0.24f,
        defaultHighlightBalance = 0.06f, defaultShadowBalance = -0.18f,
        defaultSaturation = -0.06f, defaultRimLight = 0.18f, defaultDirectionalFalloff = 0.42f,
        defaultGrain = 0f, defaultSoftGlow = 0f,
        studioBackgroundColor = null, backgroundDesaturation = 0.15f
    ),
    STAGE_LIGHT(
        id = "portrait_stage",
        displayName = "Stage Light",
        shortName = "Stage",
        description = "Subject dramatically isolated against deep studio black.",
        isCore = true, isMonochrome = false,
        defaultSubjectBrightness = 0.14f, defaultBackgroundExposure = -0.96f,
        defaultTemperature = 0.03f, defaultContrast = 0.16f,
        defaultHighlightBalance = -0.10f, defaultShadowBalance = 0.06f,
        defaultSaturation = 0.0f, defaultRimLight = 0.12f, defaultDirectionalFalloff = 0f,
        defaultGrain = 0f, defaultSoftGlow = 0f,
        studioBackgroundColor = 0xFF040406L, backgroundDesaturation = 1.0f
    ),
    STAGE_LIGHT_MONO(
        id = "portrait_stage_mono",
        displayName = "Stage Mono",
        shortName = "Stage B&W",
        description = "Crisp monochrome subject isolated against pure studio black.",
        isCore = true, isMonochrome = true,
        defaultSubjectBrightness = 0.14f, defaultBackgroundExposure = -0.98f,
        defaultTemperature = 0f, defaultContrast = 0.26f,
        defaultHighlightBalance = -0.08f, defaultShadowBalance = -0.06f,
        defaultSaturation = -1.0f, defaultRimLight = 0.15f, defaultDirectionalFalloff = 0f,
        defaultGrain = 0.06f, defaultSoftGlow = 0f,
        studioBackgroundColor = 0xFF020203L, backgroundDesaturation = 1.0f
    ),
    HIGH_KEY_LIGHT_MONO(
        id = "portrait_high_key_mono",
        displayName = "High-Key Mono",
        shortName = "High-Key",
        description = "Luminous grayscale portrait set against a clean bright white backdrop.",
        isCore = true, isMonochrome = true,
        defaultSubjectBrightness = 0.18f, defaultBackgroundExposure = 0.94f,
        defaultTemperature = 0f, defaultContrast = 0.20f,
        defaultHighlightBalance = 0.10f, defaultShadowBalance = 0.16f,
        defaultSaturation = -1.0f, defaultRimLight = 0f, defaultDirectionalFalloff = 0f,
        defaultGrain = 0.03f, defaultSoftGlow = 0.08f,
        studioBackgroundColor = 0xFFF7F7F9L, backgroundDesaturation = 1.0f
    ),

    // ── Additional 10 LUMORA Signature Treatments ─────────────────────────
    SOFT_WINDOW(
        id = "portrait_soft_window",
        displayName = "Soft Window",
        shortName = "Window",
        description = "Gentle side window-light gradient preserving delicate skin transitions.",
        isCore = false, isMonochrome = false,
        defaultSubjectBrightness = 0.12f, defaultBackgroundExposure = -0.18f,
        defaultTemperature = -0.06f, defaultContrast = 0.06f,
        defaultHighlightBalance = -0.14f, defaultShadowBalance = 0.18f,
        defaultSaturation = -0.05f, defaultRimLight = 0.06f, defaultDirectionalFalloff = -0.58f,
        defaultGrain = 0f, defaultSoftGlow = 0.12f,
        studioBackgroundColor = null, backgroundDesaturation = 0.1f
    ),
    WARM_STUDIO(
        id = "portrait_warm_studio",
        displayName = "Warm Studio",
        shortName = "Warm",
        description = "Controlled warm tungsten studio fill with natural golden skin.",
        isCore = false, isMonochrome = false,
        defaultSubjectBrightness = 0.15f, defaultBackgroundExposure = -0.20f,
        defaultTemperature = 0.26f, defaultContrast = 0.09f,
        defaultHighlightBalance = -0.18f, defaultShadowBalance = 0.16f,
        defaultSaturation = 0.04f, defaultRimLight = 0.12f, defaultDirectionalFalloff = 0.15f,
        defaultGrain = 0f, defaultSoftGlow = 0.06f,
        studioBackgroundColor = null, backgroundDesaturation = 0.12f
    ),
    GOLDEN_EDITORIAL(
        id = "portrait_golden_editorial",
        displayName = "Golden Editorial",
        shortName = "Golden",
        description = "Magazine-grade golden warmth with deep, balanced shadow tones.",
        isCore = false, isMonochrome = false,
        defaultSubjectBrightness = 0.10f, defaultBackgroundExposure = -0.22f,
        defaultTemperature = 0.36f, defaultContrast = 0.16f,
        defaultHighlightBalance = -0.22f, defaultShadowBalance = 0.04f,
        defaultSaturation = 0.08f, defaultRimLight = 0.22f, defaultDirectionalFalloff = 0.25f,
        defaultGrain = 0.04f, defaultSoftGlow = 0.10f,
        studioBackgroundColor = null, backgroundDesaturation = 0.08f
    ),
    COOL_EDITORIAL(
        id = "portrait_cool_editorial",
        displayName = "Cool Editorial",
        shortName = "Cool",
        description = "Sophisticated cool slate shadows paired with crisp clean highlights.",
        isCore = false, isMonochrome = false,
        defaultSubjectBrightness = 0.06f, defaultBackgroundExposure = -0.24f,
        defaultTemperature = -0.32f, defaultContrast = 0.18f,
        defaultHighlightBalance = -0.12f, defaultShadowBalance = -0.06f,
        defaultSaturation = -0.12f, defaultRimLight = 0.10f, defaultDirectionalFalloff = -0.20f,
        defaultGrain = 0.03f, defaultSoftGlow = 0f,
        studioBackgroundColor = null, backgroundDesaturation = 0.28f
    ),
    CLASSIC_FILM(
        id = "portrait_classic_film",
        displayName = "Classic Film",
        shortName = "Film",
        description = "Restrained analogue colour response, lifted blacks and fine grain.",
        isCore = false, isMonochrome = false,
        defaultSubjectBrightness = 0.04f, defaultBackgroundExposure = -0.12f,
        defaultTemperature = 0.10f, defaultContrast = 0.12f,
        defaultHighlightBalance = -0.28f, defaultShadowBalance = 0.22f,
        defaultSaturation = -0.16f, defaultRimLight = 0f, defaultDirectionalFalloff = 0f,
        defaultGrain = 0.22f, defaultSoftGlow = 0.04f,
        studioBackgroundColor = null, backgroundDesaturation = 0.15f
    ),
    NOIR_PORTRAIT(
        id = "portrait_noir",
        displayName = "Noir Portrait",
        shortName = "Noir",
        description = "Deep cinematic monochrome contrast with sculpted highlights.",
        isCore = false, isMonochrome = true,
        defaultSubjectBrightness = 0.02f, defaultBackgroundExposure = -0.62f,
        defaultTemperature = 0f, defaultContrast = 0.42f,
        defaultHighlightBalance = 0.08f, defaultShadowBalance = -0.26f,
        defaultSaturation = -1.0f, defaultRimLight = 0.24f, defaultDirectionalFalloff = 0.50f,
        defaultGrain = 0.16f, defaultSoftGlow = 0f,
        studioBackgroundColor = null, backgroundDesaturation = 1.0f
    ),
    PASTEL_PORTRAIT(
        id = "portrait_pastel",
        displayName = "Pastel Portrait",
        shortName = "Pastel",
        description = "Soft airy pastel lift with gentle contrast and luminous skin.",
        isCore = false, isMonochrome = false,
        defaultSubjectBrightness = 0.16f, defaultBackgroundExposure = 0.18f,
        defaultTemperature = 0.12f, defaultContrast = -0.18f,
        defaultHighlightBalance = -0.24f, defaultShadowBalance = 0.34f,
        defaultSaturation = -0.22f, defaultRimLight = 0f, defaultDirectionalFalloff = 0f,
        defaultGrain = 0.04f, defaultSoftGlow = 0.16f,
        studioBackgroundColor = null, backgroundDesaturation = 0.20f
    ),
    DRAMATIC_RIM(
        id = "portrait_dramatic_rim",
        displayName = "Dramatic Rim",
        shortName = "Rim",
        description = "Strong mask-guided edge illumination tracing hair and shoulders.",
        isCore = false, isMonochrome = false,
        defaultSubjectBrightness = 0.04f, defaultBackgroundExposure = -0.55f,
        defaultTemperature = -0.08f, defaultContrast = 0.22f,
        defaultHighlightBalance = 0.04f, defaultShadowBalance = -0.10f,
        defaultSaturation = -0.06f, defaultRimLight = 0.85f, defaultDirectionalFalloff = 0.30f,
        defaultGrain = 0.04f, defaultSoftGlow = 0.08f,
        studioBackgroundColor = null, backgroundDesaturation = 0.45f
    ),
    CLEAN_BEAUTY(
        id = "portrait_clean_beauty",
        displayName = "Clean Beauty",
        shortName = "Clean",
        description = "Fresh balanced colour and natural skin texture with zero plastic blur.",
        isCore = false, isMonochrome = false,
        defaultSubjectBrightness = 0.14f, defaultBackgroundExposure = -0.02f,
        defaultTemperature = 0.04f, defaultContrast = -0.04f,
        defaultHighlightBalance = -0.20f, defaultShadowBalance = 0.24f,
        defaultSaturation = -0.04f, defaultRimLight = 0.08f, defaultDirectionalFalloff = 0f,
        defaultGrain = 0f, defaultSoftGlow = 0.10f,
        studioBackgroundColor = null, backgroundDesaturation = 0.05f
    ),
    SOFT_GLOW(
        id = "portrait_soft_glow",
        displayName = "Soft Glow",
        shortName = "Glow",
        description = "Restrained optical highlight diffusion preserving sharp eye detail.",
        isCore = false, isMonochrome = false,
        defaultSubjectBrightness = 0.12f, defaultBackgroundExposure = -0.08f,
        defaultTemperature = 0.08f, defaultContrast = -0.06f,
        defaultHighlightBalance = -0.14f, defaultShadowBalance = 0.18f,
        defaultSaturation = 0.02f, defaultRimLight = 0.20f, defaultDirectionalFalloff = 0f,
        defaultGrain = 0.02f, defaultSoftGlow = 0.48f,
        studioBackgroundColor = null, backgroundDesaturation = 0f
    );

    companion object {
        fun byId(id: String?): PortraitLightingPreset =
            entries.firstOrNull { it.id == id } ?: NATURAL_LIGHT
    }
}

enum class PortraitApertureStop(val label: String, val fNumber: Float, val blurFraction: Float) {
    OFF("Off", 0f, 0f),
    F1_4("f/1.4", 1.4f, 1.00f),
    F2_0("f/2.0", 2.0f, 0.84f),
    F2_8("f/2.8", 2.8f, 0.68f),
    F4_0("f/4.0", 4.0f, 0.52f),
    F5_6("f/5.6", 5.6f, 0.36f),
    F8("f/8", 8.0f, 0.24f),
    F11("f/11", 11.0f, 0.13f),
    F16("f/16", 16.0f, 0.05f);

    companion object {
        fun byFNumber(f: Float): PortraitApertureStop =
            if (f <= 0f) OFF else entries.filter { it != OFF }.minByOrNull { kotlin.math.abs(it.fNumber - f) } ?: F2_8
    }
}

enum class PortraitCropRatio(val label: String, val widthOverHeight: Float?) {
    ORIGINAL("Original", null),
    RATIO_4_5("4:5", 4f / 5f),
    RATIO_1_1("1:1", 1f),
    RATIO_9_16("9:16", 9f / 16f)
}

enum class PortraitStudioTool(val label: String) {
    LIGHTING("Lighting"),
    DEPTH("Depth"),
    COLOUR("Colour"),
    CROP("Crop")
}

@Immutable
data class PortraitEditParams(
    val presetId: String = PortraitLightingPreset.NATURAL_LIGHT.id,
    val effectIntensity: Float = 0.85f,       // 0..1
    val apertureStop: PortraitApertureStop = PortraitApertureStop.F2_8,
    val blurIntensity: Float = 0.72f,         // 0..1 multiplier on aperture blur
    val subjectBrightness: Float = 0.02f,     // -0.5..+0.5
    val backgroundExposure: Float = -0.04f,   // -1..+1
    val temperature: Float = 0.02f,           // -1..+1
    val highlightBalance: Float = -0.10f,     // -0.5..+0.5
    val shadowBalance: Float = 0.08f,         // -0.5..+0.5
    val edgeSoftness: Float = 0.45f,          // 0..1 feathering width
    val cropRatio: PortraitCropRatio = PortraitCropRatio.ORIGINAL
) {
    val preset: PortraitLightingPreset
        get() = PortraitLightingPreset.byId(presetId)

    val effectiveBlurStrength: Float
        get() = if (apertureStop == PortraitApertureStop.OFF) 0f
        else (apertureStop.blurFraction * blurIntensity).coerceIn(0f, 1f)

    fun withPresetDefaults(newPreset: PortraitLightingPreset): PortraitEditParams = copy(
        presetId = newPreset.id,
        subjectBrightness = newPreset.defaultSubjectBrightness,
        backgroundExposure = newPreset.defaultBackgroundExposure,
        temperature = newPreset.defaultTemperature,
        highlightBalance = newPreset.defaultHighlightBalance,
        shadowBalance = newPreset.defaultShadowBalance
    )

    fun toJson(): String = JSONObject().apply {
        put("type", "lumora_portrait_v1")
        put("presetId", presetId)
        put("effectIntensity", effectIntensity.toDouble())
        put("apertureStop", apertureStop.name)
        put("blurIntensity", blurIntensity.toDouble())
        put("subjectBrightness", subjectBrightness.toDouble())
        put("backgroundExposure", backgroundExposure.toDouble())
        put("temperature", temperature.toDouble())
        put("highlightBalance", highlightBalance.toDouble())
        put("shadowBalance", shadowBalance.toDouble())
        put("edgeSoftness", edgeSoftness.toDouble())
        put("cropRatio", cropRatio.name)
    }.toString()

    companion object {
        fun forPreset(
            preset: PortraitLightingPreset,
            aperture: PortraitApertureStop = PortraitApertureStop.F2_8
        ): PortraitEditParams = PortraitEditParams(apertureStop = aperture).withPresetDefaults(preset)

        fun isPortraitRecipe(json: String?): Boolean =
            !json.isNullOrBlank() && json.contains("\"lumora_portrait_v1\"")

        fun fromJson(json: String?): PortraitEditParams? {
            if (json.isNullOrBlank() || !isPortraitRecipe(json)) return null
            return runCatching {
                val obj = JSONObject(json)
                val aperture = obj.optString("apertureStop", PortraitApertureStop.F2_8.name)
                    .let { name -> runCatching { PortraitApertureStop.valueOf(name) }.getOrNull() }
                    ?: PortraitApertureStop.F2_8
                val crop = obj.optString("cropRatio", PortraitCropRatio.ORIGINAL.name)
                    .let { name -> runCatching { PortraitCropRatio.valueOf(name) }.getOrNull() }
                    ?: PortraitCropRatio.ORIGINAL
                PortraitEditParams(
                    presetId = obj.optString("presetId", PortraitLightingPreset.NATURAL_LIGHT.id),
                    effectIntensity = obj.optDouble("effectIntensity", 0.85).toFloat().coerceIn(0f, 1f),
                    apertureStop = aperture,
                    blurIntensity = obj.optDouble("blurIntensity", 0.72).toFloat().coerceIn(0f, 1f),
                    subjectBrightness = obj.optDouble("subjectBrightness", 0.0).toFloat().coerceIn(-0.5f, 0.5f),
                    backgroundExposure = obj.optDouble("backgroundExposure", 0.0).toFloat().coerceIn(-1f, 1f),
                    temperature = obj.optDouble("temperature", 0.0).toFloat().coerceIn(-1f, 1f),
                    highlightBalance = obj.optDouble("highlightBalance", 0.0).toFloat().coerceIn(-0.5f, 0.5f),
                    shadowBalance = obj.optDouble("shadowBalance", 0.0).toFloat().coerceIn(-0.5f, 0.5f),
                    edgeSoftness = obj.optDouble("edgeSoftness", 0.45).toFloat().coerceIn(0f, 1f),
                    cropRatio = crop
                )
            }.getOrNull()
        }
    }
}

@Immutable
data class CameraExtensionCapabilities(
    val bokehBackSupported: Boolean = false,
    val bokehFrontSupported: Boolean = false,
    val hdrBackSupported: Boolean = false,
    val nightBackSupported: Boolean = false,
    val autoBackSupported: Boolean = false,
    val probed: Boolean = false
) {
    fun bokehSupportedFor(isFrontCamera: Boolean): Boolean =
        if (isFrontCamera) bokehFrontSupported else bokehBackSupported
}

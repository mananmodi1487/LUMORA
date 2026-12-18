package io.github.mananmodi1487.lumora.processing

import io.github.mananmodi1487.lumora.domain.model.ColorGradeParams
import io.github.mananmodi1487.lumora.domain.model.ColorProfileType
import io.github.mananmodi1487.lumora.domain.model.CurvePoint
import io.github.mananmodi1487.lumora.domain.model.HslAdjustment
import io.github.mananmodi1487.lumora.domain.model.HslChannel
import io.github.mananmodi1487.lumora.domain.model.ImageStats
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Deterministic computational photography & color-grading engine implemented in pure Kotlin.
 * Performs scene luminance/histogram/skin-locus analysis, LUT-accelerated tone mapping,
 * 8-channel HSL grading, RGB tone curves, edge-aware sharpening, noise reduction,
 * film grain, and radial vignette without generative AI or synthetic detail hallucination.
 */
class KotlinLumoraProcessingEngine : LumoraProcessingEngine {

    override val engineName: String = "KotlinLumoraEngine v1.0 (Deterministic CPU)"

    override fun analyzeImageStats(
        argbPixels: IntArray,
        width: Int,
        height: Int
    ): ImageStats {
        if (argbPixels.isEmpty() || width <= 0 || height <= 0) {
            return ImageStats()
        }

        val histLuma = IntArray(64)
        val histR = IntArray(64)
        val histG = IntArray(64)
        val histB = IntArray(64)

        val step = max(1, (argbPixels.size / 16_384))
        var count = 0
        var sumLuma = 0.0
        var shadowCount = 0
        var highlightCount = 0
        var sumR = 0.0
        var sumG = 0.0
        var sumB = 0.0
        var sumSat = 0.0
        var skinCount = 0

        var i = 0
        while (i < argbPixels.size) {
            val px = argbPixels[i]
            val r = (px ushr 16) and 0xFF
            val g = (px ushr 8) and 0xFF
            val b = px and 0xFF

            val luma = (0.2126f * r + 0.7152f * g + 0.0722f * b) / 255f
            val maxC = max(r, max(g, b))
            val minC = min(r, min(g, b))
            val sat = if (maxC == 0) 0f else (maxC - minC).toFloat() / maxC.toFloat()

            histLuma[(luma * 63f).roundToInt().coerceIn(0, 63)]++
            histR[(r * 63) / 255]++
            histG[(g * 63) / 255]++
            histB[(b * 63) / 255]++

            sumLuma += luma
            sumR += r
            sumG += g
            sumB += b
            sumSat += sat

            if (luma < 0.14f) shadowCount++
            if (luma > 0.88f) highlightCount++
            if (isSkinPixel(r, g, b)) skinCount++

            count++
            i += step
        }

        if (count == 0) return ImageStats()

        val meanLuma = (sumLuma / count).toFloat()
        val avgR = (sumR / count).toFloat().coerceAtLeast(1f)
        val avgG = (sumG / count).toFloat().coerceAtLeast(1f)
        val avgB = (sumB / count).toFloat().coerceAtLeast(1f)
        val avgGray = (avgR + avgG + avgB) / 3f

        // Compute dynamic range from 2nd and 98th percentile bins
        var acc = 0
        var p02Bin = 0
        var p98Bin = 63
        val lowTarget = (count * 0.02f).toInt()
        val highTarget = (count * 0.98f).toInt()
        var foundLow = false
        for (bin in 0 until 64) {
            acc += histLuma[bin]
            if (!foundLow && acc >= lowTarget) {
                p02Bin = bin
                foundLow = true
            }
            if (acc >= highTarget) {
                p98Bin = bin
                break
            }
        }
        val dynamicRange = ((p98Bin - p02Bin) / 63f).coerceIn(0.05f, 1f)

        return ImageStats(
            meanLuma = meanLuma,
            shadowRatio = shadowCount.toFloat() / count,
            highlightRatio = highlightCount.toFloat() / count,
            dynamicRangeEstimate = dynamicRange,
            colorCastR = avgGray / avgR,
            colorCastG = avgGray / avgG,
            colorCastB = avgGray / avgB,
            saturationMean = (sumSat / count).toFloat(),
            skinToneRatio = skinCount.toFloat() / count,
            histogramLuma = histLuma,
            histogramR = histR,
            histogramG = histG,
            histogramB = histB
        )
    }

    override fun computeAdaptiveNaturalParams(
        stats: ImageStats,
        intensity: Float,
        isNightMode: Boolean,
        isPortraitMode: Boolean,
        isHdrScene: Boolean
    ): ColorGradeParams {
        val strength = intensity.coerceIn(0f, 1f)

        // Target natural exposure around 0.46 mean luminance, clamped gently
        val targetLuma = if (isNightMode) 0.40f else 0.47f
        val lumaDelta = targetLuma - stats.meanLuma
        val autoEv = (lumaDelta * 1.45f).coerceIn(-0.65f, 0.75f) * strength

        // Highlight recovery scales with highlight clipping ratio
        val baseHighlightRecovery = -0.16f - (stats.highlightRatio * 1.6f).coerceIn(0f, 0.55f)
        val hdrHighlightExtra = if (isHdrScene) -0.16f else 0f
        val highlights = (baseHighlightRecovery + hdrHighlightExtra).coerceIn(-0.80f, 0f) * strength

        // Shadow lift scales with shadow ratio, restrained in night mode to avoid washed-out blacks
        val maxShadowLift = if (isNightMode) 0.36f else 0.45f
        val baseShadowLift = 0.10f + (stats.shadowRatio * 0.85f).coerceIn(0f, maxShadowLift)
        val hdrShadowExtra = if (isHdrScene) 0.15f else 0f
        val shadows = (baseShadowLift + hdrShadowExtra).coerceIn(0f, 0.65f) * strength

        // Gentle WB neutralization (max 35% of Gray-World cast so golden sunsets remain natural)
        val tempCorrection = ((stats.colorCastR - stats.colorCastB) * 0.25f).coerceIn(-0.18f, 0.18f) * strength
        val tintCorrection = ((stats.colorCastG - 1f) * -0.20f).coerceIn(-0.12f, 0.12f) * strength

        // Dynamic contrast: slightly lift flat scenes, keep high-DR scenes calm
        val contrastBoost = ((0.72f - stats.dynamicRangeEstimate) * 0.35f).coerceIn(0.02f, 0.22f) * strength

        // Vibrance protects skin tones and already-saturated scenes
        val skinAttenuation = (1f - stats.skinToneRatio * 1.2f).coerceIn(0.35f, 1f)
        val satDeficit = (0.36f - stats.saturationMean).coerceIn(-0.05f, 0.20f)
        val vibrance = ((0.14f + satDeficit) * skinAttenuation).coerceIn(0.05f, 0.30f) * strength

        val sharpness = when {
            isPortraitMode -> 0.12f * strength
            isNightMode -> 0.16f * strength
            else -> 0.24f * strength
        }

        val noiseReduction = when {
            isNightMode -> 0.48f * strength
            stats.meanLuma < 0.22f -> 0.22f * strength
            else -> 0f
        }

        return ColorGradeParams(
            profileId = "preset_adaptive_natural",
            name = "Adaptive Natural",
            profileType = ColorProfileType.ADAPTIVE_NATURAL,
            intensity = strength,
            exposureEv = autoEv,
            contrast = contrastBoost,
            highlights = highlights,
            shadows = shadows,
            whites = if (isHdrScene) 0.06f * strength else 0.04f * strength,
            blacks = if (isNightMode) -0.04f * strength else 0f,
            temperature = tempCorrection,
            tint = tintCorrection,
            vibrance = vibrance,
            saturation = if (isPortraitMode) 0f else 0.03f * strength,
            sharpness = sharpness,
            noiseReduction = noiseReduction,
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
        if (sourcePixels.isEmpty() || width <= 0 || height <= 0) return sourcePixels

        if (params.profileType == ColorProfileType.ORIGINAL ||
            (params.intensity <= 0.001f && params.exposureEv == 0f && params.contrast == 0f &&
                params.highlights == 0f && params.shadows == 0f && params.temperature == 0f &&
                params.tint == 0f && params.vibrance == 0f && params.saturation == 0f &&
                params.sharpness <= 0.01f && params.grain <= 0.01f && params.vignette <= 0.01f &&
                params.hsl.isEmpty())
        ) {
            return sourcePixels.copyOf()
        }

        val effective = resolveEffectiveParams(params, sourcePixels, width, height, preserveInputStats)

        // Optional Night / low-light edge-preserving spatial smoothing before tonal grading
        val working = if (effective.noiseReduction > 0.04f) {
            applyEdgePreservingDenoise(sourcePixels, width, height, effective.noiseReduction)
        } else {
            sourcePixels.copyOf()
        }

        // Precompute RGB curve LUTs [0..255]
        val masterLut = buildCurveLut(effective.curves.master)
        val redLut = buildCurveLut(effective.curves.red)
        val greenLut = buildCurveLut(effective.curves.green)
        val blueLut = buildCurveLut(effective.curves.blue)

        val evGain = 2.0f.pow(effective.exposureEv.coerceIn(-2.5f, 2.5f))
        val tempShift = effective.temperature * 0.24f
        val tintShift = effective.tint * 0.18f
        val rGain = (1f + tempShift + tintShift * 0.35f).coerceIn(0.6f, 1.5f)
        val gGain = (1f - tintShift * 0.65f).coerceIn(0.6f, 1.5f)
        val bGain = (1f - tempShift + tintShift * 0.35f).coerceIn(0.6f, 1.5f)

        val hasHsl = effective.hsl.values.any {
            abs(it.hueShift) > 0.2f || abs(it.saturation) > 0.01f || abs(it.luminance) > 0.01f
        }
        val contrastAmount = effective.contrast * 0.55f
        val halfW = width * 0.5f
        val halfH = height * 0.5f
        val invMaxRadiusSq = 1f / max(1f, halfW * halfW + halfH * halfH)

        for (y in 0 until height) {
            val dy = (y - halfH)
            val dySq = dy * dy
            val rowOffset = y * width

            for (x in 0 until width) {
                val idx = rowOffset + x
                val px = working[idx]
                val a = px and 0xFF000000.toInt()
                val origR = (px ushr 16) and 0xFF
                val origG = (px ushr 8) and 0xFF
                val origB = px and 0xFF

                // 1. Linearize-approx exposure & WB gains
                var r = (origR / 255f) * evGain * rGain
                var g = (origG / 255f) * evGain * gGain
                var b = (origB / 255f) * evGain * bGain

                // Soft highlight roll-off to avoid harsh digital clipping
                r = softClip(r)
                g = softClip(g)
                b = softClip(b)

                // 2. Luminance-aware Shadows / Highlights / Blacks / Whites
                val luma = 0.2126f * r + 0.7152f * g + 0.0722f * b
                var toneGain = 1f

                if (effective.shadows != 0f) {
                    val shadowMask = (1f - smoothstep(0.05f, 0.52f, luma))
                    toneGain += effective.shadows * shadowMask * 0.65f
                }
                if (effective.highlights != 0f) {
                    val highMask = smoothstep(0.45f, 0.96f, luma)
                    toneGain += effective.highlights * highMask * 0.48f
                }
                r = (r * toneGain).coerceIn(0f, 1f)
                g = (g * toneGain).coerceIn(0f, 1f)
                b = (b * toneGain).coerceIn(0f, 1f)

                // Blacks & Whites
                if (effective.blacks != 0f || effective.whites != 0f) {
                    val blackOffset = effective.blacks * 0.06f
                    val whiteScale = 1f + effective.whites * 0.14f
                    r = ((r + blackOffset) * whiteScale).coerceIn(0f, 1f)
                    g = ((g + blackOffset) * whiteScale).coerceIn(0f, 1f)
                    b = ((b + blackOffset) * whiteScale).coerceIn(0f, 1f)
                }

                // 3. Filmic S-curve contrast
                if (contrastAmount != 0f) {
                    r = applySCurve(r, contrastAmount)
                    g = applySCurve(g, contrastAmount)
                    b = applySCurve(b, contrastAmount)
                }

                // 4. Master + Per-channel RGB Tone Curves
                val ri = (r * 255f).roundToInt().coerceIn(0, 255)
                val gi = (g * 255f).roundToInt().coerceIn(0, 255)
                val bi = (b * 255f).roundToInt().coerceIn(0, 255)
                r = masterLut[redLut[ri]] / 255f
                g = masterLut[greenLut[gi]] / 255f
                b = masterLut[blueLut[bi]] / 255f

                // 5. Cinematic split-toning (cool shadows, warm highlights)
                if (effective.shadowTintCool > 0.01f || effective.highlightTintWarm > 0.01f) {
                    val postLuma = 0.2126f * r + 0.7152f * g + 0.0722f * b
                    val shadowW = (1f - smoothstep(0.0f, 0.42f, postLuma)) * effective.shadowTintCool * 0.055f
                    val highW = smoothstep(0.55f, 1.0f, postLuma) * effective.highlightTintWarm * 0.045f
                    r = (r - shadowW * 0.5f + highW * 1.1f).coerceIn(0f, 1f)
                    g = (g + shadowW * 0.15f + highW * 0.45f).coerceIn(0f, 1f)
                    b = (b + shadowW * 1.0f - highW * 0.65f).coerceIn(0f, 1f)
                }

                // 6. Skin-protected Vibrance + Saturation
                val skinProtection = if (isSkinPixel(origR, origG, origB)) 0.35f else 1f
                if (effective.vibrance != 0f || effective.saturation != 0f) {
                    val lum = 0.2126f * r + 0.7152f * g + 0.0722f * b
                    val cMax = max(r, max(g, b))
                    val cMin = min(r, min(g, b))
                    val sat = if (cMax <= 0.0001f) 0f else (cMax - cMin) / cMax
                    val vibScale = effective.vibrance * (1f - sat) * 1.35f * skinProtection
                    val satScale = effective.saturation * (if (effective.saturation > 0f) skinProtection else 1f)
                    val chromaMult = (1f + vibScale + satScale).coerceIn(0f, 2.2f)
                    r = (lum + (r - lum) * chromaMult).coerceIn(0f, 1f)
                    g = (lum + (g - lum) * chromaMult).coerceIn(0f, 1f)
                    b = (lum + (b - lum) * chromaMult).coerceIn(0f, 1f)
                }

                // 7. 8-channel HSL adjustments
                if (hasHsl) {
                    val adjusted = applyHslAdjustments(r, g, b, effective.hsl)
                    r = adjusted[0]
                    g = adjusted[1]
                    b = adjusted[2]
                }

                // 8. Radial optical vignette
                if (effective.vignette > 0.01f) {
                    val dx = x - halfW
                    val distSqNorm = (dx * dx + dySq) * invMaxRadiusSq
                    val vigFactor = 1f - (effective.vignette * 0.58f * distSqNorm.pow(1.35f))
                    r *= vigFactor
                    g *= vigFactor
                    b *= vigFactor
                }

                // 9. Deterministic film grain (coordinate hash)
                if (effective.grain > 0.01f) {
                    val noise = deterministicNoise(x, y) * effective.grain * 0.065f
                    r = (r + noise).coerceIn(0f, 1f)
                    g = (g + noise).coerceIn(0f, 1f)
                    b = (b + noise).coerceIn(0f, 1f)
                }

                val outR = (r * 255f).roundToInt().coerceIn(0, 255)
                val outG = (g * 255f).roundToInt().coerceIn(0, 255)
                val outB = (b * 255f).roundToInt().coerceIn(0, 255)
                working[idx] = a or (outR shl 16) or (outG shl 8) or outB
            }
        }

        // 10. Edge-aware luminance unsharp mask
        return if (effective.sharpness > 0.02f) {
            applyEdgeAwareSharpen(working, width, height, effective.sharpness)
        } else {
            working
        }
    }

    override fun computePreviewColorMatrix(
        params: ColorGradeParams,
        liveStats: ImageStats?
    ): FloatArray {
        if (params.profileType == ColorProfileType.ORIGINAL || params.intensity <= 0.001f) {
            return identityMatrix()
        }

        val resolved = if (params.profileType == ColorProfileType.ADAPTIVE_NATURAL && liveStats != null) {
            computeAdaptiveNaturalParams(liveStats, params.intensity)
        } else {
            scalePresetByIntensity(params)
        }

        // Build combined 4x5 ColorMatrix: saturation + exposure/contrast + WB tint
        val evScale = 2.0f.pow((resolved.exposureEv * 0.7f).coerceIn(-1.5f, 1.5f))
        val contrast = 1f + resolved.contrast * 0.35f
        val scale = evScale * contrast
        val translate = (1f - contrast) * 127.5f + (resolved.shadows * 10f) + (resolved.blacks * 8f)

        val sat = if (params.isMonochrome) {
            (1f - params.intensity.coerceIn(0f, 1f)).coerceIn(0f, 1f)
        } else {
            (1f + resolved.saturation * 0.9f + resolved.vibrance * 0.45f).coerceIn(0f, 2f)
        }
        val invSat = 1f - sat
        val rLum = 0.2126f * invSat
        val gLum = 0.7152f * invSat
        val bLum = 0.0722f * invSat

        val rGain = (1f + resolved.temperature * 0.14f + resolved.tint * 0.05f) * scale
        val gGain = (1f - resolved.tint * 0.09f) * scale
        val bGain = (1f - resolved.temperature * 0.14f + resolved.tint * 0.05f) * scale

        val warmOffset = if (params.isMonochrome) 0f else resolved.highlightTintWarm * 4f
        val coolOffset = if (params.isMonochrome) 0f else resolved.shadowTintCool * 4f

        return floatArrayOf(
            (rLum + sat) * rGain, gLum * rGain, bLum * rGain, 0f, translate + warmOffset,
            rLum * gGain, (gLum + sat) * gGain, bLum * gGain, 0f, translate,
            rLum * bGain, gLum * bGain, (bLum + sat) * bGain, 0f, translate + coolOffset,
            0f, 0f, 0f, 1f, 0f
        )
    }

    private fun resolveEffectiveParams(
        params: ColorGradeParams,
        pixels: IntArray,
        width: Int,
        height: Int,
        preserveInputStats: ImageStats?
    ): ColorGradeParams {
        return when (params.profileType) {
            ColorProfileType.ADAPTIVE_NATURAL -> {
                val stats = preserveInputStats ?: analyzeImageStats(pixels, width, height)
                val adaptive = computeAdaptiveNaturalParams(stats, params.intensity)
                // Allow user fine-tuning overrides stacked on top of adaptive solve
                adaptive.copy(
                    exposureEv = adaptive.exposureEv + params.exposureEv,
                    contrast = adaptive.contrast + (params.contrast - 0.06f).coerceIn(-0.5f, 0.5f),
                    temperature = adaptive.temperature + params.temperature,
                    tint = adaptive.tint + params.tint,
                    grain = params.grain,
                    vignette = params.vignette,
                    hsl = params.hsl,
                    curves = params.curves
                )
            }
            ColorProfileType.CINEMATIC_PREMIUM,
            ColorProfileType.ULTRA_VIBRANT -> scalePresetByIntensity(params)
            ColorProfileType.CUSTOM -> scalePresetByIntensity(params)
            ColorProfileType.ORIGINAL -> params
        }
    }

    private fun scalePresetByIntensity(params: ColorGradeParams): ColorGradeParams {
        val k = params.intensity.coerceIn(0f, 1.5f)
        return params.copy(
            exposureEv = params.exposureEv,
            contrast = params.contrast * k,
            highlights = params.highlights * k,
            shadows = params.shadows * k,
            whites = params.whites * k,
            blacks = params.blacks * k,
            temperature = params.temperature * k,
            tint = params.tint * k,
            vibrance = params.vibrance * k,
            saturation = params.saturation * k,
            shadowTintCool = params.shadowTintCool * k,
            highlightTintWarm = params.highlightTintWarm * k,
            vignette = params.vignette * k
        )
    }

    private fun buildCurveLut(points: List<CurvePoint>): IntArray {
        val lut = IntArray(256)
        val sorted = points.sortedBy { it.x }.ifEmpty {
            listOf(CurvePoint(0f, 0f), CurvePoint(1f, 1f))
        }
        for (i in 0 until 256) {
            val x = i / 255f
            val y = evaluatePiecewiseMonotone(sorted, x)
            lut[i] = (y * 255f).roundToInt().coerceIn(0, 255)
        }
        return lut
    }

    private fun evaluatePiecewiseMonotone(points: List<CurvePoint>, x: Float): Float {
        if (x <= points.first().x) return points.first().y.coerceIn(0f, 1f)
        if (x >= points.last().x) return points.last().y.coerceIn(0f, 1f)

        for (i in 0 until points.size - 1) {
            val p0 = points[i]
            val p1 = points[i + 1]
            if (x in p0.x..p1.x) {
                val span = (p1.x - p0.x).coerceAtLeast(0.0001f)
                val t = (x - p0.x) / span
                // Smooth Hermite interpolation for natural tone curves
                val smoothT = t * t * (3f - 2f * t)
                return (p0.y + (p1.y - p0.y) * smoothT).coerceIn(0f, 1f)
            }
        }
        return x
    }

    private fun applyHslAdjustments(
        r: Float,
        g: Float,
        b: Float,
        hslMap: Map<HslChannel, HslAdjustment>
    ): FloatArray {
        val cMax = max(r, max(g, b))
        val cMin = min(r, min(g, b))
        val delta = cMax - cMin
        if (delta < 0.0005f) return floatArrayOf(r, g, b)

        var hue = when (cMax) {
            r -> 60f * (((g - b) / delta) % 6f)
            g -> 60f * (((b - r) / delta) + 2f)
            else -> 60f * (((r - g) / delta) + 4f)
        }
        if (hue < 0f) hue += 360f

        val lum = (cMax + cMin) * 0.5f
        val sat = if (delta == 0f) 0f else delta / (1f - abs(2f * lum - 1f)).coerceAtLeast(0.001f)

        var totalHueShift = 0f
        var totalSatShift = 0f
        var totalLumShift = 0f

        for ((channel, adj) in hslMap) {
            if (abs(adj.hueShift) < 0.1f && abs(adj.saturation) < 0.005f && abs(adj.luminance) < 0.005f) {
                continue
            }
            val dist = circularHueDistance(hue, channel.centerHueDeg)
            if (dist < 42f) {
                val weight = 1f - (dist / 42f)
                val smoothW = weight * weight * (3f - 2f * weight)
                totalHueShift += adj.hueShift * smoothW
                totalSatShift += adj.saturation * smoothW
                totalLumShift += adj.luminance * smoothW
            }
        }

        if (abs(totalHueShift) < 0.05f && abs(totalSatShift) < 0.005f && abs(totalLumShift) < 0.005f) {
            return floatArrayOf(r, g, b)
        }

        val newH = ((hue + totalHueShift) % 360f + 360f) % 360f
        val newS = (sat * (1f + totalSatShift)).coerceIn(0f, 1f)
        val newL = (lum + totalLumShift * 0.30f).coerceIn(0f, 1f)
        return hslToRgb(newH, newS, newL)
    }

    private fun hslToRgb(h: Float, s: Float, l: Float): FloatArray {
        val c = (1f - abs(2f * l - 1f)) * s
        val x = c * (1f - abs((h / 60f) % 2f - 1f))
        val m = l - c * 0.5f
        val (r1, g1, b1) = when {
            h < 60f -> Triple(c, x, 0f)
            h < 120f -> Triple(x, c, 0f)
            h < 180f -> Triple(0f, c, x)
            h < 240f -> Triple(0f, x, c)
            h < 300f -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        return floatArrayOf(
            (r1 + m).coerceIn(0f, 1f),
            (g1 + m).coerceIn(0f, 1f),
            (b1 + m).coerceIn(0f, 1f)
        )
    }

    private fun circularHueDistance(h1: Float, h2: Float): Float {
        val diff = abs(h1 - h2)
        return min(diff, 360f - diff)
    }

    private fun applyEdgePreservingDenoise(
        src: IntArray,
        width: Int,
        height: Int,
        amount: Float
    ): IntArray {
        val out = src.copyOf()
        val strength = amount.coerceIn(0f, 1f)
        val threshold = 18f + strength * 28f
        val blend = 0.25f + strength * 0.55f

        for (y in 1 until height - 1) {
            val row = y * width
            for (x in 1 until width - 1) {
                val idx = row + x
                val c = src[idx]
                val cr = (c ushr 16) and 0xFF
                val cg = (c ushr 8) and 0xFF
                val cb = c and 0xFF

                var sumR = cr.toFloat()
                var sumG = cg.toFloat()
                var sumB = cb.toFloat()
                var wSum = 1f

                for (dy in -1..1) {
                    val nRow = (y + dy) * width
                    for (dx in -1..1) {
                        if (dx == 0 && dy == 0) continue
                        val np = src[nRow + x + dx]
                        val nr = (np ushr 16) and 0xFF
                        val ng = (np ushr 8) and 0xFF
                        val nb = np and 0xFF
                        val diff = abs(nr - cr) + abs(ng - cg) + abs(nb - cb)
                        if (diff < threshold * 3f) {
                            val w = 1f - (diff / (threshold * 3f))
                            sumR += nr * w
                            sumG += ng * w
                            sumB += nb * w
                            wSum += w
                        }
                    }
                }

                val avgR = sumR / wSum
                val avgG = sumG / wSum
                val avgB = sumB / wSum
                val outR = (cr * (1f - blend) + avgR * blend).roundToInt().coerceIn(0, 255)
                val outG = (cg * (1f - blend) + avgG * blend).roundToInt().coerceIn(0, 255)
                val outB = (cb * (1f - blend) + avgB * blend).roundToInt().coerceIn(0, 255)
                out[idx] = (c and 0xFF000000.toInt()) or (outR shl 16) or (outG shl 8) or outB
            }
        }
        return out
    }

    private fun applyEdgeAwareSharpen(
        src: IntArray,
        width: Int,
        height: Int,
        amount: Float
    ): IntArray {
        val out = src.copyOf()
        val gain = amount.coerceIn(0f, 1f) * 0.85f
        for (y in 1 until height - 1) {
            val row = y * width
            for (x in 1 until width - 1) {
                val idx = row + x
                val c = src[idx]
                val cr = (c ushr 16) and 0xFF
                val cg = (c ushr 8) and 0xFF
                val cb = c and 0xFF
                val cLuma = 0.2126f * cr + 0.7152f * cg + 0.0722f * cb

                val n1 = src[idx - 1]
                val n2 = src[idx + 1]
                val n3 = src[idx - width]
                val n4 = src[idx + width]

                val avgLuma = (lumaOf(n1) + lumaOf(n2) + lumaOf(n3) + lumaOf(n4)) * 0.25f
                val detail = cLuma - avgLuma
                // Coring threshold avoids amplifying micro sensor noise
                if (abs(detail) > 3.5f) {
                    val delta = (detail * gain).coerceIn(-24f, 24f)
                    val outR = (cr + delta).roundToInt().coerceIn(0, 255)
                    val outG = (cg + delta).roundToInt().coerceIn(0, 255)
                    val outB = (cb + delta).roundToInt().coerceIn(0, 255)
                    out[idx] = (c and 0xFF000000.toInt()) or (outR shl 16) or (outG shl 8) or outB
                }
            }
        }
        return out
    }

    private fun lumaOf(px: Int): Float {
        val r = (px ushr 16) and 0xFF
        val g = (px ushr 8) and 0xFF
        val b = px and 0xFF
        return 0.2126f * r + 0.7152f * g + 0.0722f * b
    }

    private fun isSkinPixel(r: Int, g: Int, b: Int): Boolean {
        // Classic YCbCr skin-tone locus check
        val cb = 128f - 0.168736f * r - 0.331264f * g + 0.5f * b
        val cr = 128f + 0.5f * r - 0.418688f * g - 0.081312f * b
        return r > 60 && g > 40 && b > 20 && r > g && r > b &&
            cb in 77f..127f && cr in 133f..173f
    }

    private fun applySCurve(x: Float, amount: Float): Float {
        val centered = x - 0.5f
        val s = (0.5f + centered * (1f + amount * 0.75f))
        // Cubic blend toward smooth S-curve
        val cubic = x * x * (3f - 2f * x)
        val blended = s * (1f - amount * 0.45f) + cubic * (amount * 0.45f)
        return blended.coerceIn(0f, 1f)
    }

    private fun softClip(v: Float): Float {
        return if (v <= 0.85f) {
            v.coerceAtLeast(0f)
        } else {
            val excess = v - 0.85f
            (0.85f + 0.15f * (1f - kotlin.math.exp(-excess * 4.5f))).coerceIn(0f, 1f)
        }
    }

    private fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
        val t = ((x - edge0) / (edge1 - edge0).coerceAtLeast(0.0001f)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    private fun deterministicNoise(x: Int, y: Int): Float {
        var n = x * 374761393 + y * 668265263
        n = (n xor (n ushr 13)) * 1274126177
        n = n xor (n ushr 16)
        return ((n and 0xFFFF) / 32767.5f) - 1f
    }

    private fun identityMatrix(): FloatArray = floatArrayOf(
        1f, 0f, 0f, 0f, 0f,
        0f, 1f, 0f, 0f, 0f,
        0f, 0f, 1f, 0f, 0f,
        0f, 0f, 0f, 1f, 0f
    )
}

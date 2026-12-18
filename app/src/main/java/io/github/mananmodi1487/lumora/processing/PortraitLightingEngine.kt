package io.github.mananmodi1487.lumora.processing

import android.graphics.Bitmap
import android.graphics.Color
import io.github.mananmodi1487.lumora.domain.model.PortraitCropRatio
import io.github.mananmodi1487.lumora.domain.model.PortraitEditParams
import io.github.mananmodi1487.lumora.domain.model.PortraitLightingPreset
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Deterministic, subject-aware Portrait Lighting & variable-aperture depth-of-field renderer.
 * Operates strictly on real subject segmentation masks (never fakes cutouts with circles).
 * Preserves realistic skin tones, eye detail, hair edges, and clothing texture.
 */
object PortraitLightingEngine {

    /**
     * Renders a portrait bitmap using [params] and the refined [mask].
     * When [mask] is null (no subject detected / segmentation unavailable), applies only honest
     * global colour/lighting tone without pretending to separate subject and background.
     */
    fun renderPortrait(
        source: Bitmap,
        mask: SubjectMask?,
        params: PortraitEditParams,
        applyCrop: Boolean = true
    ): Bitmap {
        val cropped = if (applyCrop && params.cropRatio != PortraitCropRatio.ORIGINAL) {
            cropToRatio(source, params.cropRatio)
        } else {
            source
        }
        val w = cropped.width
        val h = cropped.height
        val pixels = IntArray(w * h)
        cropped.getPixels(pixels, 0, w, 0, 0, w, h)

        val alphaMask = if (mask != null && mask.width > 0 && mask.height > 0) {
            val baseMask = if (applyCrop && params.cropRatio != PortraitCropRatio.ORIGINAL) {
                cropMaskToRatio(mask, source.width, source.height, params.cropRatio)
            } else {
                mask
            }
            MaskRefinement.upsampleBilinear(baseMask, w, h)
        } else {
            null
        }

        val rendered = renderPixels(pixels, w, h, alphaMask, params)
        val outBmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        outBmp.setPixels(rendered, 0, w, 0, 0, w, h)
        if (cropped !== source && !cropped.isRecycled) cropped.recycle()
        return outBmp
    }

    /**
     * Pure pixel-array entry point (directly unit-testable on JVM without Bitmap overhead).
     */
    fun renderPixels(
        srcPixels: IntArray,
        w: Int,
        h: Int,
        alphaMask: FloatArray?,
        params: PortraitEditParams
    ): IntArray {
        val n = w * h
        val preset = params.preset
        val intensity = params.effectIntensity.coerceIn(0f, 1f)
        if (intensity <= 0.005f && params.effectiveBlurStrength <= 0.005f) {
            return srcPixels.copyOf()
        }

        // 1. Background blur pass (weighted strictly against subject mask so hair & face stay razor sharp)
        val blurStrength = params.effectiveBlurStrength
        val blurredBg = if (alphaMask != null && blurStrength > 0.02f) {
            val radius = (1 + (blurStrength * min(w, h) * 0.018f).roundToInt()).coerceIn(1, 18)
            separableBackgroundBlur(srcPixels, alphaMask, w, h, radius)
        } else {
            null
        }

        // 2. Soft highlight bloom layer for Soft Glow / Studio / Warm presets
        val glowStrength = preset.defaultSoftGlow * intensity
        val glowLayer = if (glowStrength > 0.02f) {
            separableGlow(srcPixels, w, h, radius = (max(w, h) / 140).coerceIn(2, 6))
        } else {
            null
        }

        val out = IntArray(n)
        val subjEvMult = 2f.pow(params.subjectBrightness * intensity * 1.15f)
        val bgEvMult = 2f.pow(params.backgroundExposure * intensity * 1.55f)
        val tempShift = params.temperature * intensity
        val contrast = 1f + preset.defaultContrast * intensity * 0.85f
        val hiAdj = params.highlightBalance * intensity
        val shAdj = params.shadowBalance * intensity
        val satMult = (1f + preset.defaultSaturation * intensity).coerceAtLeast(0f)
        val bgDesat = (preset.backgroundDesaturation * intensity).coerceIn(0f, 1f)
        val rimStrength = (preset.defaultRimLight * intensity).coerceIn(0f, 1f)
        val dirFalloff = preset.defaultDirectionalFalloff * intensity
        val grainStrength = (preset.defaultGrain * intensity).coerceIn(0f, 0.35f)
        val studioBgArgb = preset.studioBackgroundColor?.toInt()
        val studioBgR = if (studioBgArgb != null) Color.red(studioBgArgb) / 255f else 0f
        val studioBgG = if (studioBgArgb != null) Color.green(studioBgArgb) / 255f else 0f
        val studioBgB = if (studioBgArgb != null) Color.blue(studioBgArgb) / 255f else 0f

        for (y in 0 until h) {
            val row = y * w
            val ny = if (h > 1) y.toFloat() / (h - 1) else 0.5f
            for (x in 0 until w) {
                val idx = row + x
                val fg = alphaMask?.get(idx) ?: 1f
                val bg = 1f - fg
                val nx = if (w > 1) x.toFloat() / (w - 1) else 0.5f

                // Source subject RGB & blurred background RGB
                val sArgb = srcPixels[idx]
                var sr = ((sArgb shr 16) and 0xFF) / 255f
                var sg = ((sArgb shr 8) and 0xFF) / 255f
                var sb = (sArgb and 0xFF) / 255f

                // Subtle directional window/contour falloff across subject frame
                val dirMult = if (abs(dirFalloff) > 0.01f) {
                    val side = if (dirFalloff > 0f) nx else (1f - nx)
                    (1f + (side - 0.5f) * abs(dirFalloff) * 0.58f).coerceIn(0.62f, 1.32f)
                } else 1f

                // Subject illumination + warmth
                sr = (sr * subjEvMult * dirMult * (1f + tempShift * 0.16f)).coerceIn(0f, 1.35f)
                sg = (sg * subjEvMult * dirMult * (1f + tempShift * 0.03f)).coerceIn(0f, 1.35f)
                sb = (sb * subjEvMult * dirMult * (1f - tempShift * 0.16f)).coerceIn(0f, 1.35f)

                // Soft highlight diffusion (Soft Glow / Studio / Pastel)
                if (glowLayer != null && glowStrength > 0.01f) {
                    val gArgb = glowLayer[idx]
                    val gr = ((gArgb shr 16) and 0xFF) / 255f
                    val gg = ((gArgb shr 8) and 0xFF) / 255f
                    val gb = (gArgb and 0xFF) / 255f
                    val gluma = 0.2126f * gr + 0.7152f * gg + 0.0722f * gb
                    val bloomAmt = glowStrength * ((gluma - 0.42f).coerceAtLeast(0f)) * 0.65f
                    sr += gr * bloomAmt
                    sg += gg * bloomAmt
                    sb += gb * bloomAmt
                }

                // Real mask-gradient rim illumination along subject edges (Dramatic Rim / Contour / Studio)
                if (alphaMask != null && rimStrength > 0.02f && x in 1 until w - 1 && y in 1 until h - 1) {
                    val gx = alphaMask[idx + 1] - alphaMask[idx - 1]
                    val gy = alphaMask[idx + w] - alphaMask[idx - w]
                    val edgeMag = sqrt(gx * gx + gy * gy).coerceIn(0f, 1f)
                    if (edgeMag > 0.08f && fg > 0.15f) {
                        val rimBoost = edgeMag * rimStrength * fg * 0.52f
                        sr += rimBoost * (1f + tempShift * 0.12f)
                        sg += rimBoost
                        sb += rimBoost * (1f - tempShift * 0.10f)
                    }
                }

                // Tone balance (highlights & shadows + contrast curve)
                val sLuma = 0.2126f * sr + 0.7152f * sg + 0.0722f * sb
                val hiWeight = ((sLuma - 0.52f) / 0.48f).coerceIn(0f, 1f)
                val shWeight = ((0.48f - sLuma) / 0.48f).coerceIn(0f, 1f)
                val toneGain = 1f + hiAdj * hiWeight * 0.55f + shAdj * shWeight * 0.65f
                sr = applyContrast(sr * toneGain, contrast)
                sg = applyContrast(sg * toneGain, contrast)
                sb = applyContrast(sb * toneGain, contrast)

                // Saturation / monochrome
                val subjLumaPost = 0.2126f * sr + 0.7152f * sg + 0.0722f * sb
                if (preset.isMonochrome) {
                    val mono = (subjLumaPost * (1f - intensity) + subjLumaPost).coerceIn(0f, 1f)
                    sr = sr + (mono - sr) * intensity
                    sg = sg + (mono - sg) * intensity
                    sb = sb + (mono - sb) * intensity
                } else {
                    sr = (subjLumaPost + (sr - subjLumaPost) * satMult).coerceIn(0f, 1f)
                    sg = (subjLumaPost + (sg - subjLumaPost) * satMult).coerceIn(0f, 1f)
                    sb = (subjLumaPost + (sb - subjLumaPost) * satMult).coerceIn(0f, 1f)
                }

                // Background layer
                val bArgb = blurredBg?.get(idx) ?: sArgb
                var br = ((bArgb shr 16) and 0xFF) / 255f
                var bgC = ((bArgb shr 8) and 0xFF) / 255f
                var bb = (bArgb and 0xFF) / 255f

                if (studioBgArgb != null && alphaMask != null) {
                    // Studio Stage / Stage Mono / High-Key Mono target backdrop replacement
                    val blend = (intensity * (1f - fg * 0.05f)).coerceIn(0f, 1f)
                    // Subtle radial vignette around center subject for natural Stage spotlight feel
                    val dx = nx - 0.5f
                    val dy = ny - 0.44f
                    val dist = sqrt(dx * dx + dy * dy).coerceIn(0f, 1f)
                    val falloff = if (params.backgroundExposure < 0f) {
                        (1f - dist * 0.55f).coerceIn(0.45f, 1f)
                    } else 1f
                    br = br * (1f - blend) + (studioBgR * falloff) * blend
                    bgC = bgC * (1f - blend) + (studioBgG * falloff) * blend
                    bb = bb * (1f - blend) + (studioBgB * falloff) * blend
                } else {
                    val bMult = bgEvMult.coerceIn(0.08f, 2.2f)
                    br = (br * bMult * (1f + tempShift * 0.10f)).coerceIn(0f, 1f)
                    bgC = (bgC * bMult).coerceIn(0f, 1f)
                    bb = (bb * bMult * (1f - tempShift * 0.10f)).coerceIn(0f, 1f)
                    if (bgDesat > 0.01f) {
                        val bLuma = 0.2126f * br + 0.7152f * bgC + 0.0722f * bb
                        br += (bLuma - br) * bgDesat
                        bgC += (bLuma - bgC) * bgDesat
                        bb += (bLuma - bb) * bgDesat
                    }
                    // Gentle natural vignette when background exposure is darkened
                    if (params.backgroundExposure < -0.15f) {
                        val dx = nx - 0.5f
                        val dy = ny - 0.46f
                        val vig = (1f - (dx * dx + dy * dy) * 0.55f * intensity).coerceIn(0.65f, 1f)
                        br *= vig
                        bgC *= vig
                        bb *= vig
                    }
                }

                // Alpha composite subject over background
                var r = sr * fg + br * bg
                var g = sg * fg + bgC * bg
                var b = sb * fg + bb * bg

                // Deterministic fine film grain (Classic Film / Noir / Stage Mono)
                if (grainStrength > 0.005f) {
                    val hash = (((x * 374761393) xor (y * 668265263)) * 1274126177)
                    val noise = ((hash and 0xFF) / 127.5f - 1f) * grainStrength * 0.14f
                    r = (r + noise).coerceIn(0f, 1f)
                    g = (g + noise).coerceIn(0f, 1f)
                    b = (b + noise).coerceIn(0f, 1f)
                }

                val ri = (r.coerceIn(0f, 1f) * 255f + 0.5f).toInt()
                val gi = (g.coerceIn(0f, 1f) * 255f + 0.5f).toInt()
                val bi = (b.coerceIn(0f, 1f) * 255f + 0.5f).toInt()
                out[idx] = (0xFF shl 24) or (ri shl 16) or (gi shl 8) or bi
            }
        }
        return out
    }

    private fun applyContrast(value: Float, contrast: Float): Float {
        val c = value.coerceIn(0f, 1f)
        return ((c - 0.5f) * contrast + 0.5f).coerceIn(0f, 1f)
    }

    /**
     * Separable two-pass background-aware blur that avoids bleeding subject foreground colours
     * outward into the background (eliminates bright halo ring around dark hair/edges).
     */
    private fun separableBackgroundBlur(
        src: IntArray,
        alphaMask: FloatArray,
        w: Int,
        h: Int,
        radius: Int
    ): IntArray {
        val tempR = FloatArray(w * h)
        val tempG = FloatArray(w * h)
        val tempB = FloatArray(w * h)
        val out = IntArray(w * h)
        val stride = if (radius > 8) 2 else 1

        // Horizontal pass weighting strictly toward background pixels
        for (y in 0 until h) {
            val row = y * w
            for (x in 0 until w) {
                var sr = 0f
                var sg = 0f
                var sb = 0f
                var sw = 0f
                var ix = (x - radius).coerceAtLeast(0)
                val xEnd = (x + radius).coerceAtMost(w - 1)
                while (ix <= xEnd) {
                    val idx = row + ix
                    val bgWeight = (1.05f - alphaMask[idx]).coerceAtLeast(0.02f)
                    val p = src[idx]
                    sr += ((p shr 16) and 0xFF) * bgWeight
                    sg += ((p shr 8) and 0xFF) * bgWeight
                    sb += (p and 0xFF) * bgWeight
                    sw += bgWeight
                    ix += stride
                }
                val inv = 1f / sw.coerceAtLeast(0.001f)
                tempR[row + x] = sr * inv
                tempG[row + x] = sg * inv
                tempB[row + x] = sb * inv
            }
        }

        // Vertical pass
        for (y in 0 until h) {
            val yStart = (y - radius).coerceAtLeast(0)
            val yEnd = (y + radius).coerceAtMost(h - 1)
            for (x in 0 until w) {
                var sr = 0f
                var sg = 0f
                var sb = 0f
                var sw = 0f
                var iy = yStart
                while (iy <= yEnd) {
                    val idx = iy * w + x
                    val bgWeight = (1.05f - alphaMask[idx]).coerceAtLeast(0.02f)
                    sr += tempR[idx] * bgWeight
                    sg += tempG[idx] * bgWeight
                    sb += tempB[idx] * bgWeight
                    sw += bgWeight
                    iy += stride
                }
                val inv = 1f / sw.coerceAtLeast(0.001f)
                val ri = (sr * inv).roundToInt().coerceIn(0, 255)
                val gi = (sg * inv).roundToInt().coerceIn(0, 255)
                val bi = (sb * inv).roundToInt().coerceIn(0, 255)
                out[y * w + x] = (0xFF shl 24) or (ri shl 16) or (gi shl 8) or bi
            }
        }
        return out
    }

    private fun separableGlow(src: IntArray, w: Int, h: Int, radius: Int): IntArray {
        val temp = IntArray(w * h)
        val out = IntArray(w * h)
        for (y in 0 until h) {
            val row = y * w
            for (x in 0 until w) {
                var sr = 0
                var sg = 0
                var sb = 0
                var count = 0
                val x0 = (x - radius).coerceAtLeast(0)
                val x1 = (x + radius).coerceAtMost(w - 1)
                for (ix in x0..x1) {
                    val p = src[row + ix]
                    sr += (p shr 16) and 0xFF
                    sg += (p shr 8) and 0xFF
                    sb += p and 0xFF
                    count++
                }
                temp[row + x] = (0xFF shl 24) or ((sr / count) shl 16) or ((sg / count) shl 8) or (sb / count)
            }
        }
        for (y in 0 until h) {
            val y0 = (y - radius).coerceAtLeast(0)
            val y1 = (y + radius).coerceAtMost(h - 1)
            for (x in 0 until w) {
                var sr = 0
                var sg = 0
                var sb = 0
                var count = 0
                for (iy in y0..y1) {
                    val p = temp[iy * w + x]
                    sr += (p shr 16) and 0xFF
                    sg += (p shr 8) and 0xFF
                    sb += p and 0xFF
                    count++
                }
                out[y * w + x] = (0xFF shl 24) or ((sr / count) shl 16) or ((sg / count) shl 8) or (sb / count)
            }
        }
        return out
    }

    private fun cropToRatio(source: Bitmap, ratio: PortraitCropRatio): Bitmap {
        val target = ratio.widthOverHeight ?: return source
        val sw = source.width
        val sh = source.height
        val cur = sw.toFloat() / sh.coerceAtLeast(1)
        return if (cur > target) {
            val cw = (sh * target).roundToInt().coerceIn(1, sw)
            Bitmap.createBitmap(source, (sw - cw) / 2, 0, cw, sh)
        } else {
            val ch = (sw / target).roundToInt().coerceIn(1, sh)
            Bitmap.createBitmap(source, 0, (sh - ch) / 2, sw, ch)
        }
    }

    private fun cropMaskToRatio(
        mask: SubjectMask,
        srcW: Int,
        srcH: Int,
        ratio: PortraitCropRatio
    ): SubjectMask {
        val target = ratio.widthOverHeight ?: return mask
        val mw = mask.width
        val mh = mask.height
        val cur = srcW.toFloat() / srcH.coerceAtLeast(1)
        val (x0, y0, cw, ch) = if (cur > target) {
            val newW = (mh * target * (srcH.toFloat() / srcW.coerceAtLeast(1)) * (mw.toFloat() / mh.coerceAtLeast(1)))
                .roundToInt().coerceIn(1, mw)
            val cw = (mh * target).roundToInt().coerceIn(1, mw)
            val chosen = if (abs(cur - 1f) < 0.01f) newW else cw
            listOf((mw - chosen) / 2, 0, chosen, mh)
        } else {
            val ch = (mw / target).roundToInt().coerceIn(1, mh)
            listOf(0, (mh - ch) / 2, mw, ch)
        }
        val out = FloatArray(cw * ch)
        var fg = 0f
        for (y in 0 until ch) {
            for (x in 0 until cw) {
                val v = mask.alpha[(y0 + y) * mw + (x0 + x)]
                out[y * cw + x] = v
                if (v > 0.5f) fg += 1f
            }
        }
        return SubjectMask(cw, ch, out, mask.inferenceMs, fg / (cw * ch).coerceAtLeast(1))
    }
}

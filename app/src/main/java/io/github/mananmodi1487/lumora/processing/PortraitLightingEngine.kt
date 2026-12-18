package io.github.mananmodi1487.lumora.processing

import android.graphics.Bitmap
import android.graphics.Color
import io.github.mananmodi1487.lumora.domain.model.PortraitCropRatio
import io.github.mananmodi1487.lumora.domain.model.PortraitEditParams
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Deterministic, subject-aware Portrait Lighting & variable-aperture depth-of-field renderer.
 * - Uses edge-aware joint-bilateral guided upsampling against real source image gradients
 *   so hair, glasses, and shoulders stay crisp.
 * - Uses fast downsampled two-pass weighted optical bokeh blur scaled proportionally to image
 *   resolution so 12 MP portraits look creamy and DSLR-like without slow full-res blur loops.
 * - Gracefully attenuates/disables blur when segmentation confidence is weak.
 * - Provides an ultra-lightweight translucent overlay renderer for zero-readback live preview.
 */
object PortraitLightingEngine {

    /**
     * Renders a full-resolution portrait bitmap using [params] and guided refinement of [mask].
     * When [mask] is null or low confidence, attenuates/disables background blur honestly
     * without producing ugly cutout halos.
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

        val alphaMask: FloatArray?
        val confidenceScale: Float
        if (mask != null && mask.width > 0 && mask.height > 0 && mask.hasSubject) {
            val baseMask = if (applyCrop && params.cropRatio != PortraitCropRatio.ORIGINAL) {
                cropMaskToRatio(mask, source.width, source.height, params.cropRatio)
            } else {
                mask
            }
            alphaMask = MaskRefinement.guidedUpsample(baseMask, pixels, w, h)
            confidenceScale = baseMask.confidenceBlurScale
        } else {
            alphaMask = null
            confidenceScale = 0f
        }

        val rendered = renderPixels(pixels, w, h, alphaMask, params, confidenceScale)
        val outBmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        outBmp.setPixels(rendered, 0, w, 0, 0, w, h)
        if (cropped !== source && !cropped.isRecycled) cropped.recycle()
        return outBmp
    }

    /**
     * Reusable double-buffered container for live Portrait preview overlays.
     * Alternates between two compact mask-sized Bitmaps so Compose never reads a
     * Bitmap while the background worker writes the next inference update.
     */
    class LiveOverlayBuffer {
        private var pixelScratch: IntArray = IntArray(0)
        private var slotA: Bitmap? = null
        private var slotB: Bitmap? = null
        private var useSlotA: Boolean = true

        @Synchronized
        fun acquireAndFill(width: Int, height: Int, writer: (IntArray) -> Unit): Bitmap {
            val needed = width * height
            if (pixelScratch.size != needed) {
                pixelScratch = IntArray(needed)
            }
            writer(pixelScratch)

            val candidate = if (useSlotA) slotA else slotB
            val target = if (candidate != null && !candidate.isRecycled &&
                candidate.width == width && candidate.height == height
            ) {
                candidate
            } else {
                Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { created ->
                    if (useSlotA) slotA = created else slotB = created
                }
            }
            target.setPixels(pixelScratch, 0, width, 0, 0, width, height)
            useSlotA = !useSlotA
            return target
        }

        /**
         * Drops references safely when leaving Portrait mode without recycling a Bitmap
         * that Compose's RenderThread may still be reading on the current frame.
         */
        @Synchronized
        fun detach() {
            slotA = null
            slotB = null
            pixelScratch = IntArray(0)
            useSlotA = true
        }

        @Synchronized
        fun release() {
            runCatching { slotA?.takeIf { !it.isRecycled }?.recycle() }
            runCatching { slotB?.takeIf { !it.isRecycled }?.recycle() }
            slotA = null
            slotB = null
            pixelScratch = IntArray(0)
        }
    }

    /**
     * Ultra-lightweight translucent overlay bitmap generated purely from the raw-size [mask]
     * for live Portrait Studio viewfinder preview. Zero `PreviewView.bitmap` readback, zero
     * full-frame blur on CPU — keeps camera preview locked to smooth hardware SurfaceView FPS!
     */
    fun renderLivePreviewOverlay(
        mask: SubjectMask,
        params: PortraitEditParams,
        buffer: LiveOverlayBuffer? = null
    ): Bitmap? {
        if (!mask.hasSubject || mask.width < 8 || mask.height < 8) return null
        val mw = mask.width
        val mh = mask.height
        val intensity = params.effectIntensity.coerceIn(0f, 1f)
        val preset = params.preset
        val blurHint = (params.effectiveBlurStrength * mask.confidenceBlurScale * 0.28f).coerceIn(0f, 0.34f)
        val studioBg = preset.studioBackgroundColor?.toInt()
        val hasStudioBackdrop = studioBg != null
        val bgBaseR = if (studioBg != null) Color.red(studioBg) else 10
        val bgBaseG = if (studioBg != null) Color.green(studioBg) else 12
        val bgBaseB = if (studioBg != null) Color.blue(studioBg) else 16
        val rimStrength = (preset.defaultRimLight * intensity * 0.38f).coerceIn(0f, 0.45f)
        val darkenBg = (-params.backgroundExposure * intensity * 0.48f).coerceIn(0f, 0.62f)
        val bgAlphaMax = if (hasStudioBackdrop) {
            (0.66f * intensity).coerceIn(0.15f, 0.72f)
        } else {
            (blurHint + darkenBg).coerceIn(0f, 0.62f)
        }

        if (bgAlphaMax < 0.02f && rimStrength < 0.02f) return null

        val fillOverlay: (IntArray) -> Unit = { pixels ->
            for (y in 0 until mh) {
                val row = y * mw
                val ny = if (mh > 1) y.toFloat() / (mh - 1) else 0.5f
                for (x in 0 until mw) {
                    val idx = row + x
                    val fg = mask.alpha[idx]
                    val bg = 1f - fg
                    var outR = bgBaseR.toFloat()
                    var outG = bgBaseG.toFloat()
                    var outB = bgBaseB.toFloat()
                    var outA = bg * bgAlphaMax

                    // Subtle radial studio depth vignette
                    if (bg > 0.08f) {
                        val dx = (if (mw > 1) x.toFloat() / (mw - 1) else 0.5f) - 0.5f
                        val dy = ny - 0.45f
                        val vig = (0.78f + sqrt(dx * dx + dy * dy) * 0.44f).coerceIn(0.75f, 1.15f)
                        outA = (outA * vig).coerceIn(0f, 0.78f)
                    }

                    // Subtle contour rim highlight along live subject edge
                    if (rimStrength > 0.02f && x in 1 until mw - 1 && y in 1 until mh - 1) {
                        val gx = mask.alpha[idx + 1] - mask.alpha[idx - 1]
                        val gy = mask.alpha[idx + mw] - mask.alpha[idx - mw]
                        val edge = sqrt(gx * gx + gy * gy).coerceIn(0f, 1f)
                        if (edge > 0.14f && fg > 0.22f) {
                            val boost = edge * rimStrength * fg
                            outR = 250f
                            outG = 248f
                            outB = 244f
                            outA = max(outA, boost).coerceIn(0f, 0.55f)
                        }
                    }

                    val ai = (outA * 255f + 0.5f).toInt().coerceIn(0, 255)
                    val ri = outR.toInt().coerceIn(0, 255)
                    val gi = outG.toInt().coerceIn(0, 255)
                    val bi = outB.toInt().coerceIn(0, 255)
                    pixels[idx] = (ai shl 24) or (ri shl 16) or (gi shl 8) or bi
                }
            }
        }

        return if (buffer != null) {
            buffer.acquireAndFill(mw, mh, fillOverlay)
        } else {
            val pixels = IntArray(mw * mh)
            fillOverlay(pixels)
            val bmp = Bitmap.createBitmap(mw, mh, Bitmap.Config.ARGB_8888)
            bmp.setPixels(pixels, 0, mw, 0, 0, mw, mh)
            bmp
        }
    }

    /**
     * Pure pixel-array entry point (directly unit-testable on JVM without Bitmap overhead).
     */
    fun renderPixels(
        srcPixels: IntArray,
        w: Int,
        h: Int,
        alphaMask: FloatArray?,
        params: PortraitEditParams,
        confidenceScale: Float = 1f
    ): IntArray {
        val n = w * h
        val preset = params.preset
        val intensity = params.effectIntensity.coerceIn(0f, 1f)
        val effectiveBlur = (params.effectiveBlurStrength * confidenceScale.coerceIn(0f, 1f)).coerceIn(0f, 1f)
        if (intensity <= 0.005f && effectiveBlur <= 0.005f) {
            return srcPixels.copyOf()
        }

        // 1. Resolution-scaled downsampled optical background blur (creamy bokeh, zero halo bleed)
        val blurredBg = if (alphaMask != null && effectiveBlur > 0.02f) {
            downsampledBokehBlur(srcPixels, alphaMask, w, h, effectiveBlur)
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
        val rimStrength = (preset.defaultRimLight * intensity * confidenceScale).coerceIn(0f, 1f)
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

                val sArgb = srcPixels[idx]
                var sr = ((sArgb shr 16) and 0xFF) / 255f
                var sg = ((sArgb shr 8) and 0xFF) / 255f
                var sb = (sArgb and 0xFF) / 255f

                val dirMult = if (abs(dirFalloff) > 0.01f) {
                    val side = if (dirFalloff > 0f) nx else (1f - nx)
                    (1f + (side - 0.5f) * abs(dirFalloff) * 0.58f).coerceIn(0.62f, 1.32f)
                } else 1f

                sr = (sr * subjEvMult * dirMult * (1f + tempShift * 0.16f)).coerceIn(0f, 1.35f)
                sg = (sg * subjEvMult * dirMult * (1f + tempShift * 0.03f)).coerceIn(0f, 1.35f)
                sb = (sb * subjEvMult * dirMult * (1f - tempShift * 0.16f)).coerceIn(0f, 1.35f)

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

                val sLuma = 0.2126f * sr + 0.7152f * sg + 0.0722f * sb
                val hiWeight = ((sLuma - 0.52f) / 0.48f).coerceIn(0f, 1f)
                val shWeight = ((0.48f - sLuma) / 0.48f).coerceIn(0f, 1f)
                val toneGain = 1f + hiAdj * hiWeight * 0.55f + shAdj * shWeight * 0.65f
                sr = applyContrast(sr * toneGain, contrast)
                sg = applyContrast(sg * toneGain, contrast)
                sb = applyContrast(sb * toneGain, contrast)

                val subjLumaPost = 0.2126f * sr + 0.7152f * sg + 0.0722f * sb
                if (preset.isMonochrome) {
                    sr = sr + (subjLumaPost - sr) * intensity
                    sg = sg + (subjLumaPost - sg) * intensity
                    sb = sb + (subjLumaPost - sb) * intensity
                } else {
                    sr = (subjLumaPost + (sr - subjLumaPost) * satMult).coerceIn(0f, 1f)
                    sg = (subjLumaPost + (sg - subjLumaPost) * satMult).coerceIn(0f, 1f)
                    sb = (subjLumaPost + (sb - subjLumaPost) * satMult).coerceIn(0f, 1f)
                }

                val bArgb = blurredBg?.get(idx) ?: sArgb
                var br = ((bArgb shr 16) and 0xFF) / 255f
                var bgC = ((bArgb shr 8) and 0xFF) / 255f
                var bb = (bArgb and 0xFF) / 255f

                if (studioBgArgb != null && alphaMask != null && confidenceScale > 0.2f) {
                    val blend = (intensity * confidenceScale * (1f - fg * 0.05f)).coerceIn(0f, 1f)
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
                    if (params.backgroundExposure < -0.15f) {
                        val dx = nx - 0.5f
                        val dy = ny - 0.46f
                        val vig = (1f - (dx * dx + dy * dy) * 0.55f * intensity).coerceIn(0.65f, 1f)
                        br *= vig
                        bgC *= vig
                        bb *= vig
                    }
                }

                // Natural optical depth falloff around foreground transition band
                var r = sr * fg + br * bg
                var g = sg * fg + bgC * bg
                var b = sb * fg + bb * bg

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
     * Fast resolution-independent optical bokeh blur:
     * 1. Downsamples background-weighted RGB into a ~480px working buffer (keeps 12 MP stills
     *    creamy AND dramatically faster than a huge full-res radius loop).
     * 2. Runs 2 separable background-weighted Gaussian/tent passes so highlights bloom smoothly
     *    and subject foreground colors never bleed outward as a halo.
     * 3. Bilinearly upsamples the bokeh buffer back to full resolution.
     */
    private fun downsampledBokehBlur(
        src: IntArray,
        alphaMask: FloatArray,
        w: Int,
        h: Int,
        blurStrength: Float
    ): IntArray {
        val maxWorkDim = 480
        val maxDim = max(w, h)
        val scale = if (maxDim > maxWorkDim) maxWorkDim.toFloat() / maxDim else 1f
        val dw = (w * scale).roundToInt().coerceIn(8, w)
        val dh = (h * scale).roundToInt().coerceIn(8, h)

        val dR = FloatArray(dw * dh)
        val dG = FloatArray(dw * dh)
        val dB = FloatArray(dw * dh)
        val dW = FloatArray(dw * dh)

        // Box-downsample premultiplied by background weight
        val xRatio = w.toFloat() / dw
        val yRatio = h.toFloat() / dh
        for (dy in 0 until dh) {
            val y0 = (dy * yRatio).toInt().coerceIn(0, h - 1)
            val y1 = min(h, ((dy + 1) * yRatio).roundToInt().coerceAtLeast(y0 + 1))
            val dRow = dy * dw
            for (dx in 0 until dw) {
                val x0 = (dx * xRatio).toInt().coerceIn(0, w - 1)
                val x1 = min(w, ((dx + 1) * xRatio).roundToInt().coerceAtLeast(x0 + 1))
                var sr = 0f
                var sg = 0f
                var sb = 0f
                var sw = 0f
                var fallbackR = 0f
                var fallbackG = 0f
                var fallbackB = 0f
                var cnt = 0
                for (sy in y0 until y1) {
                    val sRow = sy * w
                    for (sx in x0 until x1) {
                        val idx = sRow + sx
                        val p = src[idx]
                        val r = ((p shr 16) and 0xFF).toFloat()
                        val g = ((p shr 8) and 0xFF).toFloat()
                        val b = (p and 0xFF).toFloat()
                        val bgW = (1.0f - alphaMask[idx]).coerceIn(0f, 1f)
                        val weighted = bgW * bgW + 0.008f
                        sr += r * weighted
                        sg += g * weighted
                        sb += b * weighted
                        sw += weighted
                        fallbackR += r
                        fallbackG += g
                        fallbackB += b
                        cnt++
                    }
                }
                val dIdx = dRow + dx
                if (sw > 0.001f) {
                    val inv = 1f / sw
                    dR[dIdx] = sr * inv
                    dG[dIdx] = sg * inv
                    dB[dIdx] = sb * inv
                    dW[dIdx] = (sw / cnt.coerceAtLeast(1)).coerceIn(0.01f, 1f)
                } else {
                    val inv = 1f / cnt.coerceAtLeast(1)
                    dR[dIdx] = fallbackR * inv
                    dG[dIdx] = fallbackG * inv
                    dB[dIdx] = fallbackB * inv
                    dW[dIdx] = 0.01f
                }
            }
        }

        // Radius scales naturally with working resolution & aperture strength (~equivalent to f/1.4-f/8)
        val radius = (1 + (blurStrength * min(dw, dh) * 0.048f).roundToInt()).coerceIn(1, 22)
        repeat(2) {
            weightedSeparablePass(dR, dG, dB, dW, dw, dh, radius)
        }

        if (dw == w && dh == h) {
            val out = IntArray(w * h)
            for (i in out.indices) {
                out[i] = (0xFF shl 24) or
                    (dR[i].roundToInt().coerceIn(0, 255) shl 16) or
                    (dG[i].roundToInt().coerceIn(0, 255) shl 8) or
                    dB[i].roundToInt().coerceIn(0, 255)
            }
            return out
        }

        // Bilinear upsample back to full target resolution
        val out = IntArray(w * h)
        val sxScale = (dw - 1).toFloat() / (w - 1).coerceAtLeast(1)
        val syScale = (dh - 1).toFloat() / (h - 1).coerceAtLeast(1)
        for (y in 0 until h) {
            val sy = (y * syScale).coerceIn(0f, (dh - 1).toFloat())
            val y0 = sy.toInt()
            val y1 = min(dh - 1, y0 + 1)
            val wy = sy - y0
            val r0 = y0 * dw
            val r1 = y1 * dw
            val outRow = y * w
            for (x in 0 until w) {
                val sx = (x * sxScale).coerceIn(0f, (dw - 1).toFloat())
                val x0 = sx.toInt()
                val x1 = min(dw - 1, x0 + 1)
                val wx = sx - x0

                val i00 = r0 + x0
                val i10 = r0 + x1
                val i01 = r1 + x0
                val i11 = r1 + x1

                val r = bilerp(dR[i00], dR[i10], dR[i01], dR[i11], wx, wy).roundToInt().coerceIn(0, 255)
                val g = bilerp(dG[i00], dG[i10], dG[i01], dG[i11], wx, wy).roundToInt().coerceIn(0, 255)
                val b = bilerp(dB[i00], dB[i10], dB[i01], dB[i11], wx, wy).roundToInt().coerceIn(0, 255)
                out[outRow + x] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            }
        }
        return out
    }

    private fun weightedSeparablePass(
        cR: FloatArray,
        cG: FloatArray,
        cB: FloatArray,
        cW: FloatArray,
        w: Int,
        h: Int,
        radius: Int
    ) {
        val tR = FloatArray(w * h)
        val tG = FloatArray(w * h)
        val tB = FloatArray(w * h)
        val stride = if (radius > 10) 2 else 1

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
                    val kw = (radius + 1 - abs(ix - x)).toFloat() * cW[idx]
                    sr += cR[idx] * kw
                    sg += cG[idx] * kw
                    sb += cB[idx] * kw
                    sw += kw
                    ix += stride
                }
                val inv = 1f / sw.coerceAtLeast(0.0001f)
                tR[row + x] = sr * inv
                tG[row + x] = sg * inv
                tB[row + x] = sb * inv
            }
        }

        for (y in 0 until h) {
            val yStart = (y - radius).coerceAtLeast(0)
            val yEnd = (y + radius).coerceAtMost(h - 1)
            val row = y * w
            for (x in 0 until w) {
                var sr = 0f
                var sg = 0f
                var sb = 0f
                var sw = 0f
                var iy = yStart
                while (iy <= yEnd) {
                    val idx = iy * w + x
                    val kw = (radius + 1 - abs(iy - y)).toFloat() * cW[idx]
                    sr += tR[idx] * kw
                    sg += tG[idx] * kw
                    sb += tB[idx] * kw
                    sw += kw
                    iy += stride
                }
                val inv = 1f / sw.coerceAtLeast(0.0001f)
                cR[row + x] = sr * inv
                cG[row + x] = sg * inv
                cB[row + x] = sb * inv
            }
        }
    }

    private fun bilerp(v00: Float, v10: Float, v01: Float, v11: Float, wx: Float, wy: Float): Float {
        val top = v00 + (v10 - v00) * wx
        val bot = v01 + (v11 - v01) * wx
        return top + (bot - top) * wy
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
        for (y in 0 until ch) {
            for (x in 0 until cw) {
                out[y * cw + x] = mask.alpha[(y0 + y) * mw + (x0 + x)]
            }
        }
        val (cov, conf) = MaskRefinement.computeConfidenceMetrics(out)
        return SubjectMask(cw, ch, out, mask.inferenceMs, cov, conf)
    }
}

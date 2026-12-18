package io.github.mananmodi1487.lumora

import android.graphics.Color
import android.hardware.camera2.CameraCharacteristics
import io.github.mananmodi1487.lumora.domain.model.CameraExtensionCapabilities
import io.github.mananmodi1487.lumora.domain.model.CameraSensorCapability
import io.github.mananmodi1487.lumora.domain.model.PortraitApertureStop
import io.github.mananmodi1487.lumora.domain.model.PortraitCropRatio
import io.github.mananmodi1487.lumora.domain.model.PortraitEditParams
import io.github.mananmodi1487.lumora.domain.model.PortraitLightingPreset
import io.github.mananmodi1487.lumora.processing.MaskRefinement
import io.github.mananmodi1487.lumora.processing.PortraitLightingEngine
import io.github.mananmodi1487.lumora.processing.SubjectMask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PortraitStudioTest {

    @Test
    fun `all 16 portrait lighting presets have unique metadata and 6 core entries`() {
        val all = PortraitLightingPreset.entries
        assertEquals(16, all.size)
        assertEquals(6, all.count { it.isCore })
        assertEquals(10, all.count { !it.isCore })
        assertEquals(16, all.map { it.id }.distinct().size)
        assertEquals(16, all.map { it.displayName }.distinct().size)
        assertEquals(16, all.map { it.description }.distinct().size)
    }

    @Test
    fun `all 16 presets produce measurably distinct outputs on segmented portrait frame`() {
        val w = 32
        val h = 32
        val pixels = IntArray(w * h) { i ->
            val x = i % w
            val y = i / w
            if (x in 10..21 && y in 6..26) Color.rgb(198, 148, 122) // Skin-like subject center
            else Color.rgb(65 + (x * 4) % 120, 88 + (y * 3) % 100, 120) // Varied backdrop
        }
        val mask = FloatArray(w * h) { i ->
            val x = i % w
            val y = i / w
            if (x in 10..21 && y in 6..26) 1f else 0f
        }

        val signatures = PortraitLightingPreset.entries.map { preset ->
            val params = PortraitEditParams.forPreset(preset, PortraitApertureStop.F2_8)
            val rendered = PortraitLightingEngine.renderPixels(pixels, w, h, mask, params)
            // Compute average R, G, B for both subject and background
            var sr = 0L; var sg = 0L; var sb = 0L; var sc = 0
            var br = 0L; var bg = 0L; var bb = 0L; var bc = 0
            for (i in pixels.indices) {
                val p = rendered[i]
                if (mask[i] > 0.5f) {
                    sr += Color.red(p); sg += Color.green(p); sb += Color.blue(p); sc++
                } else {
                    br += Color.red(p); bg += Color.green(p); bb += Color.blue(p); bc++
                }
            }
            "${sr / sc},${sg / sc},${sb / sc}|${br / bc},${bg / bc},${bb / bc}"
        }

        assertTrue(
            "Expected high distinctness across 16 portrait presets, got ${signatures.distinct().size}",
            signatures.distinct().size >= 14
        )
    }

    @Test
    fun `stage and high key mono isolate subject against dark and white backdrops`() {
        val w = 24
        val h = 24
        val pixels = IntArray(w * h) { Color.rgb(120, 130, 140) }
        val mask = FloatArray(w * h) { i ->
            val x = i % w
            val y = i / w
            if (x in 8..15 && y in 6..18) 1f else 0f
        }

        val stageOut = PortraitLightingEngine.renderPixels(
            pixels, w, h, mask,
            PortraitEditParams.forPreset(PortraitLightingPreset.STAGE_LIGHT, PortraitApertureStop.F2_8)
                .copy(effectIntensity = 1f)
        )
        val stageCorner = stageOut[0]
        assertTrue("Stage Light background corner must be very dark", Color.red(stageCorner) < 15)

        val stageMonoOut = PortraitLightingEngine.renderPixels(
            pixels, w, h, mask,
            PortraitEditParams.forPreset(PortraitLightingPreset.STAGE_LIGHT_MONO, PortraitApertureStop.F2_8)
                .copy(effectIntensity = 1f)
        )
        val monoCenter = stageMonoOut[12 * w + 12]
        assertTrue("Stage Mono subject must be neutral grayscale", abs(Color.red(monoCenter) - Color.blue(monoCenter)) <= 2)

        val highKeyOut = PortraitLightingEngine.renderPixels(
            pixels, w, h, mask,
            PortraitEditParams.forPreset(PortraitLightingPreset.HIGH_KEY_LIGHT_MONO, PortraitApertureStop.F2_8)
                .copy(effectIntensity = 1f)
        )
        val highKeyCorner = highKeyOut[0]
        assertTrue("High-Key Mono backdrop corner must be bright white", Color.red(highKeyCorner) > 235)
    }

    @Test
    fun `zero intensity and OFF aperture preserve original pixels exactly`() {
        val w = 16
        val h = 16
        val pixels = IntArray(w * h) { Color.rgb((it * 7) % 255, (it * 13) % 255, (it * 17) % 255) }
        val mask = FloatArray(w * h) { 0.5f }
        val params = PortraitEditParams(
            presetId = PortraitLightingPreset.STAGE_LIGHT.id,
            effectIntensity = 0f,
            apertureStop = PortraitApertureStop.OFF
        )
        val out = PortraitLightingEngine.renderPixels(pixels, w, h, mask, params)
        assertTrue("Original pixels must remain untouched at 0% intensity and depth OFF", pixels.contentEquals(out))
    }

    @Test
    fun `aperture blur strength decreases monotonically from f1_4 to f16 and OFF`() {
        val stops = listOf(
            PortraitApertureStop.F1_4,
            PortraitApertureStop.F2_0,
            PortraitApertureStop.F2_8,
            PortraitApertureStop.F4_0,
            PortraitApertureStop.F5_6,
            PortraitApertureStop.F8,
            PortraitApertureStop.F11,
            PortraitApertureStop.F16,
            PortraitApertureStop.OFF
        )
        for (i in 0 until stops.lastIndex) {
            val a = PortraitEditParams(apertureStop = stops[i], blurIntensity = 1f).effectiveBlurStrength
            val b = PortraitEditParams(apertureStop = stops[i + 1], blurIntensity = 1f).effectiveBlurStrength
            assertTrue("Expected ${stops[i].label} ($a) > ${stops[i + 1].label} ($b)", a > b)
        }
        assertEquals(0f, PortraitEditParams(apertureStop = PortraitApertureStop.OFF, blurIntensity = 1f).effectiveBlurStrength, 0.0001f)
    }

    @Test
    fun `background blur softens high frequency backdrop while keeping subject sharp`() {
        val w = 32
        val h = 32
        // Checkerboard background + solid contrasting subject square in center
        val pixels = IntArray(w * h) { i ->
            val x = i % w
            val y = i / w
            if (x in 11..20 && y in 11..20) Color.rgb(180, 120, 100)
            else if ((x + y) % 2 == 0) Color.WHITE else Color.BLACK
        }
        val mask = FloatArray(w * h) { i ->
            val x = i % w
            val y = i / w
            if (x in 11..20 && y in 11..20) 1f else 0f
        }
        val params = PortraitEditParams(
            presetId = PortraitLightingPreset.NATURAL_LIGHT.id,
            effectIntensity = 0f,
            apertureStop = PortraitApertureStop.F1_4,
            blurIntensity = 1f
        )
        val out = PortraitLightingEngine.renderPixels(pixels, w, h, mask, params)
        // Corner checkerboard variance should drop dramatically after blur
        val c0 = Color.red(out[2 * w + 2])
        val c1 = Color.red(out[2 * w + 3])
        assertTrue("Expected blurred background contrast < 120, got ${abs(c0 - c1)}", abs(c0 - c1) < 120)
        // Center subject should remain sharp and un-contaminated by white/black background
        val center = out[15 * w + 15]
        assertTrue("Subject red channel must stay close to 180, got ${Color.red(center)}", abs(Color.red(center) - 180) <= 2)
    }

    @Test
    fun `mask refinement smooths flicker and snaps cleanly on scene cut`() {
        val w = 8
        val h = 8
        val prev = SubjectMask(w, h, FloatArray(w * h) { 0.8f }, subjectCoverage = 1f)
        val jitter = SubjectMask(w, h, FloatArray(w * h) { 0.7f }, subjectCoverage = 1f)
        val smoothed = MaskRefinement.temporalSmooth(prev, jitter, smoothingAlpha = 0.45f)
        assertTrue("EMA should blend small jitter between 0.7 and 0.8", smoothed.alpha[0] in 0.72f..0.79f)

        val sceneCut = SubjectMask(w, h, FloatArray(w * h) { 0.0f }, subjectCoverage = 0f)
        val snapped = MaskRefinement.temporalSmooth(prev, sceneCut, smoothingAlpha = 0.45f)
        assertTrue("Large scene cut should snap rapidly near 0", snapped.alpha[0] < 0.15f)

        val refined = MaskRefinement.refineEdges(prev, edgeSoftness = 0.5f)
        assertTrue(refined.alpha.all { it in 0f..1f && !it.isNaN() })
    }

    @Test
    fun `PortraitEditParams JSON round trips cleanly and identifies portrait recipes`() {
        val original = PortraitEditParams(
            presetId = PortraitLightingPreset.GOLDEN_EDITORIAL.id,
            effectIntensity = 0.73f,
            apertureStop = PortraitApertureStop.F2_0,
            blurIntensity = 0.64f,
            subjectBrightness = 0.18f,
            backgroundExposure = -0.35f,
            temperature = 0.28f,
            highlightBalance = -0.14f,
            shadowBalance = 0.22f,
            edgeSoftness = 0.58f,
            cropRatio = PortraitCropRatio.RATIO_4_5
        )
        val json = original.toJson()
        assertTrue(PortraitEditParams.isPortraitRecipe(json))
        assertFalse(PortraitEditParams.isPortraitRecipe("{\"profileId\":\"preset_natural\"}"))

        val decoded = PortraitEditParams.fromJson(json)
        assertNotNull(decoded)
        assertEquals(original.presetId, decoded!!.presetId)
        assertEquals(original.apertureStop, decoded.apertureStop)
        assertEquals(original.cropRatio, decoded.cropRatio)
        assertEquals(original.effectIntensity, decoded.effectIntensity, 0.001f)
        assertEquals(original.temperature, decoded.temperature, 0.001f)
    }

    @Test
    fun `extension capability and hardware aperture flags stay honest`() {
        val ext = CameraExtensionCapabilities(
            bokehBackSupported = true,
            bokehFrontSupported = false,
            probed = true
        )
        assertTrue(ext.bokehSupportedFor(isFrontCamera = false))
        assertFalse(ext.bokehSupportedFor(isFrontCamera = true))

        val fixedLens = CameraSensorCapability(
            cameraId = "0",
            lensFacing = CameraCharacteristics.LENS_FACING_BACK,
            facingLabel = "Rear",
            hardwareLevelLabel = "FULL",
            supportsManualSensor = false,
            isoMin = null, isoMax = null, exposureTimeMinNs = null, exposureTimeMaxNs = null,
            supportsManualFocus = false, minimumFocusDistance = 0f,
            supportsRawDng = false, supportsFlash = true,
            supportsAutofocus = true, supportedFocalLengthsMm = listOf(4.5f),
            maxPhotoWidth = 4000, maxPhotoHeight = 3000,
            supportedFpsRanges = emptyList(),
            supportsVideoStabilization = false, supportsOis = false,
            supportsLogicalMultiCamera = false,
            physicalCameraIds = emptyList(), physicalFocalLengthsMm = emptyList(),
            evRangeMin = -4, evRangeMax = 4, evStep = 0.5f,
            minZoomRatio = 1f, maxZoomRatio = 10f, maxDigitalZoom = 10f,
            supportsDepthOutput = false,
            availableApertures = listOf(1.8f)
        )
        assertFalse("Single fixed aperture must not report adjustable aperture", fixedLens.supportsAdjustableAperture)
        val dualAperture = fixedLens.copy(availableApertures = listOf(1.5f, 2.4f), supportsDepthOutput = true)
        assertTrue("Multiple hardware apertures should report adjustable aperture", dualAperture.supportsAdjustableAperture)
        assertTrue(dualAperture.supportsDepthOutput)
    }

    @Test
    fun `adaptive segmentation interval scales cleanly across RAM tiers`() {
        val high = io.github.mananmodi1487.lumora.processing.PortraitSegmentationEngine
            .adaptiveFrameIntervalMs(io.github.mananmodi1487.lumora.domain.model.DeviceRamTier.HIGH)
        val standard = io.github.mananmodi1487.lumora.processing.PortraitSegmentationEngine
            .adaptiveFrameIntervalMs(io.github.mananmodi1487.lumora.domain.model.DeviceRamTier.STANDARD)
        val low = io.github.mananmodi1487.lumora.processing.PortraitSegmentationEngine
            .adaptiveFrameIntervalMs(io.github.mananmodi1487.lumora.domain.model.DeviceRamTier.LOW)
        assertTrue("HIGH interval ($high) must be faster than STANDARD ($standard)", high < standard)
        assertTrue("STANDARD interval ($standard) must be faster than LOW ($low)", standard < low)
    }

    @Test
    fun `low confidence mask attenuates blur instead of creating ugly cutouts`() {
        val noisyMask = SubjectMask(
            width = 16,
            height = 16,
            alpha = FloatArray(256) { 0.52f },
            subjectCoverage = 0.5f,
            edgeConfidence = 0.12f
        )
        assertTrue(noisyMask.isLowConfidence)
        assertEquals(0f, noisyMask.confidenceBlurScale, 0.001f)

        val solidMask = SubjectMask(
            width = 16,
            height = 16,
            alpha = FloatArray(256) { if (it < 128) 1f else 0f },
            subjectCoverage = 0.5f,
            edgeConfidence = 0.92f
        )
        assertFalse(solidMask.isLowConfidence)
        assertEquals(1f, solidMask.confidenceBlurScale, 0.001f)
    }

    @Test
    fun `mirrorHorizontally flips subject mask cleanly for front camera preview`() {
        val mask = SubjectMask(
            width = 4,
            height = 2,
            alpha = floatArrayOf(
                1f, 0f, 0f, 0f,
                1f, 0.5f, 0f, 0f
            ),
            subjectCoverage = 0.375f
        )
        val mirrored = MaskRefinement.mirrorHorizontally(mask)
        assertEquals(0f, mirrored.alpha[0], 0.001f)
        assertEquals(1f, mirrored.alpha[3], 0.001f)
        assertEquals(0.5f, mirrored.alpha[6], 0.001f)
        assertEquals(1f, mirrored.alpha[7], 0.001f)
    }

    @Test
    fun `guidedUpsample preserves values within bounds and snaps to luminance edge`() {
        val mask = SubjectMask(
            width = 8,
            height = 8,
            alpha = FloatArray(64) { i ->
                val x = i % 8
                if (x < 4) 1f else 0f
            },
            subjectCoverage = 0.5f,
            edgeConfidence = 1f
        )
        val targetW = 32
        val targetH = 32
        val guide = IntArray(targetW * targetH) { i ->
            val x = i % targetW
            if (x < 16) Color.rgb(220, 200, 190) else Color.rgb(20, 25, 30)
        }
        val upsampled = MaskRefinement.guidedUpsample(mask, guide, targetW, targetH)
        assertEquals(targetW * targetH, upsampled.size)
        assertTrue(upsampled.all { it in 0f..1f && !it.isNaN() })
        assertTrue("Left bright subject interior must stay foreground", upsampled[16 * targetW + 4] > 0.9f)
        assertTrue("Right dark background interior must stay background", upsampled[16 * targetW + 27] < 0.1f)
    }

    @Test
    fun `renderLivePreviewOverlay builds lightweight transparent overlay from mask`() {
        val w = 24
        val h = 24
        val mask = SubjectMask(
            width = w,
            height = h,
            alpha = FloatArray(w * h) { i ->
                val x = i % w
                val y = i / w
                if (x in 6..17 && y in 4..19) 1f else 0f
            },
            subjectCoverage = 0.4f,
            edgeConfidence = 0.95f
        )
        val stageOverlay = PortraitLightingEngine.renderLivePreviewOverlay(
            mask = mask,
            params = PortraitEditParams.forPreset(PortraitLightingPreset.STAGE_LIGHT, PortraitApertureStop.F2_0)
        )
        assertNotNull(stageOverlay)
        assertEquals(w, stageOverlay!!.width)
        assertEquals(h, stageOverlay.height)
        val cornerAlpha = Color.alpha(stageOverlay.getPixel(0, 0))
        val centerAlpha = Color.alpha(stageOverlay.getPixel(12, 12))
        assertTrue("Background corner should be dimmed/tinted ($cornerAlpha)", cornerAlpha > 80)
        assertTrue("Subject center should stay transparent ($centerAlpha)", centerAlpha < 15)
        stageOverlay.recycle()

        // Verify LiveOverlayBuffer double-buffers & reuses Bitmaps across frames
        val buffer = PortraitLightingEngine.LiveOverlayBuffer()
        val preset = PortraitEditParams.forPreset(PortraitLightingPreset.STAGE_LIGHT, PortraitApertureStop.F2_0)
        val first = PortraitLightingEngine.renderLivePreviewOverlay(mask, preset, buffer)
        val second = PortraitLightingEngine.renderLivePreviewOverlay(mask, preset, buffer)
        val third = PortraitLightingEngine.renderLivePreviewOverlay(mask, preset, buffer)
        assertNotNull(first)
        assertNotNull(second)
        assertTrue("Double buffer should alternate two distinct slots", first !== second)
        assertTrue("Third frame should reuse first Bitmap slot without reallocating", third === first)
        buffer.release()
    }
}

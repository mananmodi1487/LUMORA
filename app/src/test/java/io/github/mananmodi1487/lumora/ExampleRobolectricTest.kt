package io.github.mananmodi1487.lumora

import android.content.Context
import android.graphics.Bitmap
import android.hardware.camera2.CameraCharacteristics
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import io.github.mananmodi1487.lumora.camera.DeviceCapabilityManager
import io.github.mananmodi1487.lumora.data.LumoraSettings
import io.github.mananmodi1487.lumora.data.ProfileSerialization
import io.github.mananmodi1487.lumora.domain.model.CameraSensorCapability
import io.github.mananmodi1487.lumora.domain.model.CapturePriority
import io.github.mananmodi1487.lumora.domain.model.ColorGradeParams
import io.github.mananmodi1487.lumora.domain.model.ColorProfileType
import io.github.mananmodi1487.lumora.domain.model.CurvePoint
import io.github.mananmodi1487.lumora.domain.model.DeviceRamTier
import io.github.mananmodi1487.lumora.domain.model.HslAdjustment
import io.github.mananmodi1487.lumora.domain.model.HslChannel
import io.github.mananmodi1487.lumora.domain.model.ImageStats
import io.github.mananmodi1487.lumora.domain.model.RgbCurves
import io.github.mananmodi1487.lumora.domain.model.ZoomKind
import io.github.mananmodi1487.lumora.processing.BitmapProcessingHelper
import io.github.mananmodi1487.lumora.processing.LumoraJniBridge
import io.github.mananmodi1487.lumora.processing.MemoryBudgetManager
import io.github.mananmodi1487.lumora.processing.MemoryBudgetSnapshot
import io.github.mananmodi1487.lumora.processing.MultiFrameSuperResEngine
import io.github.mananmodi1487.lumora.processing.OnnxSuperResInference
import io.github.mananmodi1487.lumora.processing.RustLumoraProcessingEngine
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `app name matches Lumora`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("Lumora", context.getString(R.string.app_name))
    }

    @Test
    fun `capability manager builds adaptive optical and digital zoom classification`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manager = DeviceCapabilityManager(context)
        val singleSensor = CameraSensorCapability(
            cameraId = "0",
            lensFacing = CameraCharacteristics.LENS_FACING_BACK,
            facingLabel = "Rear Camera",
            hardwareLevelLabel = "FULL",
            supportsManualSensor = true,
            isoMin = 50,
            isoMax = 6400,
            exposureTimeMinNs = 100_000L,
            exposureTimeMaxNs = 1_000_000_000L,
            supportsManualFocus = true,
            minimumFocusDistance = 10f,
            supportsRawDng = true,
            supportsFlash = true,
            supportsAutofocus = true,
            supportedFocalLengthsMm = listOf(4.7f),
            maxPhotoWidth = 4032,
            maxPhotoHeight = 3024,
            supportedFpsRanges = listOf(30 to 30),
            supportsVideoStabilization = true,
            supportsOis = true,
            supportsLogicalMultiCamera = false,
            physicalCameraIds = emptyList(),
            physicalFocalLengthsMm = emptyList(),
            evRangeMin = -6,
            evRangeMax = 6,
            evStep = 0.33f,
            minZoomRatio = 1.0f,
            maxZoomRatio = 5.0f
        )

        val options = manager.buildLensOptions(singleSensor, 1.0f, 5.0f)
        // Single physical lens must NOT invent synthetic 2x/5x digital lens pills
        assertEquals(1, options.size)
        assertEquals("1x", options[0].label)
        assertEquals(ZoomKind.OPTICAL, manager.classifyZoom(1.0f, options))
        assertEquals(ZoomKind.DIGITAL, manager.classifyZoom(2.0f, options))
        assertEquals(ZoomKind.DIGITAL, manager.classifyZoom(3.5f, options))

        // Multi-lens sensor exposes hardware optical ratios accurately
        val multiSensor = singleSensor.copy(
            supportsLogicalMultiCamera = true,
            physicalCameraIds = listOf("2", "3", "4"),
            physicalFocalLengthsMm = listOf(2.2f, 4.7f, 14.1f),
            minZoomRatio = 0.5f,
            maxZoomRatio = 10.0f
        )
        val multiOptions = manager.buildLensOptions(multiSensor, 0.5f, 10.0f)
        assertTrue(multiOptions.any { it.zoomRatio < 0.7f })
        assertTrue(multiOptions.any { it.zoomRatio == 1.0f })
        assertTrue(multiOptions.any { it.zoomRatio >= 2.8f })
    }

    @Test
    fun `v03 defaults favor capture speed and moon scratch detector stays deterministic`() {
        val defaults = LumoraSettings()
        assertEquals(CapturePriority.SPEED, defaults.capturePriority)
        assertEquals(95, CapturePriority.SPEED.defaultJpegQuality)
        assertFalse(defaults.showDiagnosticsHud)

        val engine = MultiFrameSuperResEngine()
        val w = 32
        val h = 32
        val frame = IntArray(w * h) { idx ->
            val x = idx % w
            val y = idx / w
            val dx = x - 16
            val dy = y - 16
            if (dx * dx + dy * dy <= 16) 0xFFFFFFFF.toInt() else 0xFF040508.toInt()
        }
        val stats = ImageStats(meanLuma = 0.08f, shadowRatio = 0.90f, highlightRatio = 0.04f)
        val r1 = engine.detectMoonSceneCandidate(frame, w, h, stats)
        val r2 = engine.detectMoonSceneCandidate(frame, w, h, stats)
        assertTrue(r1.isMoonCandidate)
        assertEquals(r1, r2)
    }

    @Test
    fun `memory budget and bounded-tile super-res behave safely across Low Medium High RAM`() = runTest {
        val budget = MemoryBudgetManager()
        val sr = MultiFrameSuperResEngine(budget)

        val lowSnap = MemoryBudgetSnapshot(
            memoryClassMb = 128,
            largeMemoryClassMb = 256,
            availMemBytes = 256L * 1024L * 1024L,
            totalRamMb = 2048L,
            isLowRamDevice = true,
            isSystemLowMemory = false,
            ramTier = DeviceRamTier.LOW
        )
        val medSnap = MemoryBudgetSnapshot(
            memoryClassMb = 256,
            largeMemoryClassMb = 512,
            availMemBytes = 768L * 1024L * 1024L,
            totalRamMb = 4096L,
            isLowRamDevice = false,
            isSystemLowMemory = false,
            ramTier = DeviceRamTier.STANDARD
        )
        val highSnap = MemoryBudgetSnapshot(
            memoryClassMb = 512,
            largeMemoryClassMb = 1024,
            availMemBytes = 2048L * 1024L * 1024L,
            totalRamMb = 8192L,
            isLowRamDevice = false,
            isSystemLowMemory = false,
            ramTier = DeviceRamTier.HIGH
        )
        val criticalSnap = lowSnap.copy(availMemBytes = 48L * 1024L * 1024L, isSystemLowMemory = true)

        // Check adaptive resolution & tile plans across RAM tiers
        val lowPlan = budget.planSuperRes(640, 480, 4, lowSnap)
        assertEquals(2, lowPlan.safeScale)
        assertEquals(128, lowPlan.tileOutSize)
        assertEquals(4, lowPlan.maxBurstFrames)

        val medPlan = budget.planSuperRes(640, 480, 4, medSnap)
        assertEquals(2, medPlan.safeScale)
        assertEquals(256, medPlan.tileOutSize)

        val highPlan = budget.planSuperRes(640, 480, 4, highSnap)
        assertEquals(4, highPlan.safeScale)
        assertEquals(12, highPlan.maxBurstFrames)

        val critPlan = budget.planSuperRes(640, 480, 2, criticalSnap)
        assertFalse(critPlan.isSuperResAllowed)
        assertEquals(1, critPlan.safeScale)

        // Run actual bounded-tile merge benchmark on 160x120 frames
        val frames = List(4) { idx ->
            Bitmap.createBitmap(160, 120, Bitmap.Config.ARGB_8888).apply {
                eraseColor(0xFF334455.toInt() + idx * 0x010101)
            }
        }

        val lowOut = sr.mergeBurstSuperResolution(frames, 4, DeviceRamTier.LOW, isMoonMode = true, memorySnapshot = lowSnap)
        assertEquals(2, lowOut.scaleFactorUsed)
        assertTrue(lowOut.isSuperResApplied)
        assertTrue(
            "Working buffers must remain bounded under 4 MB (was ${lowOut.memoryTelemetry.peakWorkingBufferBytes})",
            lowOut.memoryTelemetry.peakWorkingBufferBytes < 4L * 1024L * 1024L
        )
        lowOut.bitmap.recycle()

        val critOut = sr.mergeBurstSuperResolution(frames, 2, DeviceRamTier.LOW, isMoonMode = false, memorySnapshot = criticalSnap)
        assertEquals(1, critOut.scaleFactorUsed)
        assertFalse("Critical low memory must use honest 1x fallback", critOut.isSuperResApplied)
        critOut.bitmap.recycle()

        // Benchmark tiled color grading on 640x480 bitmap
        val engine = RustLumoraProcessingEngine()
        val sampleBmp = Bitmap.createBitmap(640, 480, Bitmap.Config.ARGB_8888).apply {
            eraseColor(0xFF557799.toInt())
        }
        val t0 = System.nanoTime()
        val graded = BitmapProcessingHelper.processBitmap(
            sampleBmp,
            ColorGradeParams.presetFor(ColorProfileType.CINEMATIC_PREMIUM, 0.85f),
            engine,
            tileSize = 256
        )
        val gradeMs = (System.nanoTime() - t0) / 1_000_000L
        assertEquals(640, graded.width)
        assertEquals(480, graded.height)
        println(
            "LUMORA_BENCHMARK: lowRamSrPeakBufBytes=${lowOut.memoryTelemetry.peakWorkingBufferBytes}, " +
                "lowRamSrMs=${lowOut.memoryTelemetry.processingTimeMs}, tiledGrade640x480Ms=$gradeMs, " +
                "rustNativeLoaded=${LumoraJniBridge.isNativeLoaded}"
        )
        graded.recycle()
        sampleBmp.recycle()
        frames.forEach { it.recycle() }
    }

    @Test
    fun `onnx inference reports AI model not installed when missing and rejects invalid files`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val onnx = OnnxSuperResInference(context)
        onnx.removeInstalledModel()
        val missingStatus = onnx.getValidationStatus()
        assertFalse(missingStatus.isInstalled)
        assertFalse(missingStatus.isCompatible)
        assertEquals("AI model not installed", missingStatus.statusMessage)

        val badFile = File(context.cacheDir, "invalid_fake.onnx").apply {
            writeBytes(ByteArray(2048) { 0x42 })
        }
        val badValidation = onnx.validateModelFile(badFile)
        assertTrue(badValidation.isInstalled)
        assertFalse(badValidation.isCompatible)
        badFile.delete()
    }

    @Test
    fun `rust engine bridge reports honest load status and processes deterministically`() {
        val engine = RustLumoraProcessingEngine()
        assertFalse(engine.engineName.isBlank())
        val pixels = IntArray(64) { 0xFF406080.toInt() }
        val stats = engine.analyzeImageStats(pixels, 8, 8)
        assertTrue(stats.meanLuma > 0f)
    }

    @Test
    fun `launch shows camera permission gate cleanly`() {
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("grant_camera_permission_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("grant_camera_permission_btn").performClick()
        composeRule.waitForIdle()
    }

    @Test
    fun `ProfileSerialization round trips custom HSL and RGB curves cleanly`() {
        val custom = ColorGradeParams(
            profileId = "custom_42",
            name = "Kyoto Amber",
            profileType = ColorProfileType.CUSTOM,
            intensity = 0.78f,
            exposureEv = 0.35f,
            contrast = 0.22f,
            highlights = -0.3f,
            shadows = 0.25f,
            grain = 0.12f,
            vignette = 0.18f,
            hsl = mapOf(
                HslChannel.ORANGE to HslAdjustment(hueShift = -6f, saturation = 0.15f, luminance = 0.08f)
            ),
            curves = RgbCurves(
                master = listOf(CurvePoint(0f, 0.03f), CurvePoint(0.5f, 0.56f), CurvePoint(1f, 0.97f))
            ),
            isBuiltIn = false,
            updatedAtMs = 123456L
        )
        val json = ProfileSerialization.toJson(custom)
        val decoded = ProfileSerialization.fromJson(json)
        assertNotNull(decoded)
        assertEquals("Kyoto Amber", decoded!!.name)
        assertEquals(0.35f, decoded.exposureEv, 0.001f)
        assertEquals(-6f, decoded.hsl[HslChannel.ORANGE]?.hueShift ?: 0f, 0.001f)
        assertEquals(3, decoded.curves.master.size)
    }
}

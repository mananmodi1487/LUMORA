package io.github.mananmodi1487.lumora

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Color
import android.hardware.camera2.CameraCharacteristics
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import io.github.mananmodi1487.lumora.camera.DeviceCapabilityManager
import io.github.mananmodi1487.lumora.data.LumoraSettings
import io.github.mananmodi1487.lumora.data.ProfileSerialization
import io.github.mananmodi1487.lumora.data.SettingsRepository
import io.github.mananmodi1487.lumora.domain.model.CameraSensorCapability
import io.github.mananmodi1487.lumora.domain.model.CapturePriority
import io.github.mananmodi1487.lumora.domain.model.ColorGradeParams
import io.github.mananmodi1487.lumora.domain.model.ColorProfileType
import io.github.mananmodi1487.lumora.domain.model.CurvePoint
import io.github.mananmodi1487.lumora.domain.model.DeviceRamTier
import io.github.mananmodi1487.lumora.domain.model.FlashModeOption
import io.github.mananmodi1487.lumora.domain.model.HslAdjustment
import io.github.mananmodi1487.lumora.domain.model.HslChannel
import io.github.mananmodi1487.lumora.domain.model.LumoraLooks
import io.github.mananmodi1487.lumora.domain.model.PhysicalLensDetail
import io.github.mananmodi1487.lumora.domain.model.RgbCurves
import io.github.mananmodi1487.lumora.domain.model.ZoomKind
import io.github.mananmodi1487.lumora.processing.BitmapProcessingHelper
import io.github.mananmodi1487.lumora.processing.MemoryBudgetManager
import io.github.mananmodi1487.lumora.processing.MemoryBudgetSnapshot
import io.github.mananmodi1487.lumora.processing.RustLumoraProcessingEngine
import kotlinx.coroutines.flow.first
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
import kotlin.math.abs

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
    fun `manifest enforces offline privacy and no largeHeap`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val pm = context.packageManager
        val pkgInfo = pm.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
        val perms = pkgInfo.requestedPermissions?.toList().orEmpty()
        assertFalse("INTERNET permission must not be requested", perms.contains("android.permission.INTERNET"))
        assertFalse("ACCESS_NETWORK_STATE must not be requested", perms.contains("android.permission.ACCESS_NETWORK_STATE"))

        val appInfo = pm.getApplicationInfo(context.packageName, 0)
        assertEquals("allowBackup must remain false", 0, appInfo.flags and ApplicationInfo.FLAG_ALLOW_BACKUP)
        assertEquals("largeHeap must remain disabled", 0, appInfo.flags and ApplicationInfo.FLAG_LARGE_HEAP)
    }

    @Test
    fun `onnxruntime classes are completely removed from classpath`() {
        val found = runCatching { Class.forName("ai.onnxruntime.OrtEnvironment") }.isSuccess
        assertFalse("ONNX Runtime must not be present on classpath", found)
    }

    @Test
    fun `capability manager preserves uncapped 30x zoom and separates optical from digital`() {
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
            maxZoomRatio = 30.0f,
            maxDigitalZoom = 30.0f
        )

        val options = manager.buildLensOptions(singleSensor, 1.0f, 30.0f)
        // Single physical lens must NOT invent synthetic optical lens pills
        assertEquals(1, options.size)
        assertEquals("1x", options[0].label)
        assertEquals(ZoomKind.OPTICAL, manager.classifyZoom(1.0f, options))
        assertEquals(ZoomKind.DIGITAL, manager.classifyZoom(2.0f, options))
        assertEquals(ZoomKind.DIGITAL, manager.classifyZoom(30.0f, options))

        val digitalStops = manager.buildDigitalZoomStops(30.0f, options.map { it.zoomRatio })
        assertTrue("Expected uncapped digital zoom stops including 30x", digitalStops.any { it >= 29.5f })
        assertTrue("All digital stops must exceed 1x", digitalStops.all { it > 1f })

        // Multi-lens sensor exposes hardware optical ratios accurately
        val multiSensor = singleSensor.copy(
            supportsLogicalMultiCamera = true,
            physicalCameraIds = listOf("2", "3", "4"),
            physicalFocalLengthsMm = listOf(2.2f, 4.7f, 14.1f),
            physicalLenses = listOf(
                PhysicalLensDetail("2", 2.2f, 0.5f),
                PhysicalLensDetail("3", 4.7f, 1.0f),
                PhysicalLensDetail("4", 14.1f, 3.0f)
            ),
            minZoomRatio = 0.5f,
            maxZoomRatio = 30.0f,
            maxDigitalZoom = 30.0f
        )
        val multiOptions = manager.buildLensOptions(multiSensor, 0.5f, 30.0f)
        assertTrue(multiOptions.any { it.zoomRatio < 0.7f })
        assertTrue(multiOptions.any { it.zoomRatio == 1.0f })
        assertTrue(multiOptions.any { it.zoomRatio >= 2.8f })

        // Critical regression guard: minZoom <= 0.72f WITHOUT logical multi-camera metadata
        // must NEVER advertise a fake optical ultra-wide lens button!
        val spoofedWideSensor = singleSensor.copy(
            supportsLogicalMultiCamera = false,
            physicalCameraIds = emptyList(),
            physicalFocalLengthsMm = emptyList(),
            physicalLenses = emptyList(),
            minZoomRatio = 0.6f,
            maxZoomRatio = 8.0f,
            maxDigitalZoom = 8.0f
        )
        val spoofedOptions = manager.buildLensOptions(spoofedWideSensor, 0.6f, 8.0f)
        assertFalse(
            "Must not invent optical ultra-wide button without verified physical camera metadata",
            spoofedOptions.any { it.id == "uw" }
        )
        assertEquals(1, spoofedOptions.size)
        assertEquals("1x", spoofedOptions[0].label)
    }

    @Test
    fun `defaults favor everyday fast capture, Original look, and accurate flash mode mapping`() {
        val defaults = LumoraSettings()
        assertEquals(CapturePriority.EVERYDAY_FAST, defaults.capturePriority)
        assertEquals(95, CapturePriority.EVERYDAY_FAST.defaultJpegQuality)
        assertEquals(LumoraLooks.ID_ORIGINAL, defaults.selectedLookId)
        assertEquals(ColorProfileType.ORIGINAL, defaults.defaultProfileType)
        assertEquals(0f, defaults.defaultIntensity, 0.001f)
        assertEquals(LumoraLooks.ID_ORIGINAL, ColorGradeParams().profileId)
        assertEquals(LumoraLooks.ID_ORIGINAL, LumoraLooks.byId("unknown_legacy_id").profileId)
        assertFalse(defaults.showDiagnosticsHud)

        // Verify Flash Off/Auto/On maps directly to CameraX ImageCapture constants
        assertEquals(listOf(FlashModeOption.OFF, FlashModeOption.AUTO, FlashModeOption.ON), FlashModeOption.entries)
        assertEquals(
            androidx.camera.core.ImageCapture.FLASH_MODE_OFF,
            io.github.mananmodi1487.lumora.camera.LumoraCameraController.mapFlashModeToCameraX(FlashModeOption.OFF)
        )
        assertEquals(
            androidx.camera.core.ImageCapture.FLASH_MODE_AUTO,
            io.github.mananmodi1487.lumora.camera.LumoraCameraController.mapFlashModeToCameraX(FlashModeOption.AUTO)
        )
        assertEquals(
            androidx.camera.core.ImageCapture.FLASH_MODE_ON,
            io.github.mananmodi1487.lumora.camera.LumoraCameraController.mapFlashModeToCameraX(FlashModeOption.ON)
        )

        // Critical regression guard: Auto exposure must NEVER override CONTROL_AE_MODE (breaks LED flash)
        assertFalse(
            io.github.mananmodi1487.lumora.camera.LumoraCameraController.shouldOverrideAeMode(
                supportsManualSensor = true,
                manualExposureEnabled = false
            )
        )
        assertFalse(
            io.github.mananmodi1487.lumora.camera.LumoraCameraController.shouldOverrideAeMode(
                supportsManualSensor = false,
                manualExposureEnabled = true
            )
        )
        assertTrue(
            io.github.mananmodi1487.lumora.camera.LumoraCameraController.shouldOverrideAeMode(
                supportsManualSensor = true,
                manualExposureEnabled = true
            )
        )

        // Verify explicit FlashApplyResult guards for missing flash hardware & manual exposure
        val noFlashRes = io.github.mananmodi1487.lumora.camera.LumoraCameraController.resolveSafeFlashMode(
            requested = FlashModeOption.ON,
            hasFlashUnit = false,
            supportsManualSensor = false,
            manualExposureEnabled = false
        )
        assertFalse(noFlashRes.success)
        assertEquals(FlashModeOption.OFF, noFlashRes.appliedMode)

        val manualAutoRes = io.github.mananmodi1487.lumora.camera.LumoraCameraController.resolveSafeFlashMode(
            requested = FlashModeOption.AUTO,
            hasFlashUnit = true,
            supportsManualSensor = true,
            manualExposureEnabled = true
        )
        assertFalse(manualAutoRes.success)
        assertEquals(FlashModeOption.OFF, manualAutoRes.appliedMode)

        val manualOnRes = io.github.mananmodi1487.lumora.camera.LumoraCameraController.resolveSafeFlashMode(
            requested = FlashModeOption.ON,
            hasFlashUnit = true,
            supportsManualSensor = true,
            manualExposureEnabled = true
        )
        assertTrue(manualOnRes.success)
        assertEquals(FlashModeOption.ON, manualOnRes.appliedMode)

        // Regression guard: Torch methods must remain completely removed from ViewModel & Controller
        val vmMethods = io.github.mananmodi1487.lumora.ui.viewmodel.CameraViewModel::class.java.declaredMethods.map { it.name }
        assertTrue("CameraViewModel must not expose torch methods", vmMethods.none { it.contains("torch", ignoreCase = true) })
        val ctrlMethods = io.github.mananmodi1487.lumora.camera.LumoraCameraController::class.java.declaredMethods.map { it.name }
        assertTrue("LumoraCameraController must not expose torch methods", ctrlMethods.none { it.contains("torch", ignoreCase = true) })
    }

    @Test
    fun `selected look, intensity, favorites and recents persist cleanly via SettingsRepository`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = SettingsRepository(context)
        val recents = (1..10).map { "look_$it" }
        repo.update {
            it.copy(
                selectedLookId = LumoraLooks.ID_FILM_400,
                defaultIntensity = 0.62f,
                capturePriority = CapturePriority.PRO_HIGH_RES,
                favoriteLookIds = setOf(LumoraLooks.ID_FILM_400, LumoraLooks.ID_TEAL_SHADOW),
                recentLookIds = recents
            )
        }
        val restored = repo.settingsFlow.first()
        assertEquals(LumoraLooks.ID_FILM_400, restored.selectedLookId)
        assertEquals(0.62f, restored.defaultIntensity, 0.001f)
        assertEquals(CapturePriority.PRO_HIGH_RES, restored.capturePriority)
        assertEquals(setOf(LumoraLooks.ID_FILM_400, LumoraLooks.ID_TEAL_SHADOW), restored.favoriteLookIds)
        assertEquals(SettingsRepository.MAX_RECENT_LOOKS, restored.recentLookIds.size)
        assertEquals("look_1", restored.recentLookIds.first())
        val look = LumoraLooks.byId(restored.selectedLookId, restored.defaultIntensity)
        assertEquals("Film 400", look.name)
        assertEquals(0.62f, look.intensity, 0.001f)
    }

    @Test
    fun `all 36 built-in looks render deterministically and monochrome preview desaturates cleanly`() = runTest {
        val looks = LumoraLooks.allBuiltIn(0.85f)
        assertEquals(36, looks.size)
        assertEquals(36, looks.map { it.profileId }.distinct().size)
        assertEquals(36, looks.map { it.name }.distinct().size)

        val engine = RustLumoraProcessingEngine()
        val origMatrix = engine.computePreviewColorMatrix(LumoraLooks.original(), null)
        // Diagonal identity check for Original preview matrix
        assertEquals(1f, origMatrix[0], 0.01f)
        assertEquals(1f, origMatrix[6], 0.01f)
        assertEquals(1f, origMatrix[12], 0.01f)

        val monoMatrix = engine.computePreviewColorMatrix(LumoraLooks.monochrome(1f), null)
        // In a grayscale color matrix, R, G, and B rows share identical luminance weights
        assertTrue("Monochrome preview R/G rows must match", abs(monoMatrix[0] - monoMatrix[5]) < 0.02f)
        assertTrue("Monochrome preview G/B rows must match", abs(monoMatrix[5] - monoMatrix[10]) < 0.02f)

        val sampleBmp = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.rgb(200, 90, 60))
        }
        val noir = BitmapProcessingHelper.processBitmap(sampleBmp, LumoraLooks.noir(1f), engine, tileSize = 64)
        val px = noir.getPixel(32, 32)
        assertTrue("Noir output must be monochrome", abs(Color.red(px) - Color.blue(px)) <= 2)
        noir.recycle()

        val thumbGen = io.github.mananmodi1487.lumora.processing.LookThumbnailGenerator(engine)
        val subset = looks.take(6)
        val renderedThumbs = thumbGen.renderThumbnailsForLooks(sampleBmp, subset)
        assertEquals(6, renderedThumbs.size)
        assertEquals(6, thumbGen.getCachedThumbnails().size)
        thumbGen.clear()
        assertTrue(thumbGen.getCachedThumbnails().isEmpty())
    }

    @Test
    fun `memory budget enforces 1x bounded burst plans without upscaling`() {
        val budget = MemoryBudgetManager()
        val lowSnap = MemoryBudgetSnapshot(
            memoryClassMb = 128,
            largeMemoryClassMb = 256,
            availMemBytes = 256L * 1024L * 1024L,
            totalRamMb = 2048L,
            isLowRamDevice = true,
            isSystemLowMemory = false,
            ramTier = DeviceRamTier.LOW
        )
        val plan = budget.planSuperRes(640, 480, 4, lowSnap)
        assertEquals("Upscaling SR must remain removed (1x only)", 1, plan.safeScale)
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

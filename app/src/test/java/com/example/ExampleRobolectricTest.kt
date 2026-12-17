package com.example

import android.content.Context
import android.graphics.Bitmap
import android.hardware.camera2.CameraCharacteristics
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.camera.DeviceCapabilityManager
import com.example.data.ProfileSerialization
import com.example.domain.model.CameraSensorCapability
import com.example.domain.model.ColorGradeParams
import com.example.domain.model.ColorProfileType
import com.example.domain.model.CurvePoint
import com.example.domain.model.DeviceRamTier
import com.example.domain.model.HslAdjustment
import com.example.domain.model.HslChannel
import com.example.domain.model.RgbCurves
import com.example.domain.model.ZoomKind
import com.example.processing.MultiFrameSuperResEngine
import com.example.processing.OnnxSuperResInference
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
        assertEquals(ZoomKind.OPTICAL, manager.classifyZoom(1.0f, options))
        assertEquals(ZoomKind.DIGITAL, manager.classifyZoom(2.0f, options))
        assertEquals(ZoomKind.DIGITAL, manager.classifyZoom(3.5f, options))
    }

    @Test
    fun `multi-frame super-res merges burst and gates 4x safely on low RAM`() = runTest {
        val sr = MultiFrameSuperResEngine()
        val frames = List(4) { idx ->
            val bmp = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
            bmp.eraseColor(0xFF334455.toInt() + idx * 0x010101)
            bmp
        }
        val lowRamOutput = sr.mergeBurstSuperResolution(
            frames = frames,
            requestedScale = 4,
            ramTier = DeviceRamTier.LOW,
            isMoonMode = true
        )
        // Low RAM tier caps 4x request down to 2x safely
        assertEquals(2, lowRamOutput.scaleFactorUsed)
        assertEquals(32, lowRamOutput.bitmap.width)
        assertEquals(32, lowRamOutput.bitmap.height)
        assertTrue(lowRamOutput.framesMerged >= 2)
    }

    @Test
    fun `onnx inference honestly reports false when no model file is imported`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val onnx = OnnxSuperResInference(context)
        onnx.removeInstalledModel()
        assertFalse(onnx.isModelAvailable())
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

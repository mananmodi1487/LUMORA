package io.github.mananmodi1487.lumora.camera

import android.app.ActivityManager
import android.content.Context
import android.graphics.ImageFormat
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CameraMetadata
import android.os.Build
import io.github.mananmodi1487.lumora.domain.model.CameraSensorCapability
import io.github.mananmodi1487.lumora.domain.model.DeviceCameraCapabilities
import io.github.mananmodi1487.lumora.domain.model.DeviceRamTier
import io.github.mananmodi1487.lumora.domain.model.LensOption
import io.github.mananmodi1487.lumora.domain.model.ZoomKind
import kotlin.math.abs
import kotlin.math.roundToInt

class DeviceCapabilityManager(private val context: Context) {

    fun detectCapabilities(): DeviceCameraCapabilities {
        val memSnapshot = io.github.mananmodi1487.lumora.processing.MemoryBudgetManager(context).snapshot()
        val totalRamMb = memSnapshot.totalRamMb
        val ramTier = memSnapshot.ramTier

        val manager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
            ?: return DeviceCameraCapabilities(
                totalRamMb = totalRamMb,
                ramTier = ramTier,
                detectedAtMs = System.currentTimeMillis()
            )

        val sensors = mutableListOf<CameraSensorCapability>()
        val cameraIds = runCatching { manager.cameraIdList }.getOrElse { emptyArray() }

        for (id in cameraIds) {
            runCatching {
                val chars = manager.getCameraCharacteristics(id)
                sensors.add(parseSensor(id, chars, manager))
            }
        }

        val back = sensors.firstOrNull { it.lensFacing == CameraCharacteristics.LENS_FACING_BACK }
        val front = sensors.firstOrNull { it.lensFacing == CameraCharacteristics.LENS_FACING_FRONT }

        return DeviceCameraCapabilities(
            sensors = sensors,
            backCamera = back,
            frontCamera = front,
            totalRamMb = totalRamMb,
            ramTier = ramTier,
            detectedAtMs = System.currentTimeMillis()
        )
    }

    private fun detectTotalRamMb(): Long {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return 4096L
        val info = ActivityManager.MemoryInfo()
        am.getMemoryInfo(info)
        return (info.totalMem / (1024L * 1024L)).coerceAtLeast(512L)
    }

    private fun parseSensor(
        cameraId: String,
        chars: CameraCharacteristics,
        manager: CameraManager
    ): CameraSensorCapability {
        val facing = chars.get(CameraCharacteristics.LENS_FACING)
            ?: CameraCharacteristics.LENS_FACING_BACK
        val facingLabel = when (facing) {
            CameraCharacteristics.LENS_FACING_BACK -> "Rear Camera"
            CameraCharacteristics.LENS_FACING_FRONT -> "Front Camera"
            CameraCharacteristics.LENS_FACING_EXTERNAL -> "External Camera"
            else -> "Camera $cameraId"
        }

        val hwLevel = chars.get(CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL)
        val hardwareLevelLabel = when (hwLevel) {
            CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_LEGACY -> "LEGACY"
            CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_LIMITED -> "LIMITED"
            CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_FULL -> "FULL"
            CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_3 -> "LEVEL_3"
            else -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
                hwLevel == CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_EXTERNAL
            ) "EXTERNAL" else "UNKNOWN"
        }

        val capabilities = chars.get(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES)
            ?: IntArray(0)
        val supportsManualSensor = capabilities.contains(
            CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_MANUAL_SENSOR
        )
        val supportsRawDng = capabilities.contains(
            CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_RAW
        )
        val supportsLogicalMulti = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            capabilities.contains(
                CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_LOGICAL_MULTI_CAMERA
            )
        } else {
            false
        }

        val isoRange = chars.get(CameraCharacteristics.SENSOR_INFO_SENSITIVITY_RANGE)
        val exposureRange = chars.get(CameraCharacteristics.SENSOR_INFO_EXPOSURE_TIME_RANGE)
        val minFocusDist = chars.get(CameraCharacteristics.LENS_INFO_MINIMUM_FOCUS_DISTANCE) ?: 0f
        val afModes = chars.get(CameraCharacteristics.CONTROL_AF_AVAILABLE_MODES) ?: IntArray(0)
        val supportsAutofocus = afModes.any { it != CameraMetadata.CONTROL_AF_MODE_OFF }
        val supportsManualFocus = supportsManualSensor && minFocusDist > 0f &&
            afModes.contains(CameraMetadata.CONTROL_AF_MODE_OFF)

        val supportsFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        val focalLengths = chars.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)
            ?.toList()
            ?.distinct()
            ?.sorted()
            ?: emptyList()

        val streamMap = chars.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
        val jpegSizes = streamMap?.getOutputSizes(ImageFormat.JPEG) ?: emptyArray()
        val maxSize = jpegSizes.maxByOrNull { it.width.toLong() * it.height.toLong() }

        val fpsRanges = chars.get(CameraCharacteristics.CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES)
            ?.map { it.lower to it.upper }
            ?.distinct()
            ?: emptyList()

        val videoStabModes = chars.get(CameraCharacteristics.CONTROL_AVAILABLE_VIDEO_STABILIZATION_MODES)
            ?: IntArray(0)
        val supportsVideoStab = videoStabModes.any {
            it != CameraMetadata.CONTROL_VIDEO_STABILIZATION_MODE_OFF
        }

        val oisModes = chars.get(CameraCharacteristics.LENS_INFO_AVAILABLE_OPTICAL_STABILIZATION)
            ?: IntArray(0)
        val supportsOis = oisModes.any {
            it == CameraMetadata.LENS_OPTICAL_STABILIZATION_MODE_ON
        }

        val physicalIds = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            chars.physicalCameraIds.toList()
        } else {
            emptyList()
        }

        val physicalFocals = mutableListOf<Float>()
        for (pid in physicalIds) {
            runCatching {
                val pChars = manager.getCameraCharacteristics(pid)
                pChars.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)?.firstOrNull()
                    ?.let { physicalFocals.add(it) }
            }
        }

        val evRange = chars.get(CameraCharacteristics.CONTROL_AE_COMPENSATION_RANGE)
        val evStep = chars.get(CameraCharacteristics.CONTROL_AE_COMPENSATION_STEP)?.toFloat() ?: 0.33f

        val zoomRange = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            chars.get(CameraCharacteristics.CONTROL_ZOOM_RATIO_RANGE)
        } else {
            null
        }
        val maxDigitalZoom = chars.get(CameraCharacteristics.SCALER_AVAILABLE_MAX_DIGITAL_ZOOM) ?: 4f

        return CameraSensorCapability(
            cameraId = cameraId,
            lensFacing = facing,
            facingLabel = facingLabel,
            hardwareLevelLabel = hardwareLevelLabel,
            supportsManualSensor = supportsManualSensor,
            isoMin = isoRange?.lower,
            isoMax = isoRange?.upper,
            exposureTimeMinNs = exposureRange?.lower,
            exposureTimeMaxNs = exposureRange?.upper,
            supportsManualFocus = supportsManualFocus,
            minimumFocusDistance = minFocusDist,
            supportsRawDng = supportsRawDng,
            supportsFlash = supportsFlash,
            supportsAutofocus = supportsAutofocus,
            supportedFocalLengthsMm = focalLengths,
            maxPhotoWidth = maxSize?.width ?: 0,
            maxPhotoHeight = maxSize?.height ?: 0,
            supportedFpsRanges = fpsRanges,
            supportsVideoStabilization = supportsVideoStab,
            supportsOis = supportsOis,
            supportsLogicalMultiCamera = supportsLogicalMulti,
            physicalCameraIds = physicalIds,
            physicalFocalLengthsMm = physicalFocals.distinct().sorted(),
            evRangeMin = evRange?.lower ?: -6,
            evRangeMax = evRange?.upper ?: 6,
            evStep = evStep,
            minZoomRatio = zoomRange?.lower ?: 1f,
            maxZoomRatio = zoomRange?.upper ?: maxDigitalZoom.coerceAtLeast(1f)
        )
    }

    fun buildLensOptions(
        sensor: CameraSensorCapability?,
        minZoom: Float,
        maxZoom: Float
    ): List<LensOption> {
        val options = mutableListOf<LensOption>()
        val mainFocal = sensor?.supportedFocalLengthsMm?.firstOrNull()
        val hasMultiPhysical = (sensor?.physicalFocalLengthsMm?.size ?: 0) >= 2 ||
            (sensor?.physicalCameraIds?.size ?: 0) >= 2

        if (minZoom <= 0.65f) {
            val ultraZoom = ((minZoom * 10f).roundToInt() / 10f).coerceAtLeast(0.5f)
            val uwFocal = sensor?.physicalFocalLengthsMm?.minOrNull() ?: mainFocal?.let { it * ultraZoom }
            options.add(
                LensOption(
                    id = "uw",
                    label = "${ultraZoom}x",
                    zoomRatio = minZoom.coerceAtLeast(0.5f),
                    focalLengthMm = uwFocal,
                    isPhysicalCamera = sensor?.supportsLogicalMultiCamera == true || minZoom < 0.9f,
                    zoomKind = ZoomKind.OPTICAL
                )
            )
        }

        options.add(
            LensOption(
                id = "wide",
                label = "1x",
                zoomRatio = 1f,
                focalLengthMm = mainFocal,
                isPhysicalCamera = true,
                zoomKind = ZoomKind.OPTICAL
            )
        )

        if (maxZoom >= 2f) {
            val has2xOptical = hasMultiPhysical &&
                (sensor?.physicalFocalLengthsMm?.any { mainFocal != null && it >= mainFocal * 1.7f } == true)
            options.add(
                LensOption(
                    id = "tele2x",
                    label = "2x",
                    zoomRatio = 2f,
                    focalLengthMm = mainFocal?.let { it * 2f },
                    isPhysicalCamera = has2xOptical,
                    zoomKind = if (has2xOptical) ZoomKind.OPTICAL else ZoomKind.DIGITAL
                )
            )
        }

        if (maxZoom >= 4.5f) {
            val teleZoom = if (maxZoom >= 5f) 5f else 3f
            val hasTeleOptical = sensor?.physicalFocalLengthsMm?.any {
                mainFocal != null && it >= mainFocal * (teleZoom * 0.78f)
            } == true
            options.add(
                LensOption(
                    id = "teleHigh",
                    label = "${teleZoom.toInt()}x",
                    zoomRatio = teleZoom,
                    focalLengthMm = mainFocal?.let { it * teleZoom },
                    isPhysicalCamera = hasTeleOptical,
                    zoomKind = if (hasTeleOptical) ZoomKind.OPTICAL else ZoomKind.DIGITAL
                )
            )
        }

        return options
    }

    fun classifyZoom(zoomRatio: Float, lensOptions: List<LensOption>): ZoomKind {
        val matchingLens = lensOptions.firstOrNull {
            abs(it.zoomRatio - zoomRatio) <= 0.08f
        }
        if (matchingLens != null) return matchingLens.zoomKind
        return if (abs(zoomRatio - 1f) <= 0.05f) ZoomKind.OPTICAL else ZoomKind.DIGITAL
    }
}

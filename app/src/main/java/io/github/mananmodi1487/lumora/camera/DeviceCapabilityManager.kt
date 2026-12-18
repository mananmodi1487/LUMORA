package io.github.mananmodi1487.lumora.camera

import android.content.Context
import android.graphics.ImageFormat
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CameraMetadata
import android.os.Build
import io.github.mananmodi1487.lumora.domain.model.CameraSensorCapability
import io.github.mananmodi1487.lumora.domain.model.DeviceCameraCapabilities
import io.github.mananmodi1487.lumora.domain.model.LensOption
import io.github.mananmodi1487.lumora.domain.model.PhysicalLensDetail
import io.github.mananmodi1487.lumora.domain.model.ZoomKind
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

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
        val supportsDepthOutput = capabilities.contains(
            CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_DEPTH_OUTPUT
        )
        val availableApertures = chars.get(CameraCharacteristics.LENS_INFO_AVAILABLE_APERTURES)
            ?.toList()
            ?.filter { it > 0f }
            ?.distinct()
            ?.sorted()
            ?: emptyList()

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

        val mainFocal = focalLengths.firstOrNull()
        val mainSensorSize = chars.get(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE)
        val mainEq35 = computeEquivalent35mm(mainFocal, mainSensorSize?.width, mainSensorSize?.height)
        val physicalDetails = mutableListOf<PhysicalLensDetail>()
        val physicalFocals = mutableListOf<Float>()
        for (pid in physicalIds) {
            runCatching {
                val pChars = manager.getCameraCharacteristics(pid)
                val pFocal = pChars.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)?.firstOrNull()
                if (pFocal != null && pFocal > 0f) {
                    val pSensorSize = pChars.get(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE)
                    val pEq35 = computeEquivalent35mm(pFocal, pSensorSize?.width, pSensorSize?.height)
                    physicalFocals.add(pFocal)
                    val ratio = when {
                        pEq35 != null && mainEq35 != null && mainEq35 > 0f -> pEq35 / mainEq35
                        mainFocal != null && mainFocal > 0f -> pFocal / mainFocal
                        else -> 1f
                    }
                    physicalDetails.add(
                        PhysicalLensDetail(
                            cameraId = pid,
                            focalLengthMm = pFocal,
                            equivalentZoomRatio = ratio,
                            equivalent35mmFocalLengthMm = pEq35
                        )
                    )
                }
            }
        }

        val evRange = chars.get(CameraCharacteristics.CONTROL_AE_COMPENSATION_RANGE)
        val evStep = chars.get(CameraCharacteristics.CONTROL_AE_COMPENSATION_STEP)?.toFloat() ?: 0.33f

        val zoomRange = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            chars.get(CameraCharacteristics.CONTROL_ZOOM_RATIO_RANGE)
        } else {
            null
        }
        val maxDigitalZoom = (chars.get(CameraCharacteristics.SCALER_AVAILABLE_MAX_DIGITAL_ZOOM) ?: 1f)
            .coerceAtLeast(1f)
        val resolvedMinZoom = (zoomRange?.lower ?: 1f).coerceAtLeast(0.4f)
        val resolvedMaxZoom = maxOf(
            zoomRange?.upper ?: 1f,
            maxDigitalZoom
        ).coerceAtLeast(resolvedMinZoom)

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
            physicalLenses = physicalDetails.sortedBy { it.focalLengthMm },
            evRangeMin = evRange?.lower ?: -6,
            evRangeMax = evRange?.upper ?: 6,
            evStep = evStep,
            minZoomRatio = resolvedMinZoom,
            maxZoomRatio = resolvedMaxZoom,
            maxDigitalZoom = maxDigitalZoom,
            supportsDepthOutput = supportsDepthOutput,
            availableApertures = availableApertures
        )
    }

    /**
     * Separates true physical/optical lens buttons from digital zoom.
     * NEVER advertises an optical ultra-wide button solely because `minZoom <= 0.72f`;
     * requires logical multi-camera metadata backed by actual physical camera focal lengths.
     */
    fun buildLensOptions(
        sensor: CameraSensorCapability?,
        minZoom: Float,
        maxZoom: Float
    ): List<LensOption> {
        val options = mutableListOf<LensOption>()
        val mainFocal = sensor?.supportedFocalLengthsMm?.firstOrNull()
        val physicalLenses = sensor?.physicalLenses.orEmpty()
        val physicalFocals = sensor?.physicalFocalLengthsMm.orEmpty()
        val isVerifiedMultiCamera = sensor?.supportsLogicalMultiCamera == true &&
            (physicalLenses.size >= 2 || physicalFocals.size >= 2 || sensor.physicalCameraIds.size >= 2)

        // Resolve the physical main lens baseline (closest to 1.0x or median focal length)
        val mainPhysical = physicalLenses.minByOrNull { abs(it.equivalentZoomRatio - 1f) }
        val mainRefFocal = mainPhysical?.focalLengthMm ?: mainFocal
        val mainRefEq35 = mainPhysical?.equivalent35mmFocalLengthMm

        fun lensRatioRelativeToMain(lens: PhysicalLensDetail): Float = when {
            lens.equivalent35mmFocalLengthMm != null && mainRefEq35 != null && mainRefEq35 > 0f ->
                lens.equivalent35mmFocalLengthMm / mainRefEq35
            mainRefFocal != null && mainRefFocal > 0f -> lens.focalLengthMm / mainRefFocal
            else -> lens.equivalentZoomRatio
        }

        // Ultra-wide: ONLY expose optical UW when backed by verified physical camera metadata
        if (isVerifiedMultiCamera && minZoom < 0.92f) {
            val verifiedUw = physicalLenses
                .filter { lens -> lensRatioRelativeToMain(lens) <= 0.78f }
                .minByOrNull { lensRatioRelativeToMain(it) }
                ?: if (physicalLenses.isEmpty() && mainRefFocal != null && mainRefFocal > 0f) {
                    physicalFocals.firstOrNull { it <= mainRefFocal * 0.78f }?.let { uwF ->
                        PhysicalLensDetail(cameraId = "", focalLengthMm = uwF, equivalentZoomRatio = uwF / mainRefFocal)
                    }
                } else null

            if (verifiedUw != null) {
                val computedRatio = lensRatioRelativeToMain(verifiedUw)
                    .coerceIn(minZoom.coerceAtLeast(0.4f), 0.92f)
                val rounded = ((computedRatio * 10f).roundToInt() / 10f).coerceIn(0.4f, 0.9f)
                options.add(
                    LensOption(
                        id = "uw",
                        label = formatZoomLabel(rounded),
                        zoomRatio = minZoom.coerceAtLeast(0.4f),
                        focalLengthMm = verifiedUw.focalLengthMm,
                        isPhysicalCamera = true,
                        physicalCameraId = verifiedUw.cameraId.ifEmpty { null },
                        zoomKind = ZoomKind.OPTICAL
                    )
                )
            }
        }

        options.add(
            LensOption(
                id = "wide",
                label = "1x",
                zoomRatio = 1f.coerceIn(minZoom, maxZoom),
                focalLengthMm = mainRefFocal,
                isPhysicalCamera = true,
                physicalCameraId = mainPhysical?.cameraId?.ifEmpty { null } ?: sensor?.cameraId,
                zoomKind = ZoomKind.OPTICAL
            )
        )

        // Telephoto: ONLY expose optical telephoto buttons when backed by verified physical cameras
        if (isVerifiedMultiCamera && mainRefFocal != null && mainRefFocal > 0f) {
            val teleDetails = if (physicalLenses.isNotEmpty()) {
                physicalLenses.filter { lensRatioRelativeToMain(it) >= 1.55f }
            } else {
                physicalFocals.filter { it >= mainRefFocal * 1.55f }.map {
                    PhysicalLensDetail(cameraId = "", focalLengthMm = it, equivalentZoomRatio = it / mainRefFocal)
                }
            }.sortedBy { lensRatioRelativeToMain(it) }

            val addedRatios = mutableListOf(1f)
            for (tele in teleDetails) {
                val rawRatio = lensRatioRelativeToMain(tele)
                val roundedRatio = when {
                    rawRatio >= 8.5f -> 10f
                    rawRatio >= 4.2f -> (rawRatio.roundToInt()).toFloat()
                    rawRatio >= 2.6f -> 3f
                    else -> 2f
                }
                if (roundedRatio <= maxZoom + 0.1f && addedRatios.none { abs(it - roundedRatio) < 0.45f }) {
                    addedRatios.add(roundedRatio)
                    options.add(
                        LensOption(
                            id = "tele_${roundedRatio.toInt()}x",
                            label = "${roundedRatio.toInt()}x",
                            zoomRatio = roundedRatio.coerceAtMost(maxZoom),
                            focalLengthMm = tele.focalLengthMm,
                            isPhysicalCamera = true,
                            physicalCameraId = tele.cameraId.ifEmpty { null },
                            zoomKind = ZoomKind.OPTICAL
                        )
                    )
                }
            }
        }

        return options
    }

    private fun computeEquivalent35mm(
        focalLengthMm: Float?,
        sensorWidthMm: Float?,
        sensorHeightMm: Float?
    ): Float? {
        if (focalLengthMm == null || focalLengthMm <= 0f) return null
        if (sensorWidthMm == null || sensorHeightMm == null || sensorWidthMm <= 0f || sensorHeightMm <= 0f) {
            return null
        }
        val sensorDiagMm = sqrt(sensorWidthMm * sensorWidthMm + sensorHeightMm * sensorHeightMm)
        if (sensorDiagMm <= 0f) return null
        return focalLengthMm * (43.2666f / sensorDiagMm)
    }

    /**
     * Generates convenient digital zoom quick-jump stops up to the hardware's TRUE [maxZoom]
     * without labeling them optical and without artificially capping at 4x or 5x.
     */
    fun buildDigitalZoomStops(maxZoom: Float, opticalRatios: List<Float>): List<Float> {
        val candidates = listOf(2f, 5f, 10f, 20f, 30f, 50f, 100f)
        val filtered = candidates.filter { stop ->
            stop > 1.05f &&
                stop <= maxZoom + 0.05f &&
                opticalRatios.none { abs(it - stop) < 0.35f }
        }.toMutableList()
        // Ensure true hardware maximum is always reachable as a quick stop if noticeably above the last candidate
        val last = filtered.lastOrNull() ?: 1f
        if (maxZoom >= 1.8f && maxZoom - last >= maxOf(0.5f, last * 0.25f) &&
            opticalRatios.none { abs(it - maxZoom) < 0.35f }
        ) {
            filtered.add(maxZoom)
        }
        return if (filtered.size <= 4) {
            filtered
        } else {
            // Keep first, evenly sampled middle stops, and the true hardware max
            listOf(filtered.first(), filtered[filtered.size / 2], filtered.last()).distinct()
        }
    }

    fun classifyZoom(zoomRatio: Float, lensOptions: List<LensOption>): ZoomKind {
        val matchingLens = lensOptions.firstOrNull {
            abs(it.zoomRatio - zoomRatio) <= 0.08f
        }
        if (matchingLens != null) return matchingLens.zoomKind
        return if (abs(zoomRatio - 1f) <= 0.05f) ZoomKind.OPTICAL else ZoomKind.DIGITAL
    }

    private fun formatZoomLabel(ratio: Float): String {
        val roundedInt = ratio.roundToInt()
        return if (abs(ratio - roundedInt) < 0.05f) "${roundedInt}x" else String.format("%.1fx", ratio)
    }
}

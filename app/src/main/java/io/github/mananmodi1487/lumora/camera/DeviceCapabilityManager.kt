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
        val maxTorchLevel = if (supportsFlash && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            (chars.get(CameraCharacteristics.FLASH_INFO_STRENGTH_MAXIMUM_LEVEL) ?: 1).coerceAtLeast(1)
        } else {
            1
        }
        val defaultTorchLevel = if (supportsFlash && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            (chars.get(CameraCharacteristics.FLASH_INFO_STRENGTH_DEFAULT_LEVEL) ?: 1)
                .coerceIn(1, maxTorchLevel)
        } else {
            1
        }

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
        val physicalDetails = mutableListOf<PhysicalLensDetail>()
        val physicalFocals = mutableListOf<Float>()
        for (pid in physicalIds) {
            runCatching {
                val pChars = manager.getCameraCharacteristics(pid)
                val pFocal = pChars.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)?.firstOrNull()
                if (pFocal != null && pFocal > 0f) {
                    physicalFocals.add(pFocal)
                    val ratio = if (mainFocal != null && mainFocal > 0f) pFocal / mainFocal else 1f
                    physicalDetails.add(
                        PhysicalLensDetail(
                            cameraId = pid,
                            focalLengthMm = pFocal,
                            equivalentZoomRatio = ratio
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
            maxTorchStrengthLevel = maxTorchLevel,
            defaultTorchStrengthLevel = defaultTorchLevel,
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
     * Never invents optical labels for digital crop and never artificially caps maxZoom at 4x or 5x.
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
        val hasMultiPhysical = physicalFocals.size >= 2 ||
            (sensor?.supportsLogicalMultiCamera == true && (sensor.physicalCameraIds.size >= 2))

        if (minZoom <= 0.72f) {
            val ultraRatio = minZoom.coerceAtLeast(0.4f)
            val rounded = ((ultraRatio * 10f).roundToInt() / 10f)
            val uwDetail = physicalLenses.minByOrNull { it.focalLengthMm }
            options.add(
                LensOption(
                    id = "uw",
                    label = formatZoomLabel(rounded),
                    zoomRatio = ultraRatio,
                    focalLengthMm = uwDetail?.focalLengthMm ?: mainFocal?.let { it * ultraRatio },
                    isPhysicalCamera = true,
                    physicalCameraId = uwDetail?.cameraId,
                    zoomKind = ZoomKind.OPTICAL
                )
            )
        }

        options.add(
            LensOption(
                id = "wide",
                label = "1x",
                zoomRatio = 1f.coerceIn(minZoom, maxZoom),
                focalLengthMm = mainFocal,
                isPhysicalCamera = true,
                physicalCameraId = sensor?.cameraId,
                zoomKind = ZoomKind.OPTICAL
            )
        )

        // Add optical telephoto buttons strictly when backed by real physical focal lengths
        if (hasMultiPhysical && mainFocal != null && mainFocal > 0f) {
            val teleDetails = if (physicalLenses.isNotEmpty()) {
                physicalLenses.filter { it.focalLengthMm >= mainFocal * 1.55f }
            } else {
                physicalFocals.filter { it >= mainFocal * 1.55f }.map {
                    PhysicalLensDetail(cameraId = "", focalLengthMm = it, equivalentZoomRatio = it / mainFocal)
                }
            }.sortedBy { it.focalLengthMm }

            val addedRatios = mutableListOf(1f)
            for (tele in teleDetails) {
                val rawRatio = tele.focalLengthMm / mainFocal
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

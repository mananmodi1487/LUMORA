package io.github.mananmodi1487.lumora.domain.model

import androidx.compose.runtime.Immutable

enum class DeviceRamTier(val label: String) {
    LOW("Low RAM (< 3 GB)"),
    STANDARD("Standard RAM (3–5.5 GB)"),
    HIGH("High RAM (6+ GB)")
}

@Immutable
data class PhysicalLensDetail(
    val cameraId: String,
    val focalLengthMm: Float,
    val equivalentZoomRatio: Float
)

@Immutable
data class CameraSensorCapability(
    val cameraId: String,
    val lensFacing: Int,
    val facingLabel: String,
    val hardwareLevelLabel: String,
    val supportsManualSensor: Boolean,
    val isoMin: Int?,
    val isoMax: Int?,
    val exposureTimeMinNs: Long?,
    val exposureTimeMaxNs: Long?,
    val supportsManualFocus: Boolean,
    val minimumFocusDistance: Float,
    val supportsRawDng: Boolean,
    val supportsFlash: Boolean,
    val maxTorchStrengthLevel: Int = 1,
    val defaultTorchStrengthLevel: Int = 1,
    val supportsAutofocus: Boolean,
    val supportedFocalLengthsMm: List<Float>,
    val maxPhotoWidth: Int,
    val maxPhotoHeight: Int,
    val supportedFpsRanges: List<Pair<Int, Int>>,
    val supportsVideoStabilization: Boolean,
    val supportsOis: Boolean,
    val supportsLogicalMultiCamera: Boolean,
    val physicalCameraIds: List<String>,
    val physicalFocalLengthsMm: List<Float> = emptyList(),
    val physicalLenses: List<PhysicalLensDetail> = emptyList(),
    val evRangeMin: Int,
    val evRangeMax: Int,
    val evStep: Float,
    val minZoomRatio: Float = 1f,
    val maxZoomRatio: Float = 4f,
    val maxDigitalZoom: Float = 4f,
    val supportsDepthOutput: Boolean = false,
    val availableApertures: List<Float> = emptyList()
) {
    val supportsAdjustableAperture: Boolean
        get() = availableApertures.size >= 2

    val supportsTorchStrength: Boolean
        get() = supportsFlash && maxTorchStrengthLevel > 1

    val maxMegapixelsText: String
        get() = if (maxPhotoWidth > 0 && maxPhotoHeight > 0) {
            val mp = (maxPhotoWidth.toLong() * maxPhotoHeight.toLong()) / 1_000_000.0
            String.format("%.1f MP (%d×%d)", mp, maxPhotoWidth, maxPhotoHeight)
        } else {
            "Unknown"
        }

    val manualControlExplanation: String
        get() = if (supportsManualSensor) {
            "Full Camera2 MANUAL_SENSOR supported (ISO ${isoMin ?: "?"}–${isoMax ?: "?"})."
        } else {
            "Manual ISO & shutter disabled: device camera reports $hardwareLevelLabel level without Camera2 MANUAL_SENSOR capability."
        }
}

@Immutable
data class DeviceCameraCapabilities(
    val sensors: List<CameraSensorCapability> = emptyList(),
    val backCamera: CameraSensorCapability? = null,
    val frontCamera: CameraSensorCapability? = null,
    val totalRamMb: Long = 4096L,
    val ramTier: DeviceRamTier = DeviceRamTier.STANDARD,
    val extensions: CameraExtensionCapabilities = CameraExtensionCapabilities(),
    val detectedAtMs: Long = 0L
) {
    fun forFacing(isFront: Boolean): CameraSensorCapability? =
        if (isFront) frontCamera else backCamera
}

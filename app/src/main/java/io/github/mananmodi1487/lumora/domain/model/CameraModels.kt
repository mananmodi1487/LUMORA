package io.github.mananmodi1487.lumora.domain.model

import androidx.compose.runtime.Immutable

enum class CameraMode(val label: String) {
    PHOTO("Photo"),
    PORTRAIT("Portrait"),
    NIGHT("Night"),
    VIDEO("Video"),
    PRO("Pro")
}

enum class CapturePriority(
    val label: String,
    val shortLabel: String,
    val subtitle: String,
    val defaultJpegQuality: Int
) {
    EVERYDAY_FAST(
        label = "Everyday Fast (~12 MP)",
        shortLabel = "FAST",
        subtitle = "Minimizes shutter latency with recommended ~12 MP binned output, single-frame capture, and JPEG 95.",
        defaultJpegQuality = 95
    ),
    PRO_HIGH_RES(
        label = "Pro High Resolution",
        shortLabel = "HI-RES",
        subtitle = "Uses the highest supported sensor resolution and maximize-quality pipeline. Takes noticeably longer to capture and save.",
        defaultJpegQuality = 98
    )
}

enum class AspectRatioMode(val label: String, val ratioValue: Float) {
    RATIO_4_3("4:3", 4f / 3f),
    RATIO_16_9("16:9", 16f / 9f),
    RATIO_1_1("1:1", 1f)
}

/**
 * Photo flash mode strictly for still image capture (`ImageCapture.flashMode`).
 * Continuous illumination is intentionally separated into [TorchState].
 */
enum class FlashModeOption(val label: String) {
    OFF("Off"),
    AUTO("Auto"),
    ON("On")
}

@Immutable
data class TorchState(
    val enabled: Boolean = false,
    val strengthLevel: Int = 1,
    val maxStrengthLevel: Int = 1,
    val defaultStrengthLevel: Int = 1
) {
    val supportsVariableStrength: Boolean
        get() = maxStrengthLevel > 1
}

enum class TimerOption(val seconds: Int, val label: String) {
    OFF(0, "Off"),
    SEC_3(3, "3s"),
    SEC_10(10, "10s")
}

enum class GridOverlayMode(val label: String) {
    NONE("Off"),
    THIRDS("3×3"),
    GOLDEN("Phi"),
    SQUARE("1:1")
}

enum class WhiteBalancePreset(val label: String, val awbMode: Int, val kelvinApprox: Int) {
    AUTO("AWB", 1, 5500),
    DAYLIGHT("5600K", 5, 5600),
    CLOUDY("6500K", 6, 6500),
    TUNGSTEN("3200K", 3, 3200),
    FLUORESCENT("4200K", 2, 4200),
    SHADE("7500K", 8, 7500)
}

enum class VideoQualityOption(val label: String, val shortLabel: String, val width: Int, val height: Int) {
    HD_720P("720p", "HD", 1280, 720),
    FHD_1080P("1080p", "FHD", 1920, 1080),
    UHD_4K("4K", "UHD", 3840, 2160)
}

enum class ExportQuality(val label: String, val jpegQuality: Int) {
    STANDARD("Balanced (90%)", 90),
    HIGH("High (95%)", 95),
    MASTER("Master (100%)", 100)
}

enum class ZoomKind {
    OPTICAL,
    DIGITAL
}

@Immutable
data class LensOption(
    val id: String,
    val label: String,
    val zoomRatio: Float,
    val focalLengthMm: Float? = null,
    val isPhysicalCamera: Boolean = false,
    val physicalCameraId: String? = null,
    val zoomKind: ZoomKind = ZoomKind.OPTICAL
)

enum class FocusStatus {
    CONTINUOUS,
    FOCUSING,
    LOCKED,
    MANUAL
}

@Immutable
data class ProControlsState(
    val manualExposureEnabled: Boolean = false,
    val iso: Int = 200,
    val shutterSpeedNs: Long = 10_000_000L, // 1/100s
    val manualFocusEnabled: Boolean = false,
    val focusDistanceDiopters: Float = 0f,
    val whiteBalancePreset: WhiteBalancePreset = WhiteBalancePreset.AUTO,
    val exposureCompensationIndex: Int = 0,
    val aeLocked: Boolean = false,
    val afLocked: Boolean = false,
    val awbLocked: Boolean = false,
    val showHistogram: Boolean = false,
    val showLevelIndicator: Boolean = false,
    val focusPeakingEnabled: Boolean = false,
    val hdrModeEnabled: Boolean = true,
    val rawDngEnabled: Boolean = false,
    val proHighResolutionEnabled: Boolean = false
)

@Immutable
data class VideoControlsState(
    val quality: VideoQualityOption = VideoQualityOption.FHD_1080P,
    val targetFps: Int = 30,
    val stabilizationEnabled: Boolean = true,
    val includeAudio: Boolean = true,
    val isRecording: Boolean = false,
    val recordingDurationSec: Long = 0L,
    val showExtendedHud: Boolean = true
)

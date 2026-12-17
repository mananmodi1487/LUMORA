package io.github.mananmodi1487.lumora.domain.model

import androidx.compose.runtime.Immutable

enum class CameraMode(val label: String) {
    AUTO("PHOTO"),
    PORTRAIT("PORTRAIT"),
    NIGHT("NIGHT"),
    MOON("MOON"),
    VIDEO("VIDEO"),
    PRO("PRO")
}

enum class CapturePriority(
    val label: String,
    val shortLabel: String,
    val subtitle: String,
    val defaultJpegQuality: Int
) {
    SPEED(
        label = "Speed (Default)",
        shortLabel = "FAST",
        subtitle = "Minimize capture latency with full-res JPEG 95 output for responsive shooting.",
        defaultJpegQuality = 95
    ),
    PRO_QUALITY(
        label = "Pro Quality",
        shortLabel = "MAX",
        subtitle = "Maximize multi-stage frame quality with user-selected JPEG compression up to 100.",
        defaultJpegQuality = 100
    )
}

enum class AspectRatioMode(val label: String, val ratioValue: Float) {
    RATIO_4_3("4:3", 4f / 3f),
    RATIO_16_9("16:9", 16f / 9f),
    RATIO_1_1("1:1", 1f)
}

enum class FlashModeOption(val label: String) {
    OFF("OFF"),
    AUTO("AUTO"),
    ON("ON"),
    TORCH("TORCH")
}

enum class TimerOption(val seconds: Int, val label: String) {
    OFF(0, "OFF"),
    SEC_3(3, "3s"),
    SEC_10(10, "10s")
}

enum class GridOverlayMode(val label: String) {
    NONE("OFF"),
    THIRDS("3×3"),
    GOLDEN("PHI"),
    SQUARE("1:1")
}

enum class WhiteBalancePreset(val label: String, val awbMode: Int, val kelvinApprox: Int) {
    AUTO("AUTO", 1, 5500),
    DAYLIGHT("DAY", 5, 5600),
    CLOUDY("CLD", 6, 6500),
    TUNGSTEN("TUNG", 3, 3200),
    FLUORESCENT("FLUO", 2, 4200),
    SHADE("SHADE", 8, 7500)
}

enum class VideoQualityOption(val label: String, val width: Int, val height: Int) {
    HD_720P("720p", 1280, 720),
    FHD_1080P("1080p", 1920, 1080),
    UHD_4K("4K", 3840, 2160)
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
    val zoomKind: ZoomKind = ZoomKind.OPTICAL
)

enum class SuperResScale(val factor: Int, val label: String) {
    X2(2, "2×"),
    X4(4, "4×")
}

@Immutable
data class SuperResConfig(
    val aiSuperResEnabled: Boolean = false,
    val targetScale: SuperResScale = SuperResScale.X2,
    val burstFrameCount: Int = 8,
    val modelLoaded: Boolean = false,
    val modelCompatible: Boolean = false,
    val modelName: String? = null,
    val modelStatusMessage: String = "AI model not installed"
)

@Immutable
data class MoonModeState(
    val burstFrames: Int = 10,
    val stabilityScore: Float = 0.85f,
    val isStableForCapture: Boolean = true,
    val moonSceneDetected: Boolean = false,
    val moonConfidence: Float = 0f,
    val circularityScore: Float = 0f,
    val edgeConsistencyScore: Float = 0f,
    val sceneContrastScore: Float = 0f,
    val detectionReason: String = "",
    val lastAlignmentQuality: Float? = null,
    val highlightProtectionEnabled: Boolean = true,
    val aiEnhanceEnabled: Boolean = false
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
    val showLevelIndicator: Boolean = true,
    val focusPeakingEnabled: Boolean = false,
    val hdrModeEnabled: Boolean = true,
    val rawDngEnabled: Boolean = false
)

@Immutable
data class VideoControlsState(
    val quality: VideoQualityOption = VideoQualityOption.FHD_1080P,
    val targetFps: Int = 30,
    val stabilizationEnabled: Boolean = true,
    val includeAudio: Boolean = true,
    val isRecording: Boolean = false,
    val recordingDurationSec: Long = 0L
)

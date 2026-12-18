# LUMORA — Performance & Architecture Notes

This document summarizes the key camera pipeline, memory, and UI responsiveness choices in LUMORA. Runtime FPS, bind latency, shutter-to-capture, processing, capture-to-save duration, and heap usage vary by physical hardware and are measured on-device via the `BuildConfig.DEBUG` Diagnostics HUD rather than fabricated in documentation.

## 1. CameraX Pipeline Separation (`LumoraCameraController.kt`)
- **Everyday Photo Mode (Default):** Binds only `Preview` + `ImageCapture` (zero background `ImageAnalysis`) with `CAPTURE_MODE_MINIMIZE_LATENCY`, ~12 MP binned output (`4000×3000` / `4000×2250`), single-frame capture, and JPEG 95.
- **Pro High Resolution (Opt-In):** Enabled explicitly on `ProCameraScreen` or in Settings; switches to `HIGHEST_AVAILABLE_STRATEGY` + `CAPTURE_MODE_MAXIMIZE_QUALITY` with a visible notice that capture takes longer.
- **Video Mode:** Binds only `Preview` + `VideoCapture`.
- **Conditional Analysis:** Throttled `ImageAnalysis` (`320×240`, `STRATEGY_KEEP_ONLY_LATEST`) attaches only when Live Histogram or Focus Peaking is explicitly enabled.
- **Zero Unnecessary Rebinds:** Zoom, flash mode, and continuous torch update active session controls directly without tearing down or restarting the camera pipeline.

## 2. Live Look Preview Parity
- All 12 built-in looks (`Original`, `Natural`, `Clean`, `Warm Portrait`, `Golden Hour`, `Soft Matte`, `Film 400`, `Cinematic`, `Vivid`, `Cool Night`, `Monochrome`, `Noir`) use deterministic parameters shared across preview and saved output.
- On API 31+, `CameraViewModel.applyPreviewLookEffect()` applies the look matrix via GPU `RenderEffect` (switching `PreviewView` to `COMPATIBLE` mode when a non-Original look is active) with zero CPU bitmap readbacks per frame.
- `LookThumbnailGenerator` captures one downsampled snapshot (~148 px) from the live preview to render cached thumbnails for the Looks carousel on `Dispatchers.Default`.

## 3. State Isolation & Motion
- High-frequency flows (`telemetry`, `focusStatus`, `levelReading`, `liveStatsFlow`, `focusPeakingOverlay`, `diagnosticsFlow`) are separated from `CameraUiState` (`@Immutable`).
- Animations respect system reduced-motion settings via `ValueAnimator.areAnimatorsEnabled()`.
- ONNX Runtime, AI Super-Resolution upscaling, and Moon Mode have been removed completely to keep startup instant, APK size lean, and photography honest.

## 4. Debug Instrumentation (`BuildConfig.DEBUG`)
The optional Developer Performance HUD displays live measured values only in debug builds:
- Preview resolution & FPS
- Camera bind duration (ms)
- `ImageAnalysis` status & duration (ms)
- Shutter-to-capture, processing, and capture-to-save durations (ms)
- Dropped UI frames (`Window.OnFrameMetricsAvailableListener` on API 24+)
- Java heap usage & last camera/processing error

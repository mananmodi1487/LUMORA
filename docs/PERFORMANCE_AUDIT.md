# LUMORA V0.3 — Performance & Architecture Audit

This document records the concrete code-level bottlenecks identified across the LUMORA Android and Rust codebase prior to the V0.3 optimization pass, along with the implemented architectural fixes. Every finding below was verified directly by inspecting the source files; runtime FPS, bind latency, capture-to-save duration, and heap/RSS numbers vary by physical hardware and are measured live on-device via the `BuildConfig.DEBUG` Diagnostics HUD rather than fabricated in documentation.

---

## 1. CameraX Pipeline & Preview Latency (`LumoraCameraController.kt`)

| Finding | Location | Root Cause & Impact | V0.3 Resolution |
| --- | --- | --- | --- |
| **Unconditional `ImageAnalysis` binding** | `LumoraCameraController.bindCamera` | Every mode (`AUTO`, `PORTRAIT`, `NIGHT`, `VIDEO`, `MOON`) bound a `640×480` `ImageAnalysis` stream alongside `Preview` + `ImageCapture`/`VideoCapture`, performing continuous YUV-to-RGB pixel reads (`80ms` / ~12.5 Hz) even when Histogram, Focus Peaking, and Moon Detection were off. | Split into clean pipelines: Normal `PHOTO` (`AUTO`/`PORTRAIT`/`NIGHT`) binds **only `Preview` + `ImageCapture`**; `VIDEO` binds **only `Preview` + `VideoCapture`**; `ImageAnalysis` (`320×240`, `STRATEGY_KEEP_ONLY_LATEST`) attaches **only** when Histogram, Focus Peaking, or `MOON` mode is active. |
| **Expensive Preview ISP requests** | `LumoraCameraController.bindCamera` | Applied `EDGE_MODE_HIGH_QUALITY` and `NOISE_REDUCTION_MODE_HIGH_QUALITY` to every live `Preview` stream frame, adding ISP shader/spatial pass latency. | Switched live `Preview` to `EDGE_MODE_FAST` and `NOISE_REDUCTION_MODE_FAST` while preserving full-resolution still quality on `ImageCapture`. |
| **Fixed 1080p Preview resolution** | `LumoraCameraController.bindCamera` | Always targeted `1920×1080` / `1440×1080` preview regardless of `MemoryBudgetManager` device tier. | Select preview size adaptively: target **720p** (`1280×720` / `960×720`) on `LOW`/`STANDARD` RAM devices and **1080p** (`1920×1080` / `1440×1080`) on `HIGH` RAM devices, completely decoupled from still capture (`HIGHEST_AVAILABLE_STRATEGY`). |
| **Single slow capture priority** | `LumoraCameraController.bindCamera` | Hardcoded `CAPTURE_MODE_MAXIMIZE_QUALITY` + JPEG `100` for every standard photo, increasing shutter-to-save latency. | Added user-selectable `CapturePriority`: **Speed (Default)** (`CAPTURE_MODE_MINIMIZE_LATENCY`, JPEG `95`) and **Pro Quality** (`CAPTURE_MODE_MAXIMIZE_QUALITY`, user-selected JPEG quality up to `100`). |
| **30fps telemetry `StateFlow` churn** | `onCaptureCompleted` callback | Mutated `_telemetry.value = cur.copy(...)` on nearly every Camera2 preview frame whenever sensor ISO/exposure jittered slightly. | Throttled continuous telemetry emissions to **~3.3 Hz (`300ms`)** while pushing discrete AF state, resolution, and FPS window updates cleanly. |
| **Excessive analysis polling** | `ImageAnalysis` analyzer | Polled at `80ms` (`12.5 Hz`) uniformly. | Differentiated throttling: **Histogram (`2–4 Hz` / `330ms`)**, **Moon detection (`1–2 Hz` / `600ms`)**, **Focus Peaking (`~4–5 Hz` / `220ms`)**. |

---

## 2. ViewModel State & Threading (`CameraViewModel.kt`)

| Finding | Location | Root Cause & Impact | V0.3 Resolution |
| --- | --- | --- | --- |
| **High-frequency `combine(telemetry, _uiState)` loop** | `CameraViewModel.init` | Re-evaluated `buildLensOptions(...)` on the Main thread on every `_uiState` or `telemetry` update. | Replaced with `combine` over only `capabilities` + `isFrontCamera` + `zoomMin`/`zoomMax` with `distinctUntilChanged()`. |
| **Sensor stream updating full `CameraUiState`** | `levelReading.collect` & `onLiveAnalysis` | Accelerometer updates and 64-bin histogram arrays copied the monolithic `CameraUiState` (`data class` holding 20+ fields), forcing whole-screen recomposition. | Split high-frequency streams (`liveStatsFlow`, `moonDetectionFlow`, `levelReading`, `telemetry`, `focusStatus`, `diagnosticsFlow`) out of `CameraUiState` and mark UI models `@Immutable`. |
| **Eager ONNX initialization at startup** | `CameraViewModel.init` -> `refreshOnnxModelStatus()` | Synchronously triggered `OrtEnvironment.getEnvironment()` + test inference on Main thread if a `.onnx` file was installed. | Persisted lightweight JSON metadata (`lumora_sr_model.meta.json`) on import; startup reads cached file metadata on `Dispatchers.IO` with **zero ONNX Runtime initialization** until explicit model import or SR enhancement. |
| **Stale zoom closure in pinch gesture** | `CameraHomeScreen` `pointerInput(Unit)` | Captured initial `uiState.zoomRatio` inside `pointerInput(Unit)` lambda instead of current zoom. | Added atomic `CameraViewModel.zoomBy(factor)` so pinch-to-zoom scales cleanly against live state without re-creating gesture detectors. |

---

## 3. Native Rust Engine, Memory & Analyzer Buffers

| Finding | Location | Root Cause & Impact | V0.3 Resolution |
| --- | --- | --- | --- |
| **Per-frame Focus Peaking rotation copy** | `LiveFrameAnalyzer.buildFocusPeakingOverlay` | Allocated a new `Matrix()` and full `Bitmap.createBitmap(...)` rotation copy on every peaking frame when sensor rotation != 0. | Reuse a single unrotated ARGB peaking `Bitmap` and rotate it at zero-copy cost in Compose via `Modifier.graphicsLayer { rotationZ = ... }`. |
| **Per-frame arrays in Moon detector** | `MultiFrameSuperResEngine.detectMoonSceneCandidate` | Allocated `FloatArray`, two `BooleanArray`s, `IntArray`, and `queue.copyOfRange` on every live Moon detection tick. | Added reusable scratch arrays (`ensureMoonScratch`) guarded cleanly on the single analyzer thread so live Moon detection makes zero large per-frame allocations. |
| **Burst multi-bitmap simultaneous decode** | `MultiFrameSuperResEngine.mergeBurstFromJpegPayloads` | Decoded up to 8 large aligned frames simultaneously in RAM before tiling. | Tightened simultaneous burst frame count caps by RAM tier (`3` on `LOW`, `6` on `STANDARD`, `8` on `HIGH`) while preserving `4x` high-RAM / `2x` bounded-tile drizzle. |
| **Rust JNI & per-pixel hot loop overhead** | `lumora_engine/src/color/mod.rs` & `ffi/mod.rs` | Per-pixel `smoothstep`/`soft_clip`/contrast recomputation and scalar curve lookup inside `process_argb_buffer`, plus unchecked JNI error paths. | Replaced inner-loop `apply_s_curve` + tone mapping evaluation with fast precomputed `256`-entry exposure/WB/tone/contrast LUTs when curves/adjustments allow, and reused thread-local/direct-sized scratch paths while preserving exact parity. |

---

## 4. Jetpack Compose Rendering (`CameraHomeScreen.kt`, `GlassComponents.kt`, `CameraOverlays.kt`)

| Finding | Location | Root Cause & Impact | V0.3 Resolution |
| --- | --- | --- | --- |
| **Monolithic root subscription** | `CameraHomeScreen` lines 133–140 | Collected `telemetry`, `levelReading`, `focusStatus`, `liveStats`, and `focusPeakingBitmap` at the root composable, recomposing top bar, zoom strip, mode switcher, and shutter button on every telemetry tick. | Isolated viewfinder overlays, top readout pill, live histogram card, horizon level, and Moon HUD into fine-grained child composables subscribing only to their own flows. |
| **Per-recomposition `Brush` & `Path` allocations** | `GlassPanel`, `LumoraShutterButton`, `LiveHistogramCard`, `InteractiveCurveEditor` | Instantiated `Brush.verticalGradient`, `Brush.linearGradient`, and `Path()` objects inline inside composable/Canvas draw passes, plus `animateColorAsState` on static icons. | Replaced stacked gradient panels with crisp flat translucent surfaces + `0.75.dp` borders, `remember`ed `Path` objects inside `Canvas` charts/curves, and removed unnecessary per-button `animateColorAsState` churn. |
| **Chrome crowding & dual vertical scrims** | `CameraHomeScreen` | Stacked dual top bars + heavy bottom scrim (`250dp`) + multiple open drawer affordances. | Rebuilt into an edge-to-edge flagship layout: minimal 4-control Top Pill Bar (`Flash`, `Timer`, `Exposure / Pro`, `Settings`), clean tap-to-focus + EV readout, hardware lens zoom selector (`0.5x`/`1x`/`2x`/`3x`), crisp Mode Selector (`PHOTO`, `VIDEO`, `PORTRAIT`, `NIGHT`, `MOON`), swipe-up drawer for Pro / Color / SR studio, and tactile responsive shutter row. |

---

## 5. Debug Instrumentation (`BuildConfig.DEBUG`)

A developer-only diagnostics HUD (toggleable in `BuildConfig.DEBUG` builds, stripped from release builds) reports **live measured values**:
- Live Preview FPS
- Camera Bind duration (ms)
- Frame Analysis duration (ms) & whether `ImageAnalysis` is attached or detached
- Capture-to-Save duration (ms)
- Multi-frame Super-Res / Burst duration (ms)
- Dropped UI frames (`Window.OnFrameMetricsAvailableListener` on API 24+)
- App Java heap usage & `ActivityManager` available system RAM
- Active processing engine (`lumora_engine Rust JNI` vs `Kotlin Deterministic Fallback`)

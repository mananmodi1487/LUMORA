# Changelog

All notable changes to **LUMORA CAMERA** (`io.github.mananmodi1487.lumora`) are documented in this file.

## [0.1.1] — 2026-12-18 (Critical Bugfix, Performance & Size Release)

### Fixed
- **Photo Flash Off/Auto/On:** Removed unconditional `CaptureRequest.CONTROL_AE_MODE_ON` override in `LumoraCameraController.applyProControls()` that blocked CameraX's flash AE modes (`AUTO_FLASH` / `ALWAYS_FLASH`); added explicit `FlashApplyResult` error handling with state rollback, `flashMode: StateFlow<FlashModeOption>` sync, `hasFlashUnit()` guards, manual-exposure `AUTO` flash guard, clean AE restoration when exiting manual exposure, and rear flash preservation across lens flips.
- **Portrait Mode Live Preview Lag:** Removed the slow `PreviewView.bitmap` polling loop and forced `TextureView` mode; switched to CameraX YUV `ImageAnalysis` (`STRATEGY_KEEP_ONLY_LATEST`, `STREAM_MODE`, adaptive RAM-tier cadence, `ImageProxy.close()` on completion) running ML Kit callbacks on a dedicated single-thread background worker with reusable `FloatArray` scratch buffers (omitting `enableRawSizeMask()` in live stream while keeping it for `SINGLE_IMAGE_MODE` still captures), thread-safe double-buffered overlay (`LiveOverlayBuffer` with non-recycling `detach()`), subtle GPU `Modifier.blur` edge softening (API 31+), and automatic overlay teardown when leaving Portrait mode.
- **Portrait Still Photo Quality:** Replaced naive bilinear mask upsampling with edge-aware joint-bilateral guided refinement (`MaskRefinement.guidedUpsample`), resolution-scaled downsampled weighted optical bokeh blur, and low-confidence blur attenuation.
- **Default Look & Restoration Race:** Changed default look from `Natural` to `Original` (`0%` untouched output) across `ColorProfileModels`, `SettingsDataStore`, `CameraViewModel`, and `EditorViewModel`, and added an explicit `isSettingsLoaded` gate across `CameraUiState`, `bindCamera()`, and `CameraPreviewHost` so preview looks are never applied before DataStore restores the user's persisted selection.
- **False Ultra-Wide Lens Detection:** Stopped advertising an optical ultra-wide button solely from `minZoomRatio <= 0.72f`; computed 35mm-equivalent focal lengths from `SENSOR_INFO_PHYSICAL_SIZE` and required `supportsLogicalMultiCamera == true` backed by verified physical camera metadata.
- **CI Workflow Bugs:** Escaped backticks inside the release-notes heredoc and replaced SIGPIPE-prone piped `head` commands in `.github/workflows/android-ci.yml`; switched to safe `--clobber` uploads so prior release assets are never deleted before new uploads succeed.

### Changed
- **APK Size Optimization:** Added `optimizedTesting` R8-minified, resource-shrunk build type with ProGuard rules for JNI/ML Kit/Room/CameraX, optional ABI splits (`arm64-v8a`, `armeabi-v7a`, `x86_64`), and compressed `jniLibs` packaging.
- **iPhone-Style Optical Zoom Control:** Replaced the toggleable arc dial with compact circular verified optical lens buttons (`0.5×`, `1×`, `2×`, `3×` as supported by hardware) where press-and-hold horizontal drag reveals a scrolling precision zoom ruler with hairline ticks, optical dots, live `OPTICAL`/`DIGITAL` micro-label, and haptic detents, collapsing on release and synced directly to CameraX `ZoomState`.
- **CameraX 1.7.0 & 36 Local Looks:** Built on CameraX `1.7.0` with 36 looks across 6 families, favorites, recents, and hold-to-compare preview.

### Removed
- **Complete Torch Removal:** Deleted `TorchState`, `isTorchActive`, `setTorchEnabled()`, `toggleTorch()`, `setTorchStrengthLevel()`, torch strength capability fields, `DeviceCapabilitiesScreen` torch rows, and all Torch icons/controls across camera screens (verified by reflection regression tests).

## [Unreleased] — Camera UX & Imaging Rebuild

### Changed
- **Dedicated Camera Screens:** Split the camera experience into clean `PhotoCameraScreen` (default everyday home), Blackmagic-inspired `VideoCameraScreen` (interactive HUD for `LENS`, `FPS`, `SHUTTER`, `ISO`, `WB`), `LooksScreen` (live preview with real cached snapshot thumbnails), and `ProCameraScreen` (manual ISO, shutter, EV, focus, WB, locks, histogram, focus peaking, opt-in High-Res).
- **12 Coherent Photographic Looks:** Added `Original`, `Natural`, `Clean`, `Warm Portrait`, `Golden Hour`, `Soft Matte`, `Film 400`, `Cinematic`, `Vivid`, `Cool Night`, `Monochrome`, and `Noir` with API 31+ GPU `RenderEffect` live preview parity and persisted selection/intensity.
- **Faster Everyday Capture:** Default Photo mode uses `CAPTURE_MODE_MINIMIZE_LATENCY`, ~12 MP binned output, single-frame capture, and JPEG 95. Max sensor resolution is opt-in via **Pro High Resolution**.
- **Separated Flash & Continuous Torch + Uncapped Zoom:** Strictly separated still-photo `Flash` (`Off`/`Auto`/`On`) from continuous `Torch` (including API 33+ torch strength discovery) and exposed true hardware zoom bounds separating optical physical lenses from digital zoom stops.
- **Neutral Optical Design System:** Updated palette to `#050506`, `#090A0C`, `#17191D`, `#F8F8FA`, `#A5A8AE`, `#FF453A` with neutral white translucent glass and reduced-motion support.

### Removed
- Removed ONNX Runtime dependency (`onnxruntime-android`), `OnnxSuperResInference.kt`, Moon Mode, and AI Super-Resolution upscaling UI/claims.

## [0.1.0] — 2026-12-17 (Initial Open-Source Public Release Setup)

### Added
- **Permanent Package Identity:** Migrated `applicationId` and `namespace` to `io.github.mananmodi1487.lumora` (`versionCode = 1`, `versionName = "0.1.0"`).
- **Open-Source Governance & Licensing:** Added Apache-2.0 `LICENSE`, `NOTICE`, `THIRD_PARTY_NOTICES.md`, `PRIVACY.md`, `SECURITY.md`, `CONTRIBUTING.md`, `CODE_OF_CONDUCT.md`, and `docs/RELEASE_GUIDE.md`.
- **GitHub Actions CI & Public APK Release Workflows:** Added `.github/workflows/android-ci.yml` (Rust + NDK + Gradle unit tests + debug APK artifact) and `.github/workflows/android-release.yml` (tagged `v*` signed universal APK + `SHA256SUMS.txt` GitHub Release).
- **Rust Computational Engine (`lumora_engine`):** Implemented color grading, RGB curves, 8-channel HSL, histogram, image stats, and JNI FFI exports (`RustLumoraProcessingEngine` + `LumoraJniBridge`) with seamless Kotlin fallback when `.so` binaries are absent.
- **Bounded-Tile Memory Budgeting:** Added `MemoryBudgetManager` (`ActivityManager` memory-class & low-RAM gating), `512px` tiled color grading, and strict cancellation without `android:largeHeap`.

# Changelog

All notable changes to **LUMORA CAMERA** (`io.github.mananmodi1487.lumora`) are documented in this file.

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

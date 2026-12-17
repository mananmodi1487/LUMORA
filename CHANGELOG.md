# Changelog

All notable changes to **LUMORA CAMERA** (`io.github.mananmodi1487.lumora`) are documented in this file.

## [0.1.0] — 2026-12-17 (Initial Open-Source Public Release Setup)

### Added
- **Permanent Package Identity:** Migrated `applicationId` and `namespace` to `io.github.mananmodi1487.lumora` (`versionCode = 1`, `versionName = "0.1.0"`).
- **Open-Source Governance & Licensing:** Added Apache-2.0 `LICENSE`, `NOTICE`, `THIRD_PARTY_NOTICES.md`, `PRIVACY.md`, `SECURITY.md`, `CONTRIBUTING.md`, `CODE_OF_CONDUCT.md`, and `docs/RELEASE_GUIDE.md`.
- **GitHub Actions CI & Public APK Release Workflows:** Added `.github/workflows/android-ci.yml` (Rust + NDK + Gradle unit tests + debug APK artifact) and `.github/workflows/android-release.yml` (tagged `v*` signed universal APK + `SHA256SUMS.txt` GitHub Release).
- **Rust Computational Engine (`lumora_engine`):** Implemented Adaptive Natural, Cinematic, Ultra Vibrant, RGB curves, 8-channel HSL, histogram, image stats, and JNI FFI exports (`RustLumoraProcessingEngine` + `LumoraJniBridge`) with honest Kotlin fallback when `.so` binaries are absent.
- **Bounded-Tile Super-Resolution & Memory Budgeting:** Added `MemoryBudgetManager` (`ActivityManager` memory-class & low-RAM gating), `128px`–`256px` drizzle tiling, `512px` tiled color grading, proxy alignment, and strict cancellation without `android:largeHeap`.
- **Strict ONNX Model Validation:** Validates 4D NCHW `[1/-1, 3, H, W]`, `FLOAT32`, RGB `[0..1]` normalization, `2×`–`4×` scale factor, and tile size; displays `"AI model not installed"` when absent.
- **Moon Mode & Camera Pipeline Separation:** Connected-component circularity/edge/contrast lunar disc detection, 8–12 frame burst alignment, and separate 1080p smooth `Preview` vs max-resolution `ImageCapture` + throttled `640×480` `ImageAnalysis`.

<div align="center">
  <img src="app/src/main/res/drawable/ic_lumora_launcher_1797537637305.jpg" alt="LUMORA Camera Logo" width="96" />
  <h1>LUMORA CAMERA</h1>
  <p><strong>Shoot beautifully. Control everything.</strong></p>
  <p>
    100% free, open-source, offline-first computational photography and manual camera app for Android.<br />
    No ads &bull; No subscriptions &bull; No accounts &bull; No cloud uploads &bull; No tracking
  </p>

  <p>
    <a href="https://github.com/mananmodi1487/LUMORA/actions/workflows/android-ci.yml">
      <img src="https://github.com/mananmodi1487/LUMORA/actions/workflows/android-ci.yml/badge.svg" alt="Android CI Status" />
    </a>
    <a href="LICENSE">
      <img src="https://img.shields.io/badge/License-Apache--2.0-blue.svg" alt="Apache-2.0 License" />
    </a>
    <a href="https://github.com/mananmodi1487/LUMORA/releases">
      <img src="https://img.shields.io/badge/Android-7.0%2B%20(API%2024%2B)-3DDC84.svg" alt="Android 7.0+ (API 24+)" />
    </a>
  </p>

  <h3>
    <a href="https://github.com/mananmodi1487/LUMORA/releases">Download APK (GitHub Releases)</a>
    &nbsp;&bull;&nbsp;
    <a href="#building-from-source">Build from Source</a>
    &nbsp;&bull;&nbsp;
    <a href="docs/RELEASE_GUIDE.md">Release &amp; Signing Guide</a>
  </h3>
</div>

---

## Download APK

> **Current Release Status:** **No public APK release is available yet.**  
> Once the maintainer publishes tag `v0.1.0`, the signed universal APK (`LUMORA-v0.1.0-universal.apk`) and its SHA-256 verification file (`SHA256SUMS.txt`) will appear on the [GitHub Releases](https://github.com/mananmodi1487/LUMORA/releases) page.

- **Package ID:** `io.github.mananmodi1487.lumora`
- **Target Version:** `0.1.0` (`versionCode = 1`)
- **Planned Release Asset:** `LUMORA-v0.1.0-universal.apk` + `SHA256SUMS.txt`
- **Minimum Android Version:** Android 7.0 Nougat (API 24)

In the meantime, developers can download the latest CI debug build artifact from [GitHub Actions](https://github.com/mananmodi1487/LUMORA/actions/workflows/android-ci.yml) or [build directly from source](#building-from-source).

---

## Philosophy & Free-Forever Commitment

LUMORA exists to give everyday Android photographers, enthusiasts, and mobile filmmakers genuine photographic tone and hardware control without paywalls or surveillance:

- **100% free forever** — every camera mode, color tool, and processing capability is unlocked.
- **Zero monetization traps** — no ads, no subscriptions, no in-app purchases, no "Pro" lockups.
- **Zero cloud lock-in** — no accounts, no mandatory internet connection, no Gemini/cloud AI calls, and no `INTERNET` permission in `AndroidManifest.xml`.
- **Natural computational look** — deterministic color science and multi-frame alignment rather than synthetic AI face/scene fabrication.

---

## Screenshots

Verified device screenshots will be stored in [`docs/screenshots/`](docs/screenshots/README.md).  
No screenshots are included yet because builds in the current headless environment do not have access to a physical camera sensor or screen capture hardware, and LUMORA does not publish mocked viewfinder images.

---

## Feature Status Matrix

LUMORA strictly distinguishes shipped features from experimental subsystems and upcoming work:

### Implemented

- **CameraX Hardware Pipeline (`LumoraCameraController`)**
  - Dedicated 1080p `PERFORMANCE` `Preview` stream for a sharp, fluid live viewfinder.
  - Separate max-resolution `ImageCapture` pipeline (`HIGHEST_AVAILABLE_STRATEGY`, `CAPTURE_MODE_MAXIMIZE_QUALITY`, JPEG quality 100) for full-sensor stills.
  - Throttled `640×480` `ImageAnalysis` pipeline (`STRATEGY_KEEP_ONLY_LATEST`) for real-time metering, histograms, and focus/level telemetry.
  - Multi-lens switching (wide / ultra-wide / telephoto / front where exposed by Camera2), video capture, flash modes (`OFF`, `ON`, `AUTO`, `TORCH`), capture timer, aspect ratio switcher, rule-of-thirds/golden-ratio grids, and hardware orientation horizon level.
- **Color Grading & Look Studio**
  - Built-in photographic looks including **Adaptive Natural**, **Cinematic**, **Ultra Vibrant**, and monochrome/film-inspired presets.
  - Parametric adjustments: exposure, contrast, highlights, shadows, temperature, tint, vibrance, saturation, clarity, vignette, and film grain.
  - RGB / Luma tonal curves, 8-channel HSL mixer, live RGB/luminance histogram, and image statistics.
  - Custom preset serialization & sharing via local JSON profiles (`ProfileSerialization`).
- **Pro Manual Controls**
  - Manual ISO, shutter exposure duration, manual focus distance slider, white balance presets & Kelvin temperature, and EV exposure compensation (gated transparently against per-device `CameraCharacteristics` capabilities).
- **Bounded-Tile Memory Safety (`MemoryBudgetManager`)**
  - Inspects `ActivityManager.memoryClass`, `isLowRamDevice`, and live `availMem` without relying on `android:largeHeap`.
  - Runs color grading in bounded `512px` tiles (`BitmapProcessingHelper`) and multi-frame drizzle alignment in `128px–256px` tiles with strict cancellation and prompt bitmap/buffer cleanup.
- **Local Gallery & Settings Persistence**
  - On-device Room database + MediaStore gallery preview and DataStore preferences; zero cloud sync.

### Experimental

- **Rust Native Computational Engine (`lumora_engine`)**
  - Complete Rust crate (`lumora_engine/Cargo.toml`) implementing Adaptive Natural, Cinematic, Ultra Vibrant, RGB curves, 8-channel HSL, histogram, image statistics, and JNI FFI (`Java_io_github_mananmodi1487_lumora_processing_LumoraJniBridge_*`).
  - Compiled for `arm64-v8a`, `armeabi-v7a`, and `x86_64` via `./scripts/build_rust_android.sh` and GitHub Actions NDK workflows.
  - **Runtime behavior:** If `liblumora_engine.so` is absent in a local NDK-less build, `RustLumoraProcessingEngine` automatically and honestly falls back to `KotlinLumoraProcessingEngine` and reports runtime status accurately.
- **Moon Mode**
  - Connected-component bright-region detector scoring circularity, edge sharpness, and scene contrast alongside telephoto zoom and 8–12 frame burst alignment. Detection thresholds are actively calibrated across sensors.
- **AI Super-Resolution via Local ONNX Runtime (`OnnxSuperResInference`)**
  - Strictly offline and optional (`com.microsoft.onnxruntime:onnxruntime-android:1.20.0`).
  - Validates imported `.onnx` models for 4D NCHW (`[1/-1, 3, H, W]`), `FLOAT32` tensors, RGB `[0..1]` normalization, and `2×`–`4×` scale factors before executing tiled inference.
  - **No neural network weights are bundled** with LUMORA. If no compatible model is imported by the user, LUMORA displays **"AI model not installed"** and never labels simple upscaling as AI Super-Resolution.

### Planned

- Direct Camera2 `RAW_SENSOR` / DNG capture & 16-bit linear processing path.
- Expanded physical-device calibration profiles for multi-camera switching and Moon Mode tuning.
- Verified real-device screenshot gallery in `docs/screenshots/`.
- Reproducible build metadata for F-Droid distribution.
- Community-contributed translations (`strings.xml`).

---

## System Requirements & Compatibility

| Requirement | Specification |
| --- | --- |
| **Operating System** | Android 7.0 Nougat (API 24) or higher (`targetSdk = 37`) |
| **Supported ABIs** | `arm64-v8a`, `armeabi-v7a`, `x86_64` (native Rust `.so` via NDK; Kotlin engine fallback on all ABIs) |
| **Hardware** | Device with Camera2 / CameraX support |
| **Optional Microphone** | Required only when recording video with audio (`RECORD_AUDIO`) |
| **Network Access** | **None required** (zero internet permissions declared) |

---

## Installation Instructions (Once a Release Is Published)

1. Open [GitHub Releases](https://github.com/mananmodi1487/LUMORA/releases) and download `LUMORA-vX.Y.Z-universal.apk` and `SHA256SUMS.txt`.
2. Verify the download checksum on your computer or Termux:
   ```bash
   sha256sum -c SHA256SUMS.txt
   ```
3. Open the `.apk` file on your Android device.
4. If prompted, tap **Settings** and enable **Allow from this source** ("Install unknown apps") for your browser or file manager.
5. Complete installation and grant **Camera** permission when opening LUMORA.

---

## Building from Source

### Prerequisites

- **JDK 21** (Temurin or OpenJDK 21)
- **Android SDK** (`platforms;android-37`, `build-tools;37.0.0`)
- **Optional (for native Rust engine `.so` binaries):**
  - Rust toolchain (`rustup`) with Android targets:
    ```bash
    rustup target add aarch64-linux-android armv7-linux-androideabi x86_64-linux-android
    cargo install cargo-ndk
    ```
  - Android NDK (for example `27.2.12479018`) with `ANDROID_NDK_HOME` or `$ANDROID_SDK_ROOT/ndk`

### Clone & Build

```bash
git clone https://github.com/mananmodi1487/LUMORA.git
cd LUMORA
```

#### Option A: Build with Native Rust Engine (Recommended for Release/Device Parity)

```bash
chmod +x scripts/build_rust_android.sh
./scripts/build_rust_android.sh
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
```

#### Option B: Build Pure Kotlin/Android Debug APK (Without Rust/NDK)

```bash
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
```

The debug APK is written to:

```text
app/build/outputs/apk/debug/app-debug.apk
```

For signed release builds and GitHub release automation, follow [`docs/RELEASE_GUIDE.md`](docs/RELEASE_GUIDE.md).

---

## Architecture Overview

```text
LUMORA/
├── app/src/main/java/io/github/mananmodi1487/lumora/
│   ├── camera/          # CameraX streams, Camera2 capability discovery, orientation level sensor
│   ├── processing/      # RustLumoraProcessingEngine, LumoraJniBridge, Kotlin fallback,
│   │                    # MultiFrameSuperResEngine, OnnxSuperResInference, MemoryBudgetManager, LiveFrameAnalyzer
│   ├── data/            # Room database, MediaStore photo/video repository, DataStore settings, JSON profiles
│   ├── domain/model/    # Color presets, curves, HSL parameters, capture & UI state models
│   └── ui/              # Jetpack Compose Material 3 viewfinder, Pro sheet, Color Studio, Gallery, Settings
├── lumora_engine/       # Rust computational photography crate (color/, image/, ffi/)
├── scripts/             # Android NDK cross-compilation helper (build_rust_android.sh)
├── docs/                # Release/signing documentation & future device screenshots
└── .github/workflows/   # Automated Android CI & signed GitHub Release workflows
```

---

## Privacy, Security & Permissions

LUMORA processes every frame locally on your smartphone. See [`PRIVACY.md`](PRIVACY.md) and [`SECURITY.md`](SECURITY.md) for full details.

| Android Permission | Why LUMORA Requests It | Optional? |
| --- | --- | --- |
| `android.permission.CAMERA` | Required to open device lenses, render the live viewfinder, and capture photos/video | Core camera usage |
| `android.permission.RECORD_AUDIO` | Captures microphone audio during video recording | Yes (only needed for video audio) |
| `android.permission.VIBRATE` | Subtle tactile haptic ticks on shutter, zoom detents, and horizon level lock | System normal permission |

LUMORA declares **no** `INTERNET`, `ACCESS_NETWORK_STATE`, `ACCESS_FINE_LOCATION`, or broad media storage (`READ_MEDIA_IMAGES` / `READ_EXTERNAL_STORAGE`) permissions.

---

## Known Limitations

- **Native Rust binaries in source checkouts:** Generated `.so` files are excluded from Git tracking; building locally without Android NDK + `cargo-ndk` uses the deterministic Kotlin fallback engine (`KotlinLumoraProcessingEngine`) instead of `liblumora_engine.so`.
- **Optional AI Super-Resolution:** Requires the user to supply and import a compatible local `.onnx` model (4D NCHW `FLOAT32`, `2×`–`4×` scale); otherwise AI SR stays unavailable rather than running fake upscaling.
- **Device-specific Camera2 Pro ranges:** Manual shutter, ISO, focus distance, and multi-lens focal lengths depend on hardware `CameraCharacteristics` exposed by each manufacturer's Camera2 HAL.
- **No RAW/DNG export yet:** Still captures currently export full-sensor JPEG (`quality = 100`) processed through the active color pipeline.

---

## Roadmap

- [x] Migrate permanent package ID (`io.github.mananmodi1487.lumora`) and release versioning (`0.1.0`).
- [x] Set up GitHub Actions CI + signed tag-based GitHub Release automation.
- [x] Complete Rust `lumora_engine` JNI color & statistics pipeline + bounded-tile memory architecture.
- [ ] Publish signed `v0.1.0` universal APK via GitHub Releases.
- [ ] Add verified device screenshots to `docs/screenshots/`.
- [ ] Calibrate Moon Mode thresholds across flagship and mid-range telephoto sensors.
- [ ] Add Camera2 DNG/RAW capture pipeline.

---

## Contributing & Bug Reports

Contributions, bug reports, and hardware compatibility notes are warmly welcome!

- Read [`CONTRIBUTING.md`](CONTRIBUTING.md) before opening a pull request.
- Read [`CODE_OF_CONDUCT.md`](CODE_OF_CONDUCT.md) for community expectations.
- Report bugs on [GitHub Issues](https://github.com/mananmodi1487/LUMORA/issues) with your device model, Android version, app version, and exact reproduction steps.
- Report security concerns privately by following [`SECURITY.md`](SECURITY.md) (`mananmodi148@gmail.com`).

---

## License & Acknowledgements

- **License:** LUMORA is licensed under the **Apache License, Version 2.0**. See [`LICENSE`](LICENSE) and [`NOTICE`](NOTICE).
- **Third-Party Components:** See [`THIRD_PARTY_NOTICES.md`](THIRD_PARTY_NOTICES.md) for attributions covering AndroidX, Jetpack Compose, CameraX, Coil, ONNX Runtime (`MIT`), Rust `jni` crate (`MIT OR Apache-2.0`), bundled fonts (`OFL-1.1`), and optional user-imported `.onnx` models.

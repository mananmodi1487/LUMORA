<div align="center">
  <img src="app/src/main/res/drawable/ic_lumora_launcher_1797537637305.jpg" alt="LUMORA Camera Logo" width="104" />
  <h1>LUMORA CAMERA</h1>
  <p><strong>Shoot beautifully. Control everything.</strong></p>

  <p>
    <img src="https://img.shields.io/badge/100%25%20FREE%20FOREVER-No%20Ads%20%E2%80%A2%20No%20Accounts%20%E2%80%A2%20Offline-0F766E?style=for-the-badge" alt="100% Free Forever — No Ads, No Accounts, Offline" />
  </p>

  <p>
    <a href="https://github.com/mananmodi1487/LUMORA/actions/workflows/android-ci.yml">
      <img src="https://github.com/mananmodi1487/LUMORA/actions/workflows/android-ci.yml/badge.svg" alt="Android CI Status" />
    </a>
    <img src="https://img.shields.io/badge/Android-7.0%2B%20(API%2024%2B)-3DDC84?logo=android&logoColor=white" alt="Android 7.0+ (API 24+)" />
    <a href="LICENSE">
      <img src="https://img.shields.io/badge/License-Apache--2.0-blue.svg" alt="Apache-2.0 License" />
    </a>
  </p>

  <br />

  <!-- PRIMARY ONE-CLICK TESTING APK DOWNLOAD -->
  <p>
    <a href="https://github.com/mananmodi1487/LUMORA/releases/download/testing/LUMORA-debug.apk" aria-label="Download Latest Testing APK (LUMORA-debug.apk)">
      <img src="https://img.shields.io/badge/%E2%AC%87%EF%B8%8F%20DOWNLOAD%20LATEST%20TESTING%20APK-LUMORA--debug.apk%20(Prerelease)-16A34A?style=for-the-badge&logo=android&logoColor=white" alt="Download Latest Testing APK (LUMORA-debug.apk)" width="340" />
    </a>
  </p>

  <!-- SECONDARY STABLE APK STATUS (INACTIVE UNTIL FIRST SIGNED STABLE RELEASE IS PUBLISHED) -->
  <p>
    <img src="https://img.shields.io/badge/%F0%9F%93%A6%20STABLE%20APK-Not%20Yet%20Published%20(v0.1.0%20Pending%20Release%20Key)-475569?style=for-the-badge" alt="Stable APK not yet published — v0.1.0 pending release signing key" width="340" />
  </p>

  <p>
    <sub>
      <strong>Testing APK Status:</strong> Automatically published from passing <code>main</code> builds (<code>testing</code> prerelease) &bull;
      <strong>Stable APK Status:</strong> Pending first signed <code>v0.1.0</code> release (<code>LUMORA-universal.apk</code>)
    </sub>
  </p>
</div>

### How to Install on Android (30 Seconds)

1. Tap **DOWNLOAD LATEST TESTING APK** above on your Android phone (`Android 7.0+`).
2. Open the downloaded **`LUMORA-debug.apk`** file from your browser downloads or Files app.
3. If Android asks, tap **Settings** and turn on **Allow from this source** for your browser or file manager.
4. Tap **Install**, open **LUMORA**, and grant **Camera** permission.

> **Testing Build Update Notice:** Because automatic testing APKs are signed with a temporary CI debug key, Android may ask you to **uninstall your previous testing build** before installing a newer `LUMORA-debug.apk`. Official **Stable** releases (`LUMORA-universal.apk`) will keep a single permanent signing key for seamless in-place updates once `v0.1.0` is tagged.

---

## Testing Builds vs. Stable Releases

| Track | Status | Signing Key | Direct APK Asset | Notes |
| --- | --- | --- | --- | --- |
| **Testing (`testing` prerelease)** | Auto-published by `Android CI` on `main` | Ephemeral CI debug keystore | [`LUMORA-debug.apk`](https://github.com/mananmodi1487/LUMORA/releases/download/testing/LUMORA-debug.apk) | Latest verified CI build + Rust `.so` libs; may require uninstalling prior build before upgrading |
| **Stable (`v*` releases)** | Pending first signed tag (`v0.1.0`) | Permanent maintainer release key | `LUMORA-universal.apk` *(button activates after first stable release)* | Planned canonical link: `https://github.com/mananmodi1487/LUMORA/releases/latest/download/LUMORA-universal.apk` ([Release Guide](docs/RELEASE_GUIDE.md)) |

- **Package ID:** `io.github.mananmodi1487.lumora`
- **Current App Version:** `0.1.0` (`versionCode = 1`)
- **Minimum Android Version:** Android 7.0 Nougat (API 24)
- **Supported ABIs:** `arm64-v8a`, `armeabi-v7a`, `x86_64`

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
No screenshots are included yet because headless CI builds do not have access to physical camera hardware or screen capture, and LUMORA never publishes mocked viewfinder images.

---

## Feature Status Matrix

LUMORA strictly distinguishes shipped features from experimental subsystems and upcoming work:

### Implemented

- **CameraX Hardware Pipeline (`LumoraCameraController`)**
  - Strict pipeline split: normal `PHOTO` (`AUTO`, `PORTRAIT`, `NIGHT`) binds only `Preview` + `ImageCapture` (no background `ImageAnalysis`); `VIDEO` binds only `Preview` + `VideoCapture`.
  - Adaptive `PERFORMANCE` `Preview` stream (`720p` on low/standard RAM tiers, `1080p` on high RAM tiers) with `EDGE_MODE_FAST` and `NOISE_REDUCTION_MODE_FAST` for responsive live viewfinding.
  - Capture Priority options: **Speed (Default)** (`CAPTURE_MODE_MINIMIZE_LATENCY`, JPEG 95) and **Pro Quality** (`CAPTURE_MODE_MAXIMIZE_QUALITY`, JPEG up to 100) with independent full-sensor `HIGHEST_AVAILABLE_STRATEGY`.
  - Conditional throttled `320×240` `ImageAnalysis` (`STRATEGY_KEEP_ONLY_LATEST`) attached only when Live Histogram (2–4 Hz), Focus Peaking (~4.5 Hz), or Moon Scene Detection (1–2 Hz) is active.
  - Hardware-exposed lens pills (no synthetic digital zoom pills on single-sensor hardware), video capture, flash modes (`OFF`, `ON`, `AUTO`, `TORCH`), capture timer, aspect ratio switcher, composition grids, hardware orientation horizon level, and debug-only (`BuildConfig.DEBUG`) frame-metrics Diagnostics HUD.
- **Color Grading & Look Studio**
  - Built-in photographic looks including **Adaptive Natural**, **Cinematic**, **Ultra Vibrant**, and monochrome/film-inspired presets.
  - Parametric adjustments: exposure, contrast, highlights, shadows, temperature, tint, vibrance, saturation, clarity, vignette, and film grain.
  - RGB / Luma tonal curves, 8-channel HSL mixer, live RGB/luminance histogram, and image statistics.
  - Custom preset serialization & sharing via local JSON profiles (`ProfileSerialization`).
- **Pro Manual Controls**
  - Manual ISO, shutter exposure duration, manual focus distance slider, white balance presets & Kelvin temperature, and EV exposure compensation (gated transparently against per-device `CameraCharacteristics` capabilities).
- **Bounded-Tile Memory Safety (`MemoryBudgetManager`)**
  - Inspects `ActivityManager.memoryClass`, `isLowRamDevice`, and live `availMem` without relying on `android:largeHeap`.
  - Runs color grading in bounded `512px` tiles (`BitmapProcessingHelper`) and multi-frame drizzle alignment in `128px–256px` tiles with reused scratch buffers, strict cancellation, and prompt bitmap/buffer cleanup.
- **Local Gallery & Privacy-Hardened Storage**
  - On-device Room database + MediaStore gallery preview and DataStore preferences; zero cloud sync.
  - `android:allowBackup="false"` plus explicit exclusions in `backup_rules.xml` and Android 12+ `data_extraction_rules.xml` (`<cloud-backup>` and `<device-transfer>`).

### Experimental

- **Rust Native Computational Engine (`lumora_engine`)**
  - Rust crate (`lumora_engine/Cargo.toml`) implementing Adaptive Natural, Cinematic, Ultra Vibrant, RGB curves, 8-channel HSL, histogram, image statistics, and JNI FFI (`Java_io_github_mananmodi1487_lumora_processing_LumoraJniBridge_*`).
  - Compiled for `arm64-v8a`, `armeabi-v7a`, and `x86_64` in CI via `./scripts/build_rust_android.sh`.
  - **Runtime behavior:** If `liblumora_engine.so` is absent in a local NDK-less build, `RustLumoraProcessingEngine` automatically falls back to `KotlinLumoraProcessingEngine` and reports status accurately.
- **Moon Mode**
  - Connected-component bright-region detector scoring circularity, edge sharpness, and scene contrast alongside telephoto zoom and 8–12 frame burst alignment.
- **AI Super-Resolution via Local ONNX Runtime (`OnnxSuperResInference`)**
  - Strictly lazy-loaded, offline, and optional (`com.microsoft.onnxruntime:onnxruntime-android:1.20.0`) with JSON sidecar caching (`lumora_sr_model.meta.json`) so `OrtEnvironment` never initializes during camera startup.
  - Validates user-imported `.onnx` models for 4D NCHW (`[1/-1, 3, H, W]`), `FLOAT32` tensors, RGB `[0..1]` normalization, and `2×`–`4×` scale factors before executing tiled inference.
  - **No neural network weights are bundled** with LUMORA. Shows **"AI model not installed"** when no compatible model is imported.

### Planned

- Direct Camera2 `RAW_SENSOR` / DNG capture & 16-bit linear processing path.
- Expanded physical-device calibration profiles for multi-camera switching and Moon Mode tuning.
- Verified real-device screenshot gallery in `docs/screenshots/`.
- Reproducible build metadata for F-Droid distribution.
- Community-contributed translations (`strings.xml`).

---

## Building from Source

### Prerequisites

- **JDK 21** (Temurin or OpenJDK 21)
- **Android SDK** (`platforms;android-37.0`, `build-tools;37.0.0`)
- **Optional (for native Rust engine `.so` binaries):**
  - Rust toolchain (`rustup`) with targets `aarch64-linux-android`, `armv7-linux-androideabi`, `x86_64-linux-android`, plus `cargo install cargo-ndk`
  - Android NDK (for example `27.2.12479018`)

### Commands

```bash
git clone https://github.com/mananmodi1487/LUMORA.git
cd LUMORA

# Optional native Rust build (requires Rust + Android NDK):
chmod +x scripts/build_rust_android.sh
./scripts/build_rust_android.sh

# Run unit tests & build Debug APK:
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
```

Output path: `app/build/outputs/apk/debug/app-debug.apk`. For permanent release signing, see [`docs/RELEASE_GUIDE.md`](docs/RELEASE_GUIDE.md).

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
├── docs/                # Performance audit (PERFORMANCE_AUDIT.md), release guide & future screenshots
└── .github/workflows/   # Automated Android CI (+ testing prerelease) & signed Stable Release workflows
```

---

## Privacy, Security & Permissions

LUMORA processes every frame locally on your smartphone. See [`PRIVACY.md`](PRIVACY.md) and [`SECURITY.md`](SECURITY.md) for full details.

| Android Permission | Why LUMORA Requests It | Optional? |
| --- | --- | --- |
| `android.permission.CAMERA` | Required to open device lenses, render the live viewfinder, and capture photos/video | Core camera usage |
| `android.permission.RECORD_AUDIO` | Captures microphone audio during video recording | Yes (only needed for video audio) |
| `android.permission.VIBRATE` | Subtle tactile haptic ticks on shutter, zoom detents, and horizon level lock | System normal permission |

LUMORA declares **no** `INTERNET`, `ACCESS_NETWORK_STATE`, `ACCESS_FINE_LOCATION`, or broad media storage (`READ_MEDIA_IMAGES` / `READ_EXTERNAL_STORAGE`) permissions, and explicitly disables cloud backup and Android 12+ Device-to-Device transfer of private app storage.

---

## Contributing, Bug Reports & License

- **Contributing:** [`CONTRIBUTING.md`](CONTRIBUTING.md) &bull; [`CODE_OF_CONDUCT.md`](CODE_OF_CONDUCT.md)
- **Bugs & Device Reports:** [GitHub Issues](https://github.com/mananmodi1487/LUMORA/issues)
- **Security Issues:** [`SECURITY.md`](SECURITY.md) (`mananmodi148@gmail.com`)
- **License:** **Apache License, Version 2.0** ([`LICENSE`](LICENSE), [`NOTICE`](NOTICE))
- **Third-Party Attributions:** [`THIRD_PARTY_NOTICES.md`](THIRD_PARTY_NOTICES.md)

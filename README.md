<div align="center">
  <img src="app/src/main/res/drawable/ic_lumora_launcher_1797537637305.jpg" alt="LUMORA Camera Logo" width="104" />
  <h1>LUMORA CAMERA</h1>
  <p><strong>Shoot beautifully. Control everything.</strong></p>

  <p>
    <img src="https://img.shields.io/badge/100%25%20FREE%20FOREVER-No%20Ads%20%E2%80%A2%20No%20Accounts%20%E2%80%A2%20Offline-17191D?style=for-the-badge" alt="100% Free Forever — No Ads, No Accounts, Offline" />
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

  <!-- PRIMARY ONE-CLICK TESTING / PRE-RELEASE APK DOWNLOAD (ARM64) -->
  <p>
    <a href="https://github.com/mananmodi1487/LUMORA/releases/download/testing/LUMORA-0.1.1-arm64-v8a.apk" aria-label="Download LUMORA v0.1.1 ARM64 Testing APK">
      <img src="https://img.shields.io/badge/%E2%AC%87%EF%B8%8F%20DOWNLOAD%20LUMORA%20v0.1.1-ARM64%20(Most%20Phones)-16A34A?style=for-the-badge&logo=android&logoColor=white" alt="Download LUMORA v0.1.1 ARM64 Testing APK" width="380" />
    </a>
  </p>

  <!-- SECONDARY ABI LINKS -->
  <p>
    <a href="https://github.com/mananmodi1487/LUMORA/releases/download/testing/LUMORA-0.1.1-armeabi-v7a.apk"><strong>ARMv7 (32-bit)</strong></a>
    &nbsp;&bull;&nbsp;
    <a href="https://github.com/mananmodi1487/LUMORA/releases/download/testing/LUMORA-0.1.1-x86_64.apk"><strong>x86_64 (Emulator)</strong></a>
    &nbsp;&bull;&nbsp;
    <a href="https://github.com/mananmodi1487/LUMORA/releases/download/testing/SHA256SUMS.txt"><code>SHA256SUMS.txt</code></a>
  </p>

  <!-- STABLE APK BUTTON (UNAVAILABLE UNTIL OFFICIAL SIGNED STABLE RELEASE EXISTS) -->
  <p>
    <img src="https://img.shields.io/badge/%F0%9F%93%A6%20STABLE%20APK-Unavailable%20(Signed%20Release%20Pending)-475569?style=for-the-badge" alt="Stable APK unavailable until an official signed stable release is published" width="360" />
  </p>

  <p>
    <sub>
      <strong>Latest Testing Target:</strong> <a href="https://github.com/mananmodi1487/LUMORA/releases/tag/testing"><code>testing</code> pre-release</a> (<code>v0.1.1</code>, R8-shrunk ABI-split APKs) &bull;
      <strong>Stable Release:</strong> Unavailable until an official signed release exists
    </sub>
  </p>
</div>

### How to Install the Testing APK on Android

1. Tap **DOWNLOAD LUMORA v0.1.1 — ARM64** above on your Android phone (`Android 7.0 / API 24+`). Most modern phones use **ARM64** (`arm64-v8a`).
2. Open the downloaded **`LUMORA-0.1.1-arm64-v8a.apk`** file from your browser downloads or Files app.
3. If Android prompts you, open **Settings** and enable **Allow from this source** for your browser or file manager.
4. Tap **Install**, launch **LUMORA**, and grant **Camera** permission.

> **Debug Signing Warning (Testing / Pre-Release):** These v0.1.1 APKs are **R8-shrunk testing / pre-release builds** signed with a temporary CI debug key — not a signed stable release. Android may require you to **uninstall any older testing build** before installing a newer APK. Once an official signed **Stable** release is published with a permanent release key, updates will install cleanly in place.

---

## Testing Build Details & Releases

| Track | Status | Signing Key | Direct APK Asset | Notes |
| --- | --- | --- | --- | --- |
| **Testing (`testing` pre-release)** | [View release](https://github.com/mananmodi1487/LUMORA/releases/tag/testing) | Temporary CI debug keystore | [`LUMORA-0.1.1-arm64-v8a.apk`](https://github.com/mananmodi1487/LUMORA/releases/download/testing/LUMORA-0.1.1-arm64-v8a.apk) | R8-shrunk, ABI-split (`arm64-v8a`, `armeabi-v7a`, `x86_64`) with compressed `.so` libs |
| **Stable (`v*` releases)** | Unavailable (not yet published) | Permanent maintainer release key | Disabled until first signed release | See [`docs/RELEASE_GUIDE.md`](docs/RELEASE_GUIDE.md) |

- **Package ID:** `io.github.mananmodi1487.lumora`
- **Current App Version:** `0.1.1` (`versionCode = 2`)
- **Minimum Android Version:** Android 7.0 Nougat (API 24+)
- **Supported ABIs:** `arm64-v8a` (recommended), `armeabi-v7a`, `x86_64`

---

## Philosophy & Free-Forever Commitment

LUMORA is built to be a calm, fast, everyday Android camera with genuinely useful manual tools and honest photography:

- **100% free forever** — every camera screen, photographic look, and manual control is unlocked.
- **Zero monetization traps** — no ads, no subscriptions, no in-app purchases, no accounts.
- **Zero cloud lock-in** — no network calls, no `INTERNET` permission, no cloud AI, and no uploads.
- **Deterministic photographic looks** — real color matrices, tonal curves, and HSL science applied consistently across live preview and saved JPEG output (no ONNX models or AI upscaling).

---

## Screenshots

Verified device screenshots will be stored in [`docs/screenshots/`](docs/screenshots/README.md).
No screenshots are included yet because headless CI builds do not have physical camera hardware, and LUMORA never publishes mocked viewfinder images.

---

## What's Inside

### Dedicated Camera Screens

- **Photo (`PhotoCameraScreen`)** — Default home screen focused on fast everyday photography: clean viewfinder, minimal top bar (`Flash` Off/Auto/On when hardware flash exists, `Timer`, `Settings`), tap-to-focus with exposure ring, vertical EV drag, **iPhone-style lens bar & press-and-hold horizontal precision zoom ruler** synced directly to CameraX `ZoomState`, `Looks` shortcut (defaults to **Original**), central spring shutter, `Pro` shortcut, camera switch, and clean mode strip (`Photo`, `Portrait`, `Night`, `Video`).
- **Portrait Studio (`PortraitCameraScreen` & `PortraitEditorScreen`)** — Dedicated portrait camera and non-destructive post-capture editor with **16 original lighting presets**, rotary **Aperture Ruler** (`Off`, `f/1.4`–`f/16`, honestly labeled `HARDWARE` vs `SIMULATED`), lighting/depth/colour/crop controls, hold-to-compare Before/After, and saved `lumora_portrait_v1` JSON recipes. Live preview streams YUV `ImageAnalysis` (`STRATEGY_KEEP_ONLY_LATEST`, `STREAM_MODE`, adaptive rate by RAM tier) on a dedicated background mask worker with reusable scratch buffers and a thread-safe double-buffered overlay (`LiveOverlayBuffer`) + subtle GPU edge blur (API 31+) over `SurfaceView` without `PreviewView.bitmap` readbacks; still captures run `SINGLE_IMAGE_MODE` with `enableRawSizeMask()`, edge-aware joint-bilateral guided upsampling, and resolution-scaled optical bokeh blur.
- **Night (`NightCameraScreen`)** — Dedicated low-light destination with optional CameraX `ExtensionMode.NIGHT` detection and bounded, cancellable 4-frame 1× exposure alignment on-device.
- **Video (`VideoCameraScreen`)** — Interactive cinema-inspired HUD strip (`LENS`, `FPS`, `SHUTTER`, `ISO`, `WB`) that expands inline on tap and hides/shows on swipe, recording timer indicator, microphone audio toggle, resolution (`720p`/`1080p`/`4K`), and EIS stabilization.
- **Looks (`LooksScreen`)** — Dedicated live-preview preset studio defaulting to **Original** (`0%` untouched sensor output) with **36 built-in photographic looks across 6 families** (`Natural & Clean`, `Film`, `Cinematic`, `Portrait`, `Street & Everyday`, `Monochrome`) plus saved custom looks, family filter chips, **Favorites** & **Recent** tabs, hold-to-compare Before/After preview, cached live-scene snapshot thumbnails, intensity slider, Reset, and Save Custom Look.
- **Pro (`ProCameraScreen`)** — Dedicated manual photography screen with ISO, shutter speed, EV compensation, manual focus distance, white balance presets, AE/AF/AWB locks, optional live RGB histogram, optional focus peaking, physical lens selector, and an explicit **Pro High Resolution** toggle (with notice that max-resolution capture takes longer than everyday mode).

### Fast Capture & Imaging Pipeline

- **Everyday Fast Capture (Default):** `CAPTURE_MODE_MINIMIZE_LATENCY`, ~12 MP binned output (`4000×3000` / `4000×2250`), single-frame capture, JPEG 95 — zero burst or segmentation overhead in standard Photo mode.
- **Pro High Resolution (Opt-In):** Max sensor resolution and `CAPTURE_MODE_MAXIMIZE_QUALITY` when explicitly enabled in Pro mode or Settings.
- **CameraX `1.7.0` Extensions & Honest Hardware Reporting:** Probes `ExtensionMode.BOKEH`, `HDR`, `NIGHT`, and `AUTO`, `DEPTH_OUTPUT`, and `LENS_INFO_AVAILABLE_APERTURES` directly on hardware; never claims physical aperture changed on fixed-aperture optics.
- **Real Flash & Verified Physical Lenses:** Still-photo `Flash` (`Off` / `Auto` / `On`) drives `ImageCapture.flashMode` with explicit `FlashApplyResult` error handling, guards `AUTO` flash during manual exposure (`CONTROL_AE_MODE_OFF`), and restores AE cleanly on exit; Torch controls and APIs are completely removed. Optical zoom buttons are built strictly from verified logical multi-camera physical focal lengths (35mm-equivalent via `SENSOR_INFO_PHYSICAL_SIZE`), never guessed from `minZoomRatio`. Zoom ratio is observed directly from CameraX `ZoomState`.
- **Non-Destructive Editor & Local Gallery:** Hold-to-compare before/after, curves, 8-channel HSL, portrait re-editing from preserved originals, custom look CRUD, MediaStore storage (`Pictures/Lumora`, `Movies/Lumora`), and Room + DataStore persistence.
- **Rust Native Color Engine (`lumora_engine`):** Implements color grading, RGB curves, 8-channel HSL, histogram, and image statistics via JNI (`arm64-v8a`, `armeabi-v7a`, `x86_64`) with seamless Kotlin fallback when `.so` binaries are absent.

### Privacy-Hardened Offline Architecture

- Zero `INTERNET`, `ACCESS_NETWORK_STATE`, location, or broad media storage permissions.
- `android:allowBackup="false"` plus explicit exclusions in `backup_rules.xml` and Android 12+ `data_extraction_rules.xml`.
- Neutral dark design system (`#050506`, `#090A0C`, `#17191D`, `#F8F8FA`, `#A5A8AE`, `#FF453A`) with reduced-motion support (`ValueAnimator.areAnimatorsEnabled()`).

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
│   ├── camera/          # CameraX streams, Camera2 capability/physical-lens/zoom discovery, level sensor
│   ├── processing/      # RustLumoraProcessingEngine, Kotlin fallback, LookThumbnailGenerator, MemoryBudgetManager
│   ├── data/            # Room database, MediaStore photo/video repository, DataStore settings, JSON profiles
│   ├── domain/model/    # 36 photographic looks across 6 families, curves, HSL parameters, capture & UI state models
│   └── ui/              # Dedicated Photo, Video, Looks, Pro, Gallery, Editor, Settings & Capabilities screens
├── lumora_engine/       # Rust computational photography crate (color/, image/, ffi/)
├── scripts/             # Android NDK cross-compilation helper (build_rust_android.sh)
├── docs/                # Release guide & future screenshots
└── .github/workflows/   # Automated Android CI (+ testing pre-release) & signed Stable Release workflows
```

---

## Privacy, Security & Permissions

LUMORA processes every frame locally on your smartphone. See [`PRIVACY.md`](PRIVACY.md) and [`SECURITY.md`](SECURITY.md) for full details.

| Android Permission | Why LUMORA Requests It | Optional? |
| --- | --- | --- |
| `android.permission.CAMERA` | Required to open device lenses, render the live viewfinder, and capture photos/video | Core camera usage |
| `android.permission.RECORD_AUDIO` | Captures microphone audio during video recording | Yes (only needed for video audio) |
| `android.permission.VIBRATE` | Subtle tactile haptic feedback on shutter and controls | System normal permission |

LUMORA declares **no** `INTERNET`, `ACCESS_NETWORK_STATE`, `ACCESS_FINE_LOCATION`, or broad media storage (`READ_MEDIA_IMAGES` / `READ_EXTERNAL_STORAGE`) permissions.

---

## Contributing, Bug Reports & License

- **Contributing:** [`CONTRIBUTING.md`](CONTRIBUTING.md) &bull; [`CODE_OF_CONDUCT.md`](CODE_OF_CONDUCT.md)
- **Bugs & Device Reports:** [GitHub Issues](https://github.com/mananmodi1487/LUMORA/issues)
- **Security Issues:** [`SECURITY.md`](SECURITY.md) (`mananmodi148@gmail.com`)
- **License:** **Apache License, Version 2.0** ([`LICENSE`](LICENSE), [`NOTICE`](NOTICE))
- **Third-Party Attributions:** [`THIRD_PARTY_NOTICES.md`](THIRD_PARTY_NOTICES.md)

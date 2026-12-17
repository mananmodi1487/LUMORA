# Privacy Policy — LUMORA CAMERA

**Effective Date:** December 17, 2026  
**Package ID:** `io.github.mananmodi1487.lumora`

LUMORA is built on a **local-first, zero-telemetry** architecture.

## 1. Data Collection & Network Activity
- **No `INTERNET` permission:** The LUMORA Android application does not declare `android.permission.INTERNET` or `android.permission.ACCESS_NETWORK_STATE`.
- **No photo or video uploads:** Every photograph, burst frame, DNG capability check, color grade, and video stays 100% on your device.
- **No analytics or crash SDKs:** LUMORA contains zero advertising SDKs, zero tracking pixels, zero Firebase analytics, and zero third-party telemetry.
- **No user accounts:** No registration, sign-in, or cloud backend is required or present.
- **No Gemini / cloud AI calls:** `.env.example` keeps `GEMINI_API_KEY` disabled so no cloud AI credentials are packaged in the APK.

## 2. Android Permissions Explained

| Permission / Access | Purpose | When Requested |
| --- | --- | --- |
| `android.permission.CAMERA` | Live viewfinder preview, Camera2 sensor probing, still photography, and video capture. | Runtime prompt on first launch. |
| `android.permission.RECORD_AUDIO` | Capturing microphone audio when recording video in Video mode (optional; video can still record muted if denied). | Runtime prompt only when starting video recording with audio enabled. |
| `android.permission.VIBRATE` | Subtle tactile haptic ticks on shutter press and mode switching. | Normal install-time permission (no runtime dialog). |
| Android Photo Picker (`PickVisualMedia`) | Selecting an external photo to import into the non-destructive LUMORA editor without requesting broad gallery read permissions (`READ_MEDIA_IMAGES` / `READ_EXTERNAL_STORAGE` are **not** used). | Only when tapping import in the editor/gallery. |
| Document Picker (`OpenDocument`) | Selecting an optional local `.onnx` super-resolution model file from your storage. | Only when tapping **Import .onnx Model**. |

## 3. On-Device Storage
- **MediaStore (`Pictures/Lumora`, `Movies/Lumora`):** Final exported JPEG photos and MP4 videos are saved to standard Android MediaStore collections.
- **App-Private Storage (`filesDir`):** Untouched full-resolution backup copies (when enabled in Settings), custom color profile JSON recipes, Room media metadata (`lumora_media.db`), DataStore preferences, and optional user-imported `.onnx` models (`filesDir/sr_models/`) stay locally on the device and are removed when you uninstall the app or delete items in the app.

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
- **Bundled offline Portrait Segmentation:** Portrait Studio uses `com.google.mlkit:segmentation-selfie` with model weights (`249 KB` `.tflite`) and MediaPipe native runtime (`libxeno_native.so`, ~16–22 MB per ABI) statically bundled inside the APK. Zero runtime model downloads occur, and `tools:node="remove"` strips transitive `INTERNET` / `ACCESS_NETWORK_STATE` permissions during manifest merge.

## 2. Android Permissions Explained

| Permission / Access | Purpose | When Requested |
| --- | --- | --- |
| `android.permission.CAMERA` | Live viewfinder preview, Camera2 sensor probing, still photography, and video capture. | Runtime prompt on first launch. |
| `android.permission.RECORD_AUDIO` | Capturing microphone audio when recording video in Video mode (optional; video can still record muted if denied). | Runtime prompt only when starting video recording with audio enabled. |
| `android.permission.VIBRATE` | Subtle tactile haptic ticks on shutter press and mode switching. | Normal install-time permission (no runtime dialog). |
| Android Photo Picker (`PickVisualMedia`) | Selecting an external photo to import into the non-destructive LUMORA editor without requesting broad gallery read permissions (`READ_MEDIA_IMAGES` / `READ_EXTERNAL_STORAGE` are **not** used). | Only when tapping import in the editor/gallery. |

## 3. On-Device Storage
- **MediaStore (`Pictures/Lumora`, `Movies/Lumora`):** Final exported JPEG photos and MP4 videos are saved to standard Android MediaStore collections under your own gallery controls. Disabling app backup never deletes your saved MediaStore photos or videos.
- **App-Private Storage (`filesDir`, `databases`, `shared_prefs`):** Untouched full-resolution backup copies (when enabled in Settings), custom color profile JSON recipes, Room media metadata (`lumora_media.db`), and DataStore preferences stay strictly local on the device and are removed when you uninstall the app or delete items in the app.

## 4. Android Cloud Backup & Device-to-Device Transfer
- **Cloud Auto Backup disabled (`android:allowBackup="false"`):** LUMORA disables Android cloud backup across all Android versions so app-private originals, settings, Room databases, and custom color profiles are never uploaded to Google Drive or other cloud backup transports.
- **Android 11 (API 30) and lower (`backup_rules.xml`):** Explicitly excludes `root`, `file`, `database`, `sharedpref`, and `external` app-private domains from Auto Backup.
- **Android 12 (API 31) and higher (`data_extraction_rules.xml`):** On Android 12+, `android:allowBackup="false"` alone disables cloud backup but does **not** automatically disable local Device-to-Device (D2D) transfers. LUMORA therefore defines explicit `<exclude>` rules across all app-private and device-protected domains inside both `<cloud-backup>` and `<device-transfer>`, ensuring private app data is neither uploaded to cloud backup nor copied automatically during D2D migrations. Publicly exported photos/videos in Android `MediaStore` (`Pictures/Lumora`, `Movies/Lumora`) remain governed solely by your device's system gallery settings.


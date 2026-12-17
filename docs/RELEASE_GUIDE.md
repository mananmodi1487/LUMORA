# LUMORA Release & Signing Guide

This document explains how to generate a permanent Android release signing key, configure GitHub Actions secrets, publish signed public APKs on GitHub Releases, and verify downloaded APK integrity.

---

## 1. Why the Release Signing Key Matters

Every Android APK must be digitally signed before Android will install it.

- **Permanent App Identity:** Android ties your package ID (`io.github.mananmodi1487.lumora`) to the signing certificate's public fingerprint.
- **Seamless Updates:** Users can only install future updates (`v0.1.1`, `v0.2.0`, `v1.0.0`, etc.) over an existing installation if the new APK is signed with the **exact same release key**.
- **Never Lose or Rotate Casually:** If the release keystore is lost or replaced, existing users must uninstall LUMORA before installing the new build.
- **Never Use `debug.keystore` for Public Releases:** Debug certificates are public, untrusted, and automatically rejected by `.github/workflows/android-release.yml`.

> **Critical Rule:** Never commit `.jks`, `.keystore`, or private passwords to Git. `.gitignore` ignores `*.jks` and `*.keystore` by default.

---

## 2. Generate Your Release Keystore (One-Time Setup)

Run `keytool` (included with JDK 21) on a trusted local machine:

```bash
keytool -genkeypair \
  -v \
  -keystore lumora-release.jks \
  -storetype PKCS12 \
  -alias upload \
  -keyalg RSA \
  -keysize 4096 \
  -validity 10000
```

When prompted:
1. Choose a strong **keystore password** (store it safely in a password manager).
2. Choose a strong **key password** (in PKCS12 format, pressing Enter reuses the keystore password; either way record it carefully).
3. Fill in your certificate name/organization details (for example `CN=Manan Modi`, `O=LUMORA Open Source`).
4. Confirm with `yes`.

Verify the generated keystore and fingerprint:

```bash
keytool -list -v -keystore lumora-release.jks
```

Record the **SHA-256 certificate fingerprint** so you can publish or verify it for users later.

---

## 3. Back Up the Keystore Securely Offline

Before uploading anything to GitHub:

1. Copy `lumora-release.jks` to at least **two encrypted offline locations** (for example, an encrypted USB drive + a hardware-backed password manager attachment).
2. Verify you can inspect the backup copy with `keytool -list`.
3. Remove temporary plaintext copies from shared directories after configuring GitHub Secrets.

---

## 4. Base64-Encode the Keystore for GitHub Actions

Convert `lumora-release.jks` to a single-line base64 string:

- **Linux:**
  ```bash
  base64 -w 0 lumora-release.jks > lumora-release.b64.txt
  ```
- **macOS:**
  ```bash
  base64 -i lumora-release.jks | tr -d '\n' > lumora-release.b64.txt
  ```
- **Windows (PowerShell):**
  ```powershell
  [Convert]::ToBase64String([IO.File]::ReadAllBytes("lumora-release.jks")) | Set-Content -NoNewline lumora-release.b64.txt
  ```

Copy the contents of `lumora-release.b64.txt`, then delete `lumora-release.b64.txt` from disk.

---

## 5. Configure Required GitHub Repository Secrets

In GitHub, open:

**`Settings` -> `Secrets and variables` -> `Actions` -> `New repository secret`**

Create all **four** secrets:

| Secret Name | Value |
| --- | --- |
| `ANDROID_KEYSTORE_BASE64` | Single-line base64 contents of `lumora-release.jks` |
| `ANDROID_KEYSTORE_PASSWORD` | Your keystore password |
| `ANDROID_KEY_ALIAS` | `upload` (or your chosen alias; the release workflow normalizes aliases cleanly) |
| `ANDROID_KEY_PASSWORD` | Your key password |

The release workflow validates that all four secrets exist before starting the build and fails cleanly without printing any secret values if one is missing.

---

## 6. Create and Push a Release Tag

1. Verify `app/build.gradle.kts` has the exact target version:
   ```kotlin
   versionCode = 1
   versionName = "0.1.0"
   ```
   > Notice the Git tag (`v0.1.0`) must match `versionName` (`0.1.0`) without the leading `v`. Increment both `versionCode` (strictly increasing integer) and `versionName` on every subsequent release.
2. Update `CHANGELOG.md` and commit changes to `main`.
3. Create an annotated tag and push it:
   ```bash
   git tag -a v0.1.0 -m "LUMORA CAMERA v0.1.0"
   git push origin v0.1.0
   ```

---

## 7. What the Automated Release Workflow Does

Pushing any tag matching `v*` triggers `.github/workflows/android-release.yml`, which:

1. Validates all 4 signing secrets and verifies the tag matches `versionName` in `app/build.gradle.kts`.
2. Installs JDK 21, Android SDK (`platforms;android-37.0`, `build-tools;37.0.0`, `ndk;27.2.12479018`), Rust targets (`aarch64-linux-android`, `armv7-linux-androideabi`, `x86_64-linux-android`), and `cargo-ndk`.
3. Runs `cargo test` and compiles `liblumora_engine.so` into `app/src/main/jniLibs/` via `./scripts/build_rust_android.sh`.
4. Runs Android JVM and Robolectric unit tests (`./gradlew :app:testDebugUnitTest`).
5. Decodes the temporary keystore into `$RUNNER_TEMP/release-keystore.jks`, runs `./gradlew :app:assembleRelease`, and immediately deletes the temporary keystore in an `always()` cleanup step.
6. Verifies `io.github.mananmodi1487.lumora` package metadata with `aapt2`, validates the APK signature with `apksigner` (rejecting any debug-signed output), copies the artifact to `LUMORA-universal.apk`, and generates `SHA256SUMS.txt`.
7. Publishes a GitHub Release with release notes and both attached files, making `https://github.com/mananmodi1487/LUMORA/releases/latest/download/LUMORA-universal.apk` always point to the newest stable release.

---

## 8. Downloading and Verifying the Public APK

Once a stable release is published on [GitHub Releases](https://github.com/mananmodi1487/LUMORA/releases):

1. Download [`LUMORA-universal.apk`](https://github.com/mananmodi1487/LUMORA/releases/latest/download/LUMORA-universal.apk) and `SHA256SUMS.txt` into the same folder.
2. Verify the cryptographic checksum before installing:
   ```bash
   sha256sum -c SHA256SUMS.txt
   ```
   Expected output:
   ```text
   LUMORA-universal.apk: OK
   ```
3. You can also verify the signing certificate on Linux/macOS with Android Build-Tools:
   ```bash
   apksigner verify --print-certs LUMORA-universal.apk
   ```
4. Transfer or open the APK on your Android device (Android 7.0 / API 24+) and allow **"Install unknown apps"** for your browser or file manager when prompted.

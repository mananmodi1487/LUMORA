# Contributing to LUMORA CAMERA

Thank you for helping make mobile photography free, open, and faithful to real optics.

## Core Principles (Non-Negotiable)
1. **Free Forever:** No ads, subscriptions, paywalls, or locked features.
2. **Offline & Private:** Never add tracking, analytics, mandatory login, or `INTERNET` permission.
3. **Honest Engineering:** Never fake neural super-resolution with sharpening, never paste synthetic textures (e.g. Moon Mode), and never claim hardware/ABI capabilities that aren't verified.
4. **Bounded Memory:** Keep image buffers tiled (`MemoryBudgetManager`) without `android:largeHeap`.

## Development Setup
1. Fork and clone `https://github.com/mananmodi1487/LUMORA`.
2. Open in Android Studio (JDK 21, Android SDK API 37).
3. *(Optional for Rust native engine)* Install Rust (`rustup`), `cargo-ndk`, and Android NDK, then run:
   ```bash
   ./scripts/build_rust_android.sh
   ```
4. Run unit & Robolectric tests before pushing:
   ```bash
   ./gradlew :app:testDebugUnitTest
   ```
5. Build the debug APK:
   ```bash
   ./gradlew :app:assembleDebug
   ```

## Submitting Pull Requests
- Keep PRs focused on a single feature or bug fix.
- Update or add tests in `app/src/test/java/io/github/mananmodi1487/lumora/` (and `lumora_engine/src/lib.rs` for Rust changes).
- Verify all unit tests pass locally; CI (`.github/workflows/android-ci.yml`) must pass green before merge.
- By submitting a pull request, you agree to license your contributions under the **Apache License, Version 2.0**.

## Reporting Bugs
Open a GitHub Issue including:
- Device model, Android version, and RAM capacity.
- LUMORA version (`versionName` / `versionCode`) and APK build source.
- Steps to reproduce, expected behavior, and observed behavior (plus Logcat excerpt if available).
- Whether optional `.onnx` model weights or native Rust libraries were loaded.

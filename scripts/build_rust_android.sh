#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROOT_DIR="$(cd "$SCRIPT_DIR/.." && pwd)"
CRATE_DIR="$ROOT_DIR/lumora_engine"
JNI_OUT="$ROOT_DIR/app/src/main/jniLibs"

if ! command -v cargo >/dev/null 2>&1; then
  echo "ERROR: cargo not found. Install Rust toolchain (rustup) before building lumora_engine."
  exit 1
fi

if ! command -v cargo-ndk >/dev/null 2>&1; then
  echo "ERROR: cargo-ndk not found. Install via: cargo install cargo-ndk"
  exit 1
fi

if [ -z "${ANDROID_NDK_HOME:-}" ] && [ ! -d "${ANDROID_SDK_ROOT:-}/ndk" ]; then
  echo "ERROR: Android NDK not found. Install NDK via Android SDK Manager or set ANDROID_NDK_HOME."
  exit 1
fi

echo "Running Rust unit tests..."
(cd "$CRATE_DIR" && cargo test)

echo "Building Android shared libraries into $JNI_OUT..."
mkdir -p "$JNI_OUT"
(cd "$CRATE_DIR" && cargo ndk -t arm64-v8a -t armeabi-v7a -t x86_64 -o "$JNI_OUT" build --release)

echo "Done. Built native libraries:"
find "$JNI_OUT" -name "liblumora_engine.so" -ls

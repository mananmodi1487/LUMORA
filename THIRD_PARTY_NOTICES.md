# Third-Party Notices & Attributions

LUMORA does **not** claim ownership over any third-party libraries, fonts, icons, sample media, or optional user-supplied AI models. Each component retains its original copyright and license.

## Android & JVM Dependencies

| Component | Artifact / Source | License |
| --- | --- | --- |
| AndroidX Core, Activity, Lifecycle, Navigation, Room, DataStore | `androidx.*` | Apache-2.0 |
| Jetpack Compose UI & Material 3 | `androidx.compose.*` | Apache-2.0 |
| AndroidX CameraX (`core`, `camera2`, `lifecycle`, `view`, `video`) | `androidx.camera.*` | Apache-2.0 |
| Material Symbols / Icons | `androidx.compose.material:material-icons-*` | Apache-2.0 |
| Kotlin Standard Library & Coroutines | `org.jetbrains.kotlinx:*` | Apache-2.0 |
| Coil (`coil-compose`) | `io.coil-kt:coil-compose` | Apache-2.0 |
| ONNX Runtime Android | `com.microsoft.onnxruntime:onnxruntime-android:1.20.0` | MIT |
| JUnit 4 | `junit:junit` | Eclipse Public License 1.0 |
| Robolectric | `org.robolectric:robolectric` | MIT |
| AndroidX Test & Espresso | `androidx.test.*` | Apache-2.0 |

## Rust Native Engine Dependencies (`lumora_engine/Cargo.toml`)

| Crate | Version | License |
| --- | --- | --- |
| `jni` | `0.21.1` | MIT OR Apache-2.0 |

## Bundled Typography (`app/src/main/res/font/`)

| Font Family | File | License |
| --- | --- | --- |
| Plus Jakarta Sans | `plus_jakarta_sans.ttf` | SIL Open Font License 1.1 (`OFL-1.1`) |
| Inter | `inter.ttf` | SIL Open Font License 1.1 (`OFL-1.1`) |
| JetBrains Mono | `jetbrains_mono.ttf` | SIL Open Font License 1.1 (`OFL-1.1`) |

## Optional User-Imported AI Super-Resolution Models

LUMORA **does not bundle any neural network weights** inside its source repository or release APKs.

If a user imports a local `.onnx` Super-Resolution model through the Android Storage Access Framework (`OpenDocument`), that model file remains licensed strictly under its original author's terms (for example MIT, Apache-2.0, BSD, or non-commercial research licenses). Users and redistributors are responsible for complying with the license attached to any third-party `.onnx` weights they choose to load.

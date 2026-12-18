package io.github.mananmodi1487.lumora.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.mananmodi1487.lumora.R
import io.github.mananmodi1487.lumora.domain.model.DeviceCameraCapabilities
import io.github.mananmodi1487.lumora.ui.components.GlassIconButton
import io.github.mananmodi1487.lumora.ui.components.GlassPanel
import io.github.mananmodi1487.lumora.ui.components.LabeledMetricRow
import io.github.mananmodi1487.lumora.ui.theme.LumoraAmberBright
import io.github.mananmodi1487.lumora.ui.theme.ObsidianBlack
import io.github.mananmodi1487.lumora.ui.theme.OpticalCyan
import io.github.mananmodi1487.lumora.ui.theme.OpticalMuted
import io.github.mananmodi1487.lumora.ui.theme.OpticalSilver

@Composable
fun DeviceCapabilitiesScreen(
    capabilities: DeviceCameraCapabilities,
    engineName: String,
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            GlassIconButton(
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = stringResource(R.string.cd_back),
                onClick = onBack,
                modifier = Modifier.testTag("capabilities_back_btn")
            )
            Column {
                Text(
                    text = "Device Hardware Capabilities",
                    style = MaterialTheme.typography.titleLarge,
                    color = OpticalSilver
                )
                Text(
                    text = "${capabilities.sensors.size} camera sensor(s) detected via Camera2",
                    style = MaterialTheme.typography.labelSmall,
                    color = OpticalMuted
                )
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item {
                GlassPanel(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("COMPUTATIONAL & MEMORY ARCHITECTURE", style = MaterialTheme.typography.labelSmall, color = OpticalCyan)
                        Spacer(modifier = Modifier.height(6.dp))
                        LabeledMetricRow("Active Color Engine", engineName)
                        LabeledMetricRow(
                            "Rust NDK / JNI Engine",
                            if (io.github.mananmodi1487.lumora.processing.LumoraJniBridge.isNativeLoaded) {
                                "Native liblumora_engine.so loaded & active"
                            } else {
                                "Crate & JNI bridge built; .so requires NDK + cargo-ndk (${io.github.mananmodi1487.lumora.processing.LumoraJniBridge.nativeLoadError ?: "not packaged"})"
                            }
                        )
                        LabeledMetricRow("Everyday Photo Pipeline", "Single-frame ~12 MP binned output, JPEG 95 (fast latency)")
                        LabeledMetricRow("Pro High Resolution", "Opt-in max sensor resolution on Pro screen")
                        LabeledMetricRow("Night Mode Burst", "Bounded 4-frame 1× exposure alignment (on-device)")
                        LabeledMetricRow("CameraX Version", "1.6.2 (core, camera2, lifecycle, view, video, extensions)")
                        LabeledMetricRow("Portrait Segmentation", "ML Kit Selfie Segmentation (bundled offline .tflite + native runtime)")
                        val ext = capabilities.extensions
                        LabeledMetricRow(
                            "OEM Bokeh Extension",
                            when {
                                !ext.probed -> "Probing…"
                                ext.bokehBackSupported && ext.bokehFrontSupported -> "Back & Front supported"
                                ext.bokehBackSupported -> "Back camera supported"
                                ext.bokehFrontSupported -> "Front camera supported"
                                else -> "Not reported (using offline fallback)"
                            }
                        )
                        LabeledMetricRow(
                            "OEM Night / HDR Ext.",
                            if (!ext.probed) "Probing…"
                            else "Night: ${if (ext.nightBackSupported) "Yes" else "No"} · HDR: ${if (ext.hdrBackSupported) "Yes" else "No"} · Auto: ${if (ext.autoBackSupported) "Yes" else "No"}"
                        )
                        LabeledMetricRow("Device Memory", "${capabilities.totalRamMb} MB · ${capabilities.ramTier.label}")
                    }
                }
            }

            if (capabilities.sensors.isEmpty()) {
                item {
                    GlassPanel(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "No Camera2 sensors reported by this device or emulator.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = OpticalMuted,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(capabilities.sensors, key = { it.cameraId }) { sensor ->
                    GlassPanel(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "${sensor.facingLabel} (ID ${sensor.cameraId})",
                                style = MaterialTheme.typography.titleMedium,
                                color = LumoraAmberBright
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            LabeledMetricRow("Hardware Level", sensor.hardwareLevelLabel)
                            LabeledMetricRow("Max Photo Resolution", sensor.maxMegapixelsText)
                            LabeledMetricRow(
                                "Focal Lengths",
                                if (sensor.supportedFocalLengthsMm.isEmpty()) "—"
                                else sensor.supportedFocalLengthsMm.joinToString { String.format("%.2f mm", it) }
                            )
                            LabeledMetricRow(
                                "Hardware Zoom Range",
                                String.format("%.2fx – %.1fx (digital max %.1fx)", sensor.minZoomRatio, sensor.maxZoomRatio, sensor.maxDigitalZoom)
                            )
                            LabeledMetricRow("Manual Sensor (ISO/Shutter)", if (sensor.supportsManualSensor) "Supported" else "Not Supported")
                            if (sensor.isoMin != null && sensor.isoMax != null) {
                                LabeledMetricRow("ISO Range", "${sensor.isoMin} – ${sensor.isoMax}")
                            }
                            if (sensor.exposureTimeMinNs != null && sensor.exposureTimeMaxNs != null) {
                                val minS = sensor.exposureTimeMinNs / 1_000_000_000.0
                                val maxS = sensor.exposureTimeMaxNs / 1_000_000_000.0
                                LabeledMetricRow(
                                    "Shutter Range",
                                    String.format("1/%ds – %.2fs", (1.0 / minS).toInt().coerceAtLeast(1), maxS)
                                )
                            }
                            LabeledMetricRow("Manual Focus", if (sensor.supportsManualFocus) "Supported (${sensor.minimumFocusDistance} dpt)" else "Autofocus only")
                            LabeledMetricRow("RAW / DNG Capability", if (sensor.supportsRawDng) "Reported" else "JPEG Only")
                            LabeledMetricRow(
                                "Flash & Torch",
                                when {
                                    !sensor.supportsFlash -> "None"
                                    sensor.supportsTorchStrength -> "Available (${sensor.maxTorchStrengthLevel} torch levels)"
                                    else -> "Available (on/off)"
                                }
                            )
                            LabeledMetricRow("Optical Stabilization (OIS)", if (sensor.supportsOis) "Supported" else "Not reported")
                            LabeledMetricRow("Video Stabilization", if (sensor.supportsVideoStabilization) "Supported" else "Not reported")
                            LabeledMetricRow("Depth Output", if (sensor.supportsDepthOutput) "DEPTH_OUTPUT supported" else "Not reported")
                            LabeledMetricRow(
                                "Aperture Control",
                                if (sensor.supportsAdjustableAperture) {
                                    "Hardware adjustable (${sensor.availableApertures.joinToString { "f/$it" }})"
                                } else {
                                    "Fixed aperture (Portrait uses Simulated f-stops)"
                                }
                            )
                            LabeledMetricRow(
                                "Logical Multi-Camera",
                                if (sensor.supportsLogicalMultiCamera) {
                                    "Yes (${sensor.physicalLenses.size.coerceAtLeast(sensor.physicalCameraIds.size)} physical)"
                                } else {
                                    "Single sensor"
                                }
                            )
                            LabeledMetricRow(
                                "Supported FPS Ranges",
                                sensor.supportedFpsRanges.joinToString { "${it.first}-${it.second}" }.ifEmpty { "—" }
                            )
                        }
                    }
                }
            }
        }
    }
}

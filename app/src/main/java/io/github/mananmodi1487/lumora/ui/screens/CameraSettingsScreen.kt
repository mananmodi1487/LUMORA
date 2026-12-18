package io.github.mananmodi1487.lumora.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.mananmodi1487.lumora.BuildConfig
import io.github.mananmodi1487.lumora.R
import io.github.mananmodi1487.lumora.data.LumoraSettings
import io.github.mananmodi1487.lumora.domain.model.AspectRatioMode
import io.github.mananmodi1487.lumora.domain.model.CapturePriority
import io.github.mananmodi1487.lumora.domain.model.ExportQuality
import io.github.mananmodi1487.lumora.domain.model.GridOverlayMode
import io.github.mananmodi1487.lumora.domain.model.LumoraLooks
import io.github.mananmodi1487.lumora.ui.components.GlassChipButton
import io.github.mananmodi1487.lumora.ui.components.GlassIconButton
import io.github.mananmodi1487.lumora.ui.components.GlassPanel
import io.github.mananmodi1487.lumora.ui.components.PrecisionSlider
import io.github.mananmodi1487.lumora.ui.theme.LumoraAmber
import io.github.mananmodi1487.lumora.ui.theme.LumoraAmberBright
import io.github.mananmodi1487.lumora.ui.theme.ObsidianBlack
import io.github.mananmodi1487.lumora.ui.theme.OpticalCyan
import io.github.mananmodi1487.lumora.ui.theme.OpticalMuted
import io.github.mananmodi1487.lumora.ui.theme.OpticalSilver
import kotlin.math.roundToInt

@Composable
fun CameraSettingsScreen(
    settings: LumoraSettings,
    onUpdateSettings: ((LumoraSettings) -> LumoraSettings) -> Unit,
    onOpenCapabilities: () -> Unit,
    onOpenProfileManager: () -> Unit,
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
                modifier = Modifier.testTag("settings_back_btn")
            )
            Column {
                Text(
                    text = "Lumora Settings",
                    style = MaterialTheme.typography.titleLarge,
                    color = OpticalSilver
                )
                Text(
                    text = "Free forever · 100% on-device computational photography",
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
                GlassPanel(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenCapabilities)
                        .testTag("open_capabilities_row")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(Icons.Rounded.Memory, contentDescription = null, tint = OpticalCyan)
                            Column {
                                Text("Device Camera Capabilities", style = MaterialTheme.typography.titleMedium, color = OpticalSilver)
                                Text("Inspect Camera2 hardware sensors, ISO/shutter & focal lengths", style = MaterialTheme.typography.bodyMedium, color = OpticalMuted)
                            }
                        }
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = OpticalMuted)
                    }
                }
            }

            item {
                GlassPanel(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenProfileManager)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Custom Color Profiles", style = MaterialTheme.typography.titleMedium, color = OpticalSilver)
                            Text("Create, rename, duplicate, and manage local color looks", style = MaterialTheme.typography.bodyMedium, color = OpticalMuted)
                        }
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = OpticalMuted)
                    }
                }
            }

            item {
                GlassPanel(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("DEFAULT PHOTOGRAPHIC LOOK", style = MaterialTheme.typography.labelSmall, color = OpticalMuted)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            LumoraLooks.allBuiltIn(settings.defaultIntensity).forEach { look ->
                                GlassChipButton(
                                    label = look.name,
                                    selected = settings.selectedLookId == look.profileId,
                                    onClick = {
                                        onUpdateSettings {
                                            it.copy(
                                                selectedLookId = look.profileId,
                                                defaultProfileType = look.profileType
                                            )
                                        }
                                    }
                                )
                            }
                        }

                        PrecisionSlider(
                            label = "Default Profile Intensity",
                            valueText = "${(settings.defaultIntensity * 100).roundToInt()}%",
                            value = settings.defaultIntensity,
                            onValueChange = { v -> onUpdateSettings { it.copy(defaultIntensity = v) } },
                            valueRange = 0f..1f
                        )
                    }
                }
            }

            item {
                GlassPanel(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("CAPTURE & COMPOSITION", style = MaterialTheme.typography.labelSmall, color = OpticalMuted)

                        Text("Default Aspect Ratio", style = MaterialTheme.typography.bodyMedium, color = OpticalSilver)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AspectRatioMode.entries.forEach { ratio ->
                                GlassChipButton(
                                    label = ratio.label,
                                    selected = settings.aspectRatio == ratio,
                                    onClick = { onUpdateSettings { it.copy(aspectRatio = ratio) } }
                                )
                            }
                        }

                        Text("Default Composition Grid", style = MaterialTheme.typography.bodyMedium, color = OpticalSilver)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            GridOverlayMode.entries.forEach { grid ->
                                GlassChipButton(
                                    label = grid.label,
                                    selected = settings.gridOverlay == grid,
                                    onClick = { onUpdateSettings { it.copy(gridOverlay = grid) } }
                                )
                            }
                        }

                        Text("Capture Speed Priority", style = MaterialTheme.typography.bodyMedium, color = OpticalSilver)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CapturePriority.entries.forEach { priority ->
                                GlassChipButton(
                                    label = priority.label,
                                    selected = settings.capturePriority == priority,
                                    onClick = { onUpdateSettings { it.copy(capturePriority = priority) } },
                                    modifier = Modifier.testTag("settings_priority_${priority.name.lowercase()}")
                                )
                            }
                        }
                        Text(
                            text = settings.capturePriority.subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = OpticalMuted
                        )

                        Text("JPEG Export Quality (Pro High Resolution)", style = MaterialTheme.typography.bodyMedium, color = OpticalSilver)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ExportQuality.entries.forEach { q ->
                                GlassChipButton(
                                    label = q.label,
                                    selected = settings.exportQuality == q,
                                    onClick = { onUpdateSettings { it.copy(exportQuality = q) } }
                                )
                            }
                        }

                        SettingsSwitchRow(
                            title = "Preserve Original Photograph",
                            subtitle = "Keeps an ungraded sensor copy locally for non-destructive comparison & re-editing.",
                            checked = settings.preserveOriginalCopy,
                            onCheckedChange = { v -> onUpdateSettings { it.copy(preserveOriginalCopy = v) } }
                        )
                        SettingsSwitchRow(
                            title = "Mirror Front Camera Selfies",
                            subtitle = "Saves front-facing photos as seen in the viewfinder.",
                            checked = settings.mirrorFrontCamera,
                            onCheckedChange = { v -> onUpdateSettings { it.copy(mirrorFrontCamera = v) } }
                        )
                        SettingsSwitchRow(
                            title = "Live Histogram in Auto Mode",
                            subtitle = "Shows real-time RGB + luminance histogram outside Pro mode.",
                            checked = settings.showHistogramInAuto,
                            onCheckedChange = { v -> onUpdateSettings { it.copy(showHistogramInAuto = v) } }
                        )
                        SettingsSwitchRow(
                            title = "Optical Horizon Level",
                            subtitle = "Shows real-time sensor tilt level on the viewfinder.",
                            checked = settings.showLevelIndicator,
                            onCheckedChange = { v -> onUpdateSettings { it.copy(showLevelIndicator = v) } }
                        )
                        SettingsSwitchRow(
                            title = "Haptic Shutter Feedback",
                            subtitle = "Tactile click feedback when pressing the shutter.",
                            checked = settings.hapticShutter,
                            onCheckedChange = { v -> onUpdateSettings { it.copy(hapticShutter = v) } }
                        )
                        SettingsSwitchRow(
                            title = "Thermal-Aware Processing",
                            subtitle = "Automatically scales processing resolution under elevated device temperatures.",
                            checked = settings.thermalBalancedProcessing,
                            onCheckedChange = { v -> onUpdateSettings { it.copy(thermalBalancedProcessing = v) } }
                        )
                        if (BuildConfig.DEBUG) {
                            SettingsSwitchRow(
                                title = "Developer Performance HUD",
                                subtitle = "Shows live preview FPS, bind latency, analysis timing, dropped UI frames, and memory headroom.",
                                checked = settings.showDiagnosticsHud,
                                onCheckedChange = { v -> onUpdateSettings { it.copy(showDiagnosticsHud = v) } },
                                switchModifier = Modifier.testTag("diagnostics_hud_switch")
                            )
                        }
                    }
                }
            }

            item {
                GlassPanel(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(Icons.Rounded.Security, contentDescription = null, tint = LumoraAmberBright)
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Privacy & Zero-Cloud Guarantee", style = MaterialTheme.typography.titleMedium, color = OpticalSilver)
                            Text(
                                "Lumora Camera runs 100% locally on your device. No accounts, no ads, no analytics SDKs, no cloud AI, and zero network photo uploads.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = OpticalMuted
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    switchModifier: Modifier = Modifier
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = OpticalSilver)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = OpticalMuted)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = ObsidianBlack,
                checkedTrackColor = LumoraAmber
            ),
            modifier = switchModifier
        )
    }
}

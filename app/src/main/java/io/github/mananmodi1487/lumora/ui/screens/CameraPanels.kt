package io.github.mananmodi1487.lumora.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import io.github.mananmodi1487.lumora.domain.model.AspectRatioMode
import io.github.mananmodi1487.lumora.domain.model.CameraSensorCapability
import io.github.mananmodi1487.lumora.domain.model.CapturePriority
import io.github.mananmodi1487.lumora.domain.model.ColorGradeParams
import io.github.mananmodi1487.lumora.domain.model.ColorProfileType
import io.github.mananmodi1487.lumora.domain.model.DeviceRamTier
import io.github.mananmodi1487.lumora.domain.model.GridOverlayMode
import io.github.mananmodi1487.lumora.domain.model.MoonModeState
import io.github.mananmodi1487.lumora.domain.model.ProControlsState
import io.github.mananmodi1487.lumora.domain.model.SuperResConfig
import io.github.mananmodi1487.lumora.domain.model.SuperResScale
import io.github.mananmodi1487.lumora.domain.model.VideoControlsState
import io.github.mananmodi1487.lumora.domain.model.VideoQualityOption
import io.github.mananmodi1487.lumora.domain.model.WhiteBalancePreset
import io.github.mananmodi1487.lumora.ui.components.GlassChipButton
import io.github.mananmodi1487.lumora.ui.components.GlassPanel
import io.github.mananmodi1487.lumora.ui.components.PrecisionSlider
import io.github.mananmodi1487.lumora.ui.theme.CharcoalElevated
import io.github.mananmodi1487.lumora.ui.theme.ExposureWarning
import io.github.mananmodi1487.lumora.ui.theme.FocusGreen
import io.github.mananmodi1487.lumora.ui.theme.GlassBorder
import io.github.mananmodi1487.lumora.ui.theme.LumoraAmber
import io.github.mananmodi1487.lumora.ui.theme.LumoraAmberBright
import io.github.mananmodi1487.lumora.ui.theme.ObsidianBlack
import io.github.mananmodi1487.lumora.ui.theme.OpticalCyan
import io.github.mananmodi1487.lumora.ui.theme.OpticalMuted
import io.github.mananmodi1487.lumora.ui.theme.OpticalSilver
import io.github.mananmodi1487.lumora.ui.theme.RecordCrimson
import kotlin.math.roundToInt

private val SHUTTER_STOPS_NS = listOf(
    250_000L to "1/4000",
    500_000L to "1/2000",
    1_000_000L to "1/1000",
    2_000_000L to "1/500",
    4_000_000L to "1/250",
    8_000_000L to "1/125",
    16_666_667L to "1/60",
    33_333_333L to "1/30",
    66_666_667L to "1/15",
    125_000_000L to "1/8",
    250_000_000L to "1/4",
    500_000_000L to "1/2",
    1_000_000_000L to "1.0s"
)

@Composable
fun SuperResPanel(
    config: SuperResConfig,
    ramTier: DeviceRamTier,
    isMoonMode: Boolean,
    moonState: MoonModeState,
    onToggleAiSuperRes: () -> Unit,
    onSelectScale: (SuperResScale) -> Unit,
    onMoonBurstChange: (Int) -> Unit,
    onToggleMoonHighlightProtection: () -> Unit,
    onImportOnnxUri: (Uri) -> Unit,
    onRemoveOnnxModel: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val onnxPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onImportOnnxUri(uri)
    }

    GlassPanel(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .heightIn(max = 390.dp),
        strong = true
    ) {
        Column(
            modifier = Modifier
                .padding(14.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (isMoonMode) Icons.Rounded.NightsStay else Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = OpticalCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (isMoonMode) "MOON MODE & SUPER-RES" else "LUMORA SUPER RESOLUTION",
                        style = MaterialTheme.typography.labelLarge,
                        color = OpticalSilver
                    )
                }
                IconButton(onClick = onClose) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close Super-Res panel", tint = OpticalMuted)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                    Text(
                        text = "AI SUPER RESOLUTION: ${if (config.aiSuperResEnabled) "ON" else "OFF"}",
                        style = MaterialTheme.typography.titleMedium,
                        color = if (config.aiSuperResEnabled) OpticalCyan else OpticalSilver
                    )
                    Text(
                        text = if (config.aiSuperResEnabled) {
                            "Captures multi-frame burst, aligns sub-pixel motion, merges detail, and runs ONNX neural SR when a model is loaded."
                        } else {
                            "OFF: Traditional single-frame computational photography without multi-frame or neural upscaling."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = OpticalMuted
                    )
                }
                Switch(
                    checked = config.aiSuperResEnabled,
                    onCheckedChange = { onToggleAiSuperRes() },
                    enabled = ramTier.supportsNeuralSr,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = ObsidianBlack,
                        checkedTrackColor = OpticalCyan
                    ),
                    modifier = Modifier.testTag("ai_super_res_switch")
                )
            }

            if (!ramTier.supportsNeuralSr) {
                Text(
                    text = "Device memory tier (${ramTier.label}) restricts high-memory Super-Resolution. Regular full-res capture remains active.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LumoraAmberBright
                )
            }

            // 2x vs 4x scale selector
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Target Scale:",
                    style = MaterialTheme.typography.bodyMedium,
                    color = OpticalMuted
                )
                GlassChipButton(
                    label = "2× Merge",
                    selected = config.targetScale == SuperResScale.X2,
                    accentColor = OpticalCyan,
                    onClick = { onSelectScale(SuperResScale.X2) }
                )
                GlassChipButton(
                    label = if (ramTier.supports4xSuperRes) "4× Merge" else "4× (6GB+ RAM)",
                    selected = config.targetScale == SuperResScale.X4,
                    enabled = ramTier.supports4xSuperRes,
                    accentColor = OpticalCyan,
                    onClick = { onSelectScale(SuperResScale.X4) }
                )
            }

            if (isMoonMode) {
                PrecisionSlider(
                    label = "Lunar Burst Frame Count",
                    valueText = "${moonState.burstFrames} frames",
                    value = moonState.burstFrames.toFloat(),
                    onValueChange = { onMoonBurstChange(it.roundToInt()) },
                    valueRange = 8f..12f
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Highlight Disc Protection", style = MaterialTheme.typography.bodyMedium, color = OpticalSilver)
                        Text("Biases exposure to preserve lunar crater contrast", style = MaterialTheme.typography.labelSmall, color = OpticalMuted)
                    }
                    GlassChipButton(
                        label = if (moonState.highlightProtectionEnabled) "PROTECT ON" else "OFF",
                        selected = moonState.highlightProtectionEnabled,
                        accentColor = LumoraAmberBright,
                        onClick = onToggleMoonHighlightProtection
                    )
                }
            }

            // Honest ONNX Runtime neural model status
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = CharcoalElevated.copy(alpha = 0.72f),
                border = BorderStroke(0.75.dp, GlassBorder)
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (config.modelLoaded && config.modelCompatible) {
                            "ONNX Neural SR Verified · ${config.modelStatusMessage}"
                        } else {
                            config.modelStatusMessage
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (config.modelLoaded && config.modelCompatible) FocusGreen else LumoraAmberBright
                    )
                    Text(
                        text = "Computational multi-frame sub-pixel alignment runs natively without neural hallucination. Neural ONNX reconstruction activates only when you import a compatible RGB NCHW float32 .onnx model.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = OpticalMuted
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { onnxPicker.launch(arrayOf("*/*")) },
                            modifier = Modifier.testTag("import_onnx_btn")
                        ) {
                            Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text(if (config.modelLoaded) "Replace .onnx" else "Import .onnx Model")
                        }
                        if (config.modelLoaded) {
                            TextButton(onClick = onRemoveOnnxModel) {
                                Text("Remove", color = RecordCrimson)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ProfileSelectorPanel(
    activeParams: ColorGradeParams,
    customProfiles: List<ColorGradeParams>,
    onSelectBuiltIn: (ColorProfileType) -> Unit,
    onSelectCustom: (ColorGradeParams) -> Unit,
    onIntensityChange: (Float) -> Unit,
    onOpenAdvancedColor: () -> Unit,
    onOpenProfileManager: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassPanel(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp),
        strong = true
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ColorLens,
                        contentDescription = null,
                        tint = LumoraAmberBright,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "LUMORA COLOR ENGINE",
                        style = MaterialTheme.typography.labelLarge,
                        color = OpticalSilver
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(
                        onClick = onOpenProfileManager,
                        modifier = Modifier.testTag("manage_profiles_btn")
                    ) {
                        Text("Manage", color = OpticalCyan)
                    }
                    IconButton(onClick = onClose) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close color panel", tint = OpticalMuted)
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    ColorProfileType.ADAPTIVE_NATURAL,
                    ColorProfileType.CINEMATIC_PREMIUM,
                    ColorProfileType.ULTRA_VIBRANT,
                    ColorProfileType.ORIGINAL
                ).forEach { type ->
                    val selected = activeParams.isBuiltIn && activeParams.profileType == type
                    ProfilePillCard(
                        title = type.displayName,
                        subtitle = type.shortCode,
                        selected = selected,
                        accentColor = when (type) {
                            ColorProfileType.ADAPTIVE_NATURAL -> LumoraAmberBright
                            ColorProfileType.CINEMATIC_PREMIUM -> Color(0xFFE09F5A)
                            ColorProfileType.ULTRA_VIBRANT -> OpticalCyan
                            else -> OpticalMuted
                        },
                        onClick = { onSelectBuiltIn(type) },
                        modifier = Modifier.testTag("profile_${type.name.lowercase()}")
                    )
                }

                customProfiles.forEach { custom ->
                    val selected = !activeParams.isBuiltIn && activeParams.profileId == custom.profileId
                    ProfilePillCard(
                        title = custom.name,
                        subtitle = "CUSTOM",
                        selected = selected,
                        accentColor = LumoraAmber,
                        onClick = { onSelectCustom(custom) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = activeParams.profileType.description,
                style = MaterialTheme.typography.bodyMedium,
                color = OpticalMuted
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PrecisionSlider(
                    label = "Profile Intensity",
                    valueText = "${(activeParams.intensity * 100).roundToInt()}%",
                    value = activeParams.intensity,
                    onValueChange = onIntensityChange,
                    valueRange = 0f..1f,
                    enabled = activeParams.profileType != ColorProfileType.ORIGINAL,
                    modifier = Modifier.weight(1f)
                )
                GlassChipButton(
                    label = "Tune",
                    selected = false,
                    onClick = onOpenAdvancedColor,
                    modifier = Modifier.testTag("open_advanced_color_btn")
                )
            }
        }
    }
}

@Composable
private fun ProfilePillCard(
    title: String,
    subtitle: String,
    selected: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) accentColor.copy(alpha = 0.20f) else CharcoalElevated.copy(alpha = 0.72f),
        border = BorderStroke(
            width = if (selected) 1.2.dp else 0.75.dp,
            color = if (selected) accentColor else GlassBorder
        ),
        modifier = modifier.minimumInteractiveComponentSize()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(accentColor)
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) accentColor else OpticalMuted
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = OpticalSilver
            )
        }
    }
}

@Composable
fun ProControlsDrawer(
    proState: ProControlsState,
    sensor: CameraSensorCapability?,
    aspectRatio: AspectRatioMode,
    gridMode: GridOverlayMode,
    capturePriority: CapturePriority,
    onCycleAspectRatio: () -> Unit,
    onCycleGridMode: () -> Unit,
    onSelectCapturePriority: (CapturePriority) -> Unit,
    onUpdatePro: ((ProControlsState) -> ProControlsState) -> Unit,
    onSyncAnalysisBinding: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val supportsManual = sensor?.supportsManualSensor == true
    val supportsManualFocus = sensor?.supportsManualFocus == true
    val isoMin = (sensor?.isoMin ?: 100).toFloat()
    val isoMax = (sensor?.isoMax ?: 3200).toFloat().coerceAtLeast(isoMin + 100f)
    val evMin = (sensor?.evRangeMin ?: -6).toFloat()
    val evMax = (sensor?.evRangeMax ?: 6).toFloat().coerceAtLeast(evMin + 1f)
    val evStep = sensor?.evStep ?: 0.33f

    val validStops = remember(sensor) {
        val minNs = sensor?.exposureTimeMinNs ?: 250_000L
        val maxNs = sensor?.exposureTimeMaxNs ?: 1_000_000_000L
        SHUTTER_STOPS_NS.filter { it.first in minNs..maxNs }.ifEmpty { SHUTTER_STOPS_NS }
    }

    GlassPanel(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .heightIn(max = 390.dp),
        strong = true
    ) {
        Column(
            modifier = Modifier
                .padding(14.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = null,
                        tint = LumoraAmberBright,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = "PRO STUDIO & CAPTURE CONTROLS",
                            style = MaterialTheme.typography.labelLarge,
                            color = OpticalSilver
                        )
                        val rawTag = if (sensor?.supportsRawDng == true) "RAW DNG Capable" else "JPEG Sensor Output"
                        val oisTag = if (sensor?.supportsOis == true) "OIS Active" else "No OIS"
                        Text(
                            text = "$rawTag · $oisTag",
                            style = MaterialTheme.typography.labelSmall,
                            color = OpticalMuted
                        )
                    }
                }
                IconButton(onClick = onClose) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close Pro panel", tint = OpticalMuted)
                }
            }

            if (!supportsManual) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ExposureWarning.copy(alpha = 0.14f),
                    border = BorderStroke(0.75.dp, ExposureWarning.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = sensor?.manualControlExplanation
                            ?: "Manual ISO & shutter disabled: Camera2 MANUAL_SENSOR not reported by active lens.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = LumoraAmberBright,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            // Capture Speed vs Pro Quality + Frame Aspect + Grid + HDR
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GlassChipButton(
                    label = "SPEED",
                    selected = capturePriority == CapturePriority.SPEED,
                    accentColor = OpticalCyan,
                    onClick = { onSelectCapturePriority(CapturePriority.SPEED) },
                    modifier = Modifier.testTag("capture_priority_speed_chip")
                )
                GlassChipButton(
                    label = "PRO QUALITY",
                    selected = capturePriority == CapturePriority.PRO_QUALITY,
                    accentColor = LumoraAmberBright,
                    onClick = { onSelectCapturePriority(CapturePriority.PRO_QUALITY) },
                    modifier = Modifier.testTag("capture_priority_pro_chip")
                )
                GlassChipButton(
                    label = aspectRatio.label,
                    selected = aspectRatio != AspectRatioMode.RATIO_4_3,
                    onClick = onCycleAspectRatio,
                    modifier = Modifier.testTag("aspect_toggle_btn")
                )
                GlassChipButton(
                    label = "GRID: ${gridMode.label}",
                    selected = gridMode != GridOverlayMode.NONE,
                    onClick = onCycleGridMode,
                    modifier = Modifier.testTag("grid_toggle_btn")
                )
                GlassChipButton(
                    label = if (proState.hdrModeEnabled) "HDR ON" else "HDR OFF",
                    selected = proState.hdrModeEnabled,
                    onClick = { onUpdatePro { it.copy(hdrModeEnabled = !it.hdrModeEnabled) } },
                    modifier = Modifier.testTag("hdr_toggle_btn")
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GlassChipButton(
                    label = if (proState.manualExposureEnabled) "M-EXP ON" else "AUTO EXP",
                    selected = proState.manualExposureEnabled,
                    enabled = supportsManual,
                    onClick = { onUpdatePro { it.copy(manualExposureEnabled = !it.manualExposureEnabled) } },
                    modifier = Modifier.testTag("pro_manual_exp_chip")
                )
                GlassChipButton(
                    label = if (proState.manualFocusEnabled) "MF ON" else "AF AUTO",
                    selected = proState.manualFocusEnabled,
                    enabled = supportsManualFocus,
                    onClick = { onUpdatePro { it.copy(manualFocusEnabled = !it.manualFocusEnabled) } },
                    modifier = Modifier.testTag("pro_manual_focus_chip")
                )
                GlassChipButton(
                    label = if (proState.aeLocked) "AE LOCK" else "AE",
                    selected = proState.aeLocked,
                    onClick = { onUpdatePro { it.copy(aeLocked = !it.aeLocked) } }
                )
                GlassChipButton(
                    label = if (proState.afLocked) "AF LOCK" else "AF",
                    selected = proState.afLocked,
                    onClick = { onUpdatePro { it.copy(afLocked = !it.afLocked) } }
                )
                GlassChipButton(
                    label = if (proState.awbLocked) "AWB LOCK" else "AWB",
                    selected = proState.awbLocked,
                    onClick = { onUpdatePro { it.copy(awbLocked = !it.awbLocked) } }
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GlassChipButton(
                    label = "HISTOGRAM",
                    selected = proState.showHistogram,
                    accentColor = OpticalCyan,
                    onClick = {
                        onUpdatePro { it.copy(showHistogram = !it.showHistogram) }
                        onSyncAnalysisBinding()
                    }
                )
                GlassChipButton(
                    label = "PEAKING",
                    selected = proState.focusPeakingEnabled,
                    accentColor = OpticalCyan,
                    onClick = {
                        onUpdatePro { it.copy(focusPeakingEnabled = !it.focusPeakingEnabled) }
                        onSyncAnalysisBinding()
                    }
                )
                GlassChipButton(
                    label = "LEVEL",
                    selected = proState.showLevelIndicator,
                    accentColor = FocusGreen,
                    onClick = { onUpdatePro { it.copy(showLevelIndicator = !it.showLevelIndicator) } }
                )
            }

            val evValue = proState.exposureCompensationIndex * evStep
            PrecisionSlider(
                label = "Exposure Compensation (EV)",
                valueText = String.format("%+.1f EV", evValue),
                value = proState.exposureCompensationIndex.toFloat(),
                onValueChange = { v -> onUpdatePro { it.copy(exposureCompensationIndex = v.roundToInt()) } },
                valueRange = evMin..evMax,
                enabled = !proState.manualExposureEnabled
            )

            PrecisionSlider(
                label = "ISO Sensitivity",
                valueText = if (proState.manualExposureEnabled) "${proState.iso}" else "AUTO",
                value = proState.iso.toFloat(),
                onValueChange = { v ->
                    onUpdatePro { it.copy(iso = ((v / 25f).roundToInt() * 25).coerceIn(isoMin.toInt(), isoMax.toInt())) }
                },
                valueRange = isoMin..isoMax,
                enabled = supportsManual && proState.manualExposureEnabled
            )

            val currentStopIdx = validStops.indices.minByOrNull { idx ->
                kotlin.math.abs(validStops[idx].first - proState.shutterSpeedNs)
            } ?: 0
            PrecisionSlider(
                label = "Shutter Speed",
                valueText = if (proState.manualExposureEnabled) validStops[currentStopIdx].second else "AUTO",
                value = currentStopIdx.toFloat(),
                onValueChange = { idx ->
                    val chosen = validStops[idx.roundToInt().coerceIn(0, validStops.lastIndex)]
                    onUpdatePro { it.copy(shutterSpeedNs = chosen.first) }
                },
                valueRange = 0f..(validStops.lastIndex.coerceAtLeast(1)).toFloat(),
                enabled = supportsManual && proState.manualExposureEnabled
            )

            val maxDiopters = (sensor?.minimumFocusDistance ?: 10f).coerceAtLeast(1f)
            PrecisionSlider(
                label = "Manual Focus Distance",
                valueText = if (proState.manualFocusEnabled) String.format("%.1f dpt", proState.focusDistanceDiopters) else "AF",
                value = proState.focusDistanceDiopters,
                onValueChange = { d -> onUpdatePro { it.copy(focusDistanceDiopters = d) } },
                valueRange = 0f..maxDiopters,
                enabled = supportsManualFocus && proState.manualFocusEnabled
            )

            Text("White Balance", style = MaterialTheme.typography.bodyMedium, color = OpticalMuted)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                WhiteBalancePreset.entries.forEach { preset ->
                    GlassChipButton(
                        label = "${preset.label} ${if (preset != WhiteBalancePreset.AUTO) "${preset.kelvinApprox}K" else ""}",
                        selected = proState.whiteBalancePreset == preset,
                        onClick = { onUpdatePro { it.copy(whiteBalancePreset = preset) } }
                    )
                }
            }
        }
    }
}

@Composable
fun AdvancedColorSheet(
    params: ColorGradeParams,
    onUpdateParams: (ColorGradeParams) -> Unit,
    onSaveCustomProfile: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showSaveDialog by remember { mutableStateOf(false) }
    var customName by remember { mutableStateOf("") }

    GlassPanel(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .heightIn(max = 390.dp),
        strong = true
    ) {
        Column(
            modifier = Modifier
                .padding(14.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("LIVE COLOR ADJUSTMENTS", style = MaterialTheme.typography.labelLarge, color = OpticalSilver)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    GlassChipButton(
                        label = "Save Look",
                        selected = true,
                        onClick = { showSaveDialog = true },
                        modifier = Modifier.testTag("save_look_btn")
                    )
                    IconButton(onClick = onClose) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close color sheet", tint = OpticalMuted)
                    }
                }
            }

            PrecisionSlider("Exposure", String.format("%+.2f EV", params.exposureEv), params.exposureEv, {
                onUpdateParams(params.copy(exposureEv = it, profileType = ColorProfileType.CUSTOM, isBuiltIn = false))
            }, -2f..2f)
            PrecisionSlider("Contrast", "${(params.contrast * 100).roundToInt()}", params.contrast, {
                onUpdateParams(params.copy(contrast = it, profileType = ColorProfileType.CUSTOM, isBuiltIn = false))
            }, -1f..1f)
            PrecisionSlider("Highlights", "${(params.highlights * 100).roundToInt()}", params.highlights, {
                onUpdateParams(params.copy(highlights = it, profileType = ColorProfileType.CUSTOM, isBuiltIn = false))
            }, -1f..1f)
            PrecisionSlider("Shadows", "${(params.shadows * 100).roundToInt()}", params.shadows, {
                onUpdateParams(params.copy(shadows = it, profileType = ColorProfileType.CUSTOM, isBuiltIn = false))
            }, -1f..1f)
            PrecisionSlider("Temperature", "${(params.temperature * 100).roundToInt()}", params.temperature, {
                onUpdateParams(params.copy(temperature = it, profileType = ColorProfileType.CUSTOM, isBuiltIn = false))
            }, -1f..1f)
            PrecisionSlider("Tint", "${(params.tint * 100).roundToInt()}", params.tint, {
                onUpdateParams(params.copy(tint = it, profileType = ColorProfileType.CUSTOM, isBuiltIn = false))
            }, -1f..1f)
            PrecisionSlider("Vibrance", "${(params.vibrance * 100).roundToInt()}", params.vibrance, {
                onUpdateParams(params.copy(vibrance = it, profileType = ColorProfileType.CUSTOM, isBuiltIn = false))
            }, -1f..1f)
            PrecisionSlider("Saturation", "${(params.saturation * 100).roundToInt()}", params.saturation, {
                onUpdateParams(params.copy(saturation = it, profileType = ColorProfileType.CUSTOM, isBuiltIn = false))
            }, -1f..1f)
            PrecisionSlider("Grain", "${(params.grain * 100).roundToInt()}", params.grain, {
                onUpdateParams(params.copy(grain = it, profileType = ColorProfileType.CUSTOM, isBuiltIn = false))
            }, 0f..1f)
            PrecisionSlider("Vignette", "${(params.vignette * 100).roundToInt()}", params.vignette, {
                onUpdateParams(params.copy(vignette = it, profileType = ColorProfileType.CUSTOM, isBuiltIn = false))
            }, 0f..1f)
        }
    }

    if (showSaveDialog) {
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            title = { Text("Save Custom Color Profile") },
            text = {
                OutlinedTextField(
                    value = customName,
                    onValueChange = { customName = it },
                    label = { Text("Profile Name") },
                    placeholder = { Text("e.g. Kyoto Morning") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveCustomProfile(customName)
                        customName = ""
                        showSaveDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = LumoraAmber, contentColor = ObsidianBlack)
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun VideoControlsStrip(
    videoState: VideoControlsState,
    supportsStabilization: Boolean,
    onSelectQuality: (VideoQualityOption) -> Unit,
    onToggleStabilization: () -> Unit,
    onToggleAudio: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassPanel(
        modifier = modifier.padding(horizontal = 16.dp),
        shape = RoundedCornerShape(50)
    ) {
        Row(
            modifier = Modifier
                .padding(horizontal = 10.dp, vertical = 4.dp)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            VideoQualityOption.entries.forEach { q ->
                GlassChipButton(
                    label = q.label,
                    selected = videoState.quality == q,
                    enabled = !videoState.isRecording,
                    onClick = { onSelectQuality(q) }
                )
            }
            if (supportsStabilization) {
                GlassChipButton(
                    label = if (videoState.stabilizationEnabled) "STAB ON" else "STAB OFF",
                    selected = videoState.stabilizationEnabled,
                    enabled = !videoState.isRecording,
                    accentColor = OpticalCyan,
                    onClick = onToggleStabilization
                )
            }
            GlassChipButton(
                label = if (videoState.includeAudio) "AUDIO ON" else "MUTED",
                selected = videoState.includeAudio,
                enabled = !videoState.isRecording,
                onClick = onToggleAudio
            )
        }
    }
}

package io.github.mananmodi1487.lumora.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.mananmodi1487.lumora.R
import io.github.mananmodi1487.lumora.domain.model.ColorProfileType
import io.github.mananmodi1487.lumora.domain.model.ExportQuality
import io.github.mananmodi1487.lumora.domain.model.HslAdjustment
import io.github.mananmodi1487.lumora.domain.model.HslChannel
import io.github.mananmodi1487.lumora.domain.model.RgbCurves
import io.github.mananmodi1487.lumora.ui.components.GlassChipButton
import io.github.mananmodi1487.lumora.ui.components.GlassIconButton
import io.github.mananmodi1487.lumora.ui.components.GlassPanel
import io.github.mananmodi1487.lumora.ui.components.InteractiveCurveEditor
import io.github.mananmodi1487.lumora.ui.components.PrecisionSlider
import io.github.mananmodi1487.lumora.ui.theme.FocusGreen
import io.github.mananmodi1487.lumora.ui.theme.LumoraAmber
import io.github.mananmodi1487.lumora.ui.theme.LumoraAmberBright
import io.github.mananmodi1487.lumora.ui.theme.ObsidianBlack
import io.github.mananmodi1487.lumora.ui.theme.OpticalCyan
import io.github.mananmodi1487.lumora.ui.theme.OpticalMuted
import io.github.mananmodi1487.lumora.ui.theme.OpticalSilver
import io.github.mananmodi1487.lumora.ui.theme.RecordCrimson
import io.github.mananmodi1487.lumora.ui.viewmodel.EditorViewModel
import kotlin.math.roundToInt

private enum class EditorTab(val label: String) {
    PROFILES("Profiles"),
    LIGHT("Light"),
    COLOR("Color"),
    HSL("HSL"),
    CURVES("Curves"),
    OPTICS("Optics")
}

private enum class CurveChannel(val label: String, val color: Color) {
    MASTER("RGB", OpticalSilver),
    RED("Red", RecordCrimson),
    GREEN("Green", FocusGreen),
    BLUE("Blue", OpticalCyan)
}

@Composable
fun PhotoEditorScreen(
    photoId: String,
    viewModel: EditorViewModel,
    customProfiles: List<io.github.mananmodi1487.lumora.domain.model.ColorGradeParams>,
    onBack: () -> Unit,
    onExported: (String) -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(photoId) {
        viewModel.loadPhoto(photoId)
    }

    var selectedTab by remember { mutableStateOf(EditorTab.PROFILES) }
    var selectedHslChannel by remember { mutableStateOf(HslChannel.ORANGE) }
    var selectedCurveChannel by remember { mutableStateOf(CurveChannel.MASTER) }
    var showExportDialog by remember { mutableStateOf(false) }
    var showSaveProfileDialog by remember { mutableStateOf(false) }
    var profileNameInput by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Top Action Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlassIconButton(
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = stringResource(R.string.cd_back),
                onClick = onBack,
                modifier = Modifier.testTag("editor_back_btn")
            )

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                GlassIconButton(
                    icon = Icons.AutoMirrored.Rounded.Undo,
                    contentDescription = "Undo edit",
                    enabled = state.canUndo,
                    onClick = viewModel::undo,
                    modifier = Modifier.testTag("editor_undo_btn")
                )
                GlassIconButton(
                    icon = Icons.AutoMirrored.Rounded.Redo,
                    contentDescription = "Redo edit",
                    enabled = state.canRedo,
                    onClick = viewModel::redo,
                    modifier = Modifier.testTag("editor_redo_btn")
                )
                GlassIconButton(
                    icon = Icons.Rounded.RestartAlt,
                    contentDescription = "Reset to original",
                    onClick = viewModel::resetToOriginal,
                    modifier = Modifier.testTag("editor_reset_btn")
                )
                GlassIconButton(
                    icon = Icons.Rounded.BookmarkAdd,
                    contentDescription = "Save as custom profile",
                    onClick = { showSaveProfileDialog = true }
                )
                GlassIconButton(
                    icon = Icons.Rounded.Check,
                    contentDescription = "Export edited photo",
                    active = true,
                    onClick = { showExportDialog = true },
                    modifier = Modifier.testTag("editor_export_btn")
                )
            }
        }

        // Photo Viewport with Hold-to-Compare
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .pointerInput(Unit) {
                    detectTapGestures(
                        onPress = {
                            viewModel.setShowOriginalHold(true)
                            tryAwaitRelease()
                            viewModel.setShowOriginalHold(false)
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            val activeBitmap = if (state.showOriginalHold) {
                state.originalPreviewBitmap
            } else {
                state.gradedPreviewBitmap ?: state.originalPreviewBitmap
            }

            if (state.isLoading) {
                CircularProgressIndicator(color = LumoraAmberBright)
            } else if (activeBitmap != null) {
                Image(
                    bitmap = activeBitmap.asImageBitmap(),
                    contentDescription = "Edited photo preview",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GlassPanel(shape = RoundedCornerShape(50)) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Compare,
                            contentDescription = null,
                            tint = if (state.showOriginalHold) OpticalCyan else LumoraAmberBright,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (state.showOriginalHold) "BEFORE (ORIGINAL)" else "HOLD FOR BEFORE · ${state.currentParams.name.uppercase()}",
                            style = MaterialTheme.typography.labelSmall,
                            color = OpticalSilver
                        )
                    }
                }
            }

            state.statusMessage?.let { msg ->
                GlassPanel(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 8.dp),
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.labelMedium,
                        color = LumoraAmberBright,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                    )
                }
            }
        }

        // Bottom Controls Workspace
        GlassPanel(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            strong = true
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                // Tab Strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    EditorTab.entries.forEach { tab ->
                        GlassChipButton(
                            label = tab.label,
                            selected = selectedTab == tab,
                            onClick = { selectedTab = tab }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                val params = state.currentParams
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(236.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    when (selectedTab) {
                        EditorTab.PROFILES -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(
                                    ColorProfileType.ORIGINAL,
                                    ColorProfileType.ADAPTIVE_NATURAL,
                                    ColorProfileType.CINEMATIC_PREMIUM,
                                    ColorProfileType.ULTRA_VIBRANT
                                ).forEach { t ->
                                    GlassChipButton(
                                        label = t.displayName,
                                        selected = params.isBuiltIn && params.profileType == t,
                                        onClick = { viewModel.applyPreset(t) }
                                    )
                                }
                                customProfiles.forEach { cp ->
                                    GlassChipButton(
                                        label = cp.name,
                                        selected = !params.isBuiltIn && params.profileId == cp.profileId,
                                        onClick = { viewModel.updateParams(cp) }
                                    )
                                }
                            }
                            PrecisionSlider(
                                label = "Profile Intensity",
                                valueText = "${(params.intensity * 100).roundToInt()}%",
                                value = params.intensity,
                                onValueChange = {
                                    viewModel.updateParams(params.copy(intensity = it), pushHistory = false)
                                },
                                valueRange = 0f..1f,
                                enabled = params.profileType != ColorProfileType.ORIGINAL
                            )
                        }

                        EditorTab.LIGHT -> {
                            PrecisionSlider("Exposure", String.format("%+.2f EV", params.exposureEv), params.exposureEv, {
                                viewModel.updateParams(params.copy(exposureEv = it, profileType = ColorProfileType.CUSTOM, isBuiltIn = false))
                            }, -2f..2f)
                            PrecisionSlider("Contrast", "${(params.contrast * 100).roundToInt()}", params.contrast, {
                                viewModel.updateParams(params.copy(contrast = it, profileType = ColorProfileType.CUSTOM, isBuiltIn = false))
                            }, -1f..1f)
                            PrecisionSlider("Highlights", "${(params.highlights * 100).roundToInt()}", params.highlights, {
                                viewModel.updateParams(params.copy(highlights = it, profileType = ColorProfileType.CUSTOM, isBuiltIn = false))
                            }, -1f..1f)
                            PrecisionSlider("Shadows", "${(params.shadows * 100).roundToInt()}", params.shadows, {
                                viewModel.updateParams(params.copy(shadows = it, profileType = ColorProfileType.CUSTOM, isBuiltIn = false))
                            }, -1f..1f)
                            PrecisionSlider("Whites", "${(params.whites * 100).roundToInt()}", params.whites, {
                                viewModel.updateParams(params.copy(whites = it, profileType = ColorProfileType.CUSTOM, isBuiltIn = false))
                            }, -1f..1f)
                            PrecisionSlider("Blacks", "${(params.blacks * 100).roundToInt()}", params.blacks, {
                                viewModel.updateParams(params.copy(blacks = it, profileType = ColorProfileType.CUSTOM, isBuiltIn = false))
                            }, -1f..1f)
                        }

                        EditorTab.COLOR -> {
                            PrecisionSlider("Temperature", "${(params.temperature * 100).roundToInt()}", params.temperature, {
                                viewModel.updateParams(params.copy(temperature = it, profileType = ColorProfileType.CUSTOM, isBuiltIn = false))
                            }, -1f..1f)
                            PrecisionSlider("Tint", "${(params.tint * 100).roundToInt()}", params.tint, {
                                viewModel.updateParams(params.copy(tint = it, profileType = ColorProfileType.CUSTOM, isBuiltIn = false))
                            }, -1f..1f)
                            PrecisionSlider("Vibrance", "${(params.vibrance * 100).roundToInt()}", params.vibrance, {
                                viewModel.updateParams(params.copy(vibrance = it, profileType = ColorProfileType.CUSTOM, isBuiltIn = false))
                            }, -1f..1f)
                            PrecisionSlider("Saturation", "${(params.saturation * 100).roundToInt()}", params.saturation, {
                                viewModel.updateParams(params.copy(saturation = it, profileType = ColorProfileType.CUSTOM, isBuiltIn = false))
                            }, -1f..1f)
                        }

                        EditorTab.HSL -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                HslChannel.entries.forEach { ch ->
                                    GlassChipButton(
                                        label = ch.label,
                                        selected = selectedHslChannel == ch,
                                        onClick = { selectedHslChannel = ch }
                                    )
                                }
                            }
                            val adj = params.hsl[selectedHslChannel] ?: HslAdjustment()
                            PrecisionSlider("${selectedHslChannel.label} Hue", "${adj.hueShift.roundToInt()}°", adj.hueShift, { h ->
                                val map = params.hsl.toMutableMap()
                                map[selectedHslChannel] = adj.copy(hueShift = h)
                                viewModel.updateParams(params.copy(hsl = map, profileType = ColorProfileType.CUSTOM, isBuiltIn = false))
                            }, -30f..30f)
                            PrecisionSlider("${selectedHslChannel.label} Saturation", "${(adj.saturation * 100).roundToInt()}", adj.saturation, { s ->
                                val map = params.hsl.toMutableMap()
                                map[selectedHslChannel] = adj.copy(saturation = s)
                                viewModel.updateParams(params.copy(hsl = map, profileType = ColorProfileType.CUSTOM, isBuiltIn = false))
                            }, -1f..1f)
                            PrecisionSlider("${selectedHslChannel.label} Luminance", "${(adj.luminance * 100).roundToInt()}", adj.luminance, { l ->
                                val map = params.hsl.toMutableMap()
                                map[selectedHslChannel] = adj.copy(luminance = l)
                                viewModel.updateParams(params.copy(hsl = map, profileType = ColorProfileType.CUSTOM, isBuiltIn = false))
                            }, -1f..1f)
                        }

                        EditorTab.CURVES -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    CurveChannel.entries.forEach { ch ->
                                        GlassChipButton(
                                            label = ch.label,
                                            selected = selectedCurveChannel == ch,
                                            accentColor = ch.color,
                                            onClick = { selectedCurveChannel = ch }
                                        )
                                    }
                                }
                                TextButton(onClick = {
                                    val resetCurve = RgbCurves.defaultCurve()
                                    val nextCurves = when (selectedCurveChannel) {
                                        CurveChannel.MASTER -> params.curves.copy(master = resetCurve)
                                        CurveChannel.RED -> params.curves.copy(red = resetCurve)
                                        CurveChannel.GREEN -> params.curves.copy(green = resetCurve)
                                        CurveChannel.BLUE -> params.curves.copy(blue = resetCurve)
                                    }
                                    viewModel.updateParams(params.copy(curves = nextCurves, profileType = ColorProfileType.CUSTOM, isBuiltIn = false))
                                }) {
                                    Text("Reset", color = OpticalCyan)
                                }
                            }
                            val currentPoints = when (selectedCurveChannel) {
                                CurveChannel.MASTER -> params.curves.master
                                CurveChannel.RED -> params.curves.red
                                CurveChannel.GREEN -> params.curves.green
                                CurveChannel.BLUE -> params.curves.blue
                            }
                            InteractiveCurveEditor(
                                points = currentPoints,
                                channelColor = selectedCurveChannel.color,
                                histogramLuma = state.imageStats.histogramLuma,
                                onPointsChanged = { updatedPts ->
                                    val nextCurves = when (selectedCurveChannel) {
                                        CurveChannel.MASTER -> params.curves.copy(master = updatedPts)
                                        CurveChannel.RED -> params.curves.copy(red = updatedPts)
                                        CurveChannel.GREEN -> params.curves.copy(green = updatedPts)
                                        CurveChannel.BLUE -> params.curves.copy(blue = updatedPts)
                                    }
                                    viewModel.updateParams(
                                        params.copy(curves = nextCurves, profileType = ColorProfileType.CUSTOM, isBuiltIn = false)
                                    )
                                }
                            )
                        }

                        EditorTab.OPTICS -> {
                            PrecisionSlider("Edge Sharpness", "${(params.sharpness * 100).roundToInt()}", params.sharpness, {
                                viewModel.updateParams(params.copy(sharpness = it, profileType = ColorProfileType.CUSTOM, isBuiltIn = false))
                            }, 0f..1f)
                            PrecisionSlider("Film Grain", "${(params.grain * 100).roundToInt()}", params.grain, {
                                viewModel.updateParams(params.copy(grain = it, profileType = ColorProfileType.CUSTOM, isBuiltIn = false))
                            }, 0f..1f)
                            PrecisionSlider("Optical Vignette", "${(params.vignette * 100).roundToInt()}", params.vignette, {
                                viewModel.updateParams(params.copy(vignette = it, profileType = ColorProfileType.CUSTOM, isBuiltIn = false))
                            }, 0f..1f)
                        }
                    }
                }
            }
        }
    }

    if (showExportDialog) {
        AlertDialog(
            onDismissRequest = { showExportDialog = false },
            title = { Text("Save as New Image") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Exports a new full-resolution JPEG in Pictures/Lumora without altering your original photo.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    ExportQuality.entries.forEach { q ->
                        GlassChipButton(
                            label = q.label,
                            selected = state.exportQuality == q,
                            onClick = { viewModel.setExportQuality(q) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !state.isExporting,
                    onClick = {
                        showExportDialog = false
                        viewModel.exportNewImage { exported ->
                            onExported(exported.id)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = LumoraAmber, contentColor = ObsidianBlack)
                ) {
                    Text(if (state.isExporting) "Exporting..." else "Export New Copy")
                }
            },
            dismissButton = {
                TextButton(onClick = { showExportDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showSaveProfileDialog) {
        AlertDialog(
            onDismissRequest = { showSaveProfileDialog = false },
            title = { Text("Save as Custom Profile") },
            text = {
                OutlinedTextField(
                    value = profileNameInput,
                    onValueChange = { profileNameInput = it },
                    label = { Text("Profile Name") },
                    placeholder = { Text("e.g. Golden Hour 35mm") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.saveAsCustomProfile(profileNameInput)
                        profileNameInput = ""
                        showSaveProfileDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = LumoraAmber, contentColor = ObsidianBlack)
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSaveProfileDialog = false }) { Text("Cancel") }
            }
        )
    }
}

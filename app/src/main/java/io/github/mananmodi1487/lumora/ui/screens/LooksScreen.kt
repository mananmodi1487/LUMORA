package io.github.mananmodi1487.lumora.ui.screens

import androidx.activity.compose.BackHandler
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.mananmodi1487.lumora.domain.model.CameraMode
import io.github.mananmodi1487.lumora.domain.model.ColorGradeParams
import io.github.mananmodi1487.lumora.domain.model.ColorProfileType
import io.github.mananmodi1487.lumora.domain.model.LumoraLooks
import io.github.mananmodi1487.lumora.ui.components.CameraPermissionScreen
import io.github.mananmodi1487.lumora.ui.components.CameraPreviewHost
import io.github.mananmodi1487.lumora.ui.components.GlassIconButton
import io.github.mananmodi1487.lumora.ui.components.GlassPanel
import io.github.mananmodi1487.lumora.ui.components.PrecisionSlider
import io.github.mananmodi1487.lumora.ui.components.rememberCameraPermissionState
import io.github.mananmodi1487.lumora.ui.theme.CharcoalElevated
import io.github.mananmodi1487.lumora.ui.theme.CharcoalSurface
import io.github.mananmodi1487.lumora.ui.theme.GlassBorder
import io.github.mananmodi1487.lumora.ui.theme.LocalReducedMotion
import io.github.mananmodi1487.lumora.ui.theme.LumoraMotion
import io.github.mananmodi1487.lumora.ui.theme.ObsidianBlack
import io.github.mananmodi1487.lumora.ui.theme.PearlWhite
import io.github.mananmodi1487.lumora.ui.theme.TitaniumGrey
import io.github.mananmodi1487.lumora.ui.viewmodel.CameraViewModel
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@Composable
fun LooksScreen(
    viewModel: CameraViewModel,
    onDone: () -> Unit
) {
    val (hasPermission, requestPermission) = rememberCameraPermissionState()
    if (!hasPermission) {
        CameraPermissionScreen(onRequestPermission = requestPermission)
        return
    }

    BackHandler(onBack = onDone)

    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val customProfiles by viewModel.customProfiles.collectAsStateWithLifecycle()
    val lookThumbnails by viewModel.lookThumbnails.collectAsStateWithLifecycle()
    val focusStatus by viewModel.focusStatus.collectAsStateWithLifecycle()

    var previewView by remember { mutableStateOf<PreviewView?>(null) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var customName by remember { mutableStateOf("") }

    val builtInLooks = remember { LumoraLooks.allBuiltIn(0.85f) }
    val allLooks = remember(builtInLooks, customProfiles) { builtInLooks + customProfiles }

    LaunchedEffect(previewView) {
        val pv = previewView ?: return@LaunchedEffect
        viewModel.setCameraMode(CameraMode.PHOTO, lifecycleOwner, pv)
        // Allow first preview frame to render before capturing live thumbnail snapshot
        delay(280L)
        viewModel.refreshLookThumbnails(pv, force = false)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
    ) {
        // Large Live Camera Preview with Active Look Applied
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            CameraPreviewHost(
                activeGradeParams = uiState.activeGradeParams,
                gridMode = uiState.gridMode,
                focusStatus = focusStatus,
                levelReading = null,
                showLevelIndicator = false,
                focusPeakingBitmap = null,
                showShutterFlash = false,
                exposureOffset = uiState.exposureSliderValue,
                onPreviewViewReady = { pv -> previewView = pv },
                onApplyLookEffect = viewModel::applyPreviewLookEffect,
                onZoomBy = viewModel::zoomBy,
                onTapToFocus = viewModel::tapToFocus,
                onExposureOffsetChange = viewModel::setQuickExposureOffset
            )

            // Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back to Camera",
                    onClick = onDone,
                    modifier = Modifier.testTag("looks_back_btn")
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassIconButton(
                        icon = Icons.Rounded.Refresh,
                        contentDescription = "Refresh live preview thumbnails",
                        onClick = {
                            previewView?.let { pv -> viewModel.refreshLookThumbnails(pv, force = true) }
                        },
                        modifier = Modifier.testTag("looks_refresh_btn")
                    )
                    GlassIconButton(
                        icon = Icons.Rounded.RestartAlt,
                        contentDescription = "Reset to Original",
                        onClick = viewModel::resetLookToOriginal,
                        modifier = Modifier.testTag("looks_reset_btn")
                    )
                    GlassIconButton(
                        icon = Icons.Rounded.BookmarkAdd,
                        contentDescription = "Save as custom look",
                        onClick = { showSaveDialog = true },
                        modifier = Modifier.testTag("looks_save_btn")
                    )
                    GlassIconButton(
                        icon = Icons.Rounded.Check,
                        contentDescription = "Apply and return",
                        active = true,
                        onClick = onDone,
                        modifier = Modifier.testTag("looks_done_btn")
                    )
                }
            }

            // Active Look Label Pill
            GlassPanel(
                shape = RoundedCornerShape(50),
                strong = true,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 14.dp)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = uiState.activeGradeParams.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = PearlWhite
                    )
                    Text(
                        text = LumoraLooks.shortDescription(uiState.activeGradeParams.profileId),
                        style = MaterialTheme.typography.labelSmall,
                        color = TitaniumGrey,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Bottom Looks Selector & Intensity Control
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(ObsidianBlack)
                .navigationBarsPadding()
                .padding(top = 14.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "LOOKS (${allLooks.size})",
                    style = MaterialTheme.typography.labelSmall,
                    color = TitaniumGrey
                )
                if (uiState.isRenderingLookThumbnails) {
                    CircularProgressIndicator(
                        color = PearlWhite,
                        strokeWidth = 1.5.dp,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }

            LazyRow(
                contentPadding = PaddingValues(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(allLooks, key = { it.profileId }) { look ->
                    val selected = uiState.activeGradeParams.profileId == look.profileId
                    val thumb = lookThumbnails[look.profileId]
                    LookThumbnailCard(
                        look = look,
                        thumbnail = thumb,
                        selected = selected,
                        onClick = {
                            if (look.isBuiltIn) {
                                val targetIntensity = if (look.profileType == ColorProfileType.ORIGINAL) {
                                    0f
                                } else {
                                    uiState.activeGradeParams.intensity.takeIf { it > 0.05f } ?: look.intensity
                                }
                                viewModel.selectLook(LumoraLooks.byId(look.profileId, targetIntensity), persist = true)
                            } else {
                                viewModel.selectCustomProfile(look)
                            }
                        }
                    )
                }
            }

            Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                PrecisionSlider(
                    label = "Intensity",
                    valueText = if (uiState.activeGradeParams.profileType == ColorProfileType.ORIGINAL) {
                        "Off"
                    } else {
                        "${(uiState.activeGradeParams.intensity * 100).roundToInt()}%"
                    },
                    value = uiState.activeGradeParams.intensity,
                    valueRange = 0f..1f,
                    enabled = uiState.activeGradeParams.profileType != ColorProfileType.ORIGINAL,
                    onValueChange = viewModel::updateProfileIntensity
                )
            }
        }
    }

    if (showSaveDialog) {
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            title = { Text("Save Custom Look") },
            text = {
                OutlinedTextField(
                    value = customName,
                    onValueChange = { customName = it },
                    label = { Text("Look name") },
                    placeholder = { Text("e.g. Sunday Morning") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.saveCurrentLookAsCustomProfile(customName)
                        customName = ""
                        showSaveDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PearlWhite,
                        contentColor = ObsidianBlack
                    )
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun LookThumbnailCard(
    look: ColorGradeParams,
    thumbnail: android.graphics.Bitmap?,
    selected: Boolean,
    onClick: () -> Unit
) {
    val reducedMotion = LocalReducedMotion.current
    val scale by animateFloatAsState(
        targetValue = if (selected) 1.04f else 1f,
        animationSpec = LumoraMotion.tactileSpring(reducedMotion),
        label = "look_card_scale"
    )
    Column(
        modifier = Modifier
            .width(78.dp)
            .scale(scale)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "${look.name} look" }
            .testTag("look_card_${look.profileId}"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .width(74.dp)
                .height(92.dp)
                .clip(RoundedCornerShape(12.dp))
                .border(
                    width = if (selected) 2.dp else 0.75.dp,
                    color = if (selected) PearlWhite else GlassBorder,
                    shape = RoundedCornerShape(12.dp)
                )
                .background(
                    Brush.verticalGradient(
                        listOf(CharcoalElevated, CharcoalSurface)
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            if (thumbnail != null) {
                Image(
                    bitmap = thumbnail.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Text(
                    text = look.name.take(2).uppercase(),
                    style = MaterialTheme.typography.titleMedium,
                    color = TitaniumGrey
                )
            }
            if (!look.isBuiltIn) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color.Black.copy(alpha = 0.6f))
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = "MY",
                        style = MaterialTheme.typography.labelSmall,
                        color = PearlWhite
                    )
                }
            }
        }
        Text(
            text = look.name,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) PearlWhite else TitaniumGrey,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

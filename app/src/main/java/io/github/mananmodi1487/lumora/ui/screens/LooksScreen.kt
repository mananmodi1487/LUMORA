package io.github.mananmodi1487.lumora.ui.screens

import androidx.activity.compose.BackHandler
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.mananmodi1487.lumora.domain.model.CameraMode
import io.github.mananmodi1487.lumora.domain.model.ColorGradeParams
import io.github.mananmodi1487.lumora.domain.model.ColorProfileType
import io.github.mananmodi1487.lumora.domain.model.LookFamily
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
import io.github.mananmodi1487.lumora.ui.theme.RecordCrimson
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
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val customProfiles by viewModel.customProfiles.collectAsStateWithLifecycle()
    val lookThumbnails by viewModel.lookThumbnails.collectAsStateWithLifecycle()
    val focusStatus by viewModel.focusStatus.collectAsStateWithLifecycle()

    var previewView by remember { mutableStateOf<PreviewView?>(null) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var customName by remember { mutableStateOf("") }
    var selectedFamily by remember { mutableStateOf(LookFamily.ALL) }
    var isComparingOriginal by remember { mutableStateOf(false) }

    val builtInLooks = remember { LumoraLooks.allBuiltIn(0.85f) }
    val allLooks = remember(builtInLooks, customProfiles) { builtInLooks + customProfiles }
    val lookByIdMap = remember(allLooks) { allLooks.associateBy { it.profileId } }

    val favoriteIds = settings.favoriteLookIds
    val recentIds = settings.recentLookIds

    val filteredLooks = remember(selectedFamily, allLooks, favoriteIds, recentIds, lookByIdMap) {
        when (selectedFamily) {
            LookFamily.ALL -> allLooks
            LookFamily.FAVORITES -> allLooks.filter { it.profileId in favoriteIds }
            LookFamily.RECENT -> recentIds.mapNotNull { lookByIdMap[it] }
            else -> allLooks.filter { it.isBuiltIn && it.family == selectedFamily }
        }
    }

    val activeLook = uiState.activeGradeParams
    val isActiveFavorite = activeLook.profileId in favoriteIds
    val previewGradeParams = if (isComparingOriginal) LumoraLooks.original() else activeLook

    LaunchedEffect(previewView) {
        val pv = previewView ?: return@LaunchedEffect
        viewModel.setCameraMode(CameraMode.PHOTO, lifecycleOwner, pv)
        delay(280L)
        viewModel.refreshLookThumbnails(pv, force = false)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
    ) {
        // Large Live Camera Preview with Active Look Applied (or Original while held)
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            CameraPreviewHost(
                activeGradeParams = previewGradeParams,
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

            // Bottom Overlay: Active Look Label + Favorite Toggle + Hold-to-Compare Before/After
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Hold-to-Compare Original Pill
                Surface(
                    shape = CircleShape,
                    color = if (isComparingOriginal) PearlWhite else Color.Black.copy(alpha = 0.56f),
                    border = androidx.compose.foundation.BorderStroke(
                        width = 0.75.dp,
                        color = if (isComparingOriginal) PearlWhite else GlassBorder
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onPress = {
                                    isComparingOriginal = true
                                    try {
                                        tryAwaitRelease()
                                    } finally {
                                        isComparingOriginal = false
                                    }
                                }
                            )
                        }
                        .semantics { contentDescription = "Hold to compare original ungraded preview" }
                        .testTag("looks_compare_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Compare,
                            contentDescription = null,
                            tint = if (isComparingOriginal) ObsidianBlack else PearlWhite,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (isComparingOriginal) "BEFORE" else "HOLD",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = if (isComparingOriginal) ObsidianBlack else PearlWhite
                        )
                    }
                }

                // Active Look Name & Short Description
                GlassPanel(
                    shape = RoundedCornerShape(24.dp),
                    strong = true,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 8.dp)
                ) {
                    AnimatedContent(
                        targetState = if (isComparingOriginal) "Original" to "Showing untouched sensor preview"
                        else activeLook.name to LumoraLooks.shortDescription(activeLook.profileId),
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "active_look_pill"
                    ) { (title, subtitle) ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleSmall,
                                color = PearlWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = TitaniumGrey,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Favorite Heart Toggle for Active Look
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.56f),
                    border = androidx.compose.foundation.BorderStroke(0.75.dp, GlassBorder),
                    modifier = Modifier.size(48.dp)
                ) {
                    IconButton(
                        onClick = { viewModel.toggleFavoriteLook(activeLook.profileId) },
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("looks_favorite_active_btn")
                    ) {
                        Icon(
                            imageVector = if (isActiveFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = if (isActiveFavorite) "Remove from favorites" else "Add to favorites",
                            tint = if (isActiveFavorite) RecordCrimson else PearlWhite,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }

        // Bottom Looks Studio Controls
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(ObsidianBlack)
                .navigationBarsPadding()
                .padding(top = 10.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header row with count & thumbnail progress
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${selectedFamily.label.uppercase()} (${filteredLooks.size})",
                    style = MaterialTheme.typography.labelSmall,
                    color = TitaniumGrey
                )
                if (uiState.isRenderingLookThumbnails) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CircularProgressIndicator(
                            color = PearlWhite,
                            strokeWidth = 1.5.dp,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "Caching",
                            style = MaterialTheme.typography.labelSmall,
                            color = TitaniumGrey
                        )
                    }
                }
            }

            // Family Filter Chip Strip
            LazyRow(
                contentPadding = PaddingValues(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.testTag("looks_family_filter_row")
            ) {
                items(LookFamily.entries, key = { it.name }) { family ->
                    val isSelected = selectedFamily == family
                    Surface(
                        onClick = { selectedFamily = family },
                        shape = CircleShape,
                        color = if (isSelected) PearlWhite else CharcoalSurface,
                        border = androidx.compose.foundation.BorderStroke(
                            width = 0.75.dp,
                            color = if (isSelected) PearlWhite else GlassBorder
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .semantics { contentDescription = "${family.label} looks filter" }
                            .testTag("looks_family_chip_${family.name.lowercase()}")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = family.label,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                                ),
                                color = if (isSelected) ObsidianBlack else TitaniumGrey,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Thumbnails Carousel (or helpful empty state for Favs / Recent)
            if (filteredLooks.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(114.dp)
                        .padding(horizontal = 24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = when (selectedFamily) {
                            LookFamily.FAVORITES -> "Tap the heart on any look to pin it here."
                            LookFamily.RECENT -> "Looks you try will appear here."
                            else -> "No looks in this category."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = TitaniumGrey
                    )
                }
            } else {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.testTag("looks_carousel")
                ) {
                    items(filteredLooks, key = { it.profileId }) { look ->
                        val selected = activeLook.profileId == look.profileId
                        val isFav = look.profileId in favoriteIds
                        val thumb = lookThumbnails[look.profileId]
                        LookThumbnailCard(
                            look = look,
                            thumbnail = thumb,
                            selected = selected,
                            isFavorite = isFav,
                            onClick = {
                                if (look.isBuiltIn) {
                                    val targetIntensity = when {
                                        look.profileType == ColorProfileType.ORIGINAL -> 0f
                                        look.isMonochrome -> activeLook.intensity.takeIf { it > 0.2f } ?: 1f
                                        else -> activeLook.intensity.takeIf { it > 0.05f } ?: look.intensity
                                    }
                                    viewModel.selectLook(LumoraLooks.byId(look.profileId, targetIntensity), persist = true)
                                } else {
                                    viewModel.selectCustomProfile(look)
                                }
                            }
                        )
                    }
                }
            }

            Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                PrecisionSlider(
                    label = "Intensity",
                    valueText = if (activeLook.profileType == ColorProfileType.ORIGINAL) {
                        "Off"
                    } else {
                        "${(activeLook.intensity * 100).roundToInt()}%"
                    },
                    value = activeLook.intensity,
                    valueRange = 0f..1f,
                    enabled = activeLook.profileType != ColorProfileType.ORIGINAL,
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
    isFavorite: Boolean,
    onClick: () -> Unit
) {
    val reducedMotion = LocalReducedMotion.current
    val scale by animateFloatAsState(
        targetValue = if (selected) 1.05f else 1f,
        animationSpec = LumoraMotion.tactileSpring(reducedMotion),
        label = "look_card_scale"
    )
    Column(
        modifier = Modifier
            .width(78.dp)
            .scale(scale)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics {
                contentDescription = if (isFavorite) "${look.name} favorite look" else "${look.name} look"
            }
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
            if (isFavorite) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(4.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.6f))
                        .padding(3.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Favorite,
                        contentDescription = null,
                        tint = RecordCrimson,
                        modifier = Modifier.size(11.dp)
                    )
                }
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

package io.github.mananmodi1487.lumora.ui.screens

import android.net.Uri
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.mananmodi1487.lumora.R
import io.github.mananmodi1487.lumora.domain.model.CameraMode
import io.github.mananmodi1487.lumora.domain.model.LumoraLooks
import io.github.mananmodi1487.lumora.domain.model.PortraitApertureStop
import io.github.mananmodi1487.lumora.domain.model.PortraitCropRatio
import io.github.mananmodi1487.lumora.domain.model.PortraitStudioTool
import io.github.mananmodi1487.lumora.ui.components.ApertureRulerControl
import io.github.mananmodi1487.lumora.ui.components.CameraPermissionScreen
import io.github.mananmodi1487.lumora.ui.components.CameraPreviewHost
import io.github.mananmodi1487.lumora.ui.components.CircularZoomControl
import io.github.mananmodi1487.lumora.ui.components.GalleryThumbButton
import io.github.mananmodi1487.lumora.ui.components.GlassChipButton
import io.github.mananmodi1487.lumora.ui.components.GlassIconButton
import io.github.mananmodi1487.lumora.ui.components.GlassPanel
import io.github.mananmodi1487.lumora.ui.components.LumoraShutterButton
import io.github.mananmodi1487.lumora.ui.components.PortraitLightingCarousel
import io.github.mananmodi1487.lumora.ui.components.PrecisionSlider
import io.github.mananmodi1487.lumora.ui.components.formatZoomLabel
import io.github.mananmodi1487.lumora.ui.components.rememberCameraPermissionState
import io.github.mananmodi1487.lumora.ui.theme.GlassBorder
import io.github.mananmodi1487.lumora.ui.theme.GlassSurfaceStrong
import io.github.mananmodi1487.lumora.ui.theme.ObsidianBlack
import io.github.mananmodi1487.lumora.ui.theme.PearlWhite
import io.github.mananmodi1487.lumora.ui.theme.TitaniumGrey
import io.github.mananmodi1487.lumora.ui.viewmodel.CameraViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

@Composable
fun PortraitCameraScreen(
    viewModel: CameraViewModel,
    onBackToPhoto: () -> Unit,
    onOpenPortraitEditor: (String) -> Unit,
    onOpenGallery: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val (hasPermission, requestPermission) = rememberCameraPermissionState()
    if (!hasPermission) {
        CameraPermissionScreen(onRequestPermission = requestPermission)
        return
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val portraitState by viewModel.portraitState.collectAsStateWithLifecycle()
    val liveOverlay by viewModel.livePortraitOverlay.collectAsStateWithLifecycle()
    val galleryItems by viewModel.galleryItems.collectAsStateWithLifecycle()
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val focusStatus by viewModel.focusStatus.collectAsStateWithLifecycle()
    val levelReading by viewModel.levelReading.collectAsStateWithLifecycle()

    var previewView by remember { mutableStateOf<PreviewView?>(null) }
    var activeTool by remember { mutableStateOf(PortraitStudioTool.LIGHTING) }
    var showOriginalHold by remember { mutableStateOf(false) }

    val activeSensor = uiState.capabilities.forFacing(uiState.isFrontCamera)
    val isHardwareAperture = activeSensor?.supportsAdjustableAperture == true
    val oemBokehSupported = uiState.capabilities.extensions.bokehSupportedFor(uiState.isFrontCamera)
    val oemBokehActive = oemBokehSupported && portraitState.useOemBokehIfAvailable

    LaunchedEffect(previewView) {
        val pv = previewView ?: return@LaunchedEffect
        // TextureView mode allows reading live preview frames for offline selfie segmentation
        pv.implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        viewModel.setCameraMode(CameraMode.PORTRAIT, lifecycleOwner, pv)
    }

    // Live Portrait segmentation loop ONLY active while PortraitCameraScreen is on screen
    LaunchedEffect(previewView) {
        val pv = previewView ?: return@LaunchedEffect
        while (isActive) {
            viewModel.processPortraitPreviewFrame(pv)
            delay(110L)
        }
    }

    DisposableEffect(Unit) {
        viewModel.startSensors()
        onDispose {
            viewModel.stopSensors()
            viewModel.clearPortraitLiveOverlay()
        }
    }

    val latestMediaUri = galleryItems.firstOrNull()?.mediaStoreUri?.let(Uri::parse)
    val minZ = minOf(telemetry.zoomMin, activeSensor?.minZoomRatio ?: telemetry.zoomMin).coerceAtLeast(0.4f)
    val maxZ = maxOf(telemetry.zoomMax, activeSensor?.maxZoomRatio ?: telemetry.zoomMax).coerceAtLeast(1f)
    val params = portraitState.params

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
    ) {
        // Full-size live camera preview with real-time Portrait Lighting + Depth overlay
        CameraPreviewHost(
            activeGradeParams = LumoraLooks.original(),
            gridMode = uiState.gridMode,
            focusStatus = focusStatus,
            levelReading = levelReading,
            showLevelIndicator = settings.showLevelIndicator,
            focusPeakingBitmap = null,
            showShutterFlash = uiState.showShutterFlashOverlay,
            exposureOffset = uiState.exposureSliderValue,
            onPreviewViewReady = { pv ->
                pv.implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                previewView = pv
            },
            onApplyLookEffect = { pv, _ ->
                if (pv.implementationMode != PreviewView.ImplementationMode.COMPATIBLE) {
                    pv.implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                }
            },
            onZoomBy = viewModel::zoomBy,
            onTapToFocus = viewModel::tapToFocus,
            onExposureOffsetChange = viewModel::setQuickExposureOffset
        ) {
            // Live segmented portrait preview overlay (hidden while user holds Before/After)
            val overlayBmp = liveOverlay
            if (!showOriginalHold && overlayBmp != null && !overlayBmp.isRecycled) {
                Image(
                    bitmap = overlayBmp.asImageBitmap(),
                    contentDescription = "Live portrait lighting preview",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Processing indicator pill
            AnimatedVisibility(
                visible = uiState.isProcessingCapture,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(bottom = 140.dp)
            ) {
                GlassPanel(shape = RoundedCornerShape(50), strong = true) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(
                            color = PearlWhite,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Refining portrait…",
                            style = MaterialTheme.typography.labelMedium,
                            color = PearlWhite
                        )
                    }
                }
            }

            // Subtle toast / error pill
            AnimatedVisibility(
                visible = uiState.statusToastMessage != null || uiState.cameraError != null,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 64.dp)
            ) {
                GlassPanel(shape = RoundedCornerShape(50), strong = true) {
                    Text(
                        text = uiState.statusToastMessage ?: uiState.cameraError ?: "",
                        style = MaterialTheme.typography.labelMedium,
                        color = PearlWhite,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                    )
                }
            }
        }

        // Top Bar: Back, Aperture/Lens Indicator, PORTRAIT Label, Bokeh Badge, Settings
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GlassIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back to Photo camera",
                    onClick = onBackToPhoto,
                    modifier = Modifier.testTag("portrait_back_btn")
                )

                GlassPanel(shape = RoundedCornerShape(50), strong = true) {
                    Text(
                        text = "${if (params.apertureStop == PortraitApertureStop.OFF) "Off" else params.apertureStop.label} · ${formatZoomLabel(uiState.zoomRatio)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = PearlWhite,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "PORTRAIT",
                    style = MaterialTheme.typography.labelMedium.copy(
                        letterSpacing = 1.6.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = PearlWhite
                )
                Text(
                    text = when {
                        oemBokehActive -> "OEM BOKEH"
                        portraitState.liveSubjectDetected -> "SUBJECT LOCKED"
                        else -> "OFFLINE STUDIO"
                    },
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, letterSpacing = 0.8.sp),
                    color = TitaniumGrey
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (oemBokehSupported) {
                    GlassPanel(
                        shape = RoundedCornerShape(50),
                        strong = oemBokehActive,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable(role = Role.Switch) {
                                previewView?.let { pv -> viewModel.toggleOemBokeh(lifecycleOwner, pv) }
                            }
                            .testTag("portrait_oem_bokeh_badge")
                    ) {
                        Text(
                            text = if (oemBokehActive) "BOKEH ON" else "BOKEH",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = if (oemBokehActive) PearlWhite else TitaniumGrey,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                        )
                    }
                }
                GlassIconButton(
                    icon = Icons.Rounded.Settings,
                    contentDescription = stringResource(R.string.cd_settings),
                    onClick = onOpenSettings,
                    modifier = Modifier.testTag("portrait_settings_btn")
                )
            }
        }

        // Hold-to-Compare Before/After pill floating above studio panel
        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(top = 66.dp, end = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            portraitState.lastSavedPortraitId?.let { savedId ->
                GlassPanel(
                    shape = RoundedCornerShape(50),
                    strong = true,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable(role = Role.Button) { onOpenPortraitEditor(savedId) }
                        .testTag("portrait_edit_last_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = null,
                            tint = PearlWhite,
                            modifier = Modifier.size(14.dp)
                        )
                        Text("Edit", style = MaterialTheme.typography.labelSmall, color = PearlWhite)
                    }
                }
            }

            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(50))
                    .background(GlassSurfaceStrong)
                    .border(0.75.dp, GlassBorder, RoundedCornerShape(50))
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onPress = {
                                showOriginalHold = true
                                tryAwaitRelease()
                                showOriginalHold = false
                            }
                        )
                    }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
                    .semantics { contentDescription = "Hold to compare original unedited preview" }
                    .testTag("portrait_compare_btn"),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Compare,
                        contentDescription = null,
                        tint = if (showOriginalHold) PearlWhite else TitaniumGrey,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = if (showOriginalHold) "ORIGINAL" else "HOLD",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = if (showOriginalHold) PearlWhite else TitaniumGrey
                    )
                }
            }
        }

        // Translucent Floating Liquid Glass Portrait Studio Panel + Capture Controls
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(ObsidianBlack.copy(alpha = 0.62f))
                .border(width = 0.5.dp, color = Color.White.copy(alpha = 0.14f), shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                .navigationBarsPadding()
                .padding(top = 10.dp, bottom = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Compact circular zoom ring
            CircularZoomControl(
                zoomRatio = uiState.zoomRatio,
                zoomKind = uiState.zoomKind,
                minZoom = minZ,
                maxZoom = maxZ,
                lensOptions = uiState.lensOptions,
                digitalZoomStops = uiState.digitalZoomStops,
                onSelectZoom = viewModel::setZoomRatio
            )

            // Active Tool Panel
            when (activeTool) {
                PortraitStudioTool.LIGHTING -> {
                    PortraitLightingCarousel(
                        selectedPreset = params.preset,
                        onSelectPreset = viewModel::selectPortraitPreset,
                        showDescription = true
                    )
                }

                PortraitStudioTool.DEPTH -> {
                    ApertureRulerControl(
                        selectedStop = params.apertureStop,
                        onSelectStop = { stop ->
                            viewModel.updatePortraitParams { it.copy(apertureStop = stop) }
                        },
                        isHardwareAdjustable = isHardwareAperture
                    )
                    PrecisionSlider(
                        label = "Background Blur Intensity",
                        valueText = "${(params.blurIntensity * 100).toInt()}%",
                        value = params.blurIntensity,
                        onValueChange = { v -> viewModel.updatePortraitParams { it.copy(blurIntensity = v) } },
                        valueRange = 0f..1f,
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                }

                PortraitStudioTool.COLOUR -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(144.dp)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        PrecisionSlider(
                            label = "Effect Intensity",
                            valueText = "${(params.effectIntensity * 100).toInt()}%",
                            value = params.effectIntensity,
                            onValueChange = { v -> viewModel.updatePortraitParams { it.copy(effectIntensity = v) } },
                            valueRange = 0f..1f
                        )
                        PrecisionSlider(
                            label = "Subject Brightness",
                            valueText = String.format("%+.0f", params.subjectBrightness * 100),
                            value = params.subjectBrightness,
                            onValueChange = { v -> viewModel.updatePortraitParams { it.copy(subjectBrightness = v) } },
                            valueRange = -0.5f..0.5f
                        )
                        PrecisionSlider(
                            label = "Background Exposure",
                            valueText = String.format("%+.0f", params.backgroundExposure * 100),
                            value = params.backgroundExposure,
                            onValueChange = { v -> viewModel.updatePortraitParams { it.copy(backgroundExposure = v) } },
                            valueRange = -1f..1f
                        )
                        PrecisionSlider(
                            label = "Colour Temperature",
                            valueText = String.format("%+.0f", params.temperature * 100),
                            value = params.temperature,
                            onValueChange = { v -> viewModel.updatePortraitParams { it.copy(temperature = v) } },
                            valueRange = -1f..1f
                        )
                        PrecisionSlider(
                            label = "Highlight Balance",
                            valueText = String.format("%+.0f", params.highlightBalance * 100),
                            value = params.highlightBalance,
                            onValueChange = { v -> viewModel.updatePortraitParams { it.copy(highlightBalance = v) } },
                            valueRange = -0.5f..0.5f
                        )
                        PrecisionSlider(
                            label = "Shadow Balance",
                            valueText = String.format("%+.0f", params.shadowBalance * 100),
                            value = params.shadowBalance,
                            onValueChange = { v -> viewModel.updatePortraitParams { it.copy(shadowBalance = v) } },
                            valueRange = -0.5f..0.5f
                        )
                        PrecisionSlider(
                            label = "Edge Softness",
                            valueText = "${(params.edgeSoftness * 100).toInt()}%",
                            value = params.edgeSoftness,
                            onValueChange = { v -> viewModel.updatePortraitParams { it.copy(edgeSoftness = v) } },
                            valueRange = 0f..1f
                        )
                    }
                }

                PortraitStudioTool.CROP -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PortraitCropRatio.entries.forEach { ratio ->
                            GlassChipButton(
                                label = ratio.label,
                                selected = params.cropRatio == ratio,
                                onClick = { viewModel.updatePortraitParams { it.copy(cropRatio = ratio) } },
                                modifier = Modifier.testTag("portrait_crop_${ratio.name.lowercase()}")
                            )
                        }
                    }
                }
            }

            // Bottom Studio Toolbar: Cancel, Lighting, Depth, Colour, Crop, Reset
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(50))
                        .clickable(role = Role.Button, onClick = onBackToPhoto)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Cancel", style = MaterialTheme.typography.labelSmall, color = TitaniumGrey)
                }

                PortraitStudioTool.entries.forEach { tool ->
                    val selected = activeTool == tool
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(50))
                            .background(if (selected) Color.White.copy(alpha = 0.14f) else Color.Transparent)
                            .clickable(role = Role.Tab) { activeTool = tool }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("portrait_tool_${tool.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = tool.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                            ),
                            color = if (selected) PearlWhite else TitaniumGrey
                        )
                    }
                }

                GlassIconButton(
                    icon = Icons.Rounded.Refresh,
                    contentDescription = "Reset portrait settings",
                    onClick = viewModel::resetPortraitParams,
                    modifier = Modifier.testTag("portrait_reset_btn")
                )
            }

            // Primary Capture Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                GalleryThumbButton(
                    latestUri = latestMediaUri,
                    onClick = onOpenGallery
                )

                LumoraShutterButton(
                    isVideoMode = false,
                    isRecording = false,
                    isBusy = uiState.isCapturing || uiState.isProcessingCapture,
                    hapticEnabled = settings.hapticShutter,
                    onClick = { viewModel.triggerPortraitCapture() },
                    modifier = Modifier.testTag("portrait_shutter_btn")
                )

                GlassIconButton(
                    icon = Icons.Rounded.Cameraswitch,
                    contentDescription = stringResource(R.string.cd_switch_camera),
                    onClick = {
                        previewView?.let { pv -> viewModel.toggleFrontBack(lifecycleOwner, pv) }
                    },
                    modifier = Modifier.testTag("portrait_switch_camera_btn")
                )
            }
        }
    }
}

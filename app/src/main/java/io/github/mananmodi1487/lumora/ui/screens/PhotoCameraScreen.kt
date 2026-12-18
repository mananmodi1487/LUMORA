package io.github.mananmodi1487.lumora.ui.screens

import android.net.Uri
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FlashAuto
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Timer10
import androidx.compose.material.icons.rounded.Timer3
import androidx.compose.material.icons.rounded.Tune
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
import io.github.mananmodi1487.lumora.BuildConfig
import io.github.mananmodi1487.lumora.R
import io.github.mananmodi1487.lumora.domain.model.CameraMode
import io.github.mananmodi1487.lumora.domain.model.FlashModeOption
import io.github.mananmodi1487.lumora.domain.model.TimerOption
import io.github.mananmodi1487.lumora.domain.model.ZoomKind
import io.github.mananmodi1487.lumora.ui.components.CameraPermissionScreen
import io.github.mananmodi1487.lumora.ui.components.CameraPreviewHost
import io.github.mananmodi1487.lumora.ui.components.CircularZoomControl
import io.github.mananmodi1487.lumora.ui.components.DebugDiagnosticsOverlay
import io.github.mananmodi1487.lumora.ui.components.GalleryThumbButton
import io.github.mananmodi1487.lumora.ui.components.GlassIconButton
import io.github.mananmodi1487.lumora.ui.components.GlassPanel
import io.github.mananmodi1487.lumora.ui.components.LiveHistogramCard
import io.github.mananmodi1487.lumora.ui.components.rememberCameraPermissionState
import io.github.mananmodi1487.lumora.ui.theme.GlassBorder
import io.github.mananmodi1487.lumora.ui.theme.GlassSurface
import io.github.mananmodi1487.lumora.ui.theme.GlassSurfaceStrong
import io.github.mananmodi1487.lumora.ui.theme.ObsidianBlack
import io.github.mananmodi1487.lumora.ui.theme.PearlWhite
import io.github.mananmodi1487.lumora.ui.theme.TitaniumGrey
import io.github.mananmodi1487.lumora.ui.viewmodel.CameraViewModel

@Composable
fun PhotoCameraScreen(
    viewModel: CameraViewModel,
    onOpenPortrait: () -> Unit,
    onOpenNight: () -> Unit,
    onOpenVideo: () -> Unit,
    onOpenLooks: () -> Unit,
    onOpenPro: () -> Unit,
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
    val galleryItems by viewModel.galleryItems.collectAsStateWithLifecycle()
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val focusStatus by viewModel.focusStatus.collectAsStateWithLifecycle()
    val levelReading by viewModel.levelReading.collectAsStateWithLifecycle()
    val liveStats by viewModel.liveStatsFlow.collectAsStateWithLifecycle()
    val diagnostics by viewModel.diagnosticsFlow.collectAsStateWithLifecycle()

    var previewView by remember { mutableStateOf<PreviewView?>(null) }

    LaunchedEffect(previewView) {
        val pv = previewView ?: return@LaunchedEffect
        viewModel.setCameraMode(CameraMode.PHOTO, lifecycleOwner, pv)
    }

    DisposableEffect(Unit) {
        viewModel.startSensors()
        onDispose { viewModel.stopSensors() }
    }

    val latestMediaUri = galleryItems.firstOrNull()?.mediaStoreUri?.let(Uri::parse)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
    ) {
        CameraPreviewHost(
            activeGradeParams = uiState.activeGradeParams,
            gridMode = uiState.gridMode,
            focusStatus = focusStatus,
            levelReading = levelReading,
            showLevelIndicator = settings.showLevelIndicator,
            focusPeakingBitmap = null,
            showShutterFlash = uiState.showShutterFlashOverlay,
            exposureOffset = uiState.exposureSliderValue,
            onPreviewViewReady = { pv -> previewView = pv },
            onApplyLookEffect = viewModel::applyPreviewLookEffect,
            onZoomBy = viewModel::zoomBy,
            onTapToFocus = viewModel::tapToFocus,
            onExposureOffsetChange = viewModel::setQuickExposureOffset
        ) {
            // Optional Live Histogram only when explicitly enabled in Settings
            if (settings.showHistogramInAuto) {
                LiveHistogramCard(
                    stats = liveStats,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .statusBarsPadding()
                        .padding(top = 68.dp, end = 14.dp)
                )
            }

            // Debug-only Diagnostics Overlay
            if (BuildConfig.DEBUG && settings.showDiagnosticsHud) {
                DebugDiagnosticsOverlay(
                    enabled = true,
                    snapshot = diagnostics,
                    onFrameMetricsSample = viewModel::reportUiFrameMetrics,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .statusBarsPadding()
                        .padding(top = 68.dp, start = 14.dp)
                )
            }

            // Self-timer Countdown
            if (uiState.countdownRemainingSec > 0) {
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .clip(CircleShape)
                        .background(GlassSurfaceStrong)
                        .border(1.dp, GlassBorder, CircleShape)
                        .clickable { viewModel.cancelCountdown() }
                        .padding(horizontal = 32.dp, vertical = 20.dp)
                ) {
                    Text(
                        text = "${uiState.countdownRemainingSec}",
                        style = MaterialTheme.typography.displayMedium,
                        color = PearlWhite
                    )
                }
            }

            // Minimal Processing / Night Burst Feedback
            AnimatedVisibility(
                visible = uiState.nightBurstProgressText != null || uiState.isProcessingCapture,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 24.dp)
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
                            text = uiState.nightBurstProgressText ?: "Saving…",
                            style = MaterialTheme.typography.labelMedium,
                            color = PearlWhite
                        )
                        if (uiState.nightBurstProgressText != null) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Cancel",
                                tint = TitaniumGrey,
                                modifier = Modifier
                                    .size(18.dp)
                                    .clickable { viewModel.cancelProcessing() }
                            )
                        }
                    }
                }
            }

            // Transient Toast Pill
            AnimatedVisibility(
                visible = uiState.statusToastMessage != null || uiState.cameraError != null,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 68.dp)
            ) {
                val msg = uiState.statusToastMessage ?: uiState.cameraError ?: ""
                GlassPanel(shape = RoundedCornerShape(50), strong = true) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.labelMedium,
                        color = PearlWhite,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                    )
                }
            }
        }

        // Minimal Top Control Bar: Flash, Torch (separate!), Timer, Settings
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val flashIcon = when (uiState.flashMode) {
                    FlashModeOption.OFF -> Icons.Rounded.FlashOff
                    FlashModeOption.AUTO -> Icons.Rounded.FlashAuto
                    FlashModeOption.ON -> Icons.Rounded.FlashOn
                }
                GlassIconButton(
                    icon = flashIcon,
                    contentDescription = "Photo flash: ${uiState.flashMode.label}",
                    active = uiState.flashMode != FlashModeOption.OFF,
                    badgeText = if (uiState.flashMode == FlashModeOption.AUTO) "A" else null,
                    onClick = viewModel::cycleFlashMode,
                    modifier = Modifier.testTag("photo_flash_btn")
                )

                GlassIconButton(
                    icon = if (uiState.torchState.enabled) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff,
                    contentDescription = if (uiState.torchState.enabled) "Turn off continuous torch" else "Turn on continuous torch",
                    active = uiState.torchState.enabled,
                    onClick = viewModel::toggleTorch,
                    modifier = Modifier.testTag("photo_torch_btn")
                )

                val timerIcon = when (uiState.timerOption) {
                    TimerOption.OFF -> Icons.Rounded.Timer
                    TimerOption.SEC_3 -> Icons.Rounded.Timer3
                    TimerOption.SEC_10 -> Icons.Rounded.Timer10
                }
                GlassIconButton(
                    icon = timerIcon,
                    contentDescription = "Self timer: ${uiState.timerOption.label}",
                    active = uiState.timerOption != TimerOption.OFF,
                    onClick = viewModel::cycleTimer,
                    modifier = Modifier.testTag("photo_timer_btn")
                )
            }

            GlassIconButton(
                icon = Icons.Rounded.Settings,
                contentDescription = stringResource(R.string.cd_settings),
                onClick = onOpenSettings,
                modifier = Modifier.testTag("photo_settings_btn")
            )
        }

        // Clean Bottom Controls Area: Zoom -> Shutter Row -> Mode Selector
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(ObsidianBlack.copy(alpha = 0.42f))
                .navigationBarsPadding()
                .padding(top = 10.dp, bottom = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            val activeSensor = uiState.capabilities.forFacing(uiState.isFrontCamera)
            val minZ = minOf(telemetry.zoomMin, activeSensor?.minZoomRatio ?: telemetry.zoomMin).coerceAtLeast(0.4f)
            val maxZ = maxOf(telemetry.zoomMax, activeSensor?.maxZoomRatio ?: telemetry.zoomMax).coerceAtLeast(1f)

            CircularZoomControl(
                zoomRatio = uiState.zoomRatio,
                zoomKind = uiState.zoomKind,
                minZoom = minZ,
                maxZoom = maxZ,
                lensOptions = uiState.lensOptions,
                digitalZoomStops = uiState.digitalZoomStops,
                onSelectZoom = viewModel::setZoomRatio
            )

            // Active digital zoom indicator (honest optical vs digital feedback)
            if (uiState.zoomKind == ZoomKind.DIGITAL && uiState.zoomRatio > 1.05f) {
                Text(
                    text = "DIGITAL ZOOM",
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.2.sp),
                    color = TitaniumGrey
                )
            }

            // Primary Shutter Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                GalleryThumbButton(
                    latestUri = latestMediaUri,
                    onClick = onOpenGallery
                )

                // Looks Shortcut Pill
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    GlassIconButton(
                        icon = Icons.Rounded.AutoAwesome,
                        contentDescription = "Open Photographic Looks",
                        active = uiState.activeGradeParams.profileId != "preset_original",
                        onClick = {
                            previewView?.let { pv -> viewModel.refreshLookThumbnails(pv, force = false) }
                            onOpenLooks()
                        },
                        modifier = Modifier.testTag("open_looks_btn")
                    )
                    Text(
                        text = uiState.activeGradeParams.name,
                        style = MaterialTheme.typography.labelSmall,
                        color = TitaniumGrey,
                        maxLines = 1
                    )
                }

                io.github.mananmodi1487.lumora.ui.components.LumoraShutterButton(
                    isVideoMode = false,
                    isRecording = false,
                    isBusy = uiState.isCapturing || uiState.isProcessingCapture,
                    hapticEnabled = settings.hapticShutter,
                    onClick = { viewModel.triggerPhotoCapture() },
                    modifier = Modifier.testTag("photo_shutter_btn")
                )

                // Dedicated Pro Controls Shortcut
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    GlassIconButton(
                        icon = Icons.Rounded.Tune,
                        contentDescription = "Open Pro manual controls",
                        onClick = onOpenPro,
                        modifier = Modifier.testTag("open_pro_btn")
                    )
                    Text(
                        text = "Pro",
                        style = MaterialTheme.typography.labelSmall,
                        color = TitaniumGrey
                    )
                }

                // Switch Front / Back Camera
                GlassIconButton(
                    icon = Icons.Rounded.Cameraswitch,
                    contentDescription = stringResource(R.string.cd_switch_camera),
                    onClick = {
                        previewView?.let { pv -> viewModel.toggleFrontBack(lifecycleOwner, pv) }
                    },
                    modifier = Modifier.testTag("switch_camera_btn")
                )
            }

            // Clean Mode Selector: Photo · Portrait · Night · Video
            Row(
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf(
                    CameraMode.PHOTO to "Photo",
                    CameraMode.PORTRAIT to "Portrait",
                    CameraMode.NIGHT to "Night",
                    CameraMode.VIDEO to "Video"
                ).forEach { (mode, label) ->
                    val selected = uiState.cameraMode == mode
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(50))
                            .clickable(role = Role.Tab) {
                                when (mode) {
                                    CameraMode.PORTRAIT -> onOpenPortrait()
                                    CameraMode.NIGHT -> onOpenNight()
                                    CameraMode.VIDEO -> onOpenVideo()
                                    else -> previewView?.let { pv -> viewModel.setCameraMode(CameraMode.PHOTO, lifecycleOwner, pv) }
                                }
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .semantics { contentDescription = "$label mode" }
                            .testTag("mode_${mode.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = label.uppercase(),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    letterSpacing = 0.8.sp
                                ),
                                color = if (selected) PearlWhite else TitaniumGrey
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Box(
                                modifier = Modifier
                                    .size(4.dp)
                                    .clip(CircleShape)
                                    .background(if (selected) PearlWhite else ObsidianBlack.copy(alpha = 0f))
                            )
                        }
                    }
                }
            }
        }
    }
}

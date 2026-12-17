package io.github.mananmodi1487.lumora.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.FlashAuto
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.GridOff
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.HdrOn
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import io.github.mananmodi1487.lumora.R
import io.github.mananmodi1487.lumora.domain.model.AspectRatioMode
import io.github.mananmodi1487.lumora.domain.model.CameraMode
import io.github.mananmodi1487.lumora.domain.model.FlashModeOption
import io.github.mananmodi1487.lumora.domain.model.FocusStatus
import io.github.mananmodi1487.lumora.domain.model.GridOverlayMode
import io.github.mananmodi1487.lumora.domain.model.ZoomKind
import io.github.mananmodi1487.lumora.ui.components.CompositionGridOverlay
import io.github.mananmodi1487.lumora.ui.components.FocusPeakingOverlayView
import io.github.mananmodi1487.lumora.ui.components.FocusReticleOverlay
import io.github.mananmodi1487.lumora.ui.components.GlassChipButton
import io.github.mananmodi1487.lumora.ui.components.GlassIconButton
import io.github.mananmodi1487.lumora.ui.components.GlassPanel
import io.github.mananmodi1487.lumora.ui.components.LiveHistogramCard
import io.github.mananmodi1487.lumora.ui.components.LumoraShutterButton
import io.github.mananmodi1487.lumora.ui.components.OpticalLevelIndicator
import io.github.mananmodi1487.lumora.ui.theme.CharcoalBase
import io.github.mananmodi1487.lumora.ui.theme.CharcoalElevated
import io.github.mananmodi1487.lumora.ui.theme.FocusGreen
import io.github.mananmodi1487.lumora.ui.theme.GlassBorder
import io.github.mananmodi1487.lumora.ui.theme.LumoraAmber
import io.github.mananmodi1487.lumora.ui.theme.LumoraAmberBright
import io.github.mananmodi1487.lumora.ui.theme.ObsidianBlack
import io.github.mananmodi1487.lumora.ui.theme.OpticalCyan
import io.github.mananmodi1487.lumora.ui.theme.OpticalMuted
import io.github.mananmodi1487.lumora.ui.theme.OpticalSilver
import io.github.mananmodi1487.lumora.ui.theme.RecordCrimson
import io.github.mananmodi1487.lumora.ui.viewmodel.CameraViewModel
import kotlinx.coroutines.delay

@Composable
fun CameraHomeScreen(
    viewModel: CameraViewModel,
    onOpenGallery: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenProfiles: () -> Unit,
    onOpenCapabilities: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val customProfiles by viewModel.customProfiles.collectAsStateWithLifecycle()
    val galleryItems by viewModel.galleryItems.collectAsStateWithLifecycle()
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val focusStatus by viewModel.focusStatus.collectAsStateWithLifecycle()
    val levelReading by viewModel.levelReading.collectAsStateWithLifecycle()
    val focusPeakingBitmap by viewModel.focusPeakingOverlay.collectAsStateWithLifecycle()

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        if (granted) viewModel.refreshHardwareCapabilities()
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasAudioPermission = granted
        if (uiState.cameraMode == CameraMode.VIDEO) {
            viewModel.toggleVideoRecording(granted)
        }
    }

    DisposableEffect(Unit) {
        viewModel.startSensors()
        onDispose { viewModel.stopSensors() }
    }

    // PERFORMANCE mode uses SurfaceView hardware compositor for crystal-clear, unblurred preview
    val previewView = remember {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.PERFORMANCE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    var focusTapOffset by remember { mutableStateOf<Offset?>(null) }
    var showFocusReticle by remember { mutableStateOf(false) }
    var showZoomSlider by remember { mutableStateOf(false) }

    LaunchedEffect(focusTapOffset) {
        if (focusTapOffset != null) {
            showFocusReticle = true
            delay(2200L)
            showFocusReticle = false
        }
    }

    val activeSensor = uiState.capabilities.forFacing(uiState.isFrontCamera)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
    ) {
        if (!hasCameraPermission) {
            CameraPermissionGate(
                onGrantClick = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) },
                onOpenSettings = {
                    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                        data = Uri.fromParts("package", context.packageName, null)
                    }
                    context.startActivity(intent)
                },
                onOpenGallery = onOpenGallery,
                onOpenCapabilities = onOpenCapabilities
            )
        } else {
            // 1. CRYSTAL-CLEAR FULL-SCREEN EDGE-TO-EDGE CAMERA VIEWFINDER
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                val frameModifier = when (uiState.aspectRatio) {
                    AspectRatioMode.RATIO_16_9 -> Modifier.fillMaxSize()
                    AspectRatioMode.RATIO_4_3 -> Modifier
                        .fillMaxWidth()
                        .aspectRatio(3f / 4f)
                    AspectRatioMode.RATIO_1_1 -> Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                }

                Box(
                    modifier = frameModifier
                        .pointerInput(Unit) {
                            detectTransformGestures { _, _, zoom, _ ->
                                if (kotlin.math.abs(zoom - 1f) > 0.01f) {
                                    viewModel.setZoomRatio(uiState.zoomRatio * zoom)
                                }
                            }
                        }
                        .pointerInput(Unit) {
                            detectTapGestures { offset ->
                                focusTapOffset = offset
                                viewModel.tapToFocus(previewView, offset.x, offset.y)
                            }
                        }
                ) {
                    AndroidView(
                        factory = {
                            viewModel.bindCamera(lifecycleOwner, previewView)
                            previewView
                        },
                        modifier = Modifier.fillMaxSize()
                    )

                    if (uiState.cameraMode == CameraMode.PRO && uiState.proControls.focusPeakingEnabled) {
                        FocusPeakingOverlayView(bitmap = focusPeakingBitmap)
                    }

                    CompositionGridOverlay(mode = uiState.gridMode)

                    FocusReticleOverlay(
                        tapOffset = focusTapOffset,
                        visible = showFocusReticle,
                        locked = focusStatus == FocusStatus.LOCKED || uiState.proControls.afLocked
                    )

                    if (uiState.proControls.showLevelIndicator) {
                        OpticalLevelIndicator(
                            level = levelReading,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }
                }
            }

            // Subtle top & bottom gradient scrims strictly behind chrome (never blurring viewfinder)
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(110.dp)
                    .background(
                        Brush.verticalGradient(
                            listOf(ObsidianBlack.copy(alpha = 0.72f), Color.Transparent)
                        )
                    )
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(250.dp)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, ObsidianBlack.copy(alpha = 0.78f), ObsidianBlack.copy(alpha = 0.94f))
                        )
                    )
            )

            // 2. TOP HARDWARE & STATUS BAR (Settings · Flash · Timer · HDR · Stabilization)
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GlassIconButton(
                        icon = Icons.Rounded.Settings,
                        contentDescription = stringResource(R.string.cd_settings),
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("settings_btn")
                    )

                    val flashIcon = when (uiState.flashMode) {
                        FlashModeOption.OFF -> Icons.Rounded.FlashOff
                        FlashModeOption.AUTO -> Icons.Rounded.FlashAuto
                        FlashModeOption.ON -> Icons.Rounded.FlashOn
                        FlashModeOption.TORCH -> Icons.Rounded.FlashlightOn
                    }
                    GlassIconButton(
                        icon = flashIcon,
                        contentDescription = stringResource(R.string.cd_flash),
                        active = uiState.flashMode != FlashModeOption.OFF,
                        badgeText = uiState.flashMode.label,
                        onClick = { viewModel.cycleFlashMode() },
                        modifier = Modifier.testTag("flash_toggle_btn")
                    )

                    GlassIconButton(
                        icon = Icons.Rounded.Timer,
                        contentDescription = stringResource(R.string.cd_timer),
                        active = uiState.timerOption.seconds > 0,
                        badgeText = if (uiState.timerOption.seconds > 0) uiState.timerOption.label else null,
                        onClick = { viewModel.cycleTimer() },
                        modifier = Modifier.testTag("timer_toggle_btn")
                    )

                    GlassIconButton(
                        icon = Icons.Rounded.HdrOn,
                        contentDescription = "Toggle HDR tone mapping",
                        active = uiState.proControls.hdrModeEnabled,
                        onClick = {
                            viewModel.updateProControls { it.copy(hdrModeEnabled = !it.hdrModeEnabled) }
                        },
                        modifier = Modifier.testTag("hdr_toggle_btn")
                    )

                    val stabLabel = when {
                        activeSensor?.supportsOis == true -> "OIS"
                        activeSensor?.supportsVideoStabilization == true -> "STAB"
                        else -> "NO-OIS"
                    }
                    GlassPanel(shape = RoundedCornerShape(50)) {
                        Text(
                            text = stabLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (stabLabel == "NO-OIS") OpticalMuted else FocusGreen,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                        )
                    }
                }

                // Compact Sub-bar: Telemetry, Focus state, Zoom Classification, Histogram, Moon HUD
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    val showHist = (uiState.cameraMode == CameraMode.PRO && uiState.proControls.showHistogram) ||
                        (uiState.cameraMode != CameraMode.PRO && settings.showHistogramInAuto)
                    if (showHist) {
                        LiveHistogramCard(stats = uiState.liveStats)
                    } else {
                        // Crisp minimal focus + resolution readout pill
                        GlassPanel(shape = RoundedCornerShape(50)) {
                            val afColor = when (focusStatus) {
                                FocusStatus.LOCKED -> FocusGreen
                                FocusStatus.FOCUSING -> LumoraAmberBright
                                FocusStatus.MANUAL -> OpticalCyan
                                FocusStatus.CONTINUOUS -> OpticalSilver
                            }
                            val resLabel = if (telemetry.maxCaptureWidth > 0) {
                                val mp = (telemetry.maxCaptureWidth.toLong() * telemetry.maxCaptureHeight) / 1_000_000.0
                                String.format("%.0fMP", mp)
                            } else "MAX"
                            val fpsSuffix = if (telemetry.previewFps >= 1f) " · ${telemetry.previewFps.toInt()}fps" else ""
                            Text(
                                text = "${focusStatus.name} · $resLabel$fpsSuffix",
                                style = MaterialTheme.typography.labelSmall,
                                color = afColor,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }

                    // Exposure + Zoom Kind Pill
                    GlassPanel(shape = RoundedCornerShape(12.dp)) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            horizontalAlignment = Alignment.End
                        ) {
                            val shutterTxt = telemetry.exposureTimeNs?.let { formatShutterNs(it) } ?: "AUTO"
                            val isoTxt = telemetry.iso?.let { "ISO $it" } ?: "AUTO"
                            Text(
                                text = "$isoTxt · $shutterTxt",
                                style = MaterialTheme.typography.labelSmall,
                                color = OpticalSilver
                            )
                            Text(
                                text = String.format(
                                    "%.1fx %s · %s",
                                    uiState.zoomRatio,
                                    if (uiState.zoomKind == ZoomKind.OPTICAL) "OPTICAL" else "DIGITAL",
                                    uiState.activeGradeParams.profileType.shortCode
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (uiState.zoomKind == ZoomKind.OPTICAL) LumoraAmberBright else OpticalCyan
                            )
                        }
                    }
                }

                // Dedicated Moon Mode Live HUD
                if (uiState.cameraMode == CameraMode.MOON) {
                    GlassPanel(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.NightsStay,
                                    contentDescription = null,
                                    tint = LumoraAmberBright,
                                    modifier = Modifier.size(16.dp)
                                )
                                Column {
                                    Text(
                                        text = if (uiState.moonState.moonSceneDetected) {
                                            "LUNAR DISC LOCKED (${(uiState.moonState.moonConfidence * 100).toInt()}%) · C${(uiState.moonState.circularityScore * 100).toInt()}"
                                        } else {
                                            "MOON MODE · ${uiState.moonState.burstFrames}-FRAME ALIGNMENT"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (uiState.moonState.moonSceneDetected) FocusGreen else OpticalSilver
                                    )
                                    val modeDetail = if (uiState.superResConfig.aiSuperResEnabled && uiState.superResConfig.modelCompatible) {
                                        "Computational + ONNX Neural"
                                    } else {
                                        "Computational Drizzle Only"
                                    }
                                    Text(
                                        text = "$modeDetail · ${uiState.moonState.detectionReason.ifEmpty { "EV highlight protection ON" }}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = OpticalMuted
                                    )
                                }
                            }
                            Text(
                                text = if (uiState.moonState.isStableForCapture) "STEADY" else "HOLD STILL",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (uiState.moonState.isStableForCapture) FocusGreen else LumoraAmberBright
                            )
                        }
                    }
                }

                if (uiState.videoControls.isRecording) {
                    GlassPanel(
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                        shape = RoundedCornerShape(50)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(RecordCrimson)
                            )
                            val secs = uiState.videoControls.recordingDurationSec
                            Text(
                                text = String.format("REC %02d:%02d", secs / 60, secs % 60),
                                style = MaterialTheme.typography.labelMedium,
                                color = OpticalSilver
                            )
                        }
                    }
                }
            }

            // Countdown Overlay
            if (uiState.countdownRemainingSec > 0) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.40f))
                        .clickable { viewModel.cancelCountdown() },
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "${uiState.countdownRemainingSec}",
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontSize = androidx.compose.ui.unit.TextUnit(74f, androidx.compose.ui.unit.TextUnitType.Sp)
                            ),
                            color = LumoraAmberBright
                        )
                        Text(
                            text = "Tap to cancel",
                            style = MaterialTheme.typography.labelMedium,
                            color = OpticalSilver
                        )
                    }
                }
            }

            // Brief Shutter Confirmation Flash
            AnimatedVisibility(
                visible = uiState.showShutterFlashOverlay,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.White.copy(alpha = 0.25f))
                )
            }

            // 3. FLOATING SLIDING PANELS (SUPER-RES / PRO / COLOR / VIDEO)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 222.dp)
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (uiState.isCapturing || uiState.isProcessingCapture || uiState.burstProgressText != null) {
                        GlassPanel(shape = RoundedCornerShape(50)) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 2.dp,
                                    color = OpticalCyan
                                )
                                Text(
                                    text = uiState.burstProgressText ?: "Processing full-res ${uiState.activeGradeParams.name}...",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = OpticalSilver
                                )
                                TextButton(onClick = viewModel::cancelSuperResProcessing) {
                                    Text("Cancel", color = RecordCrimson)
                                }
                            }
                        }
                    }

                    uiState.statusToastMessage?.let { msg ->
                        GlassPanel(shape = RoundedCornerShape(50)) {
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.labelMedium,
                                color = LumoraAmberBright,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                            )
                        }
                    }

                    uiState.cameraError?.let { err ->
                        GlassPanel(shape = RoundedCornerShape(14.dp)) {
                            Text(
                                text = err,
                                style = MaterialTheme.typography.bodyMedium,
                                color = RecordCrimson,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = uiState.showAdvancedColorSheet,
                        enter = slideInVertically { it / 2 } + fadeIn(),
                        exit = slideOutVertically { it / 2 } + fadeOut()
                    ) {
                        AdvancedColorSheet(
                            params = uiState.activeGradeParams,
                            onUpdateParams = viewModel::updateActiveGradeParams,
                            onSaveCustomProfile = viewModel::saveCurrentLookAsCustomProfile,
                            onClose = { viewModel.setAdvancedColorSheetVisible(false) }
                        )
                    }

                    AnimatedVisibility(
                        visible = uiState.showSuperResDrawer && !uiState.showAdvancedColorSheet,
                        enter = slideInVertically { it / 2 } + fadeIn(),
                        exit = slideOutVertically { it / 2 } + fadeOut()
                    ) {
                        SuperResPanel(
                            config = uiState.superResConfig,
                            ramTier = uiState.capabilities.ramTier,
                            isMoonMode = uiState.cameraMode == CameraMode.MOON,
                            moonState = uiState.moonState,
                            onToggleAiSuperRes = viewModel::toggleAiSuperRes,
                            onSelectScale = viewModel::setSuperResScale,
                            onMoonBurstChange = viewModel::updateMoonBurstFrames,
                            onToggleMoonHighlightProtection = viewModel::toggleMoonHighlightProtection,
                            onImportOnnxUri = viewModel::importOnnxModel,
                            onRemoveOnnxModel = viewModel::removeOnnxModel,
                            onClose = viewModel::toggleSuperResDrawer
                        )
                    }

                    AnimatedVisibility(
                        visible = uiState.showProfileDrawer && !uiState.showAdvancedColorSheet,
                        enter = slideInVertically { it / 2 } + fadeIn(),
                        exit = slideOutVertically { it / 2 } + fadeOut()
                    ) {
                        ProfileSelectorPanel(
                            activeParams = uiState.activeGradeParams,
                            customProfiles = customProfiles,
                            onSelectBuiltIn = viewModel::selectBuiltInProfile,
                            onSelectCustom = viewModel::selectCustomProfile,
                            onIntensityChange = viewModel::updateProfileIntensity,
                            onOpenAdvancedColor = { viewModel.setAdvancedColorSheetVisible(true) },
                            onOpenProfileManager = onOpenProfiles,
                            onClose = viewModel::toggleProfileDrawer
                        )
                    }

                    AnimatedVisibility(
                        visible = uiState.showProDrawer && !uiState.showAdvancedColorSheet,
                        enter = slideInVertically { it / 2 } + fadeIn(),
                        exit = slideOutVertically { it / 2 } + fadeOut()
                    ) {
                        ProControlsDrawer(
                            proState = uiState.proControls,
                            sensor = activeSensor,
                            onUpdatePro = viewModel::updateProControls,
                            onClose = viewModel::toggleProDrawer
                        )
                    }

                    if (uiState.cameraMode == CameraMode.VIDEO && !uiState.showProfileDrawer) {
                        VideoControlsStrip(
                            videoState = uiState.videoControls,
                            supportsStabilization = activeSensor?.supportsVideoStabilization == true,
                            onSelectQuality = { q ->
                                viewModel.updateVideoControls(lifecycleOwner, previewView, rebindRequired = true) {
                                    it.copy(quality = q)
                                }
                            },
                            onToggleStabilization = {
                                viewModel.updateVideoControls(lifecycleOwner, previewView, rebindRequired = true) {
                                    it.copy(stabilizationEnabled = !it.stabilizationEnabled)
                                }
                            },
                            onToggleAudio = {
                                viewModel.updateVideoControls(lifecycleOwner, previewView, rebindRequired = false) {
                                    it.copy(includeAudio = !it.includeAudio)
                                }
                            }
                        )
                    }
                }
            }

            // 4. FLAGSHIP BOTTOM CAMERA DOCK
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(bottom = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Continuous Zoom Slider (revealed when tapping active zoom badge)
                AnimatedVisibility(visible = showZoomSlider && telemetry.zoomMax > telemetry.zoomMin) {
                    GlassPanel(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp),
                        shape = RoundedCornerShape(50)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = String.format("%.1fx", uiState.zoomRatio),
                                style = MaterialTheme.typography.labelMedium,
                                color = LumoraAmberBright
                            )
                            Slider(
                                value = uiState.zoomRatio.coerceIn(telemetry.zoomMin, telemetry.zoomMax),
                                onValueChange = viewModel::setZoomRatio,
                                valueRange = telemetry.zoomMin..telemetry.zoomMax,
                                colors = SliderDefaults.colors(
                                    thumbColor = LumoraAmberBright,
                                    activeTrackColor = LumoraAmber,
                                    inactiveTrackColor = CharcoalElevated
                                ),
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = if (uiState.zoomKind == ZoomKind.OPTICAL) "OPT" else "DIG",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (uiState.zoomKind == ZoomKind.OPTICAL) LumoraAmberBright else OpticalCyan
                            )
                        }
                    }
                }

                // Lens Pills + Quick Aspect/Grid/AI-SR Chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GlassChipButton(
                        label = if (uiState.superResConfig.aiSuperResEnabled) "AI SR ON" else "AI SR OFF",
                        selected = uiState.superResConfig.aiSuperResEnabled,
                        accentColor = OpticalCyan,
                        onClick = viewModel::toggleSuperResDrawer,
                        modifier = Modifier.testTag("ai_sr_quick_btn")
                    )

                    GlassPanel(shape = RoundedCornerShape(50)) {
                        Row(
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            uiState.lensOptions.forEach { lens ->
                                val isSelected = kotlin.math.abs(uiState.zoomRatio - lens.zoomRatio) < 0.25f
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(CircleShape)
                                        .background(if (isSelected) LumoraAmber.copy(alpha = 0.25f) else Color.Transparent)
                                        .clickable {
                                            if (isSelected) {
                                                showZoomSlider = !showZoomSlider
                                            } else {
                                                viewModel.setZoomRatio(lens.zoomRatio)
                                            }
                                        }
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (isSelected) {
                                            String.format("%.1fx", uiState.zoomRatio).replace(".0x", "x")
                                        } else {
                                            lens.label
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = when {
                                            isSelected && uiState.zoomKind == ZoomKind.DIGITAL -> OpticalCyan
                                            isSelected -> LumoraAmberBright
                                            else -> OpticalMuted
                                        }
                                    )
                                }
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        GlassIconButton(
                            icon = Icons.Rounded.AspectRatio,
                            contentDescription = stringResource(R.string.cd_aspect_ratio),
                            onClick = { viewModel.cycleAspectRatio(lifecycleOwner, previewView) },
                            modifier = Modifier.testTag("aspect_toggle_btn")
                        )
                        GlassIconButton(
                            icon = if (uiState.gridMode == GridOverlayMode.NONE) Icons.Rounded.GridOff else Icons.Rounded.GridOn,
                            contentDescription = stringResource(R.string.cd_grid),
                            active = uiState.gridMode != GridOverlayMode.NONE,
                            onClick = { viewModel.cycleGridMode() },
                            modifier = Modifier.testTag("grid_toggle_btn")
                        )
                    }
                }

                // Mode Switcher Strip (AUTO · PRO · PORTRAIT · NIGHT · MOON · VIDEO)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CameraMode.entries.forEach { mode ->
                        val selected = uiState.cameraMode == mode
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(50))
                                .background(if (selected) LumoraAmber.copy(alpha = 0.14f) else Color.Transparent)
                                .clickable { viewModel.setCameraMode(mode, lifecycleOwner, previewView) }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("mode_${mode.name.lowercase()}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) LumoraAmberBright else OpticalMuted
                            )
                        }
                    }
                }

                // Primary Shutter Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val latestPhoto = galleryItems.firstOrNull()
                    Surface(
                        onClick = onOpenGallery,
                        shape = RoundedCornerShape(14.dp),
                        color = CharcoalBase,
                        border = BorderStroke(1.dp, GlassBorder),
                        modifier = Modifier
                            .size(52.dp)
                            .testTag("gallery_thumb_btn")
                    ) {
                        if (latestPhoto != null) {
                            AsyncImage(
                                model = Uri.parse(latestPhoto.mediaStoreUri),
                                contentDescription = stringResource(R.string.cd_gallery),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.PhotoLibrary,
                                    contentDescription = stringResource(R.string.cd_gallery),
                                    tint = OpticalSilver,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }

                    GlassIconButton(
                        icon = Icons.Rounded.ColorLens,
                        contentDescription = "Open color profiles",
                        active = uiState.showProfileDrawer,
                        onClick = viewModel::toggleProfileDrawer,
                        modifier = Modifier.testTag("profile_drawer_btn")
                    )

                    LumoraShutterButton(
                        isVideoMode = uiState.cameraMode == CameraMode.VIDEO,
                        isRecording = uiState.videoControls.isRecording,
                        isBusy = uiState.isCapturing,
                        hapticEnabled = settings.hapticShutter,
                        accentColor = when (uiState.cameraMode) {
                            CameraMode.NIGHT, CameraMode.MOON -> OpticalCyan
                            CameraMode.PORTRAIT -> LumoraAmberBright
                            else -> OpticalSilver
                        },
                        onClick = {
                            if (uiState.cameraMode == CameraMode.VIDEO) {
                                if (uiState.videoControls.includeAudio && !hasAudioPermission) {
                                    audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                } else {
                                    viewModel.toggleVideoRecording(hasAudioPermission)
                                }
                            } else {
                                viewModel.triggerPhotoCapture()
                            }
                        },
                        modifier = Modifier.testTag("shutter_button")
                    )

                    GlassIconButton(
                        icon = Icons.Rounded.Tune,
                        contentDescription = "Open Pro controls",
                        active = uiState.showProDrawer,
                        onClick = viewModel::toggleProDrawer,
                        modifier = Modifier.testTag("pro_drawer_btn")
                    )

                    GlassIconButton(
                        icon = Icons.Rounded.Cameraswitch,
                        contentDescription = stringResource(R.string.cd_switch_camera),
                        onClick = { viewModel.toggleFrontBack(lifecycleOwner, previewView) },
                        modifier = Modifier.testTag("switch_camera_btn")
                    )
                }
            }
        }
    }
}

@Composable
private fun CameraPermissionGate(
    onGrantClick: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenGallery: () -> Unit,
    onOpenCapabilities: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        GlassPanel(strong = true, modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = LumoraAmberBright,
                    modifier = Modifier.size(40.dp)
                )
                Text(
                    text = stringResource(R.string.camera_permission_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = OpticalSilver,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = stringResource(R.string.camera_permission_body),
                    style = MaterialTheme.typography.bodyLarge,
                    color = OpticalMuted,
                    textAlign = TextAlign.Center
                )
                Button(
                    onClick = onGrantClick,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = LumoraAmber,
                        contentColor = ObsidianBlack
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("grant_camera_permission_btn")
                ) {
                    Text(stringResource(R.string.grant_camera_permission))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onOpenGallery,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Gallery", color = OpticalSilver)
                    }
                    OutlinedButton(
                        onClick = onOpenCapabilities,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Sensors", color = OpticalCyan)
                    }
                }
                OutlinedButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.open_settings), color = OpticalMuted)
                }
            }
        }
    }
}

private fun formatShutterNs(ns: Long): String {
    if (ns <= 0L) return "AUTO"
    val sec = ns / 1_000_000_000.0
    return if (sec >= 0.5) {
        String.format("%.1fs", sec)
    } else {
        val denom = (1.0 / sec).toInt().coerceAtLeast(1)
        "1/${denom}s"
    }
}

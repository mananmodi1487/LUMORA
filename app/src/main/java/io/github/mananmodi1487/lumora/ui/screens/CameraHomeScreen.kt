package io.github.mananmodi1487.lumora.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.Exposure
import androidx.compose.material.icons.rounded.FlashAuto
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Timer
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.TextUnitType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import io.github.mananmodi1487.lumora.BuildConfig
import io.github.mananmodi1487.lumora.R
import io.github.mananmodi1487.lumora.domain.model.AspectRatioMode
import io.github.mananmodi1487.lumora.domain.model.CameraMode
import io.github.mananmodi1487.lumora.domain.model.FlashModeOption
import io.github.mananmodi1487.lumora.domain.model.FocusStatus
import io.github.mananmodi1487.lumora.domain.model.LensOption
import io.github.mananmodi1487.lumora.domain.model.SuperResConfig
import io.github.mananmodi1487.lumora.domain.model.ZoomKind
import io.github.mananmodi1487.lumora.ui.components.CompositionGridOverlay
import io.github.mananmodi1487.lumora.ui.components.DebugDiagnosticsOverlay
import io.github.mananmodi1487.lumora.ui.components.FocusPeakingOverlayView
import io.github.mananmodi1487.lumora.ui.components.FocusReticleOverlay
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
import kotlin.math.abs

private val PRIMARY_CAMERA_MODES = listOf(
    CameraMode.AUTO,
    CameraMode.VIDEO,
    CameraMode.PORTRAIT,
    CameraMode.NIGHT,
    CameraMode.MOON
)

private val DockScrimColor = Color(0x99080A0E)
private val TopChromeBg = Color(0x66080A0E)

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

    // Root collects only low-frequency structural UI state so 30-60Hz sensor/telemetry
    // streams never trigger full-screen Compose recomposition.
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val customProfiles by viewModel.customProfiles.collectAsStateWithLifecycle()
    val galleryItems by viewModel.galleryItems.collectAsStateWithLifecycle()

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

    val hasAnyDrawerOpen = uiState.showProDrawer || uiState.showProfileDrawer ||
        uiState.showSuperResDrawer || uiState.showAdvancedColorSheet
    BackHandler(enabled = hasAnyDrawerOpen) {
        viewModel.closeAllDrawers()
    }

    DisposableEffect(Unit) {
        viewModel.startSensors()
        onDispose { viewModel.stopSensors() }
    }

    // Hardware SurfaceView compositor: crystal-clear, low-latency viewfinder with zero blur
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
            delay(2000L)
            showFocusReticle = false
        }
    }

    val activeSensor = uiState.capabilities.forFacing(uiState.isFrontCamera)
    val latestPhotoUri = remember(galleryItems.firstOrNull()?.mediaStoreUri) {
        galleryItems.firstOrNull()?.mediaStoreUri?.let(Uri::parse)
    }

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
            // 1. EDGE-TO-EDGE CRISP HARDWARE VIEWFINDER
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
                                if (abs(zoom - 1f) > 0.01f) {
                                    viewModel.zoomBy(zoom)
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

                    if (uiState.proControls.focusPeakingEnabled && uiState.cameraMode != CameraMode.VIDEO) {
                        PeakingOverlayHost(viewModel = viewModel)
                    }

                    CompositionGridOverlay(mode = uiState.gridMode)

                    FocusReticleHost(
                        viewModel = viewModel,
                        tapOffset = focusTapOffset,
                        visible = showFocusReticle,
                        manualAfLocked = uiState.proControls.afLocked
                    )

                    if (uiState.proControls.showLevelIndicator) {
                        LevelIndicatorHost(
                            viewModel = viewModel,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }
                }
            }

            // 2. MINIMAL FLAGSHIP TOP UTILITY BAR (Flash · Timer · Pro/EV · Settings)
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .background(TopChromeBg)
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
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
                        badgeText = if (uiState.flashMode != FlashModeOption.OFF) uiState.flashMode.label else null,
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

                    val proActive = uiState.showProDrawer ||
                        uiState.proControls.manualExposureEnabled ||
                        uiState.proControls.manualFocusEnabled ||
                        uiState.proControls.exposureCompensationIndex != 0
                    GlassIconButton(
                        icon = Icons.Rounded.Exposure,
                        contentDescription = "Open Pro controls",
                        active = proActive,
                        badgeText = if (uiState.proControls.exposureCompensationIndex != 0) {
                            "${if (uiState.proControls.exposureCompensationIndex > 0) "+" else ""}${uiState.proControls.exposureCompensationIndex}EV"
                        } else {
                            "PRO"
                        },
                        onClick = viewModel::toggleProDrawer,
                        modifier = Modifier.testTag("pro_drawer_btn")
                    )

                    GlassIconButton(
                        icon = Icons.Rounded.Settings,
                        contentDescription = stringResource(R.string.cd_settings),
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("settings_btn")
                    )
                }

                // Contextual HUD row: stays empty/clean in default Photo mode unless user enables Histogram, Moon, Video REC, or Debug HUD
                val showHist = uiState.proControls.showHistogram ||
                    (uiState.cameraMode != CameraMode.PRO && settings.showHistogramInAuto)
                if (showHist || (BuildConfig.DEBUG && settings.showDiagnosticsHud)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        if (showHist) {
                            HistogramHudHost(viewModel = viewModel)
                        } else {
                            Box(modifier = Modifier.width(1.dp))
                        }

                        if (BuildConfig.DEBUG && settings.showDiagnosticsHud) {
                            DiagnosticsOverlayHost(viewModel = viewModel)
                        }
                    }
                }

                if (uiState.cameraMode == CameraMode.MOON) {
                    MoonStatusBannerHost(
                        viewModel = viewModel,
                        superResConfig = uiState.superResConfig
                    )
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
                        .background(Color.Black.copy(alpha = 0.42f))
                        .clickable { viewModel.cancelCountdown() },
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "${uiState.countdownRemainingSec}",
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontSize = TextUnit(74f, TextUnitType.Sp)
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
                        .background(Color.White.copy(alpha = 0.22f))
                )
            }

            // 3. FLOATING STUDIO DRAWERS (Pro · Color · Super-Res · Video)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 216.dp)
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
                                    text = uiState.burstProgressText
                                        ?: "Saving ${uiState.activeGradeParams.name}...",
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
                        val moonState by viewModel.moonDetectionState.collectAsStateWithLifecycle()
                        SuperResPanel(
                            config = uiState.superResConfig,
                            ramTier = uiState.capabilities.ramTier,
                            isMoonMode = uiState.cameraMode == CameraMode.MOON,
                            moonState = moonState,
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
                            aspectRatio = uiState.aspectRatio,
                            gridMode = uiState.gridMode,
                            capturePriority = settings.capturePriority,
                            onCycleAspectRatio = { viewModel.cycleAspectRatio(lifecycleOwner, previewView) },
                            onCycleGridMode = viewModel::cycleGridMode,
                            onSelectCapturePriority = { p ->
                                viewModel.setCapturePriority(p, lifecycleOwner, previewView)
                            },
                            onUpdatePro = viewModel::updateProControls,
                            onSyncAnalysisBinding = {
                                viewModel.syncAnalysisBindingIfNeeded(lifecycleOwner, previewView)
                            },
                            onClose = viewModel::toggleProDrawer
                        )
                    }

                    if (uiState.cameraMode == CameraMode.VIDEO && !uiState.showProfileDrawer && !uiState.showProDrawer) {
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

            // 4. FLAGSHIP BOTTOM CAMERA DOCK (Swipe-up opens Studio / Pro Controls)
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(DockScrimColor)
                    .pointerInput(hasAnyDrawerOpen) {
                        detectVerticalDragGestures { _, dragAmount ->
                            if (dragAmount < -22f && !hasAnyDrawerOpen) {
                                viewModel.toggleProDrawer()
                            } else if (dragAmount > 22f && hasAnyDrawerOpen) {
                                viewModel.closeAllDrawers()
                            }
                        }
                    }
                    .navigationBarsPadding()
                    .padding(top = 6.dp, bottom = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AnimatedVisibility(visible = showZoomSlider) {
                    DynamicZoomSliderHost(
                        viewModel = viewModel,
                        zoomRatio = uiState.zoomRatio,
                        zoomKind = uiState.zoomKind
                    )
                }

                // Hardware-Exposed Lens Selector Pills
                LensPillBar(
                    lensOptions = uiState.lensOptions,
                    zoomRatio = uiState.zoomRatio,
                    zoomKind = uiState.zoomKind,
                    onTapSelected = { showZoomSlider = !showZoomSlider },
                    onSelectLens = viewModel::setZoomRatio
                )

                // Clean Flagship Mode Strip: PHOTO · VIDEO · PORTRAIT · NIGHT · MOON
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PRIMARY_CAMERA_MODES.forEach { mode ->
                        val selected = uiState.cameraMode == mode
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(50))
                                .clickable { viewModel.setCameraMode(mode, lifecycleOwner, previewView) }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("mode_${mode.name.lowercase()}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (selected) LumoraAmberBright else OpticalMuted
                            )
                        }
                    }
                }

                // Primary Shutter Dock: Gallery · Color · Shutter · Super-Res · Switch Camera
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 22.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        onClick = onOpenGallery,
                        shape = CircleShape,
                        color = CharcoalBase,
                        border = BorderStroke(1.2.dp, GlassBorder),
                        modifier = Modifier
                            .size(50.dp)
                            .testTag("gallery_thumb_btn")
                    ) {
                        if (latestPhotoUri != null) {
                            AsyncImage(
                                model = latestPhotoUri,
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
                                    modifier = Modifier.size(21.dp)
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
                            else -> Color.White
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
                        icon = Icons.Rounded.AutoAwesome,
                        contentDescription = "Open Super Resolution studio",
                        active = uiState.showSuperResDrawer || uiState.superResConfig.aiSuperResEnabled,
                        onClick = viewModel::toggleSuperResDrawer,
                        modifier = Modifier.testTag("ai_sr_quick_btn")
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
private fun LensPillBar(
    lensOptions: List<LensOption>,
    zoomRatio: Float,
    zoomKind: ZoomKind,
    onTapSelected: () -> Unit,
    onSelectLens: (Float) -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(Color(0x88101319))
            .border(0.75.dp, GlassBorder, RoundedCornerShape(50))
            .padding(horizontal = 6.dp, vertical = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        lensOptions.forEach { lens ->
            val isSelected = abs(zoomRatio - lens.zoomRatio) < 0.25f ||
                (lensOptions.size == 1 && zoomRatio >= lens.zoomRatio)
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .background(if (isSelected) Color(0x38F5B841) else Color.Transparent)
                    .clickable {
                        if (isSelected) onTapSelected() else onSelectLens(lens.zoomRatio)
                    }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (isSelected) {
                        String.format("%.1fx", zoomRatio).replace(".0x", "x")
                    } else {
                        lens.label
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = when {
                        isSelected && zoomKind == ZoomKind.DIGITAL -> OpticalCyan
                        isSelected -> LumoraAmberBright
                        else -> OpticalMuted
                    }
                )
            }
        }
    }
}

@Composable
private fun DynamicZoomSliderHost(
    viewModel: CameraViewModel,
    zoomRatio: Float,
    zoomKind: ZoomKind
) {
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    if (telemetry.zoomMax <= telemetry.zoomMin) return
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
                text = String.format("%.1fx", zoomRatio),
                style = MaterialTheme.typography.labelMedium,
                color = LumoraAmberBright
            )
            Slider(
                value = zoomRatio.coerceIn(telemetry.zoomMin, telemetry.zoomMax),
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
                text = if (zoomKind == ZoomKind.OPTICAL) "OPT" else "DIG",
                style = MaterialTheme.typography.labelSmall,
                color = if (zoomKind == ZoomKind.OPTICAL) LumoraAmberBright else OpticalCyan
            )
        }
    }
}

@Composable
private fun PeakingOverlayHost(viewModel: CameraViewModel) {
    val bitmap by viewModel.focusPeakingOverlay.collectAsStateWithLifecycle()
    FocusPeakingOverlayView(bitmap = bitmap)
}

@Composable
private fun FocusReticleHost(
    viewModel: CameraViewModel,
    tapOffset: Offset?,
    visible: Boolean,
    manualAfLocked: Boolean
) {
    val focusStatus by viewModel.focusStatus.collectAsStateWithLifecycle()
    FocusReticleOverlay(
        tapOffset = tapOffset,
        visible = visible,
        locked = focusStatus == FocusStatus.LOCKED || manualAfLocked
    )
}

@Composable
private fun LevelIndicatorHost(
    viewModel: CameraViewModel,
    modifier: Modifier = Modifier
) {
    val level by viewModel.levelReading.collectAsStateWithLifecycle()
    OpticalLevelIndicator(level = level, modifier = modifier)
}

@Composable
private fun HistogramHudHost(viewModel: CameraViewModel) {
    val stats by viewModel.liveStatsFlow.collectAsStateWithLifecycle()
    LiveHistogramCard(stats = stats)
}

@Composable
private fun DiagnosticsOverlayHost(viewModel: CameraViewModel) {
    val snapshot by viewModel.diagnosticsFlow.collectAsStateWithLifecycle()
    DebugDiagnosticsOverlay(
        enabled = true,
        snapshot = snapshot,
        onFrameMetricsSample = viewModel::reportUiFrameMetrics
    )
}

@Composable
private fun MoonStatusBannerHost(
    viewModel: CameraViewModel,
    superResConfig: SuperResConfig
) {
    val moonState by viewModel.moonDetectionState.collectAsStateWithLifecycle()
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
                        text = if (moonState.moonSceneDetected) {
                            "LUNAR DISC LOCKED (${(moonState.moonConfidence * 100).toInt()}%)"
                        } else {
                            "MOON MODE · ${moonState.burstFrames}-FRAME ALIGNMENT"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (moonState.moonSceneDetected) FocusGreen else OpticalSilver
                    )
                    val modeDetail = if (superResConfig.aiSuperResEnabled && superResConfig.modelCompatible) {
                        "Computational + ONNX Neural"
                    } else {
                        "Computational Drizzle"
                    }
                    Text(
                        text = "$modeDetail · ${moonState.detectionReason.ifEmpty { "Highlight protection ON" }}",
                        style = MaterialTheme.typography.labelSmall,
                        color = OpticalMuted
                    )
                }
            }
            Text(
                text = if (moonState.isStableForCapture) "STEADY" else "HOLD STILL",
                style = MaterialTheme.typography.labelSmall,
                color = if (moonState.isStableForCapture) FocusGreen else LumoraAmberBright
            )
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

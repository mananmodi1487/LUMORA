package io.github.mananmodi1487.lumora.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.mananmodi1487.lumora.R
import io.github.mananmodi1487.lumora.domain.model.CameraMode
import io.github.mananmodi1487.lumora.domain.model.VideoQualityOption
import io.github.mananmodi1487.lumora.domain.model.WhiteBalancePreset
import io.github.mananmodi1487.lumora.ui.components.CameraPermissionScreen
import io.github.mananmodi1487.lumora.ui.components.CameraPreviewHost
import io.github.mananmodi1487.lumora.ui.components.GalleryThumbButton
import io.github.mananmodi1487.lumora.ui.components.GlassChipButton
import io.github.mananmodi1487.lumora.ui.components.GlassIconButton
import io.github.mananmodi1487.lumora.ui.components.GlassPanel
import io.github.mananmodi1487.lumora.ui.components.LumoraShutterButton
import io.github.mananmodi1487.lumora.ui.components.PrecisionSlider
import io.github.mananmodi1487.lumora.ui.components.formatZoomLabel
import io.github.mananmodi1487.lumora.ui.components.rememberCameraPermissionState
import io.github.mananmodi1487.lumora.ui.theme.GlassBorder
import io.github.mananmodi1487.lumora.ui.theme.GlassSurfaceStrong
import io.github.mananmodi1487.lumora.ui.theme.ObsidianBlack
import io.github.mananmodi1487.lumora.ui.theme.PearlWhite
import io.github.mananmodi1487.lumora.ui.theme.RecordCrimson
import io.github.mananmodi1487.lumora.ui.theme.TitaniumGrey
import io.github.mananmodi1487.lumora.ui.viewmodel.CameraViewModel
import kotlin.math.abs

private enum class VideoHudParam { LENS, FPS, SHUTTER, ISO, WB }

@Composable
fun VideoCameraScreen(
    viewModel: CameraViewModel,
    onBackToPhoto: () -> Unit,
    onOpenGallery: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val (hasPermission, requestPermission) = rememberCameraPermissionState()
    if (!hasPermission) {
        CameraPermissionScreen(onRequestPermission = requestPermission)
        return
    }

    BackHandler(onBack = onBackToPhoto)

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val galleryItems by viewModel.galleryItems.collectAsStateWithLifecycle()
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val focusStatus by viewModel.focusStatus.collectAsStateWithLifecycle()

    var previewView by remember { mutableStateOf<PreviewView?>(null) }
    var activeHudParam by remember { mutableStateOf<VideoHudParam?>(null) }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.toggleVideoRecording(hasAudioPermission = granted)
    }

    LaunchedEffect(previewView) {
        val pv = previewView ?: return@LaunchedEffect
        viewModel.setCameraMode(CameraMode.VIDEO, lifecycleOwner, pv)
    }

    val video = uiState.videoControls
    val activeSensor = uiState.capabilities.forFacing(uiState.isFrontCamera)
    val latestMediaUri = galleryItems.firstOrNull()?.mediaStoreUri?.let(Uri::parse)

    val expNsVal = telemetry.exposureTimeNs
    val shutterLabel = if (expNsVal != null && expNsVal > 0L) {
        val denom = (1_000_000_000.0 / expNsVal).toInt().coerceAtLeast(1)
        "1/$denom"
    } else {
        "AUTO"
    }
    val isoVal = telemetry.iso
    val isoLabel = if (isoVal != null && isoVal > 0) "$isoVal" else "AUTO"

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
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

        // Top Control Bar + Blackmagic-inspired Interactive Video Telemetry HUD
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    GlassIconButton(
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back to Photo",
                        enabled = !video.isRecording,
                        onClick = onBackToPhoto,
                        modifier = Modifier.testTag("video_back_btn")
                    )
                    GlassIconButton(
                        icon = if (uiState.torchState.enabled) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff,
                        contentDescription = "Toggle continuous video torch",
                        active = uiState.torchState.enabled,
                        onClick = viewModel::toggleTorch,
                        modifier = Modifier.testTag("video_torch_btn")
                    )
                    GlassIconButton(
                        icon = if (video.includeAudio) Icons.Rounded.Mic else Icons.Rounded.MicOff,
                        contentDescription = if (video.includeAudio) "Mute audio" else "Enable audio",
                        active = video.includeAudio,
                        enabled = !video.isRecording,
                        onClick = {
                            viewModel.updateVideoControls { it.copy(includeAudio = !it.includeAudio) }
                        },
                        modifier = Modifier.testTag("video_audio_btn")
                    )
                }

                // Recording Timer Badge OR Quality Pill
                if (video.isRecording) {
                    GlassPanel(shape = RoundedCornerShape(50), strong = true) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(RecordCrimson)
                            )
                            val mins = video.recordingDurationSec / 60
                            val secs = video.recordingDurationSec % 60
                            Text(
                                text = String.format("%02d:%02d", mins, secs),
                                style = MaterialTheme.typography.labelMedium,
                                color = PearlWhite
                            )
                        }
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GlassIconButton(
                            icon = Icons.Rounded.Tune,
                            contentDescription = if (video.showExtendedHud) "Hide video HUD" else "Show video HUD",
                            active = video.showExtendedHud,
                            onClick = {
                                activeHudParam = null
                                viewModel.updateVideoControls { it.copy(showExtendedHud = !it.showExtendedHud) }
                            }
                        )
                        GlassIconButton(
                            icon = Icons.Rounded.Settings,
                            contentDescription = stringResource(R.string.cd_settings),
                            onClick = onOpenSettings
                        )
                    }
                }
            }

            // Interactive Video HUD Strip (swipe horizontally to toggle HUD visibility)
            AnimatedVisibility(
                visible = video.showExtendedHud,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                GlassPanel(
                    shape = RoundedCornerShape(16.dp),
                    strong = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .pointerInput(Unit) {
                            detectHorizontalDragGestures { _, dragAmount ->
                                if (abs(dragAmount) > 36f) {
                                    activeHudParam = null
                                    viewModel.updateVideoControls { it.copy(showExtendedHud = false) }
                                }
                            }
                        }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        VideoHudCell(
                            label = "LENS",
                            value = formatZoomLabel(uiState.zoomRatio),
                            selected = activeHudParam == VideoHudParam.LENS,
                            onClick = { activeHudParam = if (activeHudParam == VideoHudParam.LENS) null else VideoHudParam.LENS }
                        )
                        VideoHudCell(
                            label = "FPS",
                            value = "${video.targetFps}",
                            selected = activeHudParam == VideoHudParam.FPS,
                            onClick = { activeHudParam = if (activeHudParam == VideoHudParam.FPS) null else VideoHudParam.FPS }
                        )
                        VideoHudCell(
                            label = "SHUTTER",
                            value = shutterLabel,
                            selected = activeHudParam == VideoHudParam.SHUTTER,
                            onClick = { activeHudParam = if (activeHudParam == VideoHudParam.SHUTTER) null else VideoHudParam.SHUTTER }
                        )
                        VideoHudCell(
                            label = "ISO",
                            value = isoLabel,
                            selected = activeHudParam == VideoHudParam.ISO,
                            onClick = { activeHudParam = if (activeHudParam == VideoHudParam.ISO) null else VideoHudParam.ISO }
                        )
                        VideoHudCell(
                            label = "WB",
                            value = uiState.proControls.whiteBalancePreset.label,
                            selected = activeHudParam == VideoHudParam.WB,
                            onClick = { activeHudParam = if (activeHudParam == VideoHudParam.WB) null else VideoHudParam.WB }
                        )
                    }
                }
            }

            // Expanded inline editor when a HUD readout is tapped
            AnimatedVisibility(visible = activeHudParam != null && video.showExtendedHud) {
                GlassPanel(shape = RoundedCornerShape(16.dp), strong = true, modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        when (activeHudParam) {
                            VideoHudParam.LENS -> {
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    uiState.lensOptions.forEach { lens ->
                                        GlassChipButton(
                                            label = lens.label,
                                            selected = abs(uiState.zoomRatio - lens.zoomRatio) < 0.14f,
                                            onClick = { viewModel.setZoomRatio(lens.zoomRatio) }
                                        )
                                    }
                                }
                            }
                            VideoHudParam.FPS -> {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(24, 30, 60).forEach { fps ->
                                        GlassChipButton(
                                            label = "${fps} fps",
                                            selected = video.targetFps == fps,
                                            enabled = !video.isRecording,
                                            onClick = {
                                                viewModel.updateVideoControls(lifecycleOwner, previewView, rebindRequired = true) {
                                                    it.copy(targetFps = fps)
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                            VideoHudParam.SHUTTER -> {
                                val supported = activeSensor?.supportsManualSensor == true
                                if (supported) {
                                    val stops = listOf(24, 50, 60, 120, 250, 500)
                                    Row(
                                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        stops.forEach { denom ->
                                            val ns = (1_000_000_000L / denom)
                                            GlassChipButton(
                                                label = "1/$denom",
                                                selected = uiState.proControls.manualExposureEnabled &&
                                                    abs(uiState.proControls.shutterSpeedNs - ns) < ns / 4,
                                                onClick = {
                                                    viewModel.updateProControls {
                                                        it.copy(manualExposureEnabled = true, shutterSpeedNs = ns)
                                                    }
                                                }
                                            )
                                        }
                                        GlassChipButton(
                                            label = "Auto",
                                            selected = !uiState.proControls.manualExposureEnabled,
                                            onClick = {
                                                viewModel.updateProControls { it.copy(manualExposureEnabled = false) }
                                            }
                                        )
                                    }
                                } else {
                                    Text(
                                        text = "Manual shutter is unavailable on this sensor; using automatic exposure.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TitaniumGrey
                                    )
                                }
                            }
                            VideoHudParam.ISO -> {
                                val supported = activeSensor?.supportsManualSensor == true
                                if (supported) {
                                    val minIso = (activeSensor.isoMin ?: 100).toFloat()
                                    val maxIso = (activeSensor.isoMax ?: 3200).toFloat()
                                    PrecisionSlider(
                                        label = "ISO",
                                        valueText = "${uiState.proControls.iso}",
                                        value = uiState.proControls.iso.toFloat(),
                                        valueRange = minIso..maxIso,
                                        onValueChange = { iso ->
                                            viewModel.updateProControls {
                                                it.copy(manualExposureEnabled = true, iso = iso.toInt())
                                            }
                                        }
                                    )
                                } else {
                                    Text(
                                        text = "Manual ISO is unavailable on this camera; drag vertically on preview for EV offset.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TitaniumGrey
                                    )
                                }
                            }
                            VideoHudParam.WB -> {
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    WhiteBalancePreset.entries.forEach { preset ->
                                        GlassChipButton(
                                            label = preset.label,
                                            selected = uiState.proControls.whiteBalancePreset == preset,
                                            onClick = {
                                                viewModel.updateProControls { it.copy(whiteBalancePreset = preset) }
                                            }
                                        )
                                    }
                                }
                            }
                            null -> Unit
                        }
                    }
                }
            }
        }

        // Bottom Controls: Resolution/Stabilization Pills + Record Button
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(ObsidianBlack.copy(alpha = 0.45f))
                .navigationBarsPadding()
                .padding(top = 10.dp, bottom = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                VideoQualityOption.entries.forEach { q ->
                    GlassChipButton(
                        label = q.label,
                        selected = video.quality == q,
                        enabled = !video.isRecording,
                        onClick = {
                            viewModel.updateVideoControls(lifecycleOwner, previewView, rebindRequired = true) {
                                it.copy(quality = q)
                            }
                        }
                    )
                }
                GlassChipButton(
                    label = if (video.stabilizationEnabled) "EIS ON" else "EIS OFF",
                    selected = video.stabilizationEnabled,
                    enabled = !video.isRecording,
                    onClick = {
                        viewModel.updateVideoControls(lifecycleOwner, previewView, rebindRequired = true) {
                            it.copy(stabilizationEnabled = !it.stabilizationEnabled)
                        }
                    }
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 28.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                GalleryThumbButton(
                    latestUri = latestMediaUri,
                    onClick = onOpenGallery
                )

                LumoraShutterButton(
                    isVideoMode = true,
                    isRecording = video.isRecording,
                    isBusy = false,
                    hapticEnabled = settings.hapticShutter,
                    onClick = {
                        if (video.isRecording || !video.includeAudio) {
                            viewModel.toggleVideoRecording(hasAudioPermission = false)
                        } else {
                            val hasAudio = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED
                            if (hasAudio) {
                                viewModel.toggleVideoRecording(hasAudioPermission = true)
                            } else {
                                audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        }
                    },
                    modifier = Modifier.testTag("video_record_btn")
                )

                GlassIconButton(
                    icon = Icons.Rounded.Cameraswitch,
                    contentDescription = stringResource(R.string.cd_switch_camera),
                    enabled = !video.isRecording,
                    onClick = {
                        previewView?.let { pv -> viewModel.toggleFrontBack(lifecycleOwner, pv) }
                    },
                    modifier = Modifier.testTag("video_switch_camera_btn")
                )
            }
        }
    }
}

@Composable
private fun VideoHudCell(
    label: String,
    value: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) PearlWhite.copy(alpha = 0.16f) else ObsidianBlack.copy(alpha = 0f))
            .border(
                width = if (selected) 0.75.dp else 0.dp,
                color = if (selected) GlassBorder else ObsidianBlack.copy(alpha = 0f),
                shape = RoundedCornerShape(10.dp)
            )
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TitaniumGrey
        )
        Spacer(modifier = Modifier.height(1.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            color = PearlWhite
        )
    }
}

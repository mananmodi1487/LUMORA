package io.github.mananmodi1487.lumora.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.mananmodi1487.lumora.R
import io.github.mananmodi1487.lumora.domain.model.CameraMode
import io.github.mananmodi1487.lumora.domain.model.WhiteBalancePreset
import io.github.mananmodi1487.lumora.ui.components.CameraPermissionScreen
import io.github.mananmodi1487.lumora.ui.components.CameraPreviewHost
import io.github.mananmodi1487.lumora.ui.components.GalleryThumbButton
import io.github.mananmodi1487.lumora.ui.components.GlassChipButton
import io.github.mananmodi1487.lumora.ui.components.GlassIconButton
import io.github.mananmodi1487.lumora.ui.components.GlassPanel
import io.github.mananmodi1487.lumora.ui.components.LiveHistogramCard
import io.github.mananmodi1487.lumora.ui.components.LumoraShutterButton
import io.github.mananmodi1487.lumora.ui.components.PrecisionSlider
import io.github.mananmodi1487.lumora.ui.components.rememberCameraPermissionState
import io.github.mananmodi1487.lumora.ui.theme.ObsidianBlack
import io.github.mananmodi1487.lumora.ui.theme.PearlWhite
import io.github.mananmodi1487.lumora.ui.theme.TitaniumGrey
import io.github.mananmodi1487.lumora.ui.viewmodel.CameraViewModel
import kotlin.math.abs

private enum class ProControlTab(val label: String) {
    ISO("ISO"),
    SHUTTER("Shutter"),
    EV("EV"),
    FOCUS("Focus"),
    WB("WB"),
    LENS("Lens")
}

@Composable
fun ProCameraScreen(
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

    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val galleryItems by viewModel.galleryItems.collectAsStateWithLifecycle()
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val focusStatus by viewModel.focusStatus.collectAsStateWithLifecycle()
    val levelReading by viewModel.levelReading.collectAsStateWithLifecycle()
    val liveStats by viewModel.liveStatsFlow.collectAsStateWithLifecycle()
    val peakingBitmap by viewModel.focusPeakingOverlay.collectAsStateWithLifecycle()

    var previewView by remember { mutableStateOf<PreviewView?>(null) }
    var selectedTab by remember { mutableStateOf(ProControlTab.ISO) }

    LaunchedEffect(previewView) {
        val pv = previewView ?: return@LaunchedEffect
        viewModel.setCameraMode(CameraMode.PRO, lifecycleOwner, pv)
    }

    DisposableEffect(Unit) {
        viewModel.startSensors()
        onDispose { viewModel.stopSensors() }
    }

    val pro = uiState.proControls
    val activeSensor = uiState.capabilities.forFacing(uiState.isFrontCamera)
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
            showLevelIndicator = pro.showLevelIndicator,
            focusPeakingBitmap = if (pro.focusPeakingEnabled) peakingBitmap else null,
            showShutterFlash = uiState.showShutterFlashOverlay,
            exposureOffset = uiState.exposureSliderValue,
            onPreviewViewReady = { pv -> previewView = pv },
            onApplyLookEffect = viewModel::applyPreviewLookEffect,
            onZoomBy = viewModel::zoomBy,
            onTapToFocus = viewModel::tapToFocus,
            onExposureOffsetChange = viewModel::setQuickExposureOffset,
            applyLookEnabled = uiState.isSettingsLoaded
        ) {
            if (pro.showHistogram) {
                LiveHistogramCard(
                    stats = liveStats,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .statusBarsPadding()
                        .padding(top = 112.dp, end = 14.dp)
                )
            }
        }

        // Top Pro Bar: Back, AE/AF/AWB Locks, Histogram, Peaking, High-Res Toggle, Settings
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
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
                        onClick = onBackToPhoto,
                        modifier = Modifier.testTag("pro_back_btn")
                    )
                    Text(
                        text = "PRO",
                        style = MaterialTheme.typography.titleMedium,
                        color = PearlWhite
                    )
                }

                GlassIconButton(
                    icon = Icons.Rounded.Settings,
                    contentDescription = stringResource(R.string.cd_settings),
                    onClick = onOpenSettings
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                GlassChipButton(
                    label = if (pro.aeLocked) "AE LOCK" else "AE",
                    selected = pro.aeLocked,
                    onClick = { viewModel.updateProControls { it.copy(aeLocked = !it.aeLocked) } }
                )
                GlassChipButton(
                    label = if (pro.afLocked) "AF LOCK" else "AF",
                    selected = pro.afLocked,
                    onClick = { viewModel.updateProControls { it.copy(afLocked = !it.afLocked) } }
                )
                GlassChipButton(
                    label = if (pro.awbLocked) "AWB LOCK" else "AWB",
                    selected = pro.awbLocked,
                    onClick = { viewModel.updateProControls { it.copy(awbLocked = !it.awbLocked) } }
                )
                GlassChipButton(
                    label = "HIST",
                    selected = pro.showHistogram,
                    onClick = {
                        viewModel.updateProControls(lifecycleOwner, previewView) {
                            it.copy(showHistogram = !it.showHistogram)
                        }
                    }
                )
                GlassChipButton(
                    label = "PEAK",
                    selected = pro.focusPeakingEnabled,
                    onClick = {
                        viewModel.updateProControls(lifecycleOwner, previewView) {
                            it.copy(focusPeakingEnabled = !it.focusPeakingEnabled)
                        }
                    }
                )
                GlassChipButton(
                    label = "HIGH RES",
                    selected = pro.proHighResolutionEnabled,
                    onClick = {
                        viewModel.updateProControls(lifecycleOwner, previewView) {
                            it.copy(proHighResolutionEnabled = !it.proHighResolutionEnabled)
                        }
                    },
                    modifier = Modifier.testTag("pro_high_res_toggle")
                )
            }

            if (pro.proHighResolutionEnabled) {
                GlassPanel(shape = RoundedCornerShape(12.dp), strong = true) {
                    Text(
                        text = "Pro High Resolution active — captures max sensor resolution. Takes longer than everyday Photo mode.",
                        style = MaterialTheme.typography.labelSmall,
                        color = TitaniumGrey,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // Bottom Manual Control Deck + Shutter
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(ObsidianBlack.copy(alpha = 0.72f))
                .navigationBarsPadding()
                .padding(top = 10.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Live Telemetry Readout Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val isoVal = telemetry.iso
                val expNsVal = telemetry.exposureTimeNs
                val isoStr = if (isoVal != null && isoVal > 0) "ISO $isoVal" else "ISO --"
                val shutterStr = if (expNsVal != null && expNsVal > 0L) {
                    "1/${(1_000_000_000.0 / expNsVal).toInt().coerceAtLeast(1)}s"
                } else {
                    "S --"
                }
                Text(text = "$isoStr  ·  $shutterStr", style = MaterialTheme.typography.labelSmall, color = PearlWhite)
                Text(
                    text = "${pro.whiteBalancePreset.label}  ·  EV ${String.format("%+.1f", uiState.exposureSliderValue * 2f)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TitaniumGrey
                )
            }

            // Tab Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ProControlTab.entries.forEach { tab ->
                    GlassChipButton(
                        label = tab.label,
                        selected = selectedTab == tab,
                        onClick = { selectedTab = tab },
                        modifier = Modifier.testTag("pro_tab_${tab.name.lowercase()}")
                    )
                }
            }

            // Active Manual Control Editor
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                when (selectedTab) {
                    ProControlTab.ISO -> {
                        if (activeSensor?.supportsManualSensor == true) {
                            val minIso = (activeSensor.isoMin ?: 50).toFloat()
                            val maxIso = (activeSensor.isoMax ?: 3200).toFloat()
                            PrecisionSlider(
                                label = "Manual ISO",
                                valueText = if (pro.manualExposureEnabled) "${pro.iso}" else "AUTO",
                                value = pro.iso.toFloat(),
                                valueRange = minIso..maxIso,
                                onValueChange = { iso ->
                                    viewModel.updateProControls {
                                        it.copy(manualExposureEnabled = true, iso = iso.toInt())
                                    }
                                }
                            )
                        } else {
                            Text(
                                text = activeSensor?.manualControlExplanation
                                    ?: "Manual ISO is not reported by this camera sensor.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TitaniumGrey
                            )
                        }
                    }

                    ProControlTab.SHUTTER -> {
                        if (activeSensor?.supportsManualSensor == true) {
                            val speeds = listOf(10, 24, 50, 60, 125, 250, 500, 1000, 2000)
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                GlassChipButton(
                                    label = "AUTO",
                                    selected = !pro.manualExposureEnabled,
                                    onClick = {
                                        viewModel.updateProControls { it.copy(manualExposureEnabled = false) }
                                    }
                                )
                                speeds.forEach { denom ->
                                    val ns = 1_000_000_000L / denom
                                    GlassChipButton(
                                        label = "1/$denom",
                                        selected = pro.manualExposureEnabled && abs(pro.shutterSpeedNs - ns) < ns / 4,
                                        onClick = {
                                            viewModel.updateProControls {
                                                it.copy(manualExposureEnabled = true, shutterSpeedNs = ns)
                                            }
                                        }
                                    )
                                }
                            }
                        } else {
                            Text(
                                text = activeSensor?.manualControlExplanation
                                    ?: "Manual shutter speed is not reported by this camera sensor.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TitaniumGrey
                            )
                        }
                    }

                    ProControlTab.EV -> {
                        PrecisionSlider(
                            label = "Exposure Compensation",
                            valueText = String.format("%+.2f EV", uiState.exposureSliderValue * 2f),
                            value = uiState.exposureSliderValue,
                            valueRange = -1f..1f,
                            onValueChange = viewModel::setQuickExposureOffset
                        )
                    }

                    ProControlTab.FOCUS -> {
                        if (activeSensor?.supportsManualFocus == true) {
                            val maxDiopters = activeSensor.minimumFocusDistance.coerceAtLeast(1f)
                            PrecisionSlider(
                                label = "Manual Focus",
                                valueText = if (pro.manualFocusEnabled) {
                                    String.format("%.2f dpt", pro.focusDistanceDiopters)
                                } else {
                                    "AF"
                                },
                                value = pro.focusDistanceDiopters,
                                valueRange = 0f..maxDiopters,
                                onValueChange = { dpt ->
                                    viewModel.updateProControls {
                                        it.copy(manualFocusEnabled = true, focusDistanceDiopters = dpt)
                                    }
                                }
                            )
                        } else {
                            Text(
                                text = "Manual focus distance is unavailable on this sensor. Tap anywhere on the preview to focus.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TitaniumGrey
                            )
                        }
                    }

                    ProControlTab.WB -> {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            WhiteBalancePreset.entries.forEach { preset ->
                                GlassChipButton(
                                    label = preset.label,
                                    selected = pro.whiteBalancePreset == preset,
                                    onClick = {
                                        viewModel.updateProControls { it.copy(whiteBalancePreset = preset) }
                                    }
                                )
                            }
                        }
                    }

                    ProControlTab.LENS -> {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            uiState.lensOptions.forEach { lens ->
                                GlassChipButton(
                                    label = if (lens.focalLengthMm != null) {
                                        "${lens.label} (${String.format("%.0fmm", lens.focalLengthMm)})"
                                    } else {
                                        lens.label
                                    },
                                    selected = abs(uiState.zoomRatio - lens.zoomRatio) < 0.14f,
                                    onClick = { viewModel.setZoomRatio(lens.zoomRatio) }
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

            // Shutter Row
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
                    isVideoMode = false,
                    isRecording = false,
                    isBusy = uiState.isCapturing || uiState.isProcessingCapture,
                    hapticEnabled = settings.hapticShutter,
                    onClick = { viewModel.triggerPhotoCapture() },
                    modifier = Modifier.testTag("pro_shutter_btn")
                )

                GlassIconButton(
                    icon = Icons.Rounded.Cameraswitch,
                    contentDescription = stringResource(R.string.cd_switch_camera),
                    onClick = {
                        previewView?.let { pv -> viewModel.toggleFrontBack(lifecycleOwner, pv) }
                    }
                )
            }
        }
    }
}

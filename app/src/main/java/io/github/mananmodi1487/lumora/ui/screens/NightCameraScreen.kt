package io.github.mananmodi1487.lumora.ui.screens

import android.net.Uri
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.NightlightRound
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.mananmodi1487.lumora.R
import io.github.mananmodi1487.lumora.domain.model.CameraMode
import io.github.mananmodi1487.lumora.ui.components.CameraPermissionScreen
import io.github.mananmodi1487.lumora.ui.components.CameraPreviewHost
import io.github.mananmodi1487.lumora.ui.components.CircularZoomControl
import io.github.mananmodi1487.lumora.ui.components.GalleryThumbButton
import io.github.mananmodi1487.lumora.ui.components.GlassIconButton
import io.github.mananmodi1487.lumora.ui.components.GlassPanel
import io.github.mananmodi1487.lumora.ui.components.LumoraShutterButton
import io.github.mananmodi1487.lumora.ui.components.rememberCameraPermissionState
import io.github.mananmodi1487.lumora.ui.theme.ObsidianBlack
import io.github.mananmodi1487.lumora.ui.theme.PearlWhite
import io.github.mananmodi1487.lumora.ui.theme.TitaniumGrey
import io.github.mananmodi1487.lumora.ui.viewmodel.CameraViewModel

/**
 * Dedicated low-light Night camera screen keeping bounded 4-frame 1× exposure alignment burst
 * and optional CameraX Night Extension strictly isolated from everyday fast Photo mode.
 */
@Composable
fun NightCameraScreen(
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

    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val galleryItems by viewModel.galleryItems.collectAsStateWithLifecycle()
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val focusStatus by viewModel.focusStatus.collectAsStateWithLifecycle()
    val levelReading by viewModel.levelReading.collectAsStateWithLifecycle()

    var previewView by remember { mutableStateOf<PreviewView?>(null) }

    LaunchedEffect(previewView) {
        val pv = previewView ?: return@LaunchedEffect
        viewModel.setCameraMode(CameraMode.NIGHT, lifecycleOwner, pv)
    }

    DisposableEffect(Unit) {
        viewModel.startSensors()
        onDispose { viewModel.stopSensors() }
    }

    val latestMediaUri = galleryItems.firstOrNull()?.mediaStoreUri?.let(Uri::parse)
    val activeSensor = uiState.capabilities.forFacing(uiState.isFrontCamera)
    val minZ = minOf(telemetry.zoomMin, activeSensor?.minZoomRatio ?: telemetry.zoomMin).coerceAtLeast(0.4f)
    val maxZ = maxOf(telemetry.zoomMax, activeSensor?.maxZoomRatio ?: telemetry.zoomMax).coerceAtLeast(1f)
    val nightExtSupported = !uiState.isFrontCamera && uiState.capabilities.extensions.nightBackSupported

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
                            text = uiState.nightBurstProgressText ?: "Aligning…",
                            style = MaterialTheme.typography.labelMedium,
                            color = PearlWhite
                        )
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Cancel night capture",
                            tint = TitaniumGrey,
                            modifier = Modifier
                                .size(20.dp)
                                .clickable { viewModel.cancelProcessing() }
                        )
                    }
                }
            }
        }

        // Top Bar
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
                    modifier = Modifier.testTag("night_back_btn")
                )
                GlassIconButton(
                    icon = if (uiState.torchState.enabled) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff,
                    contentDescription = "Toggle continuous torch",
                    active = uiState.torchState.enabled,
                    onClick = viewModel::toggleTorch,
                    modifier = Modifier.testTag("night_torch_btn")
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NightlightRound,
                        contentDescription = null,
                        tint = PearlWhite,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "NIGHT",
                        style = MaterialTheme.typography.labelMedium.copy(
                            letterSpacing = 1.6.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = PearlWhite
                    )
                }
                Text(
                    text = if (nightExtSupported) "OEM NIGHT EXTENSION" else "4-FRAME 1× ALIGNMENT",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, letterSpacing = 0.8.sp),
                    color = TitaniumGrey
                )
            }

            GlassIconButton(
                icon = Icons.Rounded.Settings,
                contentDescription = stringResource(R.string.cd_settings),
                onClick = onOpenSettings,
                modifier = Modifier.testTag("night_settings_btn")
            )
        }

        // Bottom Controls
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(ObsidianBlack.copy(alpha = 0.45f))
                .navigationBarsPadding()
                .padding(top = 10.dp, bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            CircularZoomControl(
                zoomRatio = uiState.zoomRatio,
                zoomKind = uiState.zoomKind,
                minZoom = minZ,
                maxZoom = maxZ,
                lensOptions = uiState.lensOptions,
                digitalZoomStops = uiState.digitalZoomStops,
                onSelectZoom = viewModel::setZoomRatio
            )

            Text(
                text = "Hold steady during low-light capture",
                style = MaterialTheme.typography.bodySmall,
                color = TitaniumGrey
            )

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
                    onClick = { viewModel.triggerPhotoCapture() },
                    modifier = Modifier.testTag("night_shutter_btn")
                )
                GlassIconButton(
                    icon = Icons.Rounded.Cameraswitch,
                    contentDescription = stringResource(R.string.cd_switch_camera),
                    onClick = {
                        previewView?.let { pv -> viewModel.toggleFrontBack(lifecycleOwner, pv) }
                    },
                    modifier = Modifier.testTag("night_switch_camera_btn")
                )
            }
        }
    }
}

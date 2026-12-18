package io.github.mananmodi1487.lumora.ui.components

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import io.github.mananmodi1487.lumora.R
import io.github.mananmodi1487.lumora.camera.LevelReading
import io.github.mananmodi1487.lumora.domain.model.ColorGradeParams
import io.github.mananmodi1487.lumora.domain.model.FocusStatus
import io.github.mananmodi1487.lumora.domain.model.GridOverlayMode
import io.github.mananmodi1487.lumora.domain.model.LensOption
import io.github.mananmodi1487.lumora.domain.model.ZoomKind
import io.github.mananmodi1487.lumora.ui.theme.CharcoalElevated
import io.github.mananmodi1487.lumora.ui.theme.GlassBorder
import io.github.mananmodi1487.lumora.ui.theme.GlassBorderHighlight
import io.github.mananmodi1487.lumora.ui.theme.GlassSurface
import io.github.mananmodi1487.lumora.ui.theme.GlassSurfaceStrong
import io.github.mananmodi1487.lumora.ui.theme.GlassSurfaceSubtle
import io.github.mananmodi1487.lumora.ui.theme.LocalReducedMotion
import io.github.mananmodi1487.lumora.ui.theme.LumoraMotion
import io.github.mananmodi1487.lumora.ui.theme.ObsidianBlack
import io.github.mananmodi1487.lumora.ui.theme.PearlWhite
import io.github.mananmodi1487.lumora.ui.theme.TitaniumGrey
import kotlinx.coroutines.delay
import kotlin.math.abs

@Composable
fun rememberCameraPermissionState(): Pair<Boolean, () -> Unit> {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var granted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { ok -> granted = ok }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                    PackageManager.PERMISSION_GRANTED
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    return granted to { launcher.launch(Manifest.permission.CAMERA) }
}

@Composable
fun CameraPermissionScreen(
    onRequestPermission: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBlack)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        GlassPanel(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            strong = true
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(58.dp)
                        .clip(CircleShape)
                        .background(GlassSurface)
                        .border(0.75.dp, GlassBorder, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CameraAlt,
                        contentDescription = null,
                        tint = PearlWhite,
                        modifier = Modifier.size(28.dp)
                    )
                }
                Text(
                    text = stringResource(R.string.camera_permission_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = PearlWhite,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = stringResource(R.string.camera_permission_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TitaniumGrey,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = onRequestPermission,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PearlWhite,
                        contentColor = ObsidianBlack
                    ),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("grant_camera_permission_btn")
                ) {
                    Text(stringResource(R.string.grant_camera_permission))
                }
                TextButton(
                    onClick = {
                        val intent = Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.fromParts("package", context.packageName, null)
                        )
                        context.startActivity(intent)
                    }
                ) {
                    Text(
                        text = stringResource(R.string.open_settings),
                        color = TitaniumGrey
                    )
                }
            }
        }
    }
}

@Composable
fun CameraPreviewHost(
    activeGradeParams: ColorGradeParams,
    gridMode: GridOverlayMode,
    focusStatus: FocusStatus,
    levelReading: LevelReading?,
    showLevelIndicator: Boolean,
    focusPeakingBitmap: Bitmap?,
    showShutterFlash: Boolean,
    exposureOffset: Float,
    onPreviewViewReady: (PreviewView) -> Unit,
    onApplyLookEffect: (PreviewView, ColorGradeParams) -> Unit,
    onZoomBy: (Float) -> Unit,
    onTapToFocus: (PreviewView, Float, Float) -> Unit,
    onExposureOffsetChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    applyLookEnabled: Boolean = true,
    overlayContent: @Composable BoxScope.() -> Unit = {}
) {
    val context = LocalContext.current
    var previewViewRef by remember { mutableStateOf<PreviewView?>(null) }
    var tapOffset by remember { mutableStateOf<Offset?>(null) }
    var showReticle by remember { mutableStateOf(false) }
    var showEvIndicator by remember { mutableStateOf(false) }

    LaunchedEffect(activeGradeParams, previewViewRef, applyLookEnabled) {
        val pv = previewViewRef ?: return@LaunchedEffect
        if (applyLookEnabled) {
            onApplyLookEffect(pv, activeGradeParams)
        }
    }

    LaunchedEffect(showReticle, tapOffset) {
        if (showReticle) {
            delay(2200L)
            showReticle = false
        }
    }

    LaunchedEffect(showEvIndicator, exposureOffset) {
        if (showEvIndicator) {
            delay(1600L)
            showEvIndicator = false
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBlack)
            .pointerInput(Unit) {
                detectTransformGestures { _, _, zoom, _ ->
                    if (abs(zoom - 1f) > 0.008f) {
                        onZoomBy(zoom)
                    }
                }
            }
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val pv = previewViewRef ?: return@detectTapGestures
                    tapOffset = offset
                    showReticle = true
                    onTapToFocus(pv, offset.x, offset.y)
                }
            }
            .pointerInput(exposureOffset) {
                detectVerticalDragGestures(
                    onDragStart = { showEvIndicator = true },
                    onVerticalDrag = { change, dragAmount ->
                        if (abs(dragAmount) > 2f) {
                            change.consume()
                            val delta = -dragAmount / 420f
                            onExposureOffsetChange((exposureOffset + delta).coerceIn(-1f, 1f))
                            showEvIndicator = true
                        }
                    }
                )
            }
    ) {
        AndroidView(
            factory = { ctx ->
                PreviewView(ctx).apply {
                    scaleType = PreviewView.ScaleType.FILL_CENTER
                    implementationMode = PreviewView.ImplementationMode.PERFORMANCE
                    previewViewRef = this
                    onPreviewViewReady(this)
                }
            },
            update = { pv ->
                if (previewViewRef !== pv) {
                    previewViewRef = pv
                    onPreviewViewReady(pv)
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        FocusPeakingOverlayView(bitmap = focusPeakingBitmap)
        CompositionGridOverlay(mode = gridMode)

        if (showLevelIndicator && levelReading != null) {
            OpticalLevelIndicator(
                level = levelReading,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        FocusReticleOverlay(
            tapOffset = tapOffset,
            visible = showReticle,
            locked = focusStatus == FocusStatus.LOCKED
        )

        AnimatedVisibility(
            visible = showEvIndicator,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 16.dp)
        ) {
            GlassPanel(shape = RoundedCornerShape(50), strong = true) {
                Text(
                    text = String.format("EV %+.1f", exposureOffset * 2f),
                    style = MaterialTheme.typography.labelSmall,
                    color = PearlWhite,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }

        overlayContent()

        if (showShutterFlash) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.White.copy(alpha = 0.32f))
            )
        }
    }
}

/**
 * Compact flagship zoom bar strictly separating physical/optical lenses from digital zoom stops,
 * using the true hardware min/max range without artificial 4x/5x caps.
 */
@Composable
fun CameraZoomBar(
    zoomRatio: Float,
    zoomKind: ZoomKind,
    minZoom: Float,
    maxZoom: Float,
    lensOptions: List<LensOption>,
    digitalZoomStops: List<Float>,
    onSelectZoom: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var sliderExpanded by remember { mutableStateOf(false) }
    val reducedMotion = LocalReducedMotion.current
    val safeMax = maxOf(maxZoom, 1f)
    val safeMin = minOf(minZoom, 1f).coerceAtLeast(0.4f)

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        AnimatedVisibility(
            visible = sliderExpanded && safeMax > safeMin + 0.1f,
            enter = fadeIn(LumoraMotion.quickTween(reducedMotion, 150)) + expandVertically(),
            exit = fadeOut(LumoraMotion.quickTween(reducedMotion, 120)) + shrinkVertically()
        ) {
            GlassPanel(
                shape = RoundedCornerShape(50),
                strong = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = formatZoomLabel(zoomRatio),
                        style = MaterialTheme.typography.labelMedium,
                        color = PearlWhite
                    )
                    Slider(
                        value = zoomRatio.coerceIn(safeMin, safeMax),
                        onValueChange = onSelectZoom,
                        valueRange = safeMin..safeMax,
                        colors = SliderDefaults.colors(
                            thumbColor = PearlWhite,
                            activeTrackColor = PearlWhite,
                            inactiveTrackColor = CharcoalElevated
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = if (zoomKind == ZoomKind.OPTICAL) "OPT" else "DIG",
                        style = MaterialTheme.typography.labelSmall,
                        color = TitaniumGrey
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(GlassSurfaceStrong)
                .border(0.75.dp, GlassBorder, RoundedCornerShape(50))
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            // Optical physical lenses first
            lensOptions.forEach { lens ->
                val selected = abs(zoomRatio - lens.zoomRatio) < 0.14f
                ZoomStopPill(
                    label = if (selected) formatZoomLabel(zoomRatio) else lens.label,
                    selected = selected,
                    isDigital = false,
                    onClick = { onSelectZoom(lens.zoomRatio) },
                    modifier = Modifier.testTag("zoom_lens_${lens.id}")
                )
            }

            // Separator if digital stops exist
            if (digitalZoomStops.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .padding(horizontal = 4.dp)
                        .width(1.dp)
                        .height(16.dp)
                        .background(GlassBorder)
                )
                digitalZoomStops.forEach { stop ->
                    val selected = abs(zoomRatio - stop) < maxOf(0.18f, stop * 0.08f) &&
                        lensOptions.none { abs(zoomRatio - it.zoomRatio) < 0.14f }
                    ZoomStopPill(
                        label = formatDigitalStop(stop),
                        selected = selected,
                        isDigital = true,
                        onClick = { onSelectZoom(stop) },
                        modifier = Modifier.testTag("zoom_dig_${stop.toInt()}")
                    )
                }
            }

            // Expand continuous zoom slider toggle
            if (safeMax > safeMin + 0.1f) {
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .clickable(role = Role.Button) { sliderExpanded = !sliderExpanded }
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                        .semantics { contentDescription = "Toggle continuous zoom slider" },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = null,
                        tint = if (sliderExpanded) PearlWhite else TitaniumGrey,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ZoomStopPill(
    label: String,
    selected: Boolean,
    isDigital: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (selected) PearlWhite else Color.Transparent,
        border = if (selected) BorderStroke(0.75.dp, GlassBorderHighlight) else null,
        modifier = modifier.minimumInteractiveComponentSize()
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = when {
                    selected -> ObsidianBlack
                    isDigital -> TitaniumGrey.copy(alpha = 0.85f)
                    else -> PearlWhite
                }
            )
        }
    }
}

@Composable
fun GalleryThumbButton(
    latestUri: Uri?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(50.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(GlassSurfaceSubtle)
            .border(1.dp, GlassBorder, RoundedCornerShape(14.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "Open Gallery" }
            .testTag("gallery_thumb_btn"),
        contentAlignment = Alignment.Center
    ) {
        if (latestUri != null) {
            AsyncImage(
                model = latestUri,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.PhotoLibrary,
                contentDescription = null,
                tint = PearlWhite,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

fun formatZoomLabel(ratio: Float): String = when {
    ratio < 0.99f -> String.format("%.1fx", ratio)
    ratio >= 10f -> String.format("%.0fx", ratio)
    abs(ratio - ratio.toInt().toFloat()) < 0.06f -> "${ratio.toInt()}x"
    else -> String.format("%.1fx", ratio)
}

private fun formatDigitalStop(ratio: Float): String =
    if (abs(ratio - ratio.toInt().toFloat()) < 0.05f) "${ratio.toInt()}x" else String.format("%.1fx", ratio)

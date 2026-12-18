package io.github.mananmodi1487.lumora.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BlurCircular
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.Deblur
import androidx.compose.material.icons.rounded.FilterBAndW
import androidx.compose.material.icons.rounded.FilterDrama
import androidx.compose.material.icons.rounded.FilterVintage
import androidx.compose.material.icons.rounded.Flare
import androidx.compose.material.icons.rounded.Gradient
import androidx.compose.material.icons.rounded.Highlight
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.NightlightRound
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Tonality
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.mananmodi1487.lumora.domain.model.LensOption
import io.github.mananmodi1487.lumora.domain.model.PortraitApertureStop
import io.github.mananmodi1487.lumora.domain.model.PortraitLightingPreset
import io.github.mananmodi1487.lumora.domain.model.ZoomKind
import io.github.mananmodi1487.lumora.ui.theme.GlassBorder
import io.github.mananmodi1487.lumora.ui.theme.GlassBorderHighlight
import io.github.mananmodi1487.lumora.ui.theme.GlassSurfaceStrong
import io.github.mananmodi1487.lumora.ui.theme.LocalReducedMotion
import io.github.mananmodi1487.lumora.ui.theme.LumoraMotion
import io.github.mananmodi1487.lumora.ui.theme.ObsidianBlack
import io.github.mananmodi1487.lumora.ui.theme.PearlWhite
import io.github.mananmodi1487.lumora.ui.theme.TitaniumGrey
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Neutral optical icon mapping for each of the 16 original LUMORA Portrait Lighting presets.
 */
fun portraitPresetIcon(preset: PortraitLightingPreset): ImageVector = when (preset) {
    PortraitLightingPreset.NATURAL_LIGHT -> Icons.Rounded.WbSunny
    PortraitLightingPreset.STUDIO_LIGHT -> Icons.Rounded.LightMode
    PortraitLightingPreset.CONTOUR_LIGHT -> Icons.Rounded.Contrast
    PortraitLightingPreset.STAGE_LIGHT -> Icons.Rounded.Highlight
    PortraitLightingPreset.STAGE_LIGHT_MONO -> Icons.Rounded.FilterBAndW
    PortraitLightingPreset.HIGH_KEY_LIGHT_MONO -> Icons.Rounded.Tonality
    PortraitLightingPreset.SOFT_WINDOW -> Icons.Rounded.Gradient
    PortraitLightingPreset.WARM_STUDIO -> Icons.Rounded.WbTwilight
    PortraitLightingPreset.GOLDEN_EDITORIAL -> Icons.Rounded.Flare
    PortraitLightingPreset.COOL_EDITORIAL -> Icons.Rounded.FilterDrama
    PortraitLightingPreset.CLASSIC_FILM -> Icons.Rounded.FilterVintage
    PortraitLightingPreset.NOIR_PORTRAIT -> Icons.Rounded.NightlightRound
    PortraitLightingPreset.PASTEL_PORTRAIT -> Icons.Rounded.Palette
    PortraitLightingPreset.DRAMATIC_RIM -> Icons.Rounded.BlurCircular
    PortraitLightingPreset.CLEAN_BEAUTY -> Icons.Rounded.AutoAwesome
    PortraitLightingPreset.SOFT_GLOW -> Icons.Rounded.Deblur
}

/**
 * Layered 3D Liquid Glass sphere with neutral translucent white dome, specular reflection,
 * subtle inner shadow, and fine crisp glass rim stroke.
 */
@Composable
fun GlassSphereButton(
    icon: ImageVector,
    contentDescription: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    diameter: Dp = 52.dp,
    iconTint: Color = PearlWhite,
    accentGlow: Color = Color.White,
    isMonochromeBadge: Boolean = false
) {
    val reducedMotion = LocalReducedMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = when {
            pressed -> 0.91f
            selected -> 1.06f
            else -> 1f
        },
        animationSpec = LumoraMotion.tactileSpring(reducedMotion),
        label = "glass_sphere_scale"
    )
    val rimAlpha by animateFloatAsState(
        targetValue = if (selected) 0.56f else 0.22f,
        animationSpec = LumoraMotion.quickTween(reducedMotion, 160),
        label = "glass_sphere_rim"
    )

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .size(maxOf(diameter, 48.dp))
            .scale(scale)
            .clip(CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val r = size.minDimension * 0.48f
            val center = Offset(size.width / 2f, size.height / 2f)

            // Outer ambient halo for selected sphere
            if (selected) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            accentGlow.copy(alpha = 0.24f),
                            accentGlow.copy(alpha = 0.06f),
                            Color.Transparent
                        ),
                        center = center,
                        radius = size.minDimension * 0.55f
                    ),
                    radius = size.minDimension * 0.55f,
                    center = center
                )
            }

            // Frosted translucent sphere body
            val baseColors = if (selected) {
                listOf(
                    Color(0x52FFFFFF),
                    Color(0x28F2F3F6),
                    Color(0x16121418)
                )
            } else {
                listOf(
                    Color(0x24FFFFFF),
                    Color(0x141F2227),
                    Color(0x4007080A)
                )
            }
            drawCircle(
                brush = Brush.radialGradient(
                    colors = baseColors,
                    center = Offset(center.x - r * 0.25f, center.y - r * 0.30f),
                    radius = r * 1.45f
                ),
                radius = r,
                center = center
            )

            // Top-left specular highlight reflection
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (selected) 0.58f else 0.30f),
                        Color.White.copy(alpha = if (selected) 0.14f else 0.05f),
                        Color.Transparent
                    ),
                    center = Offset(center.x - r * 0.34f, center.y - r * 0.38f),
                    radius = r * 0.68f
                ),
                radius = r * 0.92f,
                center = center
            )

            // Subtle inner bottom rim bounce for 3D glass thickness
            drawArc(
                color = Color.White.copy(alpha = if (selected) 0.22f else 0.10f),
                startAngle = 35f,
                sweepAngle = 110f,
                useCenter = false,
                topLeft = Offset(center.x - r * 0.88f, center.y - r * 0.88f),
                size = Size(r * 1.76f, r * 1.76f),
                style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
            )

            // Fine glass border stroke
            drawCircle(
                color = Color.White.copy(alpha = rimAlpha),
                radius = r,
                center = center,
                style = Stroke(width = if (selected) 1.4.dp.toPx() else 0.8.dp.toPx())
            )
        }

        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = when {
                selected -> if (isMonochromeBadge) Color(0xFFE6E8EC) else PearlWhite
                else -> iconTint.copy(alpha = 0.78f)
            },
            modifier = Modifier.size(if (selected) diameter * 0.44f else diameter * 0.40f)
        )
    }
}

/**
 * Curved horizontally navigable Portrait Lighting carousel showcasing all 16 original presets.
 * Features centered elevated active 3D glass sphere, vertical arc offset, haptic detent feedback,
 * and smooth crossfade title + description.
 */
@Composable
fun PortraitLightingCarousel(
    selectedPreset: PortraitLightingPreset,
    onSelectPreset: (PortraitLightingPreset) -> Unit,
    modifier: Modifier = Modifier,
    showDescription: Boolean = true
) {
    val presets = PortraitLightingPreset.entries
    val initialIndex = presets.indexOf(selectedPreset).coerceAtLeast(0)
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialIndex)
    val snapBehavior = rememberSnapFlingBehavior(lazyListState = listState)
    val coroutineScope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val itemWidth = 68.dp
    val itemWidthPx = with(density) { itemWidth.toPx() }
    val reducedMotion = LocalReducedMotion.current

    var lastReportedIdx by remember { mutableIntStateOf(initialIndex) }

    // Keep carousel aligned when preset changes externally (e.g. Reset or load recipe)
    LaunchedEffect(selectedPreset) {
        val target = presets.indexOf(selectedPreset).coerceAtLeast(0)
        if (target != lastReportedIdx) {
            lastReportedIdx = target
            if (reducedMotion) listState.scrollToItem(target)
            else listState.animateScrollToItem(target)
        }
    }

    // Track centered item during drag/fling and fire crisp haptic tick on detent change
    LaunchedEffect(listState) {
        snapshotFlow {
            val info = listState.layoutInfo
            val viewportCenter = (info.viewportStartOffset + info.viewportEndOffset) / 2f
            info.visibleItemsInfo.minByOrNull { item ->
                abs((item.offset + item.size / 2f) - viewportCenter)
            }?.index
        }
            .map { it ?: initialIndex }
            .distinctUntilChanged()
            .collect { centerIdx ->
                if (centerIdx in presets.indices && centerIdx != lastReportedIdx) {
                    lastReportedIdx = centerIdx
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSelectPreset(presets[centerIdx])
                }
            }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Active preset label + brief subtle description
        AnimatedContent(
            targetState = selectedPreset,
            transitionSpec = {
                fadeIn(LumoraMotion.quickTween(reducedMotion, 160)) togetherWith
                    fadeOut(LumoraMotion.quickTween(reducedMotion, 110))
            },
            label = "portrait_preset_label"
        ) { preset ->
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(horizontal = 24.dp)
            ) {
                Text(
                    text = preset.displayName.uppercase(),
                    style = MaterialTheme.typography.labelMedium.copy(
                        letterSpacing = 1.4.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = PearlWhite,
                    maxLines = 1
                )
                if (showDescription) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = preset.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = TitaniumGrey.copy(alpha = 0.88f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(82.dp),
            contentAlignment = Alignment.Center
        ) {
            androidx.compose.foundation.layout.BoxWithConstraints(
                modifier = Modifier.fillMaxSize()
            ) {
                val sidePadding = ((maxWidth - itemWidth) / 2f).coerceAtLeast(16.dp)
                LazyRow(
                    state = listState,
                    flingBehavior = snapBehavior,
                    contentPadding = PaddingValues(horizontal = sidePadding),
                    horizontalArrangement = Arrangement.spacedBy(0.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("portrait_lighting_carousel")
                ) {
                    itemsIndexed(presets, key = { _, p -> p.id }) { index, preset ->
                        val distanceFromCenter by remember {
                            derivedStateOf {
                                val info = listState.layoutInfo
                                val itemInfo = info.visibleItemsInfo.firstOrNull { it.index == index }
                                if (itemInfo == null) {
                                    abs(index - lastReportedIdx).toFloat()
                                } else {
                                    val vpCenter = (info.viewportStartOffset + info.viewportEndOffset) / 2f
                                    val itemCenter = itemInfo.offset + itemInfo.size / 2f
                                    abs(itemCenter - vpCenter) / itemWidthPx.coerceAtLeast(1f)
                                }
                            }
                        }

                        val isSelected = preset == selectedPreset
                        val arcOffsetDp = (distanceFromCenter * distanceFromCenter * 2.8f).coerceAtMost(14f).dp
                        val itemScale = (1f - (distanceFromCenter * 0.11f)).coerceIn(0.76f, 1.0f)
                        val itemAlpha = (1f - (distanceFromCenter * 0.18f)).coerceIn(0.42f, 1.0f)

                        Column(
                            modifier = Modifier
                                .width(itemWidth)
                                .offset(y = arcOffsetDp)
                                .alpha(itemAlpha),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            GlassSphereButton(
                                icon = portraitPresetIcon(preset),
                                contentDescription = "Portrait lighting: ${preset.displayName}",
                                selected = isSelected,
                                diameter = if (isSelected) 54.dp else 48.dp,
                                isMonochromeBadge = preset.isMonochrome,
                                accentGlow = if (preset.isMonochrome) Color(0xFFD8DCE2) else Color.White,
                                onClick = {
                                    if (index != lastReportedIdx) {
                                        lastReportedIdx = index
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSelectPreset(preset)
                                        coroutineScope.launch {
                                            if (reducedMotion) listState.scrollToItem(index)
                                            else listState.animateScrollToItem(index)
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .scale(itemScale)
                                    .testTag("portrait_preset_${preset.id}")
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Precision rotary / horizontal draggable optical Aperture Ruler (`Off`, `f/1.4` .. `f/16`).
 * Honestly indicates whether physical adjustable aperture hardware or simulated depth bokeh is active.
 */
@Composable
fun ApertureRulerControl(
    selectedStop: PortraitApertureStop,
    onSelectStop: (PortraitApertureStop) -> Unit,
    isHardwareAdjustable: Boolean,
    modifier: Modifier = Modifier
) {
    val stops = PortraitApertureStop.entries
    val selectedIndex = stops.indexOf(selectedStop).coerceAtLeast(0)
    val haptic = LocalHapticFeedback.current
    var dragAccumPx by remember { mutableFloatStateOf(0f) }
    val stepPx = with(LocalDensity.current) { 38.dp.toPx() }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = if (selectedStop == PortraitApertureStop.OFF) "DEPTH OFF" else selectedStop.label,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.6.sp
                ),
                color = PearlWhite
            )
            Surface(
                shape = RoundedCornerShape(50),
                color = Color.White.copy(alpha = 0.12f),
                border = BorderStroke(0.5.dp, GlassBorder)
            ) {
                Text(
                    text = if (isHardwareAdjustable) "HARDWARE" else "SIMULATED",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 9.sp,
                        letterSpacing = 0.9.sp
                    ),
                    color = TitaniumGrey,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Interactive rotary ruler ticks
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Color.White.copy(alpha = 0.06f))
                .border(0.6.dp, GlassBorder, RoundedCornerShape(14.dp))
                .pointerInput(selectedIndex) {
                    detectHorizontalDragGestures(
                        onDragEnd = { dragAccumPx = 0f },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            dragAccumPx += dragAmount
                            if (abs(dragAccumPx) >= stepPx) {
                                val steps = (dragAccumPx / stepPx).toInt()
                                dragAccumPx -= steps * stepPx
                                val nextIdx = (selectedIndex - steps).coerceIn(0, stops.lastIndex)
                                if (nextIdx != selectedIndex) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelectStop(stops[nextIdx])
                                }
                            }
                        }
                    )
                }
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        val frac = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                        val idx = (frac * stops.lastIndex).roundToInt().coerceIn(0, stops.lastIndex)
                        if (stops[idx] != selectedStop) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelectStop(stops[idx])
                        }
                    }
                }
                .semantics {
                    contentDescription = "Aperture control: ${selectedStop.label}, " +
                        if (isHardwareAdjustable) "hardware aperture" else "simulated depth"
                }
                .testTag("portrait_aperture_ruler"),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp)) {
                val count = stops.size
                val w = size.width
                val h = size.height
                val centerX = w / 2f
                val spacing = w / (count - 1).coerceAtLeast(1)

                for (i in 0 until count) {
                    val x = i * spacing
                    val isActive = i == selectedIndex
                    val tickH = if (isActive) h * 0.56f else h * 0.28f
                    drawLine(
                        color = if (isActive) PearlWhite else Color.White.copy(alpha = 0.34f),
                        start = Offset(x, (h - tickH) / 2f),
                        end = Offset(x, (h + tickH) / 2f),
                        strokeWidth = if (isActive) 2.2.dp.toPx() else 1.2.dp.toPx(),
                        cap = StrokeCap.Round
                    )

                    // Minor sub-ticks between stops
                    if (i < count - 1) {
                        for (sub in 1..2) {
                            val sx = x + spacing * (sub / 3f)
                            drawLine(
                                color = Color.White.copy(alpha = 0.16f),
                                start = Offset(sx, h * 0.40f),
                                end = Offset(sx, h * 0.60f),
                                strokeWidth = 1.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                        }
                    }
                }

                // Subtle center indicator dot
                drawCircle(
                    color = PearlWhite.copy(alpha = 0.35f),
                    radius = 2.dp.toPx(),
                    center = Offset(centerX, h - 5.dp.toPx())
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            stops.forEach { stop ->
                val isSelected = stop == selectedStop
                Text(
                    text = if (stop == PortraitApertureStop.OFF) "Off" else stop.label.removePrefix("f/"),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                    ),
                    color = if (isSelected) PearlWhite else TitaniumGrey.copy(alpha = 0.65f)
                )
            }
        }
    }
}

/**
 * Apple iPhone-inspired precision zoom control:
 * - Collapsed state: sleek, compact circular magnification buttons matching verified hardware
 *   lenses (`0.5x`, `1x`, `2x`, `3x`, etc.). Never invents fake optical labels.
 * - Single tap on any lens circle selects that magnification immediately.
 * - Press-and-hold + horizontal drag reveals a minimalist scrolling precision zoom ruler
 *   with calibrated hairline ticks, center reticle, real-time tabular readout, honest
 *   `OPTICAL` / `DIGITAL` micro-label, and tactile detent haptics. Collapses on release.
 * - Shares the exact same observed CameraX `ZoomState` with pinch-to-zoom.
 */
@Composable
fun CircularZoomControl(
    zoomRatio: Float,
    zoomKind: ZoomKind,
    minZoom: Float,
    maxZoom: Float,
    lensOptions: List<LensOption>,
    digitalZoomStops: List<Float>,
    onSelectZoom: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var rulerExpanded by remember { mutableStateOf(false) }
    var isDraggingRuler by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current
    val reducedMotion = LocalReducedMotion.current
    val density = LocalDensity.current
    val safeMin = minOf(minZoom, 1f).coerceAtLeast(0.4f)
    val safeMax = maxOf(maxZoom, 1f).coerceAtLeast(safeMin + 0.05f)
    val canZoom = safeMax > safeMin + 0.1f

    val logMin = ln(safeMin.toDouble())
    val logMax = ln(safeMax.toDouble())

    fun ratioToFraction(r: Float): Float {
        if (logMax <= logMin) return 0f
        return ((ln(r.coerceIn(safeMin, safeMax).toDouble()) - logMin) / (logMax - logMin)).toFloat()
            .coerceIn(0f, 1f)
    }

    fun fractionToRatio(f: Float): Float {
        return exp(logMin + f.coerceIn(0f, 1f) * (logMax - logMin)).toFloat()
            .coerceIn(safeMin, safeMax)
    }

    val animatedFrac by animateFloatAsState(
        targetValue = ratioToFraction(zoomRatio),
        animationSpec = LumoraMotion.tactileSpring(reducedMotion),
        label = "zoom_ruler_fraction"
    )

    var lastTickStop by remember { mutableFloatStateOf(zoomRatio) }
    var dragOriginZoom by remember { mutableFloatStateOf(zoomRatio) }
    var dragAccumPx by remember { mutableFloatStateOf(0f) }
    val fullRangeSpanPx = with(density) { 260.dp.toPx() }

    // Apply zoom delta smoothly with subtle haptic ticks at optical detents and regular intervals
    fun applyRulerDrag(deltaPx: Float) {
        dragAccumPx += deltaPx
        val baseFrac = ratioToFraction(dragOriginZoom)
        // Dragging left zooms in (like rotating a physical lens ring / iPhone ruler)
        val nextFrac = (baseFrac - (dragAccumPx / fullRangeSpanPx)).coerceIn(0f, 1f)
        val rawRatio = fractionToRatio(nextFrac)
        val snapped = lensOptions.firstOrNull { abs(rawRatio - it.zoomRatio) < 0.045f }?.zoomRatio ?: rawRatio

        val crossedOptical = lensOptions.any {
            abs(snapped - it.zoomRatio) < 0.012f && abs(lastTickStop - it.zoomRatio) >= 0.025f
        }
        val crossedStep = abs(snapped - lastTickStop) >= maxOf(0.12f, snapped * 0.065f)
        if (crossedOptical || crossedStep) {
            lastTickStop = snapped
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
        onSelectZoom(snapped)
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Horizontal precision zoom ruler (revealed strictly while pressing/holding & dragging)
        AnimatedVisibility(
            visible = rulerExpanded && canZoom,
            enter = fadeIn(LumoraMotion.quickTween(reducedMotion, 130)) + expandVertically(),
            exit = fadeOut(LumoraMotion.quickTween(reducedMotion, 120)) + shrinkVertically()
        ) {
            val rulerShape = RoundedCornerShape(18.dp)
            Column(
                modifier = Modifier
                    .width(296.dp)
                    .clip(rulerShape)
                    .background(ObsidianBlack.copy(alpha = 0.80f))
                    .border(0.65.dp, Color.White.copy(alpha = 0.16f), rulerShape)
                    .padding(top = 8.dp, bottom = 10.dp)
                    .pointerInput(safeMin, safeMax, lensOptions) {
                        detectHorizontalDragGestures(
                            onDragStart = {
                                isDraggingRuler = true
                                dragOriginZoom = zoomRatio
                                dragAccumPx = 0f
                            },
                            onDragEnd = {
                                isDraggingRuler = false
                                rulerExpanded = false
                            },
                            onDragCancel = {
                                isDraggingRuler = false
                                rulerExpanded = false
                            },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                applyRulerDrag(dragAmount)
                            }
                        )
                    }
                    .testTag("precision_zoom_ruler"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // Live tabular magnification readout + honest OPTICAL/DIGITAL micro-label
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = formatZoomLabel(zoomRatio),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.3.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = PearlWhite
                    )
                    Text(
                        text = if (zoomKind == ZoomKind.OPTICAL) "OPTICAL" else "DIGITAL",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.sp,
                            letterSpacing = 1.2.sp
                        ),
                        color = TitaniumGrey
                    )
                }

                // Scrolling hairline ruler ticks centered around a fixed titanium reticle
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(34.dp)
                ) {
                    val centerX = size.width / 2f
                    val rulerHalfSpanPx = size.width * 0.44f
                    val totalSpanPx = rulerHalfSpanPx * 2f
                    val tickCount = 40

                    for (i in 0..tickCount) {
                        val f = i / tickCount.toFloat()
                        val x = centerX + (f - animatedFrac) * totalSpanPx
                        if (x < 6.dp.toPx() || x > size.width - 6.dp.toPx()) continue

                        val edgeFade = (1f - (abs(x - centerX) / (size.width * 0.48f))).coerceIn(0f, 1f)
                        val isMajor = i % 5 == 0
                        val tickH = if (isMajor) 14.dp.toPx() else 7.dp.toPx()
                        val yTop = (size.height - tickH) / 2f + 2.dp.toPx()
                        drawLine(
                            color = Color.White.copy(alpha = (if (isMajor) 0.68f else 0.28f) * edgeFade),
                            start = Offset(x, yTop),
                            end = Offset(x, yTop + tickH),
                            strokeWidth = if (isMajor) 1.35.dp.toPx() else 0.85.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }

                    // Physical optical lens dots along the ruler
                    lensOptions.forEach { lens ->
                        val f = ratioToFraction(lens.zoomRatio)
                        val x = centerX + (f - animatedFrac) * totalSpanPx
                        if (x in 10.dp.toPx()..(size.width - 10.dp.toPx())) {
                            val edgeFade = (1f - (abs(x - centerX) / (size.width * 0.48f))).coerceIn(0f, 1f)
                            drawCircle(
                                color = PearlWhite.copy(alpha = 0.92f * edgeFade),
                                radius = 2.4.dp.toPx(),
                                center = Offset(x, size.height - 4.dp.toPx())
                            )
                        }
                    }

                    // Fixed center precision reticle needle
                    drawLine(
                        color = PearlWhite,
                        start = Offset(centerX, 2.dp.toPx()),
                        end = Offset(centerX, size.height - 2.dp.toPx()),
                        strokeWidth = 2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }
        }

        // Compact floating circular magnification buttons (iPhone-style pill)
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(ObsidianBlack.copy(alpha = 0.58f))
                .border(0.65.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(50))
                .padding(horizontal = 4.dp, vertical = 1.dp)
                .pointerInput(safeMin, safeMax, lensOptions, canZoom) {
                    if (!canZoom) return@pointerInput
                    detectHorizontalDragGestures(
                        onDragStart = {
                            rulerExpanded = true
                            isDraggingRuler = true
                            dragOriginZoom = zoomRatio
                            dragAccumPx = 0f
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        },
                        onDragEnd = {
                            isDraggingRuler = false
                            rulerExpanded = false
                        },
                        onDragCancel = {
                            isDraggingRuler = false
                            rulerExpanded = false
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            applyRulerDrag(dragAmount)
                        }
                    )
                }
                .testTag("zoom_lens_bar"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            val onOpticalLens = lensOptions.any { abs(zoomRatio - it.zoomRatio) < 0.14f }

            lensOptions.forEach { lens ->
                val selected = abs(zoomRatio - lens.zoomRatio) < 0.14f
                val pillSize by animateDpAsState(
                    targetValue = if (selected) 36.dp else 30.dp,
                    animationSpec = LumoraMotion.tactileSpring(reducedMotion),
                    label = "zoom_lens_pill_size"
                )
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .pointerInput(lens.zoomRatio, canZoom, selected) {
                            detectTapGestures(
                                onTap = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelectZoom(lens.zoomRatio)
                                    if (!selected) rulerExpanded = false
                                },
                                onLongPress = {
                                    if (canZoom) {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        dragOriginZoom = zoomRatio
                                        dragAccumPx = 0f
                                        rulerExpanded = !rulerExpanded
                                    }
                                }
                            )
                        }
                        .semantics {
                            contentDescription = "${lens.label} optical lens. Tap to switch, press and hold for zoom ruler."
                        }
                        .testTag("zoom_lens_${lens.id}"),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(pillSize)
                            .clip(CircleShape)
                            .background(if (selected) PearlWhite else Color.White.copy(alpha = 0.08f))
                            .border(
                                width = if (selected) 0.5.dp else 0.dp,
                                color = if (selected) Color.White else Color.Transparent,
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (selected) formatZoomLabel(zoomRatio) else lens.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                fontSize = if (selected) 11.sp else 10.sp,
                                fontFeatureSettings = "tnum"
                            ),
                            color = if (selected) ObsidianBlack else PearlWhite.copy(alpha = 0.90f)
                        )
                    }
                }
            }

            // Show current non-optical zoom readout cleanly when zoomed between/beyond physical lenses
            if (!onOpticalLens && canZoom) {
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .pointerInput(canZoom) {
                            detectTapGestures(
                                onTap = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    rulerExpanded = !rulerExpanded
                                },
                                onLongPress = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    rulerExpanded = true
                                }
                            )
                        }
                        .semantics {
                            contentDescription = "Current digital zoom ${formatZoomLabel(zoomRatio)}. Tap or hold for zoom ruler."
                        }
                        .testTag("zoom_active_digital"),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .height(34.dp)
                            .clip(RoundedCornerShape(50))
                            .background(PearlWhite)
                            .padding(horizontal = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = formatZoomLabel(zoomRatio),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 11.sp,
                                fontFeatureSettings = "tnum"
                            ),
                            color = ObsidianBlack
                        )
                    }
                }
            }
        }
    }
}

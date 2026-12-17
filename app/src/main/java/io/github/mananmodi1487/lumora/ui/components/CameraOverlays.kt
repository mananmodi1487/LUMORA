package io.github.mananmodi1487.lumora.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.mananmodi1487.lumora.camera.LevelReading
import io.github.mananmodi1487.lumora.domain.model.CurvePoint
import io.github.mananmodi1487.lumora.domain.model.GridOverlayMode
import io.github.mananmodi1487.lumora.domain.model.ImageStats
import io.github.mananmodi1487.lumora.ui.theme.FocusGreen
import io.github.mananmodi1487.lumora.ui.theme.LumoraAmber
import io.github.mananmodi1487.lumora.ui.theme.LumoraAmberBright
import io.github.mananmodi1487.lumora.ui.theme.OpticalCyan
import io.github.mananmodi1487.lumora.ui.theme.OpticalMuted
import io.github.mananmodi1487.lumora.ui.theme.OpticalSilver
import io.github.mananmodi1487.lumora.ui.theme.RecordCrimson
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
fun CompositionGridOverlay(
    mode: GridOverlayMode,
    modifier: Modifier = Modifier
) {
    if (mode == GridOverlayMode.NONE) return

    Canvas(modifier = modifier.fillMaxSize()) {
        val lineColor = Color.White.copy(alpha = 0.24f)
        val stroke = 1.dp.toPx()

        when (mode) {
            GridOverlayMode.THIRDS -> {
                val thirdW = size.width / 3f
                val thirdH = size.height / 3f
                for (i in 1..2) {
                    drawLine(lineColor, Offset(thirdW * i, 0f), Offset(thirdW * i, size.height), stroke)
                    drawLine(lineColor, Offset(0f, thirdH * i), Offset(size.width, thirdH * i), stroke)
                }
            }
            GridOverlayMode.GOLDEN -> {
                val phiA = 0.382f
                val phiB = 0.618f
                drawLine(lineColor, Offset(size.width * phiA, 0f), Offset(size.width * phiA, size.height), stroke)
                drawLine(lineColor, Offset(size.width * phiB, 0f), Offset(size.width * phiB, size.height), stroke)
                drawLine(lineColor, Offset(0f, size.height * phiA), Offset(size.width, size.height * phiA), stroke)
                drawLine(lineColor, Offset(0f, size.height * phiB), Offset(size.width, size.height * phiB), stroke)
            }
            GridOverlayMode.SQUARE -> {
                val side = minOf(size.width, size.height)
                val left = (size.width - side) / 2f
                val top = (size.height - side) / 2f
                drawRect(
                    color = Color.White.copy(alpha = 0.38f),
                    topLeft = Offset(left, top),
                    size = Size(side, side),
                    style = Stroke(width = stroke)
                )
            }
            GridOverlayMode.NONE -> Unit
        }
    }
}

@Composable
fun OpticalLevelIndicator(
    level: LevelReading,
    modifier: Modifier = Modifier
) {
    if (!level.hasSensor) return

    val activeColor = if (level.isLevel) FocusGreen else LumoraAmberBright.copy(alpha = 0.78f)
    Box(
        modifier = modifier
            .width(128.dp)
            .height(28.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cy = size.height / 2f
            val cx = size.width / 2f
            // Fixed center reference ticks
            drawLine(
                color = Color.White.copy(alpha = 0.35f),
                start = Offset(cx - 46.dp.toPx(), cy),
                end = Offset(cx - 32.dp.toPx(), cy),
                strokeWidth = 1.5.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawLine(
                color = Color.White.copy(alpha = 0.35f),
                start = Offset(cx + 32.dp.toPx(), cy),
                end = Offset(cx + 46.dp.toPx(), cy),
                strokeWidth = 1.5.dp.toPx(),
                cap = StrokeCap.Round
            )
            // Tilting horizon bar
            rotate(degrees = -level.rollDegrees.coerceIn(-35f, 35f), pivot = Offset(cx, cy)) {
                drawLine(
                    color = activeColor,
                    start = Offset(cx - 26.dp.toPx(), cy),
                    end = Offset(cx + 26.dp.toPx(), cy),
                    strokeWidth = if (level.isLevel) 2.2.dp.toPx() else 1.5.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }
    }
}

@Composable
fun LiveHistogramCard(
    stats: ImageStats,
    modifier: Modifier = Modifier
) {
    GlassPanel(
        modifier = modifier
            .width(156.dp)
            .height(68.dp),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "HIST",
                    style = MaterialTheme.typography.labelSmall,
                    color = OpticalMuted
                )
                val clipWarning = stats.highlightRatio > 0.08f
                Text(
                    text = if (clipWarning) "CLIP ${(stats.highlightRatio * 100).roundToInt()}%" else "DR ${(stats.dynamicRangeEstimate * 10).roundToInt()}/10",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (clipWarning) LumoraAmberBright else OpticalCyan
                )
            }
            val reusablePath = remember { Path() }
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp)
            ) {
                val bins = stats.histogramLuma.size
                if (bins < 2) return@Canvas
                val maxPeak = max(
                    1,
                    max(
                        stats.histogramLuma.maxOrNull() ?: 1,
                        max(
                            stats.histogramR.maxOrNull() ?: 1,
                            max(stats.histogramG.maxOrNull() ?: 1, stats.histogramB.maxOrNull() ?: 1)
                        )
                    )
                ).toFloat()

                fun drawChannel(hist: IntArray, color: Color) {
                    reusablePath.reset()
                    reusablePath.moveTo(0f, size.height)
                    for (i in hist.indices) {
                        val x = (i.toFloat() / (bins - 1)) * size.width
                        val normY = (hist[i] / maxPeak).coerceIn(0f, 1f)
                        reusablePath.lineTo(x, size.height * (1f - normY))
                    }
                    reusablePath.lineTo(size.width, size.height)
                    reusablePath.close()
                    drawPath(path = reusablePath, color = color)
                }

                drawChannel(stats.histogramR, Color(0x55FF453A))
                drawChannel(stats.histogramG, Color(0x5532D74B))
                drawChannel(stats.histogramB, Color(0x5567D4E8))
                drawChannel(stats.histogramLuma, Color(0x66FFFFFF))
            }
        }
    }
}

@Composable
fun FocusReticleOverlay(
    tapOffset: Offset?,
    visible: Boolean,
    locked: Boolean,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible && tapOffset != null,
        enter = fadeIn() + scaleIn(initialScale = 1.25f),
        exit = fadeOut(),
        modifier = modifier
    ) {
        val pos = tapOffset ?: Offset.Zero
        Box(
            modifier = Modifier
                .offset { IntOffset((pos.x - 38.dp.toPx()).roundToInt(), (pos.y - 38.dp.toPx()).roundToInt()) }
                .size(76.dp)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val color = if (locked) LumoraAmberBright else OpticalSilver
                val stroke = 1.6.dp.toPx()
                val corner = 14.dp.toPx()
                val w = size.width
                val h = size.height
                // Four precision optical corner brackets
                drawLine(color, Offset(0f, 0f), Offset(corner, 0f), stroke)
                drawLine(color, Offset(0f, 0f), Offset(0f, corner), stroke)

                drawLine(color, Offset(w, 0f), Offset(w - corner, 0f), stroke)
                drawLine(color, Offset(w, 0f), Offset(w, corner), stroke)

                drawLine(color, Offset(0f, h), Offset(corner, h), stroke)
                drawLine(color, Offset(0f, h), Offset(0f, h - corner), stroke)

                drawLine(color, Offset(w, h), Offset(w - corner, h), stroke)
                drawLine(color, Offset(w, h), Offset(w, h - corner), stroke)

                drawCircle(color = color.copy(alpha = 0.7f), radius = 2.5.dp.toPx(), center = Offset(w / 2f, h / 2f))
            }
        }
    }
}

@Composable
fun FocusPeakingOverlayView(
    bitmap: Bitmap?,
    modifier: Modifier = Modifier
) {
    if (bitmap == null) return
    Image(
        bitmap = bitmap.asImageBitmap(),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier.fillMaxSize(),
        alpha = 0.85f
    )
}

@Composable
fun InteractiveCurveEditor(
    points: List<CurvePoint>,
    channelColor: Color,
    histogramLuma: IntArray,
    onPointsChanged: (List<CurvePoint>) -> Unit,
    modifier: Modifier = Modifier
) {
    val histPath = remember { Path() }
    val curvePath = remember { Path() }
    GlassPanel(
        modifier = modifier
            .fillMaxWidth()
            .height(210.dp),
        shape = RoundedCornerShape(18.dp)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp)
                .pointerInput(points) {
                    var selectedIdx = -1
                    detectDragGestures(
                        onDragStart = { start ->
                            val nx = (start.x / size.width).coerceIn(0f, 1f)
                            val ny = (1f - start.y / size.height).coerceIn(0f, 1f)
                            selectedIdx = points.indices.minByOrNull { idx ->
                                hypot(points[idx].x - nx, points[idx].y - ny)
                            } ?: -1
                        },
                        onDrag = { change, _ ->
                            if (selectedIdx in points.indices) {
                                change.consume()
                                val nx = (change.position.x / size.width).coerceIn(0f, 1f)
                                val ny = (1f - change.position.y / size.height).coerceIn(0f, 1f)
                                val updated = points.toMutableList()
                                val minX = if (selectedIdx == 0) 0f else points[selectedIdx - 1].x + 0.04f
                                val maxX = if (selectedIdx == points.lastIndex) 1f else points[selectedIdx + 1].x - 0.04f
                                val clampedX = when (selectedIdx) {
                                    0 -> 0f
                                    points.lastIndex -> 1f
                                    else -> nx.coerceIn(minX, maxX)
                                }
                                updated[selectedIdx] = CurvePoint(clampedX, ny)
                                onPointsChanged(updated)
                            }
                        }
                    )
                }
        ) {
            // 4x4 grid
            val gridColor = Color.White.copy(alpha = 0.10f)
            for (i in 1..3) {
                val p = i / 4f
                drawLine(gridColor, Offset(size.width * p, 0f), Offset(size.width * p, size.height), 1.dp.toPx())
                drawLine(gridColor, Offset(0f, size.height * p), Offset(size.width, size.height * p), 1.dp.toPx())
            }
            // Diagonal baseline
            drawLine(
                color = Color.White.copy(alpha = 0.18f),
                start = Offset(0f, size.height),
                end = Offset(size.width, 0f),
                strokeWidth = 1.dp.toPx()
            )

            // Histogram backdrop
            if (histogramLuma.isNotEmpty()) {
                val maxH = max(1, histogramLuma.maxOrNull() ?: 1).toFloat()
                histPath.reset()
                histPath.moveTo(0f, size.height)
                for (i in histogramLuma.indices) {
                    val x = (i.toFloat() / (histogramLuma.size - 1)) * size.width
                    val y = size.height * (1f - (histogramLuma[i] / maxH) * 0.65f)
                    histPath.lineTo(x, y)
                }
                histPath.lineTo(size.width, size.height)
                histPath.close()
                drawPath(histPath, Color.White.copy(alpha = 0.08f))
            }

            // Smooth curve path
            val sorted = points.sortedBy { it.x }
            if (sorted.size >= 2) {
                curvePath.reset()
                val steps = 64
                for (s in 0..steps) {
                    val x = s / steps.toFloat()
                    var y = x
                    for (i in 0 until sorted.size - 1) {
                        val p0 = sorted[i]
                        val p1 = sorted[i + 1]
                        if (x in p0.x..p1.x) {
                            val t = (x - p0.x) / (p1.x - p0.x).coerceAtLeast(0.0001f)
                            val st = t * t * (3f - 2f * t)
                            y = (p0.y + (p1.y - p0.y) * st).coerceIn(0f, 1f)
                            break
                        }
                    }
                    val px = x * size.width
                    val py = (1f - y) * size.height
                    if (s == 0) curvePath.moveTo(px, py) else curvePath.lineTo(px, py)
                }
                drawPath(
                    path = curvePath,
                    color = channelColor,
                    style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            // Control nodes
            for (pt in sorted) {
                val cx = pt.x * size.width
                val cy = (1f - pt.y) * size.height
                drawCircle(color = Color.Black.copy(alpha = 0.65f), radius = 7.dp.toPx(), center = Offset(cx, cy))
                drawCircle(color = channelColor, radius = 5.dp.toPx(), center = Offset(cx, cy))
            }
        }
    }
}

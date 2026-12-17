package io.github.mananmodi1487.lumora.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Handler
import android.os.Looper
import android.view.FrameMetrics
import android.view.Window
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import io.github.mananmodi1487.lumora.BuildConfig
import io.github.mananmodi1487.lumora.ui.theme.FocusGreen
import io.github.mananmodi1487.lumora.ui.theme.LumoraAmberBright
import io.github.mananmodi1487.lumora.ui.theme.OpticalCyan
import io.github.mananmodi1487.lumora.ui.theme.OpticalMuted
import io.github.mananmodi1487.lumora.ui.theme.OpticalSilver
import io.github.mananmodi1487.lumora.ui.viewmodel.PerformanceDiagnosticsSnapshot

/**
 * Debug-only live performance diagnostics overlay ([BuildConfig.DEBUG]).
 * Measures real UI dropped frames using [Window.OnFrameMetricsAvailableListener] (API 24+),
 * live CameraX preview FPS/bind latency, ImageAnalysis timing, capture-to-save duration,
 * and heap/RAM headroom. Completely stripped from release builds.
 */
@Composable
fun DebugDiagnosticsOverlay(
    enabled: Boolean,
    snapshot: PerformanceDiagnosticsSnapshot,
    onFrameMetricsSample: (totalFrames: Int, droppedFrames: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    if (!BuildConfig.DEBUG || !enabled) return

    val context = LocalContext.current
    DisposableEffect(context, enabled) {
        val window = context.findActivity()?.window
        var total = 0
        var dropped = 0
        val listener = if (window != null) {
            val handler = Handler(Looper.getMainLooper())
            val metricListener = Window.OnFrameMetricsAvailableListener { _, metrics, _ ->
                val frameDurationNs = metrics.getMetric(FrameMetrics.TOTAL_DURATION)
                if (frameDurationNs > 0L) {
                    total++
                    if (frameDurationNs > 16_666_667L) {
                        dropped++
                    }
                    if (total % 20 == 0 || frameDurationNs > 16_666_667L) {
                        onFrameMetricsSample(total, dropped)
                    }
                }
            }
            runCatching { window.addOnFrameMetricsAvailableListener(metricListener, handler) }
            metricListener
        } else null

        onDispose {
            if (window != null && listener != null) {
                runCatching { window.removeOnFrameMetricsAvailableListener(listener) }
            }
        }
    }

    GlassPanel(
        modifier = modifier.testTag("debug_diagnostics_hud"),
        shape = RoundedCornerShape(12.dp),
        strong = true
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            val fpsText = if (snapshot.previewFps >= 1f) "${snapshot.previewFps.toInt()} fps" else "-- fps"
            Text(
                text = "PERF HUD · ${snapshot.previewResolution} @ $fpsText",
                style = MaterialTheme.typography.labelSmall,
                color = OpticalCyan
            )
            Text(
                text = "Bind ${snapshot.cameraBindMs}ms · Analysis ${if (snapshot.analysisBound) "${snapshot.analysisDurationMs}ms" else "UNBOUND"}",
                style = MaterialTheme.typography.labelSmall,
                color = if (!snapshot.analysisBound) FocusGreen else OpticalSilver
            )
            val savePart = if (snapshot.lastCaptureToSaveMs > 0L) "${snapshot.lastCaptureToSaveMs}ms" else "--"
            val srPart = if (snapshot.lastSuperResMs > 0L) "${snapshot.lastSuperResMs}ms" else "--"
            Text(
                text = "Save $savePart · SR $srPart · UI drop ${snapshot.droppedUiFrames}/${snapshot.totalUiFrames}",
                style = MaterialTheme.typography.labelSmall,
                color = LumoraAmberBright
            )
            Text(
                text = "Heap ${snapshot.heapUsedMb}/${snapshot.heapMaxMb}MB · Free ${snapshot.systemAvailMb}MB",
                style = MaterialTheme.typography.labelSmall,
                color = OpticalMuted
            )
            Text(
                text = snapshot.engineMode.take(42),
                style = MaterialTheme.typography.labelSmall,
                color = OpticalMuted
            )
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

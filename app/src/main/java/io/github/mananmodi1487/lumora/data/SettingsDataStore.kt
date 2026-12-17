package io.github.mananmodi1487.lumora.data

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import io.github.mananmodi1487.lumora.domain.model.AspectRatioMode
import io.github.mananmodi1487.lumora.domain.model.CapturePriority
import io.github.mananmodi1487.lumora.domain.model.ColorProfileType
import io.github.mananmodi1487.lumora.domain.model.ExportQuality
import io.github.mananmodi1487.lumora.domain.model.GridOverlayMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.lumoraDataStore by preferencesDataStore(name = "lumora_settings")

@Immutable
data class LumoraSettings(
    val defaultProfileType: ColorProfileType = ColorProfileType.ADAPTIVE_NATURAL,
    val defaultIntensity: Float = 0.85f,
    val gridOverlay: GridOverlayMode = GridOverlayMode.THIRDS,
    val aspectRatio: AspectRatioMode = AspectRatioMode.RATIO_4_3,
    val preserveOriginalCopy: Boolean = true,
    val mirrorFrontCamera: Boolean = true,
    val showHistogramInAuto: Boolean = false,
    val showLevelIndicator: Boolean = true,
    val hapticShutter: Boolean = true,
    val capturePriority: CapturePriority = CapturePriority.SPEED,
    val exportQuality: ExportQuality = ExportQuality.HIGH,
    val thermalBalancedProcessing: Boolean = true,
    val showDiagnosticsHud: Boolean = false
)

class SettingsRepository(private val context: Context) {

    private object Keys {
        val DEFAULT_PROFILE = stringPreferencesKey("default_profile")
        val DEFAULT_INTENSITY = floatPreferencesKey("default_intensity")
        val GRID_OVERLAY = stringPreferencesKey("grid_overlay")
        val ASPECT_RATIO = stringPreferencesKey("aspect_ratio")
        val PRESERVE_ORIGINAL = booleanPreferencesKey("preserve_original")
        val MIRROR_FRONT = booleanPreferencesKey("mirror_front")
        val SHOW_HISTOGRAM_AUTO = booleanPreferencesKey("show_histogram_auto")
        val SHOW_LEVEL = booleanPreferencesKey("show_level")
        val HAPTIC_SHUTTER = booleanPreferencesKey("haptic_shutter")
        val CAPTURE_PRIORITY = stringPreferencesKey("capture_priority")
        val EXPORT_QUALITY = stringPreferencesKey("export_quality")
        val THERMAL_BALANCED = booleanPreferencesKey("thermal_balanced")
        val SHOW_DIAGNOSTICS_HUD = booleanPreferencesKey("show_diagnostics_hud")
    }

    val settingsFlow: Flow<LumoraSettings> = context.lumoraDataStore.data.map { prefs ->
        LumoraSettings(
            defaultProfileType = prefs[Keys.DEFAULT_PROFILE]?.let {
                runCatching { ColorProfileType.valueOf(it) }.getOrNull()
            } ?: ColorProfileType.ADAPTIVE_NATURAL,
            defaultIntensity = prefs[Keys.DEFAULT_INTENSITY] ?: 0.85f,
            gridOverlay = prefs[Keys.GRID_OVERLAY]?.let {
                runCatching { GridOverlayMode.valueOf(it) }.getOrNull()
            } ?: GridOverlayMode.THIRDS,
            aspectRatio = prefs[Keys.ASPECT_RATIO]?.let {
                runCatching { AspectRatioMode.valueOf(it) }.getOrNull()
            } ?: AspectRatioMode.RATIO_4_3,
            preserveOriginalCopy = prefs[Keys.PRESERVE_ORIGINAL] ?: true,
            mirrorFrontCamera = prefs[Keys.MIRROR_FRONT] ?: true,
            showHistogramInAuto = prefs[Keys.SHOW_HISTOGRAM_AUTO] ?: false,
            showLevelIndicator = prefs[Keys.SHOW_LEVEL] ?: true,
            hapticShutter = prefs[Keys.HAPTIC_SHUTTER] ?: true,
            capturePriority = prefs[Keys.CAPTURE_PRIORITY]?.let {
                runCatching { CapturePriority.valueOf(it) }.getOrNull()
            } ?: CapturePriority.SPEED,
            exportQuality = prefs[Keys.EXPORT_QUALITY]?.let {
                runCatching { ExportQuality.valueOf(it) }.getOrNull()
            } ?: ExportQuality.HIGH,
            thermalBalancedProcessing = prefs[Keys.THERMAL_BALANCED] ?: true,
            showDiagnosticsHud = prefs[Keys.SHOW_DIAGNOSTICS_HUD] ?: false
        )
    }

    suspend fun update(transform: (LumoraSettings) -> LumoraSettings) {
        context.lumoraDataStore.edit { prefs ->
            val current = LumoraSettings(
                defaultProfileType = prefs[Keys.DEFAULT_PROFILE]?.let {
                    runCatching { ColorProfileType.valueOf(it) }.getOrNull()
                } ?: ColorProfileType.ADAPTIVE_NATURAL,
                defaultIntensity = prefs[Keys.DEFAULT_INTENSITY] ?: 0.85f,
                gridOverlay = prefs[Keys.GRID_OVERLAY]?.let {
                    runCatching { GridOverlayMode.valueOf(it) }.getOrNull()
                } ?: GridOverlayMode.THIRDS,
                aspectRatio = prefs[Keys.ASPECT_RATIO]?.let {
                    runCatching { AspectRatioMode.valueOf(it) }.getOrNull()
                } ?: AspectRatioMode.RATIO_4_3,
                preserveOriginalCopy = prefs[Keys.PRESERVE_ORIGINAL] ?: true,
                mirrorFrontCamera = prefs[Keys.MIRROR_FRONT] ?: true,
                showHistogramInAuto = prefs[Keys.SHOW_HISTOGRAM_AUTO] ?: false,
                showLevelIndicator = prefs[Keys.SHOW_LEVEL] ?: true,
                hapticShutter = prefs[Keys.HAPTIC_SHUTTER] ?: true,
                capturePriority = prefs[Keys.CAPTURE_PRIORITY]?.let {
                    runCatching { CapturePriority.valueOf(it) }.getOrNull()
                } ?: CapturePriority.SPEED,
                exportQuality = prefs[Keys.EXPORT_QUALITY]?.let {
                    runCatching { ExportQuality.valueOf(it) }.getOrNull()
                } ?: ExportQuality.HIGH,
                thermalBalancedProcessing = prefs[Keys.THERMAL_BALANCED] ?: true,
                showDiagnosticsHud = prefs[Keys.SHOW_DIAGNOSTICS_HUD] ?: false
            )
            val next = transform(current)
            prefs[Keys.DEFAULT_PROFILE] = next.defaultProfileType.name
            prefs[Keys.DEFAULT_INTENSITY] = next.defaultIntensity
            prefs[Keys.GRID_OVERLAY] = next.gridOverlay.name
            prefs[Keys.ASPECT_RATIO] = next.aspectRatio.name
            prefs[Keys.PRESERVE_ORIGINAL] = next.preserveOriginalCopy
            prefs[Keys.MIRROR_FRONT] = next.mirrorFrontCamera
            prefs[Keys.SHOW_HISTOGRAM_AUTO] = next.showHistogramInAuto
            prefs[Keys.SHOW_LEVEL] = next.showLevelIndicator
            prefs[Keys.HAPTIC_SHUTTER] = next.hapticShutter
            prefs[Keys.CAPTURE_PRIORITY] = next.capturePriority.name
            prefs[Keys.EXPORT_QUALITY] = next.exportQuality.name
            prefs[Keys.THERMAL_BALANCED] = next.thermalBalancedProcessing
            prefs[Keys.SHOW_DIAGNOSTICS_HUD] = next.showDiagnosticsHud
        }
    }
}

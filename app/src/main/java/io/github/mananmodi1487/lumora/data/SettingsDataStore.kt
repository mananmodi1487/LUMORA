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
import io.github.mananmodi1487.lumora.domain.model.LumoraLooks
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.lumoraDataStore by preferencesDataStore(name = "lumora_settings")

@Immutable
data class LumoraSettings(
    val selectedLookId: String = LumoraLooks.ID_ORIGINAL,
    val defaultProfileType: ColorProfileType = ColorProfileType.ORIGINAL,
    val defaultIntensity: Float = 0f,
    val gridOverlay: GridOverlayMode = GridOverlayMode.NONE,
    val aspectRatio: AspectRatioMode = AspectRatioMode.RATIO_4_3,
    val preserveOriginalCopy: Boolean = true,
    val mirrorFrontCamera: Boolean = true,
    val showHistogramInAuto: Boolean = false,
    val showLevelIndicator: Boolean = false,
    val hapticShutter: Boolean = true,
    val capturePriority: CapturePriority = CapturePriority.EVERYDAY_FAST,
    val exportQuality: ExportQuality = ExportQuality.HIGH,
    val thermalBalancedProcessing: Boolean = true,
    val showDiagnosticsHud: Boolean = false,
    val favoriteLookIds: Set<String> = emptySet(),
    val recentLookIds: List<String> = emptyList()
)

class SettingsRepository(private val context: Context) {

    private object Keys {
        val SELECTED_LOOK_ID = stringPreferencesKey("selected_look_id")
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
        val FAVORITE_LOOK_IDS = stringPreferencesKey("favorite_look_ids")
        val RECENT_LOOK_IDS = stringPreferencesKey("recent_look_ids")
    }

    val settingsFlow: Flow<LumoraSettings> = context.lumoraDataStore.data.map { prefs ->
        decode(prefs)
    }

    suspend fun update(transform: (LumoraSettings) -> LumoraSettings) {
        context.lumoraDataStore.edit { prefs ->
            val current = decode(prefs)
            val next = transform(current)
            prefs[Keys.SELECTED_LOOK_ID] = next.selectedLookId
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
            prefs[Keys.FAVORITE_LOOK_IDS] = next.favoriteLookIds.joinToString(",")
            prefs[Keys.RECENT_LOOK_IDS] = next.recentLookIds.take(MAX_RECENT_LOOKS).joinToString(",")
        }
    }

    private fun decode(prefs: androidx.datastore.preferences.core.Preferences): LumoraSettings {
        val rawPriority = prefs[Keys.CAPTURE_PRIORITY]
        val priority = when (rawPriority) {
            "PRO_QUALITY", "PRO_HIGH_RES" -> CapturePriority.PRO_HIGH_RES
            "SPEED", "EVERYDAY_FAST" -> CapturePriority.EVERYDAY_FAST
            else -> CapturePriority.EVERYDAY_FAST
        }
        val legacyType = prefs[Keys.DEFAULT_PROFILE]?.let {
            runCatching { ColorProfileType.valueOf(it) }.getOrNull()
        } ?: ColorProfileType.ORIGINAL
        val lookId = prefs[Keys.SELECTED_LOOK_ID] ?: when (legacyType) {
            ColorProfileType.ORIGINAL -> LumoraLooks.ID_ORIGINAL
            ColorProfileType.ADAPTIVE_NATURAL -> LumoraLooks.ID_NATURAL
            ColorProfileType.CINEMATIC_PREMIUM -> LumoraLooks.ID_CINEMATIC
            ColorProfileType.ULTRA_VIBRANT -> LumoraLooks.ID_VIVID
            else -> LumoraLooks.ID_ORIGINAL
        }
        return LumoraSettings(
            selectedLookId = lookId,
            defaultProfileType = legacyType,
            defaultIntensity = prefs[Keys.DEFAULT_INTENSITY] ?: if (lookId == LumoraLooks.ID_ORIGINAL) 0f else 0.85f,
            gridOverlay = prefs[Keys.GRID_OVERLAY]?.let {
                runCatching { GridOverlayMode.valueOf(it) }.getOrNull()
            } ?: GridOverlayMode.NONE,
            aspectRatio = prefs[Keys.ASPECT_RATIO]?.let {
                runCatching { AspectRatioMode.valueOf(it) }.getOrNull()
            } ?: AspectRatioMode.RATIO_4_3,
            preserveOriginalCopy = prefs[Keys.PRESERVE_ORIGINAL] ?: true,
            mirrorFrontCamera = prefs[Keys.MIRROR_FRONT] ?: true,
            showHistogramInAuto = prefs[Keys.SHOW_HISTOGRAM_AUTO] ?: false,
            showLevelIndicator = prefs[Keys.SHOW_LEVEL] ?: false,
            hapticShutter = prefs[Keys.HAPTIC_SHUTTER] ?: true,
            capturePriority = priority,
            exportQuality = prefs[Keys.EXPORT_QUALITY]?.let {
                runCatching { ExportQuality.valueOf(it) }.getOrNull()
            } ?: ExportQuality.HIGH,
            thermalBalancedProcessing = prefs[Keys.THERMAL_BALANCED] ?: true,
            showDiagnosticsHud = prefs[Keys.SHOW_DIAGNOSTICS_HUD] ?: false,
            favoriteLookIds = decodeIdList(prefs[Keys.FAVORITE_LOOK_IDS]).toSet(),
            recentLookIds = decodeIdList(prefs[Keys.RECENT_LOOK_IDS]).take(MAX_RECENT_LOOKS)
        )
    }

    private fun decodeIdList(raw: String?): List<String> =
        raw?.split(',')
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?.distinct()
            ?: emptyList()

    companion object {
        const val MAX_RECENT_LOOKS = 8
    }
}

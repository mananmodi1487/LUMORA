package io.github.mananmodi1487.lumora.ui.viewmodel

import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import io.github.mananmodi1487.lumora.LumoraAppContainer
import io.github.mananmodi1487.lumora.data.ProfileSerialization
import io.github.mananmodi1487.lumora.domain.model.CapturedPhotoItem
import io.github.mananmodi1487.lumora.domain.model.ColorGradeParams
import io.github.mananmodi1487.lumora.domain.model.ColorProfileType
import io.github.mananmodi1487.lumora.domain.model.ExportQuality
import io.github.mananmodi1487.lumora.domain.model.ImageStats
import io.github.mananmodi1487.lumora.processing.BitmapProcessingHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class EditorUiState(
    val photoItem: CapturedPhotoItem? = null,
    val originalPreviewBitmap: Bitmap? = null,
    val gradedPreviewBitmap: Bitmap? = null,
    val currentParams: ColorGradeParams = ColorGradeParams.presetFor(ColorProfileType.ADAPTIVE_NATURAL),
    val imageStats: ImageStats = ImageStats(),
    val showOriginalHold: Boolean = false,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val isLoading: Boolean = true,
    val isExporting: Boolean = false,
    val exportQuality: ExportQuality = ExportQuality.HIGH,
    val statusMessage: String? = null
)

class EditorViewModel(private val container: LumoraAppContainer) : ViewModel() {

    private val _uiState = MutableStateFlow(EditorUiState())
    val uiState: StateFlow<EditorUiState> = _uiState.asStateFlow()

    private val undoStack = ArrayDeque<ColorGradeParams>()
    private val redoStack = ArrayDeque<ColorGradeParams>()
    private var renderJob: Job? = null
    private var initialParams: ColorGradeParams = ColorGradeParams.presetFor(ColorProfileType.ADAPTIVE_NATURAL)

    fun loadPhoto(photoId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val item = container.mediaRepository.getPhotoItem(photoId)
            if (item == null) {
                _uiState.update { it.copy(isLoading = false, statusMessage = "Photo not found") }
                return@launch
            }
            val bitmap = container.mediaRepository.loadPreviewBitmap(
                originalBackupPath = item.originalBackupPath,
                mediaStoreUri = Uri.parse(item.mediaStoreUri),
                maxDimension = 1280
            )
            if (bitmap == null) {
                _uiState.update { it.copy(isLoading = false, statusMessage = "Unable to decode photo") }
                return@launch
            }

            val stats = withContext(Dispatchers.Default) {
                val px = IntArray(bitmap.width * bitmap.height)
                bitmap.getPixels(px, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
                container.processingEngine.analyzeImageStats(px, bitmap.width, bitmap.height)
            }

            val restoredParams = item.editRecipeJson?.let { ProfileSerialization.fromJson(it) }
                ?: ColorGradeParams.presetFor(ColorProfileType.ORIGINAL)
            initialParams = restoredParams
            undoStack.clear()
            redoStack.clear()

            _uiState.update {
                it.copy(
                    photoItem = item,
                    originalPreviewBitmap = bitmap,
                    gradedPreviewBitmap = bitmap,
                    currentParams = restoredParams,
                    imageStats = stats,
                    isLoading = false,
                    canUndo = false,
                    canRedo = false
                )
            }
            scheduleRender(restoredParams)
        }
    }

    fun updateParams(newParams: ColorGradeParams, pushHistory: Boolean = true) {
        val current = _uiState.value.currentParams
        if (newParams == current) return
        if (pushHistory) {
            undoStack.addLast(current)
            if (undoStack.size > 40) undoStack.removeFirst()
            redoStack.clear()
        }
        _uiState.update {
            it.copy(
                currentParams = newParams,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty()
            )
        }
        scheduleRender(newParams)
    }

    fun applyPreset(type: ColorProfileType) {
        val next = ColorGradeParams.presetFor(type, _uiState.value.currentParams.intensity.coerceAtLeast(0.85f))
        updateParams(next, pushHistory = true)
    }

    fun undo() {
        val prev = undoStack.removeLastOrNull() ?: return
        redoStack.addLast(_uiState.value.currentParams)
        _uiState.update {
            it.copy(
                currentParams = prev,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty()
            )
        }
        scheduleRender(prev)
    }

    fun redo() {
        val next = redoStack.removeLastOrNull() ?: return
        undoStack.addLast(_uiState.value.currentParams)
        _uiState.update {
            it.copy(
                currentParams = next,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty()
            )
        }
        scheduleRender(next)
    }

    fun resetToOriginal() {
        updateParams(ColorGradeParams.presetFor(ColorProfileType.ORIGINAL), pushHistory = true)
    }

    fun setShowOriginalHold(show: Boolean) {
        _uiState.update { it.copy(showOriginalHold = show) }
    }

    fun setExportQuality(quality: ExportQuality) {
        _uiState.update { it.copy(exportQuality = quality) }
    }

    fun exportNewImage(onExported: (CapturedPhotoItem) -> Unit) {
        val state = _uiState.value
        val item = state.photoItem ?: return
        if (state.isExporting) return

        viewModelScope.launch {
            _uiState.update { it.copy(isExporting = true) }
            runCatching {
                container.mediaRepository.exportEditedCopy(
                    sourceUri = Uri.parse(item.mediaStoreUri),
                    originalBackupPath = item.originalBackupPath,
                    params = state.currentParams,
                    exportQuality = state.exportQuality
                )
            }.onSuccess { exported ->
                _uiState.update {
                    it.copy(isExporting = false, statusMessage = "Saved new image: ${exported.displayName}")
                }
                onExported(exported)
            }.onFailure { err ->
                _uiState.update {
                    it.copy(isExporting = false, statusMessage = err.localizedMessage ?: "Export failed")
                }
            }
        }
    }

    fun saveAsCustomProfile(name: String) {
        val trimmed = name.trim().ifEmpty { "Editor Look" }
        val custom = _uiState.value.currentParams.copy(
            profileId = "custom_${System.currentTimeMillis()}",
            name = trimmed,
            profileType = ColorProfileType.CUSTOM,
            isBuiltIn = false,
            updatedAtMs = System.currentTimeMillis()
        )
        viewModelScope.launch {
            container.profileRepository.saveProfile(custom)
            _uiState.update { it.copy(statusMessage = "Saved custom profile \"$trimmed\"") }
        }
    }

    fun clearMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    private fun scheduleRender(params: ColorGradeParams) {
        renderJob?.cancel()
        renderJob = viewModelScope.launch {
            delay(35L)
            val original = _uiState.value.originalPreviewBitmap ?: return@launch
            val stats = _uiState.value.imageStats
            val rendered = withContext(Dispatchers.Default) {
                BitmapProcessingHelper.processBitmap(original, params, container.processingEngine, stats)
            }
            _uiState.update { it.copy(gradedPreviewBitmap = rendered) }
        }
    }

    class Factory(private val container: LumoraAppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return EditorViewModel(container) as T
        }
    }
}

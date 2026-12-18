package io.github.mananmodi1487.lumora.processing

import android.graphics.Bitmap
import android.os.Build
import androidx.camera.view.PreviewView
import io.github.mananmodi1487.lumora.domain.model.ColorGradeParams
import io.github.mananmodi1487.lumora.domain.model.ColorProfileType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Generates real downsampled scene preview thumbnails for the Looks carousel directly
 * from the active live [PreviewView] frame. Thumbnails are rendered once off the main thread
 * using the exact same [LumoraProcessingEngine] used for saved photographs, then cached.
 */
class LookThumbnailGenerator(
    private val engine: LumoraProcessingEngine
) {
    private var lastSceneSnapshot: Bitmap? = null
    private val thumbnailCache = LinkedHashMap<String, Bitmap>()

    /**
     * Captures a small downsampled snapshot (~160px long edge) from [previewView] on the main thread.
     * Returns null safely if the viewfinder surface is not yet ready (e.g., headless tests or startup).
     */
    fun captureSnapshotFromPreview(previewView: PreviewView, maxSidePx: Int = 160): Bitmap? {
        val raw = runCatching { previewView.bitmap }.getOrNull() ?: return null
        if (raw.width <= 0 || raw.height <= 0 || raw.isRecycled) return null

        val longEdge = max(raw.width, raw.height)
        val scale = (maxSidePx.toFloat() / longEdge.toFloat()).coerceAtMost(1f)
        val targetW = max(16, (raw.width * scale).roundToInt())
        val targetH = max(16, (raw.height * scale).roundToInt())

        val scaled = if (targetW == raw.width && targetH == raw.height) {
            raw.copy(Bitmap.Config.ARGB_8888, false)
        } else {
            Bitmap.createScaledBitmap(raw, targetW, targetH, true)
        }
        if (scaled !== raw && !raw.isRecycled) {
            raw.recycle()
        }
        return scaled
    }

    suspend fun renderThumbnailsForLooks(
        sceneSnapshot: Bitmap,
        looks: List<ColorGradeParams>
    ): Map<String, Bitmap> = withContext(Dispatchers.Default) {
        val w = sceneSnapshot.width
        val h = sceneSnapshot.height
        if (w <= 0 || h <= 0 || sceneSnapshot.isRecycled) return@withContext emptyMap()

        val sourcePixels = IntArray(w * h)
        sceneSnapshot.getPixels(sourcePixels, 0, w, 0, 0, w, h)
        val sharedStats = engine.analyzeImageStats(sourcePixels, w, h)

        val result = LinkedHashMap<String, Bitmap>(looks.size)
        for (look in looks) {
            val rendered = if (look.profileType == ColorProfileType.ORIGINAL) {
                sceneSnapshot.copy(Bitmap.Config.ARGB_8888, false)
            } else {
                val gradedPx = engine.processArgbBuffer(
                    sourcePixels = sourcePixels,
                    width = w,
                    height = h,
                    params = look,
                    preserveInputStats = sharedStats
                )
                Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
                    setPixels(gradedPx, 0, w, 0, 0, w, h)
                }
            }
            result[look.profileId] = rendered
        }
        replaceCache(sceneSnapshot, result)
        result
    }

    fun getCachedThumbnails(): Map<String, Bitmap> =
        thumbnailCache.filterValues { !it.isRecycled }

    fun clear() {
        thumbnailCache.values.forEach { if (!it.isRecycled) it.recycle() }
        thumbnailCache.clear()
        lastSceneSnapshot?.let { if (!it.isRecycled) it.recycle() }
        lastSceneSnapshot = null
    }

    private fun replaceCache(newSnapshot: Bitmap, newMap: Map<String, Bitmap>) {
        // Keep the latest snapshot without leaking previous copies
        if (lastSceneSnapshot !== newSnapshot) {
            lastSceneSnapshot?.let { if (!it.isRecycled) it.recycle() }
            lastSceneSnapshot = newSnapshot
        }
        thumbnailCache.clear()
        thumbnailCache.putAll(newMap)
    }

    companion object {
        val supportsHardwareRenderEffect: Boolean
            get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    }
}

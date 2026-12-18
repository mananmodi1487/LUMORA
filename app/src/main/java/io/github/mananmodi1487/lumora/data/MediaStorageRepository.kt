package io.github.mananmodi1487.lumora.data

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.provider.MediaStore
import io.github.mananmodi1487.lumora.camera.CapturedFramePayload
import io.github.mananmodi1487.lumora.domain.model.CameraMode
import io.github.mananmodi1487.lumora.domain.model.CapturedPhotoItem
import io.github.mananmodi1487.lumora.domain.model.ColorGradeParams
import io.github.mananmodi1487.lumora.domain.model.ColorProfileType
import io.github.mananmodi1487.lumora.domain.model.ExportQuality
import io.github.mananmodi1487.lumora.domain.model.PortraitEditParams
import io.github.mananmodi1487.lumora.processing.BitmapProcessingHelper
import io.github.mananmodi1487.lumora.processing.LumoraProcessingEngine
import io.github.mananmodi1487.lumora.processing.MultiFrameSuperResEngine
import io.github.mananmodi1487.lumora.processing.PortraitLightingEngine
import io.github.mananmodi1487.lumora.processing.PortraitSegmentationEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.coroutines.coroutineContext

class MediaStorageRepository(
    private val context: Context,
    private val dao: LumoraDao,
    private val engine: LumoraProcessingEngine,
    private val nightBurstEngine: MultiFrameSuperResEngine = MultiFrameSuperResEngine(),
    private val portraitSegmentationEngine: PortraitSegmentationEngine = PortraitSegmentationEngine()
) {
    private val originalsDir: File by lazy {
        File(context.filesDir, "originals").apply { mkdirs() }
    }

    fun observeGallery(): Flow<List<CapturedPhotoItem>> =
        dao.observeAllMedia().map { list -> list.map { it.toDomain() } }

    suspend fun getPhotoItem(id: String): CapturedPhotoItem? =
        dao.getMediaById(id)?.toDomain()

    /**
     * Fast single-frame capture pipeline:
     * - Single decode pass with orientation + optional selfie mirror
     * - Preserves untouched original only when user enables it
     * - Applies the exact selected Lumora Look (Rust engine or Kotlin fallback)
     * - Safe pending MediaStore write (Android 10+)
     */
    suspend fun processAndSaveCapturedPhoto(
        jpegBytes: ByteArray,
        rotationDegrees: Int,
        mirrorHorizontally: Boolean,
        gradeParams: ColorGradeParams,
        cameraMode: CameraMode,
        hdrEnabled: Boolean,
        exportQuality: ExportQuality,
        preserveOriginal: Boolean,
        thermalBalanced: Boolean,
        liveIso: Int?,
        liveShutterNs: Long?,
        focalLengthMm: Float?,
        zoomUsed: Float = 1f,
        isDigitalZoom: Boolean = false,
        jpegQualityOverride: Int? = null
    ): CapturedPhotoItem = withContext(Dispatchers.Default) {
        val id = UUID.randomUUID().toString()
        val timestamp = System.currentTimeMillis()
        val dateStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date(timestamp))
        val displayName = "LUMORA_${dateStamp}.jpg"

        val maxSide = computeThermalCap(thermalBalanced, defaultMax = 8192)
        val rawDecoded = BitmapProcessingHelper.decodeSampledBitmap(jpegBytes, maxSide)
            ?: throw IllegalStateException("Unable to decode captured JPEG image")

        val orientedOriginal = applyOrientationAndMirror(rawDecoded, rotationDegrees, mirrorHorizontally)
        if (orientedOriginal !== rawDecoded) rawDecoded.recycle()

        val originalPath: String? = if (preserveOriginal) {
            val file = File(originalsDir, "${id}_orig.jpg")
            FileOutputStream(file).use { out ->
                orientedOriginal.compress(Bitmap.CompressFormat.JPEG, 96, out)
            }
            file.absolutePath
        } else null

        val (parsedIso, parsedShutter, parsedFocal) = parseExifTelemetry(
            jpegBytes, liveIso, liveShutterNs, focalLengthMm
        )

        val effectiveParams = resolveModeParams(orientedOriginal, gradeParams, cameraMode, hdrEnabled)
        val gradedBitmap = if (effectiveParams.profileType == ColorProfileType.ORIGINAL) {
            orientedOriginal
        } else {
            BitmapProcessingHelper.processBitmap(orientedOriginal, effectiveParams, engine)
        }

        val targetQuality = jpegQualityOverride ?: exportQuality.jpegQuality
        val uri = saveBitmapToMediaStore(gradedBitmap, displayName, targetQuality)
        val w = gradedBitmap.width
        val h = gradedBitmap.height
        if (gradedBitmap !== orientedOriginal) gradedBitmap.recycle()
        orientedOriginal.recycle()

        val item = CapturedPhotoItem(
            id = id,
            mediaStoreUri = uri.toString(),
            originalBackupPath = originalPath,
            displayName = displayName,
            timestampMs = timestamp,
            width = w,
            height = h,
            profileId = effectiveParams.profileId,
            profileName = effectiveParams.name,
            profileIntensity = effectiveParams.intensity,
            modeUsed = cameraMode.label,
            iso = parsedIso,
            shutterSpeedNs = parsedShutter,
            focalLengthMm = parsedFocal,
            isVideo = false,
            editRecipeJson = ProfileSerialization.toJson(effectiveParams),
            superResMethod = if (cameraMode == CameraMode.PRO) "Single-Frame Pro" else "Single-Frame",
            zoomUsed = zoomUsed,
            isDigitalZoom = isDigitalZoom
        )
        dao.upsertMedia(item.toEntity())
        item
    }

    /**
     * Bounded, same-resolution (1x) multi-frame Night-mode burst merge for noise reduction.
     * Never upscales beyond captured sensor resolution and never uses ONNX/AI models.
     */
    suspend fun processAndSaveNightBurst(
        frames: List<CapturedFramePayload>,
        mirrorHorizontally: Boolean,
        gradeParams: ColorGradeParams,
        hdrEnabled: Boolean,
        exportQuality: ExportQuality,
        preserveOriginal: Boolean,
        liveIso: Int?,
        liveShutterNs: Long?,
        focalLengthMm: Float?,
        zoomUsed: Float,
        isDigitalZoom: Boolean,
        jpegQualityOverride: Int? = null
    ): CapturedPhotoItem = withContext(Dispatchers.Default) {
        require(frames.isNotEmpty()) { "Night burst frames cannot be empty" }
        coroutineContext.ensureActive()

        val id = UUID.randomUUID().toString()
        val timestamp = System.currentTimeMillis()
        val dateStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date(timestamp))
        val displayName = "LUMORA_NIGHT_${dateStamp}.jpg"

        val originalPath: String? = if (preserveOriginal) {
            val origFull = BitmapProcessingHelper.decodeSampledBitmap(frames[0].jpegBytes, 4096)
            val oriented = origFull?.let { applyOrientationAndMirror(it, frames[0].rotationDegrees, mirrorHorizontally) }
            val file = File(originalsDir, "${id}_orig.jpg")
            if (oriented != null) {
                try {
                    FileOutputStream(file).use { out ->
                        oriented.compress(Bitmap.CompressFormat.JPEG, 96, out)
                    }
                } finally {
                    if (origFull !== oriented && !origFull.isRecycled) origFull.recycle()
                    if (!oriented.isRecycled) oriented.recycle()
                }
                file.absolutePath
            } else null
        } else null

        val merged = nightBurstEngine.mergeBurstFromJpegPayloads(
            payloads = frames,
            mirrorHorizontally = mirrorHorizontally,
            requestedScale = 1,
            isMoonMode = false
        )

        val nightBitmap = merged.bitmap
        val effectiveParams = resolveModeParams(nightBitmap, gradeParams, CameraMode.NIGHT, hdrEnabled)
        val finalBitmap = if (effectiveParams.profileType == ColorProfileType.ORIGINAL) {
            nightBitmap
        } else {
            BitmapProcessingHelper.processBitmap(nightBitmap, effectiveParams, engine)
        }

        val targetQuality = jpegQualityOverride ?: exportQuality.jpegQuality
        val uri = saveBitmapToMediaStore(finalBitmap, displayName, targetQuality)
        val outW = finalBitmap.width
        val outH = finalBitmap.height
        if (finalBitmap !== nightBitmap && !finalBitmap.isRecycled) finalBitmap.recycle()
        if (!nightBitmap.isRecycled) nightBitmap.recycle()

        val (parsedIso, parsedShutter, parsedFocal) = parseExifTelemetry(
            frames[0].jpegBytes, liveIso, liveShutterNs, focalLengthMm
        )

        val item = CapturedPhotoItem(
            id = id,
            mediaStoreUri = uri.toString(),
            originalBackupPath = originalPath,
            displayName = displayName,
            timestampMs = timestamp,
            width = outW,
            height = outH,
            profileId = effectiveParams.profileId,
            profileName = effectiveParams.name,
            profileIntensity = effectiveParams.intensity,
            modeUsed = CameraMode.NIGHT.label,
            iso = parsedIso,
            shutterSpeedNs = parsedShutter,
            focalLengthMm = parsedFocal,
            isVideo = false,
            editRecipeJson = ProfileSerialization.toJson(effectiveParams),
            superResMethod = "Night 1× (${merged.framesMerged}f)",
            zoomUsed = zoomUsed,
            isDigitalZoom = isDigitalZoom
        )
        dao.upsertMedia(item.toEntity())
        item
    }

    /**
     * Portrait Studio capture pipeline:
     * - ALWAYS preserves the unmodified original JPEG locally so lighting/depth/aperture remain re-editable.
     * - Uses bundled offline ML Kit Selfie Segmentation (SINGLE_IMAGE_MODE) when OEM bokeh wasn't applied.
     * - Applies selected Portrait Lighting preset, depth blur, rim light, exposure balance, and optional crop.
     */
    suspend fun processAndSavePortraitPhoto(
        jpegBytes: ByteArray,
        rotationDegrees: Int,
        mirrorHorizontally: Boolean,
        portraitParams: PortraitEditParams,
        usedOemBokeh: Boolean,
        exportQuality: ExportQuality,
        thermalBalanced: Boolean,
        liveIso: Int?,
        liveShutterNs: Long?,
        focalLengthMm: Float?,
        zoomUsed: Float = 1f,
        isDigitalZoom: Boolean = false
    ): CapturedPhotoItem = withContext(Dispatchers.Default) {
        val id = UUID.randomUUID().toString()
        val timestamp = System.currentTimeMillis()
        val dateStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date(timestamp))
        val displayName = "LUMORA_PORTRAIT_${dateStamp}.jpg"

        val maxSide = computeThermalCap(thermalBalanced, defaultMax = 4096)
        val rawDecoded = BitmapProcessingHelper.decodeSampledBitmap(jpegBytes, maxSide)
            ?: throw IllegalStateException("Unable to decode portrait JPEG image")

        val orientedOriginal = applyOrientationAndMirror(rawDecoded, rotationDegrees, mirrorHorizontally)
        if (orientedOriginal !== rawDecoded) rawDecoded.recycle()

        // Always store unmodified original so user can re-edit lighting/aperture/crop in Portrait Studio
        val origFile = File(originalsDir, "${id}_orig.jpg")
        FileOutputStream(origFile).use { out ->
            orientedOriginal.compress(Bitmap.CompressFormat.JPEG, 96, out)
        }

        val (parsedIso, parsedShutter, parsedFocal) = parseExifTelemetry(
            jpegBytes, liveIso, liveShutterNs, focalLengthMm
        )

        val mask = if (!usedOemBokeh) {
            portraitSegmentationEngine.segmentStillImage(orientedOriginal)
        } else {
            null
        }

        // If OEM bokeh already blurred the hardware capture, avoid double-blurring the background
        val effectiveParams = if (usedOemBokeh) {
            portraitParams.copy(blurIntensity = 0f)
        } else {
            portraitParams
        }

        val rendered = PortraitLightingEngine.renderPortrait(
            source = orientedOriginal,
            mask = mask,
            params = effectiveParams,
            applyCrop = true
        )

        val uri = saveBitmapToMediaStore(rendered, displayName, exportQuality.jpegQuality.coerceAtLeast(95))
        val outW = rendered.width
        val outH = rendered.height
        if (rendered !== orientedOriginal && !rendered.isRecycled) rendered.recycle()
        if (!orientedOriginal.isRecycled) orientedOriginal.recycle()

        val methodLabel = when {
            usedOemBokeh -> "OEM Bokeh Extension"
            mask != null -> "ML Kit Selfie Segmentation"
            else -> "Portrait Lighting"
        }

        val item = CapturedPhotoItem(
            id = id,
            mediaStoreUri = uri.toString(),
            originalBackupPath = origFile.absolutePath,
            displayName = displayName,
            timestampMs = timestamp,
            width = outW,
            height = outH,
            profileId = portraitParams.preset.id,
            profileName = portraitParams.preset.displayName,
            profileIntensity = portraitParams.effectIntensity,
            modeUsed = CameraMode.PORTRAIT.label,
            iso = parsedIso,
            shutterSpeedNs = parsedShutter,
            focalLengthMm = parsedFocal,
            isVideo = false,
            editRecipeJson = portraitParams.toJson(),
            superResMethod = methodLabel,
            zoomUsed = zoomUsed,
            isDigitalZoom = isDigitalZoom
        )
        dao.upsertMedia(item.toEntity())
        item
    }

    /**
     * Non-destructively exports an edited portrait from its preserved original JPEG + cached mask,
     * persisting the full [PortraitEditParams] JSON so future re-edits remain accurate.
     */
    suspend fun exportEditedPortrait(
        sourceItem: CapturedPhotoItem,
        originalBitmap: Bitmap,
        mask: io.github.mananmodi1487.lumora.processing.SubjectMask?,
        params: PortraitEditParams,
        exportQuality: ExportQuality
    ): CapturedPhotoItem = withContext(Dispatchers.Default) {
        val rendered = PortraitLightingEngine.renderPortrait(
            source = originalBitmap,
            mask = mask,
            params = params,
            applyCrop = true
        )
        val timestamp = System.currentTimeMillis()
        val dateStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date(timestamp))
        val displayName = "LUMORA_PORTRAIT_EDIT_${dateStamp}.jpg"
        val outUri = saveBitmapToMediaStore(rendered, displayName, exportQuality.jpegQuality.coerceAtLeast(95))
        val outW = rendered.width
        val outH = rendered.height
        if (rendered !== originalBitmap && !rendered.isRecycled) rendered.recycle()

        val newItem = sourceItem.copy(
            id = UUID.randomUUID().toString(),
            mediaStoreUri = outUri.toString(),
            originalBackupPath = sourceItem.originalBackupPath,
            displayName = displayName,
            timestampMs = timestamp,
            width = outW,
            height = outH,
            profileId = params.preset.id,
            profileName = params.preset.displayName,
            profileIntensity = params.effectIntensity,
            modeUsed = CameraMode.PORTRAIT.label,
            editRecipeJson = params.toJson(),
            superResMethod = if (mask != null) "Portrait Studio (Offline)" else "Portrait Lighting"
        )
        dao.upsertMedia(newItem.toEntity())
        newItem
    }

    suspend fun saveRecordedVideoEntry(
        videoUri: Uri,
        durationMs: Long,
        qualityLabel: String
    ): CapturedPhotoItem = withContext(Dispatchers.IO) {
        val id = UUID.randomUUID().toString()
        val timestamp = System.currentTimeMillis()
        val dateStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date(timestamp))
        val item = CapturedPhotoItem(
            id = id,
            mediaStoreUri = videoUri.toString(),
            originalBackupPath = null,
            displayName = "LUMORA_VID_${dateStamp}.mp4",
            timestampMs = timestamp,
            width = 0,
            height = 0,
            profileId = "video_natural",
            profileName = "Video $qualityLabel",
            profileIntensity = 1f,
            modeUsed = CameraMode.VIDEO.label,
            isVideo = true,
            durationMs = durationMs
        )
        dao.upsertMedia(item.toEntity())
        item
    }

    suspend fun exportEditedCopy(
        sourceUri: Uri,
        originalBackupPath: String?,
        params: ColorGradeParams,
        exportQuality: ExportQuality
    ): CapturedPhotoItem = withContext(Dispatchers.Default) {
        val sourceBitmap = loadFullBitmap(originalBackupPath, sourceUri, 8192)
            ?: throw IllegalStateException("Could not load photo for export")

        val graded = BitmapProcessingHelper.processBitmap(sourceBitmap, params, engine)
        val timestamp = System.currentTimeMillis()
        val dateStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date(timestamp))
        val displayName = "LUMORA_EDIT_${dateStamp}.jpg"
        val outUri = saveBitmapToMediaStore(graded, displayName, exportQuality.jpegQuality)

        val w = graded.width
        val h = graded.height
        if (graded !== sourceBitmap) graded.recycle()
        sourceBitmap.recycle()

        val newItem = CapturedPhotoItem(
            id = UUID.randomUUID().toString(),
            mediaStoreUri = outUri.toString(),
            originalBackupPath = originalBackupPath,
            displayName = displayName,
            timestampMs = timestamp,
            width = w,
            height = h,
            profileId = params.profileId,
            profileName = params.name,
            profileIntensity = params.intensity,
            modeUsed = "EDITED",
            isVideo = false,
            editRecipeJson = ProfileSerialization.toJson(params)
        )
        dao.upsertMedia(newItem.toEntity())
        newItem
    }

    suspend fun importExternalPhoto(uri: Uri): CapturedPhotoItem = withContext(Dispatchers.IO) {
        val id = UUID.randomUUID().toString()
        val timestamp = System.currentTimeMillis()
        val bmp = loadFullBitmap(null, uri, 8192)
        val backupFile = File(originalsDir, "${id}_orig.jpg")
        var w = 0
        var h = 0
        if (bmp != null) {
            w = bmp.width
            h = bmp.height
            FileOutputStream(backupFile).use { out ->
                bmp.compress(Bitmap.CompressFormat.JPEG, 96, out)
            }
            bmp.recycle()
        }
        val item = CapturedPhotoItem(
            id = id,
            mediaStoreUri = uri.toString(),
            originalBackupPath = if (backupFile.exists()) backupFile.absolutePath else null,
            displayName = "Imported_${SimpleDateFormat("HHmmss", Locale.US).format(Date(timestamp))}.jpg",
            timestampMs = timestamp,
            width = w,
            height = h,
            profileId = "preset_original",
            profileName = "Imported",
            profileIntensity = 1f,
            modeUsed = "IMPORT"
        )
        dao.upsertMedia(item.toEntity())
        item
    }

    suspend fun loadPreviewBitmap(
        originalBackupPath: String?,
        mediaStoreUri: Uri,
        maxDimension: Int = 1440
    ): Bitmap? = withContext(Dispatchers.IO) {
        loadFullBitmap(originalBackupPath, mediaStoreUri, maxDimension)
    }

    suspend fun deletePhotoItem(item: CapturedPhotoItem) = withContext(Dispatchers.IO) {
        runCatching {
            val uri = Uri.parse(item.mediaStoreUri)
            context.contentResolver.delete(uri, null, null)
        }
        item.originalBackupPath?.let { path ->
            runCatching { File(path).delete() }
        }
        dao.deleteMediaById(item.id)
    }

    private fun parseExifTelemetry(
        jpegBytes: ByteArray,
        liveIso: Int?,
        liveShutterNs: Long?,
        focalLengthMm: Float?
    ): Triple<Int?, Long?, Float?> {
        var parsedIso = liveIso
        var parsedShutter = liveShutterNs
        var parsedFocal = focalLengthMm
        runCatching {
            val exif = ExifInterface(ByteArrayInputStream(jpegBytes))
            if (parsedIso == null) {
                @Suppress("DEPRECATION")
                parsedIso = exif.getAttributeInt(ExifInterface.TAG_ISO_SPEED_RATINGS, -1)
                    .takeIf { it > 0 }
            }
            if (parsedShutter == null) {
                val expSec = exif.getAttributeDouble(ExifInterface.TAG_EXPOSURE_TIME, -1.0)
                if (expSec > 0.0) parsedShutter = (expSec * 1_000_000_000.0).toLong()
            }
            if (parsedFocal == null) {
                val f = exif.getAttributeDouble(ExifInterface.TAG_FOCAL_LENGTH, -1.0)
                if (f > 0.0) parsedFocal = f.toFloat()
            }
        }
        return Triple(parsedIso, parsedShutter, parsedFocal)
    }

    private fun resolveModeParams(
        orientedOriginal: Bitmap,
        baseParams: ColorGradeParams,
        cameraMode: CameraMode,
        hdrEnabled: Boolean
    ): ColorGradeParams {
        if (baseParams.profileType != ColorProfileType.ADAPTIVE_NATURAL &&
            cameraMode != CameraMode.NIGHT &&
            cameraMode != CameraMode.PORTRAIT
        ) {
            return baseParams
        }

        val sampleW = 200
        val sampleH = (200f * orientedOriginal.height / orientedOriginal.width.coerceAtLeast(1))
            .toInt().coerceIn(64, 280)
        val thumb = Bitmap.createScaledBitmap(orientedOriginal, sampleW, sampleH, true)
        val thumbPixels = IntArray(sampleW * sampleH)
        thumb.getPixels(thumbPixels, 0, sampleW, 0, 0, sampleW, sampleH)
        thumb.recycle()

        val stats = engine.analyzeImageStats(thumbPixels, sampleW, sampleH)
        return if (baseParams.profileType == ColorProfileType.ADAPTIVE_NATURAL) {
            engine.computeAdaptiveNaturalParams(
                stats = stats,
                intensity = baseParams.intensity,
                isNightMode = cameraMode == CameraMode.NIGHT,
                isPortraitMode = cameraMode == CameraMode.PORTRAIT,
                isHdrScene = hdrEnabled
            )
        } else {
            baseParams.copy(
                noiseReduction = if (cameraMode == CameraMode.NIGHT) maxOf(baseParams.noiseReduction, 0.32f)
                else baseParams.noiseReduction
            )
        }
    }

    private suspend fun saveBitmapToMediaStore(
        bitmap: Bitmap,
        displayName: String,
        jpegQuality: Int
    ): Uri = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Lumora")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: throw IllegalStateException("MediaStore insert returned null")

        try {
            resolver.openOutputStream(uri)?.use { stream ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, jpegQuality.coerceIn(75, 100), stream)
            } ?: throw IllegalStateException("Failed to open MediaStore output stream")

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
        } catch (t: Throwable) {
            runCatching { resolver.delete(uri, null, null) }
            throw t
        }
        uri
    }

    private fun loadFullBitmap(
        originalBackupPath: String?,
        mediaStoreUri: Uri,
        maxDimension: Int
    ): Bitmap? {
        val bytes = when {
            !originalBackupPath.isNullOrBlank() && File(originalBackupPath).exists() ->
                File(originalBackupPath).readBytes()
            else -> context.contentResolver.openInputStream(mediaStoreUri)?.use { it.readBytes() }
        } ?: return null

        val decoded = BitmapProcessingHelper.decodeSampledBitmap(bytes, maxDimension) ?: return null
        val orientation = runCatching {
            ExifInterface(ByteArrayInputStream(bytes))
                .getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val rotation = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90
            ExifInterface.ORIENTATION_ROTATE_180 -> 180
            ExifInterface.ORIENTATION_ROTATE_270 -> 270
            else -> 0
        }
        return if (rotation != 0) {
            val rotated = applyOrientationAndMirror(decoded, rotation, false)
            if (rotated !== decoded) decoded.recycle()
            rotated
        } else {
            decoded
        }
    }

    private fun applyOrientationAndMirror(
        bitmap: Bitmap,
        rotationDegrees: Int,
        mirrorHorizontally: Boolean
    ): Bitmap {
        if (rotationDegrees == 0 && !mirrorHorizontally) return bitmap
        val matrix = Matrix()
        if (rotationDegrees != 0) matrix.postRotate(rotationDegrees.toFloat())
        if (mirrorHorizontally) matrix.postScale(-1f, 1f, bitmap.width / 2f, bitmap.height / 2f)
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private fun computeThermalCap(thermalBalanced: Boolean, defaultMax: Int = 8192): Int {
        if (!thermalBalanced || Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return defaultMax
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        return when (pm?.currentThermalStatus) {
            PowerManager.THERMAL_STATUS_SEVERE,
            PowerManager.THERMAL_STATUS_CRITICAL,
            PowerManager.THERMAL_STATUS_EMERGENCY -> 2400
            PowerManager.THERMAL_STATUS_MODERATE -> 3600
            else -> defaultMax
        }
    }
}

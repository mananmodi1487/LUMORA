package com.example.data

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.provider.MediaStore
import com.example.camera.CapturedFramePayload
import com.example.domain.model.CameraMode
import com.example.domain.model.CapturedPhotoItem
import com.example.domain.model.ColorGradeParams
import com.example.domain.model.ColorProfileType
import com.example.domain.model.DeviceRamTier
import com.example.domain.model.ExportQuality
import com.example.processing.BitmapProcessingHelper
import com.example.processing.LumoraProcessingEngine
import com.example.processing.MultiFrameSuperResEngine
import com.example.processing.OnnxSuperResInference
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
    private val multiFrameEngine: MultiFrameSuperResEngine = MultiFrameSuperResEngine(),
    private val onnxInference: OnnxSuperResInference? = null
) {
    private val originalsDir: File by lazy {
        File(context.filesDir, "originals").apply { mkdirs() }
    }

    fun observeGallery(): Flow<List<CapturedPhotoItem>> =
        dao.observeAllMedia().map { list -> list.map { it.toDomain() } }

    suspend fun getPhotoItem(id: String): CapturedPhotoItem? =
        dao.getMediaById(id)?.toDomain()

    /**
     * Single-frame maximum-resolution capture & deterministic Lumora color grading.
     * Preserves the full-resolution untouched original image locally before grading.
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
        isDigitalZoom: Boolean = false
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
                orientedOriginal.compress(Bitmap.CompressFormat.JPEG, 100, out)
            }
            file.absolutePath
        } else null

        val (parsedIso, parsedShutter, parsedFocal) = parseExifTelemetry(jpegBytes, liveIso, liveShutterNs, focalLengthMm)

        val effectiveParams = resolveModeParams(orientedOriginal, gradeParams, cameraMode, hdrEnabled)
        val gradedBitmap = if (effectiveParams.profileType == ColorProfileType.ORIGINAL) {
            orientedOriginal
        } else {
            BitmapProcessingHelper.processBitmap(orientedOriginal, effectiveParams, engine)
        }

        val uri = saveBitmapToMediaStore(gradedBitmap, displayName, exportQuality.jpegQuality)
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
            superResMethod = "Single-Frame Full-Res",
            zoomUsed = zoomUsed,
            isDigitalZoom = isDigitalZoom
        )
        dao.upsertMedia(item.toEntity())
        item
    }

    /**
     * Multi-frame burst Super-Resolution & Moon Mode pipeline:
     * 1. Preserves anchor original frame untouched locally.
     * 2. Aligns burst frames with sub-pixel registration & merges via 2x (or RAM-gated 4x) drizzle.
     * 3. Optionally runs ONNX Runtime neural super-resolution ONLY if a verified local `.onnx` model is installed.
     * 4. Applies selected Lumora Color Engine grade separately so color & detail stay independent.
     */
    suspend fun processAndSaveBurstSuperRes(
        frames: List<CapturedFramePayload>,
        mirrorHorizontally: Boolean,
        gradeParams: ColorGradeParams,
        cameraMode: CameraMode,
        hdrEnabled: Boolean,
        requestedScale: Int,
        useOnnxIfAvailable: Boolean,
        ramTier: DeviceRamTier,
        exportQuality: ExportQuality,
        preserveOriginal: Boolean,
        thermalBalanced: Boolean,
        liveIso: Int?,
        liveShutterNs: Long?,
        focalLengthMm: Float?,
        zoomUsed: Float,
        isDigitalZoom: Boolean
    ): CapturedPhotoItem = withContext(Dispatchers.Default) {
        require(frames.isNotEmpty()) { "Burst frames cannot be empty" }
        coroutineContext.ensureActive()

        val id = UUID.randomUUID().toString()
        val timestamp = System.currentTimeMillis()
        val dateStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date(timestamp))
        val prefix = if (cameraMode == CameraMode.MOON) "LUMORA_MOON" else "LUMORA_SR"
        val displayName = "${prefix}_${dateStamp}.jpg"

        // Cap decoded burst frame dimension based on RAM tier to prevent OOM
        val burstMaxDim = when (ramTier) {
            DeviceRamTier.LOW -> 1440
            DeviceRamTier.STANDARD -> 2048
            DeviceRamTier.HIGH -> if (thermalBalanced) 2560 else 3072
        }

        val decodedFrames = frames.mapNotNull { payload ->
            coroutineContext.ensureActive()
            val decoded = multiFrameEngine.decodeBurstFrame(payload.jpegBytes, payload.rotationDegrees, burstMaxDim)
            if (decoded != null && mirrorHorizontally) {
                val mirrored = applyOrientationAndMirror(decoded, 0, true)
                if (mirrored !== decoded) decoded.recycle()
                mirrored
            } else {
                decoded
            }
        }
        if (decodedFrames.isEmpty()) throw IllegalStateException("Failed to decode burst frames")

        // Preserve full-resolution original of frame 0 before any merging or grading
        val originalPath: String? = if (preserveOriginal) {
            val origFull = BitmapProcessingHelper.decodeSampledBitmap(frames[0].jpegBytes, 8192)
            val oriented = origFull?.let { applyOrientationAndMirror(it, frames[0].rotationDegrees, mirrorHorizontally) }
            val file = File(originalsDir, "${id}_orig.jpg")
            if (oriented != null) {
                FileOutputStream(file).use { out ->
                    oriented.compress(Bitmap.CompressFormat.JPEG, 100, out)
                }
                if (oriented !== origFull) origFull.recycle()
                oriented.recycle()
                file.absolutePath
            } else null
        } else null

        val merged = multiFrameEngine.mergeBurstSuperResolution(
            frames = decodedFrames,
            requestedScale = requestedScale,
            ramTier = ramTier,
            isMoonMode = cameraMode == CameraMode.MOON
        )
        decodedFrames.forEach { if (!it.isRecycled) it.recycle() }

        var superResBitmap = merged.bitmap
        var methodLabel = merged.methodLabel

        // Optional real ONNX Runtime inference if user installed a valid .onnx model & enabled AI SR
        if (useOnnxIfAvailable && ramTier.supportsNeuralSr && onnxInference?.isModelAvailable() == true) {
            val nnResult = onnxInference.runTiledSuperResolution(superResBitmap)
            nnResult.onSuccess { (nnBmp, nnScale) ->
                if (nnBmp !== superResBitmap) superResBitmap.recycle()
                superResBitmap = nnBmp
                methodLabel = "$methodLabel + ONNX ${nnScale}× AI"
            }
        }

        // Apply Lumora Color Engine grade separately from detail enhancement
        val effectiveParams = resolveModeParams(superResBitmap, gradeParams, cameraMode, hdrEnabled)
        val finalBitmap = if (effectiveParams.profileType == ColorProfileType.ORIGINAL) {
            superResBitmap
        } else {
            BitmapProcessingHelper.processBitmap(superResBitmap, effectiveParams, engine)
        }

        val uri = saveBitmapToMediaStore(finalBitmap, displayName, exportQuality.jpegQuality)
        val outW = finalBitmap.width
        val outH = finalBitmap.height
        if (finalBitmap !== superResBitmap) finalBitmap.recycle()
        if (!superResBitmap.isRecycled) superResBitmap.recycle()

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
            modeUsed = cameraMode.label,
            iso = parsedIso,
            shutterSpeedNs = parsedShutter,
            focalLengthMm = parsedFocal,
            isVideo = false,
            editRecipeJson = ProfileSerialization.toJson(effectiveParams),
            superResMethod = methodLabel,
            zoomUsed = zoomUsed,
            isDigitalZoom = isDigitalZoom
        )
        dao.upsertMedia(item.toEntity())
        item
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
                bmp.compress(Bitmap.CompressFormat.JPEG, 100, out)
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
            cameraMode != CameraMode.PORTRAIT &&
            cameraMode != CameraMode.MOON
        ) {
            return baseParams
        }

        val sampleW = 240
        val sampleH = (240f * orientedOriginal.height / orientedOriginal.width.coerceAtLeast(1))
            .toInt().coerceIn(64, 320)
        val thumb = Bitmap.createScaledBitmap(orientedOriginal, sampleW, sampleH, true)
        val thumbPixels = IntArray(sampleW * sampleH)
        thumb.getPixels(thumbPixels, 0, sampleW, 0, 0, sampleW, sampleH)
        thumb.recycle()

        val stats = engine.analyzeImageStats(thumbPixels, sampleW, sampleH)
        return when {
            cameraMode == CameraMode.MOON && baseParams.profileType == ColorProfileType.ADAPTIVE_NATURAL ->
                baseParams.copy(
                    contrast = 0.20f * baseParams.intensity,
                    highlights = -0.38f * baseParams.intensity,
                    shadows = 0f,
                    blacks = -0.06f * baseParams.intensity,
                    vibrance = 0.04f * baseParams.intensity,
                    sharpness = 0.28f * baseParams.intensity,
                    noiseReduction = 0.25f * baseParams.intensity
                )
            baseParams.profileType == ColorProfileType.ADAPTIVE_NATURAL ->
                engine.computeAdaptiveNaturalParams(
                    stats = stats,
                    intensity = baseParams.intensity,
                    isNightMode = cameraMode == CameraMode.NIGHT,
                    isPortraitMode = cameraMode == CameraMode.PORTRAIT,
                    isHdrScene = hdrEnabled
                )
            else -> baseParams.copy(
                noiseReduction = if (cameraMode == CameraMode.NIGHT) 0.45f else baseParams.noiseReduction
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

        resolver.openOutputStream(uri)?.use { stream ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, jpegQuality.coerceIn(70, 100), stream)
        } ?: throw IllegalStateException("Failed to open MediaStore output stream")

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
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

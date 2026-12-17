package io.github.mananmodi1487.lumora.processing

import ai.onnxruntime.OnnxJavaType
import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import ai.onnxruntime.TensorInfo
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.nio.FloatBuffer
import kotlin.coroutines.coroutineContext
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class OnnxModelValidation(
    val isInstalled: Boolean,
    val isCompatible: Boolean,
    val statusMessage: String,
    val modelName: String? = null,
    val inputShapeLabel: String? = null,
    val tensorDataType: String? = null,
    val colorFormat: String = "RGB NCHW float32 [0..1]",
    val normalizationVerified: Boolean = false,
    val outputShapeLabel: String? = null,
    val upscaleFactor: Int = 0,
    val supportedTileSize: Int = 128
)

data class OnnxSuperResResult(
    val bitmap: Bitmap,
    val scaleFactor: Int,
    val validation: OnnxModelValidation,
    val memoryTelemetry: MemoryTelemetry
)

/**
 * Genuine, optional, 100% offline neural Super-Resolution runner via ONNX Runtime (MIT License).
 *
 * Strict guarantees:
 * - Never bundles unlicensed weights and never fakes AI inference.
 * - Reports "AI model not installed" honestly when no compatible `.onnx` file is loaded.
 * - Validates input shape `[1/-1, 3, H, W]`, `FLOAT` tensor type, RGB `[0..1]` normalization,
 *   output shape, integer scale factor (2x-4x), and supported tile size before inference.
 * - Runs completely in bounded overlapping tiles using fixed reusable buffers and direct
 *   valid-interior crops into the output [Bitmap] (zero full-image accumulation arrays).
 */
class OnnxSuperResInference(
    private val context: Context,
    private val memoryBudgetManager: MemoryBudgetManager = MemoryBudgetManager(context)
) {

    private val modelsDir: File by lazy {
        File(context.filesDir, "sr_models").apply { mkdirs() }
    }

    private val metadataFile: File
        get() = File(modelsDir, "lumora_sr_model.meta.json")

    @Volatile
    private var cachedValidation: OnnxModelValidation? = null

    fun getInstalledModelFile(): File? =
        modelsDir.listFiles()?.firstOrNull {
            it.extension.equals("onnx", ignoreCase = true) && it.length() > 1024L
        }

    fun isModelAvailable(): Boolean = getInstalledModelFile() != null

    fun getInstalledModelName(): String? = getInstalledModelFile()?.name

    /**
     * Returns ONNX model status without initializing [OrtEnvironment] at startup.
     * Reads cached memory or metadata sidecar generated on model import/validation;
     * falls back to live ORT inspection only if an `.onnx` file exists with no matching sidecar.
     */
    fun getValidationStatus(): OnnxModelValidation {
        val file = getInstalledModelFile() ?: return OnnxModelValidation(
            isInstalled = false,
            isCompatible = false,
            statusMessage = "AI model not installed"
        )
        cachedValidation?.takeIf { it.modelName == file.name }?.let { return it }
        readSidecarValidation(file)?.let {
            cachedValidation = it
            return it
        }
        return validateModelFile(file).also {
            cachedValidation = it
            writeSidecarValidation(file, it)
        }
    }

    suspend fun importOnnxModel(uri: Uri): Result<OnnxModelValidation> = withContext(Dispatchers.IO) {
        runCatching {
            val tempFile = File(modelsDir, "candidate_import.onnx.tmp")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(tempFile).use { output ->
                    input.copyTo(output)
                }
            } ?: error("Unable to open selected ONNX model file")

            val validation = validateModelFile(tempFile)
            if (!validation.isCompatible) {
                tempFile.delete()
                error(validation.statusMessage)
            }

            val dest = File(modelsDir, "lumora_sr_model.onnx")
            if (dest.exists()) dest.delete()
            if (!tempFile.renameTo(dest)) {
                tempFile.copyTo(dest, overwrite = true)
                tempFile.delete()
            }
            val finalVal = validation.copy(modelName = dest.name)
            cachedValidation = finalVal
            writeSidecarValidation(dest, finalVal)
            finalVal
        }
    }

    fun removeInstalledModel() {
        cachedValidation = null
        if (metadataFile.exists()) metadataFile.delete()
        modelsDir.listFiles()?.forEach { it.delete() }
    }

    private fun readSidecarValidation(modelFile: File): OnnxModelValidation? {
        if (!metadataFile.exists()) return null
        return runCatching {
            val json = JSONObject(metadataFile.readText())
            if (json.optString("modelName") != modelFile.name) return@runCatching null
            if (json.optLong("fileLength", -1L) != modelFile.length()) return@runCatching null
            if (json.optLong("lastModified", -1L) != modelFile.lastModified()) return@runCatching null
            OnnxModelValidation(
                isInstalled = json.optBoolean("isInstalled", true),
                isCompatible = json.optBoolean("isCompatible", false),
                statusMessage = json.optString("statusMessage", "Verified ONNX model"),
                modelName = json.optString("modelName", modelFile.name),
                inputShapeLabel = json.optString("inputShapeLabel").takeIf { it.isNotEmpty() },
                tensorDataType = json.optString("tensorDataType").takeIf { it.isNotEmpty() },
                colorFormat = json.optString("colorFormat", "RGB NCHW float32 [0..1]"),
                normalizationVerified = json.optBoolean("normalizationVerified", false),
                outputShapeLabel = json.optString("outputShapeLabel").takeIf { it.isNotEmpty() },
                upscaleFactor = json.optInt("upscaleFactor", 0),
                supportedTileSize = json.optInt("supportedTileSize", 128)
            )
        }.getOrNull()
    }

    private fun writeSidecarValidation(modelFile: File, v: OnnxModelValidation) {
        runCatching {
            val json = JSONObject().apply {
                put("fileLength", modelFile.length())
                put("lastModified", modelFile.lastModified())
                put("isInstalled", v.isInstalled)
                put("isCompatible", v.isCompatible)
                put("statusMessage", v.statusMessage)
                put("modelName", v.modelName ?: modelFile.name)
                put("inputShapeLabel", v.inputShapeLabel ?: "")
                put("tensorDataType", v.tensorDataType ?: "")
                put("colorFormat", v.colorFormat)
                put("normalizationVerified", v.normalizationVerified)
                put("outputShapeLabel", v.outputShapeLabel ?: "")
                put("upscaleFactor", v.upscaleFactor)
                put("supportedTileSize", v.supportedTileSize)
            }
            metadataFile.writeText(json.toString())
        }
    }

    fun validateModelFile(modelFile: File): OnnxModelValidation {
        if (!modelFile.exists() || modelFile.length() <= 1024L) {
            return OnnxModelValidation(
                isInstalled = false,
                isCompatible = false,
                statusMessage = "AI model not installed"
            )
        }

        return runCatching {
            val env = OrtEnvironment.getEnvironment()
            OrtSession.SessionOptions().use { opts ->
                opts.setIntraOpNumThreads(2)
                env.createSession(modelFile.absolutePath, opts).use { session ->
                    val inputEntry = session.inputInfo.entries.firstOrNull()
                        ?: return OnnxModelValidation(
                            isInstalled = true,
                            isCompatible = false,
                            modelName = modelFile.name,
                            statusMessage = "Incompatible ONNX: missing model inputs"
                        )
                    val inputName = inputEntry.key
                    val tensorInfo = inputEntry.value.info as? TensorInfo
                        ?: return OnnxModelValidation(
                            isInstalled = true,
                            isCompatible = false,
                            modelName = modelFile.name,
                            statusMessage = "Incompatible ONNX: primary input is not a tensor"
                        )

                    val shape = tensorInfo.shape
                    val shapeLabel = shape.joinToString(prefix = "[", postfix = "]")
                    val typeLabel = tensorInfo.type.name

                    if (tensorInfo.type != OnnxJavaType.FLOAT) {
                        return OnnxModelValidation(
                            isInstalled = true,
                            isCompatible = false,
                            modelName = modelFile.name,
                            inputShapeLabel = shapeLabel,
                            tensorDataType = typeLabel,
                            statusMessage = "Incompatible tensor type $typeLabel (requires FLOAT32)"
                        )
                    }

                    if (shape.size != 4 || (shape[0] != 1L && shape[0] != -1L) || shape[1] != 3L) {
                        return OnnxModelValidation(
                            isInstalled = true,
                            isCompatible = false,
                            modelName = modelFile.name,
                            inputShapeLabel = shapeLabel,
                            tensorDataType = typeLabel,
                            statusMessage = "Incompatible input shape $shapeLabel (requires NCHW [1, 3, H, W] RGB)"
                        )
                    }

                    val fixedH = shape[2]
                    val fixedW = shape[3]
                    val tileSize = when {
                        fixedH > 0 && fixedW > 0 -> {
                            if (fixedH != fixedW || fixedH !in 32L..256L) {
                                return OnnxModelValidation(
                                    isInstalled = true,
                                    isCompatible = false,
                                    modelName = modelFile.name,
                                    inputShapeLabel = shapeLabel,
                                    tensorDataType = typeLabel,
                                    statusMessage = "Unsupported fixed tile size ${fixedW}×${fixedH} (must be 32..256 square)"
                                )
                            }
                            fixedH.toInt()
                        }
                        else -> 128
                    }

                    // Probe inference with normalized [0..1] RGB mid-gray patch to check output shape, scale, and range
                    val probeLen = 3 * tileSize * tileSize
                    val probeBuf = FloatBuffer.allocate(probeLen)
                    for (i in 0 until probeLen) probeBuf.put(i, 0.5f)
                    probeBuf.rewind()

                    val probeShape = longArrayOf(1L, 3L, tileSize.toLong(), tileSize.toLong())
                    var outShapeLabel = ""
                    var scaleFactor = 0
                    var normOk = false

                    OnnxTensor.createTensor(env, probeBuf, probeShape).use { tensor ->
                        session.run(mapOf(inputName to tensor)).use { res ->
                            val outTensor = res[0] as? OnnxTensor
                                ?: return OnnxModelValidation(
                                    isInstalled = true,
                                    isCompatible = false,
                                    modelName = modelFile.name,
                                    inputShapeLabel = shapeLabel,
                                    tensorDataType = typeLabel,
                                    statusMessage = "Incompatible output: non-tensor output"
                                )
                            val oInfo = outTensor.info
                            val oShape = oInfo.shape
                            outShapeLabel = oShape.joinToString(prefix = "[", postfix = "]")

                            if (oInfo.type != OnnxJavaType.FLOAT || oShape.size != 4 || oShape[1] != 3L) {
                                return OnnxModelValidation(
                                    isInstalled = true,
                                    isCompatible = false,
                                    modelName = modelFile.name,
                                    inputShapeLabel = shapeLabel,
                                    tensorDataType = typeLabel,
                                    outputShapeLabel = outShapeLabel,
                                    statusMessage = "Incompatible output tensor $outShapeLabel (requires FLOAT [1,3,H,W])"
                                )
                            }

                            val scaleH = oShape[2] / tileSize.toLong()
                            val scaleW = oShape[3] / tileSize.toLong()
                            if (scaleH != scaleW || scaleH !in 2L..4L ||
                                oShape[2] != tileSize * scaleH || oShape[3] != tileSize * scaleW
                            ) {
                                return OnnxModelValidation(
                                    isInstalled = true,
                                    isCompatible = false,
                                    modelName = modelFile.name,
                                    inputShapeLabel = shapeLabel,
                                    tensorDataType = typeLabel,
                                    outputShapeLabel = outShapeLabel,
                                    statusMessage = "Unsupported upscale factor from $shapeLabel -> $outShapeLabel (requires 2×..4×)"
                                )
                            }
                            scaleFactor = scaleH.toInt()

                            // Check normalization sanity: normalized [0..1] model shouldn't emit NaN or 0..255 unscaled values
                            val outBuf = outTensor.floatBuffer
                            var sampleCount = 0
                            var minVal = Float.MAX_VALUE
                            var maxVal = -Float.MAX_VALUE
                            var validNums = true
                            val limit = min(outBuf.remaining(), 2048)
                            for (i in 0 until limit) {
                                val v = outBuf.get(i)
                                if (v.isNaN() || v.isInfinite()) {
                                    validNums = false
                                    break
                                }
                                if (v < minVal) minVal = v
                                if (v > maxVal) maxVal = v
                                sampleCount++
                            }
                            normOk = validNums && sampleCount > 0 && minVal >= -1.0f && maxVal <= 2.0f
                        }
                    }

                    if (!normOk) {
                        return OnnxModelValidation(
                            isInstalled = true,
                            isCompatible = false,
                            modelName = modelFile.name,
                            inputShapeLabel = shapeLabel,
                            tensorDataType = typeLabel,
                            outputShapeLabel = outShapeLabel,
                            upscaleFactor = scaleFactor,
                            supportedTileSize = tileSize,
                            normalizationVerified = false,
                            statusMessage = "Incompatible normalization: expected [0..1] float RGB output"
                        )
                    }

                    OnnxModelValidation(
                        isInstalled = true,
                        isCompatible = true,
                        modelName = modelFile.name,
                        inputShapeLabel = shapeLabel,
                        tensorDataType = typeLabel,
                        outputShapeLabel = outShapeLabel,
                        upscaleFactor = scaleFactor,
                        supportedTileSize = tileSize,
                        normalizationVerified = true,
                        statusMessage = "Verified ${scaleFactor}× RGB ONNX SR (${tileSize}px tiles)"
                    )
                }
            }
        }.getOrElse { err ->
            OnnxModelValidation(
                isInstalled = true,
                isCompatible = false,
                modelName = modelFile.name,
                statusMessage = "Model validation failed: ${err.localizedMessage ?: "Invalid ONNX"}"
            )
        }
    }

    /**
     * Runs genuine bounded-tile ONNX neural super-resolution using ONLY reusable tile buffers
     * and interior crop placement directly into a single output [Bitmap].
     * Zero full-image accumulation arrays are allocated.
     */
    suspend fun runTiledSuperResolution(
        source: Bitmap,
        overlap: Int = 8
    ): Result<OnnxSuperResResult> = withContext(Dispatchers.Default) {
        runCatching {
            val startMs = System.currentTimeMillis()
            val modelFile = getInstalledModelFile()
                ?: error("AI model not installed")
            val validation = getValidationStatus()
            if (!validation.isCompatible) {
                error(validation.statusMessage)
            }

            val snap = memoryBudgetManager.snapshot()
            val availBefore = snap.availMemBytes
            val scale = validation.upscaleFactor
            val tileSize = if (snap.ramTier.name == "LOW" && validation.inputShapeLabel?.contains("-1") == true) {
                min(64, validation.supportedTileSize)
            } else {
                validation.supportedTileSize
            }
            val safeOverlap = overlap.coerceIn(0, (tileSize / 4).coerceAtLeast(1))
            val validStep = (tileSize - safeOverlap * 2).coerceAtLeast(16)

            val srcW = source.width
            val srcH = source.height
            val outW = srcW * scale
            val outH = srcH * scale

            val plan = memoryBudgetManager.planSuperRes(srcW, srcH, scale, snap)
            if (!plan.isSuperResAllowed) {
                error(plan.fallbackReason ?: "Insufficient memory for ${scale}× ONNX super-resolution")
            }

            val env = OrtEnvironment.getEnvironment()
            val opts = OrtSession.SessionOptions().apply { setIntraOpNumThreads(2) }
            val outBmp = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)

            // Reusable single-tile working buffers (~1.5 MB peak total)
            val srcTilePixels = IntArray(tileSize * tileSize)
            val tensorBuf = FloatBuffer.allocate(3 * tileSize * tileSize)
            val outTilePixels = IntArray((tileSize * scale) * (tileSize * scale))
            val peakWorkingBytes = (srcTilePixels.size * 4L) + (3L * tileSize * tileSize * 4L) + (outTilePixels.size * 4L)

            try {
                opts.use { sessionOpts ->
                    env.createSession(modelFile.absolutePath, sessionOpts).use { session ->
                        val inputName = session.inputNames.first()
                        val tensorShape = longArrayOf(1L, 3L, tileSize.toLong(), tileSize.toLong())

                        var yValid = 0
                        while (yValid < srcH) {
                            val tileValidH = min(validStep, srcH - yValid)
                            val srcY0 = (yValid - safeOverlap).coerceIn(0, max(0, srcH - tileSize))
                            val readH = min(tileSize, srcH - srcY0)

                            var xValid = 0
                            while (xValid < srcW) {
                                coroutineContext.ensureActive()
                                val tileValidW = min(validStep, srcW - xValid)
                                val srcX0 = (xValid - safeOverlap).coerceIn(0, max(0, srcW - tileSize))
                                val readW = min(tileSize, srcW - srcX0)

                                source.getPixels(srcTilePixels, 0, readW, srcX0, srcY0, readW, readH)

                                // Fill [1, 3, tileSize, tileSize] with edge replication if source < tileSize
                                val planeSize = tileSize * tileSize
                                for (ty in 0 until tileSize) {
                                    val sy = ty.coerceAtMost(readH - 1)
                                    val sRow = sy * readW
                                    val dRow = ty * tileSize
                                    for (tx in 0 until tileSize) {
                                        val sx = tx.coerceAtMost(readW - 1)
                                        val px = srcTilePixels[sRow + sx]
                                        val off = dRow + tx
                                        tensorBuf.put(off, ((px ushr 16) and 0xFF) / 255f)
                                        tensorBuf.put(planeSize + off, ((px ushr 8) and 0xFF) / 255f)
                                        tensorBuf.put(2 * planeSize + off, (px and 0xFF) / 255f)
                                    }
                                }
                                tensorBuf.rewind()

                                OnnxTensor.createTensor(env, tensorBuf, tensorShape).use { inputTensor ->
                                    session.run(mapOf(inputName to inputTensor)).use { result ->
                                        val outTensor = result[0] as OnnxTensor
                                        val oShape = outTensor.info.shape
                                        val outTileW = oShape[3].toInt()
                                        val outTileH = oShape[2].toInt()
                                        val outPlane = outTileW * outTileH
                                        val outBuf = outTensor.floatBuffer

                                        val cropOffX = (xValid - srcX0) * scale
                                        val cropOffY = (yValid - srcY0) * scale
                                        val cropW = tileValidW * scale
                                        val cropH = tileValidH * scale

                                        for (cy in 0 until cropH) {
                                            val oty = (cropOffY + cy).coerceIn(0, outTileH - 1)
                                            val tileRow = oty * outTileW
                                            val dstRow = cy * cropW
                                            for (cx in 0 until cropW) {
                                                val otx = (cropOffX + cx).coerceIn(0, outTileW - 1)
                                                val tIdx = tileRow + otx
                                                val r = (outBuf.get(tIdx).coerceIn(0f, 1f) * 255f).roundToInt()
                                                val g = (outBuf.get(outPlane + tIdx).coerceIn(0f, 1f) * 255f).roundToInt()
                                                val b = (outBuf.get(2 * outPlane + tIdx).coerceIn(0f, 1f) * 255f).roundToInt()
                                                outTilePixels[dstRow + cx] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
                                            }
                                        }

                                        outBmp.setPixels(
                                            outTilePixels,
                                            0,
                                            cropW,
                                            xValid * scale,
                                            yValid * scale,
                                            cropW,
                                            cropH
                                        )
                                    }
                                }

                                xValid += validStep
                            }
                            yValid += validStep
                        }
                    }
                }
            } catch (t: Throwable) {
                if (!outBmp.isRecycled) outBmp.recycle()
                throw t
            }

            OnnxSuperResResult(
                bitmap = outBmp,
                scaleFactor = scale,
                validation = validation,
                memoryTelemetry = MemoryTelemetry(
                    peakWorkingBufferBytes = peakWorkingBytes,
                    outputBitmapBytes = outBmp.allocationByteCount.toLong(),
                    availMemBeforeBytes = availBefore,
                    availMemAfterBytes = memoryBudgetManager.availableMemBytes(),
                    tileSizeUsed = tileSize,
                    processingTimeMs = System.currentTimeMillis() - startMs
                )
            )
        }
    }
}

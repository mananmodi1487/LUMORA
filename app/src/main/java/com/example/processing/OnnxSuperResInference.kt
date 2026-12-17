package com.example.processing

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
import java.io.File
import java.io.FileOutputStream
import java.nio.FloatBuffer
import kotlin.coroutines.coroutineContext
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Genuine on-device neural Super-Resolution runner powered by ONNX Runtime (MIT License).
 *
 * Expects an optional user-imported local `.onnx` model with NCHW float32 input [1, 3, H, W]
 * in [0, 1] range and float32 output [1, 3, scale*H, scale*W].
 * Processes images in overlapping 128x128 tiles so low/mid-RAM phones never OOM.
 *
 * Never fakes AI inference: if no model is imported, [isModelAvailable] is false.
 */
class OnnxSuperResInference(private val context: Context) {

    private val modelsDir: File by lazy {
        File(context.filesDir, "sr_models").apply { mkdirs() }
    }

    fun getInstalledModelFile(): File? =
        modelsDir.listFiles()?.firstOrNull { it.extension.equals("onnx", ignoreCase = true) && it.length() > 1024L }

    fun isModelAvailable(): Boolean = getInstalledModelFile() != null

    fun getInstalledModelName(): String? = getInstalledModelFile()?.name

    suspend fun importOnnxModel(uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val dest = File(modelsDir, "lumora_sr_model.onnx")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(dest).use { output ->
                    input.copyTo(output)
                }
            } ?: error("Unable to open selected ONNX model file")

            // Validate session loads cleanly in ONNX Runtime before accepting
            val env = OrtEnvironment.getEnvironment()
            OrtSession.SessionOptions().use { opts ->
                opts.setIntraOpNumThreads(2)
                env.createSession(dest.absolutePath, opts).use { session ->
                    val inputMeta = session.inputInfo.values.firstOrNull()?.info as? TensorInfo
                    require(inputMeta != null) { "Model missing tensor input metadata" }
                }
            }
            dest.name
        }
    }

    fun removeInstalledModel() {
        modelsDir.listFiles()?.forEach { it.delete() }
    }

    suspend fun runTiledSuperResolution(
        source: Bitmap,
        tileSize: Int = 128,
        overlap: Int = 8
    ): Result<Pair<Bitmap, Int>> = withContext(Dispatchers.Default) {
        runCatching {
            val modelFile = getInstalledModelFile()
                ?: error("No local ONNX super-resolution model installed")

            val env = OrtEnvironment.getEnvironment()
            val opts = OrtSession.SessionOptions().apply {
                setIntraOpNumThreads(2)
            }

            opts.use { sessionOpts ->
                env.createSession(modelFile.absolutePath, sessionOpts).use { session ->
                    val inputName = session.inputNames.first()
                    val srcW = source.width
                    val srcH = source.height

                    // Probe scale factor from a 16x16 test patch
                    val probeScale = detectScaleFactor(env, session, inputName)
                    val outW = srcW * probeScale
                    val outH = srcH * probeScale

                    val srcPixels = IntArray(srcW * srcH)
                    source.getPixels(srcPixels, 0, srcW, 0, 0, srcW, srcH)

                    val outAccumR = FloatArray(outW * outH)
                    val outAccumG = FloatArray(outW * outH)
                    val outAccumB = FloatArray(outW * outH)
                    val outWeights = FloatArray(outW * outH)

                    val step = (tileSize - overlap * 2).coerceAtLeast(32)
                    var y = 0
                    while (y < srcH) {
                        val th = min(tileSize, srcH - y)
                        var x = 0
                        while (x < srcW) {
                            coroutineContext.ensureActive()
                            val tw = min(tileSize, srcW - x)

                            val tensorBuf = FloatBuffer.allocate(3 * tw * th)
                            val planeSize = tw * th
                            for (ty in 0 until th) {
                                val srcRow = (y + ty) * srcW
                                for (tx in 0 until tw) {
                                    val px = srcPixels[srcRow + x + tx]
                                    val offset = ty * tw + tx
                                    tensorBuf.put(offset, ((px ushr 16) and 0xFF) / 255f)
                                    tensorBuf.put(planeSize + offset, ((px ushr 8) and 0xFF) / 255f)
                                    tensorBuf.put(2 * planeSize + offset, (px and 0xFF) / 255f)
                                }
                            }
                            tensorBuf.rewind()

                            val shape = longArrayOf(1L, 3L, th.toLong(), tw.toLong())
                            OnnxTensor.createTensor(env, tensorBuf, shape).use { inputTensor ->
                                session.run(mapOf(inputName to inputTensor)).use { result ->
                                    val outTensor = result[0] as OnnxTensor
                                    val outShape = outTensor.info.shape
                                    val outTileH = outShape[2].toInt()
                                    val outTileW = outShape[3].toInt()
                                    val outPlane = outTileW * outTileH
                                    val outBuf = outTensor.floatBuffer

                                    val oxBase = x * probeScale
                                    val oyBase = y * probeScale

                                    for (oty in 0 until outTileH) {
                                        val oy = oyBase + oty
                                        if (oy >= outH) continue
                                        val wy = featherWeight(oty, outTileH, overlap * probeScale)
                                        val outRow = oy * outW
                                        for (otx in 0 until outTileW) {
                                            val ox = oxBase + otx
                                            if (ox >= outW) continue
                                            val wx = featherWeight(otx, outTileW, overlap * probeScale)
                                            val weight = wx * wy
                                            val tileIdx = oty * outTileW + otx
                                            val outIdx = outRow + ox

                                            outAccumR[outIdx] += outBuf.get(tileIdx).coerceIn(0f, 1f) * 255f * weight
                                            outAccumG[outIdx] += outBuf.get(outPlane + tileIdx).coerceIn(0f, 1f) * 255f * weight
                                            outAccumB[outIdx] += outBuf.get(2 * outPlane + tileIdx).coerceIn(0f, 1f) * 255f * weight
                                            outWeights[outIdx] += weight
                                        }
                                    }
                                }
                            }

                            if (x + tw >= srcW) break
                            x += step
                        }
                        if (y + th >= srcH) break
                        y += step
                    }

                    val finalPixels = IntArray(outW * outH)
                    for (i in finalPixels.indices) {
                        val w = outWeights[i].coerceAtLeast(0.0001f)
                        val r = (outAccumR[i] / w).roundToInt().coerceIn(0, 255)
                        val g = (outAccumG[i] / w).roundToInt().coerceIn(0, 255)
                        val b = (outAccumB[i] / w).roundToInt().coerceIn(0, 255)
                        finalPixels[i] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
                    }
                    val outBmp = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
                    outBmp.setPixels(finalPixels, 0, outW, 0, 0, outW, outH)
                    outBmp to probeScale
                }
            }
        }
    }

    private fun detectScaleFactor(env: OrtEnvironment, session: OrtSession, inputName: String): Int {
        val probe = FloatBuffer.allocate(3 * 16 * 16)
        val shape = longArrayOf(1L, 3L, 16L, 16L)
        OnnxTensor.createTensor(env, probe, shape).use { tensor ->
            session.run(mapOf(inputName to tensor)).use { result ->
                val outShape = (result[0] as OnnxTensor).info.shape
                return max(1, (outShape[2] / 16L).toInt())
            }
        }
    }

    private fun featherWeight(pos: Int, total: Int, border: Int): Float {
        if (border <= 0) return 1f
        val dEdge = min(pos + 1, total - pos)
        return (dEdge.toFloat() / border.toFloat()).coerceIn(0.1f, 1f)
    }
}

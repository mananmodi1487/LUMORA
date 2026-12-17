package io.github.mananmodi1487.lumora.processing

import android.app.ActivityManager
import android.content.Context
import io.github.mananmodi1487.lumora.domain.model.DeviceRamTier
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

data class MemoryBudgetSnapshot(
    val memoryClassMb: Int,
    val largeMemoryClassMb: Int,
    val availMemBytes: Long,
    val totalRamMb: Long,
    val isLowRamDevice: Boolean,
    val isSystemLowMemory: Boolean,
    val ramTier: DeviceRamTier
)

data class SuperResMemoryPlan(
    val safeScale: Int,
    val isSuperResAllowed: Boolean,
    val tileOutSize: Int,
    val maxBurstFrames: Int,
    val maxInputLongEdge: Int,
    val maxOutputMegapixels: Double,
    val estimatedOutputBytes: Long,
    val fallbackReason: String? = null
)

data class MemoryTelemetry(
    val peakWorkingBufferBytes: Long = 0L,
    val outputBitmapBytes: Long = 0L,
    val availMemBeforeBytes: Long = 0L,
    val availMemAfterBytes: Long = 0L,
    val tileSizeUsed: Int = 256,
    val processingTimeMs: Long = 0L
)

/**
 * Adaptive memory governor backed by [ActivityManager] memory-class, low-RAM flags,
 * and live available system memory (without relying on `android:largeHeap`).
 */
class MemoryBudgetManager(private val context: Context? = null) {

    fun snapshot(): MemoryBudgetSnapshot {
        val am = context?.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        if (am == null) {
            return MemoryBudgetSnapshot(
                memoryClassMb = 256,
                largeMemoryClassMb = 512,
                availMemBytes = 1024L * 1024L * 1024L,
                totalRamMb = 4096L,
                isLowRamDevice = false,
                isSystemLowMemory = false,
                ramTier = DeviceRamTier.STANDARD
            )
        }
        val memInfo = ActivityManager.MemoryInfo()
        am.getMemoryInfo(memInfo)
        val totalMb = (memInfo.totalMem / (1024L * 1024L)).coerceAtLeast(512L)
        val isLowRam = am.isLowRamDevice
        val tier = when {
            isLowRam || totalMb < 3072L || am.memoryClass < 192 -> DeviceRamTier.LOW
            totalMb < 5632L || am.memoryClass < 384 -> DeviceRamTier.STANDARD
            else -> DeviceRamTier.HIGH
        }
        return MemoryBudgetSnapshot(
            memoryClassMb = am.memoryClass,
            largeMemoryClassMb = am.largeMemoryClass,
            availMemBytes = memInfo.availMem,
            totalRamMb = totalMb,
            isLowRamDevice = isLowRam,
            isSystemLowMemory = memInfo.lowMemory,
            ramTier = tier
        )
    }

    fun availableMemBytes(): Long {
        val am = context?.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return 512L * 1024L * 1024L
        val info = ActivityManager.MemoryInfo()
        am.getMemoryInfo(info)
        return info.availMem
    }

    fun planSuperRes(
        baseWidth: Int,
        baseHeight: Int,
        requestedScale: Int,
        snapshot: MemoryBudgetSnapshot = snapshot()
    ): SuperResMemoryPlan {
        val basePixels = baseWidth.toLong() * baseHeight.toLong()
        val tileOut = when (snapshot.ramTier) {
            DeviceRamTier.LOW -> 128
            DeviceRamTier.STANDARD -> 256
            DeviceRamTier.HIGH -> 256
        }
        val maxFrames = when (snapshot.ramTier) {
            DeviceRamTier.LOW -> 4
            DeviceRamTier.STANDARD -> 8
            DeviceRamTier.HIGH -> 12
        }
        val maxEdge = when (snapshot.ramTier) {
            DeviceRamTier.LOW -> 1440
            DeviceRamTier.STANDARD -> 2048
            DeviceRamTier.HIGH -> 2880
        }
        val maxMp = when (snapshot.ramTier) {
            DeviceRamTier.LOW -> 12.0
            DeviceRamTier.STANDARD -> 24.0
            DeviceRamTier.HIGH -> 48.0
        }

        // Critical low-memory guard: refuse upscaling rather than crashing or faking SR
        if (snapshot.isSystemLowMemory || snapshot.availMemBytes < 96L * 1024L * 1024L) {
            return SuperResMemoryPlan(
                safeScale = 1,
                isSuperResAllowed = false,
                tileOutSize = tileOut,
                maxBurstFrames = maxFrames,
                maxInputLongEdge = maxEdge,
                maxOutputMegapixels = maxMp,
                estimatedOutputBytes = basePixels * 4L,
                fallbackReason = "System memory critically low (${snapshot.availMemBytes / (1024 * 1024)} MB free)"
            )
        }

        if (requestedScale <= 1) {
            return SuperResMemoryPlan(
                safeScale = 1,
                isSuperResAllowed = false,
                tileOutSize = tileOut,
                maxBurstFrames = maxFrames,
                maxInputLongEdge = maxEdge,
                maxOutputMegapixels = maxMp,
                estimatedOutputBytes = basePixels * 4L
            )
        }

        // Heap-safe pixel ceiling based on ActivityManager memoryClass & available RAM
        val heapBudgetBytes = min(
            snapshot.memoryClassMb.toLong() * 1024L * 1024L / 3L,
            snapshot.availMemBytes / 5L
        ).coerceAtLeast(16L * 1024L * 1024L)

        var chosenScale = if (requestedScale >= 4 && snapshot.ramTier.supports4xSuperRes && !snapshot.isLowRamDevice) {
            4
        } else {
            2
        }

        while (chosenScale > 1) {
            val outPixels = basePixels * chosenScale.toLong() * chosenScale.toLong()
            val outBytes = outPixels * 4L
            val outMp = outPixels / 1_000_000.0
            if (outBytes <= heapBudgetBytes && outMp <= maxMp) {
                return SuperResMemoryPlan(
                    safeScale = chosenScale,
                    isSuperResAllowed = true,
                    tileOutSize = tileOut,
                    maxBurstFrames = maxFrames,
                    maxInputLongEdge = maxEdge,
                    maxOutputMegapixels = maxMp,
                    estimatedOutputBytes = outBytes
                )
            }
            chosenScale = if (chosenScale == 4) 2 else 1
        }

        // If even 2x at full base dimensions exceeds memory budget, check if input is already huge
        return SuperResMemoryPlan(
            safeScale = 1,
            isSuperResAllowed = false,
            tileOutSize = tileOut,
            maxBurstFrames = maxFrames,
            maxInputLongEdge = maxEdge,
            maxOutputMegapixels = maxMp,
            estimatedOutputBytes = basePixels * 4L,
            fallbackReason = "Memory class (${snapshot.memoryClassMb} MB) insufficient for ${requestedScale}× upscaled output"
        )
    }

    /**
     * Computes scaled input dimensions so that an upscaled output stays within [plan.maxOutputMegapixels]
     * if bounded downscaling of huge inputs is safer, or returns original dimensions.
     */
    fun clampSourceDimensionForMemory(
        width: Int,
        height: Int,
        maxLongEdge: Int
    ): Pair<Int, Int> {
        val longEdge = max(width, height)
        if (longEdge <= maxLongEdge || longEdge <= 0) return width to height
        val ratio = maxLongEdge.toFloat() / longEdge.toFloat()
        return max(1, (width * ratio).toInt()) to max(1, (height * ratio).toInt())
    }
}

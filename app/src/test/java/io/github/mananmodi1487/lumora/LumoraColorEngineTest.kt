package io.github.mananmodi1487.lumora

import io.github.mananmodi1487.lumora.domain.model.ColorGradeParams
import io.github.mananmodi1487.lumora.domain.model.ColorProfileType
import io.github.mananmodi1487.lumora.processing.KotlinLumoraProcessingEngine
import io.github.mananmodi1487.lumora.processing.MultiFrameSuperResEngine
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LumoraColorEngineTest {

    private val engine = KotlinLumoraProcessingEngine()
    private val multiFrameEngine = MultiFrameSuperResEngine()

    @Test
    fun `analyzeImageStats detects dark shadow scene and bright highlight scene`() {
        val darkPixels = IntArray(100) { (0xFF shl 24) or (15 shl 16) or (18 shl 8) or 20 }
        val darkStats = engine.analyzeImageStats(darkPixels, 10, 10)
        assertTrue("Expected low mean luma", darkStats.meanLuma < 0.15f)
        assertTrue("Expected high shadow ratio", darkStats.shadowRatio > 0.9f)

        val brightPixels = IntArray(100) { (0xFF shl 24) or (245 shl 16) or (240 shl 8) or 238 }
        val brightStats = engine.analyzeImageStats(brightPixels, 10, 10)
        assertTrue("Expected high mean luma", brightStats.meanLuma > 0.9f)
        assertTrue("Expected high highlight ratio", brightStats.highlightRatio > 0.9f)
    }

    @Test
    fun `computeAdaptiveNaturalParams lifts shadows and enables night denoise when requested`() {
        val darkPixels = IntArray(100) { (0xFF shl 24) or (20 shl 16) or (22 shl 8) or 24 }
        val stats = engine.analyzeImageStats(darkPixels, 10, 10)

        val dayParams = engine.computeAdaptiveNaturalParams(stats, intensity = 1f, isNightMode = false)
        assertTrue("Expected positive EV lift on dark scene", dayParams.exposureEv > 0.1f)
        assertTrue("Expected positive shadow lift", dayParams.shadows > 0.2f)

        val nightParams = engine.computeAdaptiveNaturalParams(stats, intensity = 1f, isNightMode = true)
        assertTrue("Expected night mode denoising", nightParams.noiseReduction > 0.3f)
    }

    @Test
    fun `processArgbBuffer preserves original pixels when profile is ORIGINAL`() {
        val source = IntArray(64) { i ->
            (0xFF shl 24) or ((i * 3) shl 16) or ((i * 2) shl 8) or (255 - i * 3)
        }
        val originalParams = ColorGradeParams.presetFor(ColorProfileType.ORIGINAL)
        val output = engine.processArgbBuffer(source, 8, 8, originalParams)
        assertArrayEquals(source, output)
    }

    @Test
    fun `processArgbBuffer applies deterministic cinematic and vibrant grades`() {
        val source = IntArray(64) { i ->
            val v = (40 + i * 2).coerceIn(0, 255)
            (0xFF shl 24) or (v shl 16) or ((v * 0.8f).toInt() shl 8) or (v * 0.6f).toInt()
        }
        val cinema = ColorGradeParams.presetFor(ColorProfileType.CINEMATIC_PREMIUM, 0.9f)
        val vibrant = ColorGradeParams.presetFor(ColorProfileType.ULTRA_VIBRANT, 0.9f)

        val cinemaOut1 = engine.processArgbBuffer(source, 8, 8, cinema)
        val cinemaOut2 = engine.processArgbBuffer(source, 8, 8, cinema)
        val vibrantOut = engine.processArgbBuffer(source, 8, 8, vibrant)

        assertArrayEquals("Processing must be 100% deterministic", cinemaOut1, cinemaOut2)
        assertTrue("Cinematic and Vibrant outputs should differ", !cinemaOut1.contentEquals(vibrantOut))
    }

    @Test
    fun `detectMoonSceneCandidate detects circular lunar disc and rejects non-circular lights or daylight`() {
        val w = 48
        val h = 48
        val nightSkyWithMoon = IntArray(w * h) { (0xFF shl 24) or (8 shl 16) or (10 shl 8) or 14 }
        // Draw crisp circular lunar disc (radius 5) in center
        val cx = 24
        val cy = 24
        for (y in 0 until h) {
            for (x in 0 until w) {
                val dx = x - cx
                val dy = y - cy
                if (dx * dx + dy * dy <= 25) {
                    nightSkyWithMoon[y * w + x] = (0xFF shl 24) or (242 shl 16) or (238 shl 8) or 224
                }
            }
        }
        val stats = engine.analyzeImageStats(nightSkyWithMoon, w, h)
        val moonRes = multiFrameEngine.detectMoonSceneCandidate(nightSkyWithMoon, w, h, stats)
        assertTrue("Expected lunar disc candidate detection (${moonRes.reason})", moonRes.isMoonCandidate)
        assertTrue("Expected high circularity >= 0.6", moonRes.circularityScore >= 0.6f)
        assertTrue("Expected high contrast >= 0.5", moonRes.sceneContrastScore >= 0.5f)

        // Elongated fluorescent tube in dark room must be rejected by circularity check
        val lightBar = IntArray(w * h) { (0xFF shl 24) or (8 shl 16) or (10 shl 8) or 14 }
        for (y in 22..24) {
            for (x in 4..43) {
                lightBar[y * w + x] = (0xFF shl 24) or (245 shl 16) or (245 shl 8) or 245
            }
        }
        val barStats = engine.analyzeImageStats(lightBar, w, h)
        val barRes = multiFrameEngine.detectMoonSceneCandidate(lightBar, w, h, barStats)
        assertFalse("Elongated light bar must not be classified as moon", barRes.isMoonCandidate)

        val daylight = IntArray(w * h) { (0xFF shl 24) or (190 shl 16) or (200 shl 8) or 210 }
        val dayStats = engine.analyzeImageStats(daylight, w, h)
        val dayRes = multiFrameEngine.detectMoonSceneCandidate(daylight, w, h, dayStats)
        assertFalse("Daylight scene should not trigger moon detection", dayRes.isMoonCandidate)
    }
}

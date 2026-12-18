package io.github.mananmodi1487.lumora

import io.github.mananmodi1487.lumora.domain.model.ColorGradeParams
import io.github.mananmodi1487.lumora.domain.model.ColorProfileType
import io.github.mananmodi1487.lumora.domain.model.LumoraLooks
import io.github.mananmodi1487.lumora.processing.KotlinLumoraProcessingEngine
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class LumoraColorEngineTest {

    private val engine = KotlinLumoraProcessingEngine()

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
    fun `all 12 built-in looks process deterministically and monochrome strips chroma`() {
        val source = IntArray(64) { i ->
            val r = (80 + i * 2).coerceIn(0, 255)
            val g = (40 + i).coerceIn(0, 255)
            val b = (200 - i * 2).coerceIn(0, 255)
            (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }

        val allLooks = LumoraLooks.allBuiltIn(0.85f)
        assertEquals(12, allLooks.size)

        allLooks.forEach { look ->
            val out1 = engine.processArgbBuffer(source, 8, 8, look)
            val out2 = engine.processArgbBuffer(source, 8, 8, look)
            assertArrayEquals("${look.name} must be 100% deterministic", out1, out2)
        }

        val cinematicOut = engine.processArgbBuffer(source, 8, 8, LumoraLooks.cinematic(0.9f))
        val vividOut = engine.processArgbBuffer(source, 8, 8, LumoraLooks.vivid(0.9f))
        assertTrue("Cinematic and Vivid outputs must differ", !cinematicOut.contentEquals(vividOut))

        val monoOut = engine.processArgbBuffer(source, 8, 8, LumoraLooks.monochrome(1f))
        monoOut.forEach { argb ->
            val r = (argb shr 16) and 0xFF
            val g = (argb shr 8) and 0xFF
            val b = argb and 0xFF
            assertTrue("Monochrome R/G channels must match", abs(r - g) <= 2)
            assertTrue("Monochrome G/B channels must match", abs(g - b) <= 2)
        }
    }
}

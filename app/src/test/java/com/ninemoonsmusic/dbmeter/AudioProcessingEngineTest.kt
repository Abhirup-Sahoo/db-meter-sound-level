package com.ninemoonsmusic.dbmeter

import com.ninemoonsmusic.dbmeter.data.audio.AudioProcessingEngine
import com.ninemoonsmusic.dbmeter.domain.model.NoiseCategory
import com.ninemoonsmusic.dbmeter.domain.model.ResponseSpeed
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import kotlin.math.abs

class AudioProcessingEngineTest {

    private lateinit var engine: AudioProcessingEngine

    @Before
    fun setUp() {
        engine = AudioProcessingEngine()
    }

    @Test
    fun testCalculateRms_emptyOrZeroReadSize_returnsZero() {
        val buffer = ShortArray(1024)
        val rmsZero = engine.calculateRms(buffer, 0)
        assertEquals(0.0, rmsZero, 0.0001)

        val rmsNegative = engine.calculateRms(buffer, -5)
        assertEquals(0.0, rmsNegative, 0.0001)
    }

    @Test
    fun testCalculateRms_silence_returnsZero() {
        val buffer = ShortArray(512) { 0 }
        val rms = engine.calculateRms(buffer, buffer.size)
        assertEquals(0.0, rms, 0.0001)
    }

    @Test
    fun testCalculateRms_constantSignal_returnsCorrectValue() {
        val buffer = ShortArray(512) { 1000 }
        val rms = engine.calculateRms(buffer, buffer.size)
        assertEquals(1000.0, rms, 0.0001)
    }

    @Test
    fun testRmsToInstantaneousDb_boundaryClamping() {
        // Zero or minimal RMS clamped to MIN_DB (0.0f) or higher
        val dbMin = engine.rmsToInstantaneousDb(0.0, 0.0f)
        assertTrue("dB should be >= 0.0, was $dbMin", dbMin >= AudioProcessingEngine.MIN_DB)

        // Extremely loud input with +50 dB offset should not exceed MAX_DB (130.0f)
        val dbMax = engine.rmsToInstantaneousDb(32767.0, 50.0f)
        assertTrue("dB should be <= 130.0, was $dbMax", dbMax <= AudioProcessingEngine.MAX_DB)
    }

    @Test
    fun testRmsToInstantaneousDb_calibrationOffsetApplied() {
        val rms = 1000.0
        val baseDb = engine.rmsToInstantaneousDb(rms, 0.0f)
        val offsetDb = engine.rmsToInstantaneousDb(rms, 5.0f)
        assertEquals(baseDb + 5.0f, offsetDb, 0.01f)
    }

    @Test
    fun testApplyTimeWeighting_fastVsSlow() {
        val initialDb = 30.0f
        engine.reset(initialDb)

        val stepTargetDb = 80.0f
        val fastEngine = AudioProcessingEngine().apply { reset(initialDb) }
        val slowEngine = AudioProcessingEngine().apply { reset(initialDb) }

        val time1 = 1000L
        val time2 = 1100L // 100 ms step

        fastEngine.applyTimeWeighting(initialDb, ResponseSpeed.FAST, time1)
        slowEngine.applyTimeWeighting(initialDb, ResponseSpeed.SLOW, time1)

        val fastSmoothed = fastEngine.applyTimeWeighting(stepTargetDb, ResponseSpeed.FAST, time2)
        val slowSmoothed = slowEngine.applyTimeWeighting(stepTargetDb, ResponseSpeed.SLOW, time2)

        // Fast should respond faster (be closer to target 80.0f) than Slow
        assertTrue("Fast smoothed ($fastSmoothed) should be greater than slow ($slowSmoothed)", fastSmoothed > slowSmoothed)
    }

    @Test
    fun testNoiseCategoryFromDb() {
        assertEquals(NoiseCategory.VERY_QUIET, NoiseCategory.fromDb(20.0f))
        assertEquals(NoiseCategory.QUIET, NoiseCategory.fromDb(40.0f))
        assertEquals(NoiseCategory.MODERATE, NoiseCategory.fromDb(55.0f))
        assertEquals(NoiseCategory.NORMAL, NoiseCategory.fromDb(70.0f))
        assertEquals(NoiseCategory.LOUD, NoiseCategory.fromDb(80.0f))
        assertEquals(NoiseCategory.VERY_LOUD, NoiseCategory.fromDb(90.0f))
        assertEquals(NoiseCategory.DANGEROUS, NoiseCategory.fromDb(110.0f))
    }
}

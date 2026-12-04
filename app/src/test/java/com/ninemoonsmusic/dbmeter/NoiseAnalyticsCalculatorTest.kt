package com.ninemoonsmusic.dbmeter

import com.ninemoonsmusic.dbmeter.domain.analytics.LeqCalculator
import com.ninemoonsmusic.dbmeter.domain.analytics.NoiseStatisticsCalculator
import com.ninemoonsmusic.dbmeter.domain.analytics.PercentileCalculator
import com.ninemoonsmusic.dbmeter.domain.model.MeasurementSample
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs

class NoiseAnalyticsCalculatorTest {

    @Test
    fun leqCalculator_computesLogarithmicEnergyAverage_notArithmeticMean() {
        val samples = listOf(
            MeasurementSample(0L, 0L, 40.0f, 1000L, 0f, "Fast", "Z"),
            MeasurementSample(1000L, 1000L, 80.0f, 1000L, 0f, "Fast", "Z")
        )
        val laeq = LeqCalculator.calculate(samples)
        assertNotNull(laeq)
        // Energy average of 40 dB and 80 dB over equal durations = 10*log10((10^4 + 10^8)/2) ~= 76.99 dB
        assertTrue("Expected ~76.99 dB, got $laeq", abs(laeq!! - 76.99f) < 0.05f)
        assertNotEquals(60.0f, laeq, 1.0f)
    }

    @Test
    fun leqCalculator_appliesDurationWeighting() {
        val samples = listOf(
            MeasurementSample(0L, 0L, 40.0f, 9000L, 0f, "Slow", "A"),
            MeasurementSample(9000L, 9000L, 80.0f, 1000L, 0f, "Slow", "A")
        )
        val laeq = LeqCalculator.calculate(samples)
        assertNotNull(laeq)
        // 10*log10(0.9*10^4 + 0.1*10^8) ~= 70.004 dB
        assertEquals(70.0f, laeq!!, 0.05f)
    }

    @Test
    fun leqCalculator_ignoresInvalidAndEmptyInputs() {
        assertNull(LeqCalculator.calculate(emptyList()))
        val badOnly = listOf(
            MeasurementSample(0L, 0L, Float.NaN, 1000L, 0f, "Fast", "Z"),
            MeasurementSample(1000L, 1000L, 65.0f, 0L, 0f, "Fast", "Z"),
            MeasurementSample(2000L, 2000L, Float.POSITIVE_INFINITY, 500L, 0f, "Fast", "Z")
        )
        assertNull(LeqCalculator.calculate(badOnly))
    }

    @Test
    fun percentileCalculator_ordersL10L50L90WithIrregularDurations() {
        val samples = listOf(
            MeasurementSample(0L, 0L, 90.0f, 1000L, 0f, "Fast", "A"),   // top 10%
            MeasurementSample(1000L, 1000L, 60.0f, 4000L, 0f, "Fast", "A"), // next 40%
            MeasurementSample(5000L, 5000L, 40.0f, 5000L, 0f, "Fast", "A")  // bottom 50%
        )
        val stats = PercentileCalculator.calculate(samples)
        assertEquals(90.0f, stats.l10!!, 0.01f)
        assertEquals(60.0f, stats.l50!!, 0.01f)
        assertEquals(40.0f, stats.l90!!, 0.01f)
        assertTrue(stats.l10!! >= stats.l50!! && stats.l50!! >= stats.l90!!)
    }

    @Test
    fun percentileCalculator_handlesSingleSampleSession() {
        val samples = listOf(
            MeasurementSample(100L, 0L, 52.3f, 200L, 0f, "Fast", "Z")
        )
        val stats = PercentileCalculator.calculate(samples)
        assertEquals(52.3f, stats.l10!!, 0.01f)
        assertEquals(52.3f, stats.l50!!, 0.01f)
        assertEquals(52.3f, stats.l90!!, 0.01f)
    }

    @Test
    fun noiseStatisticsCalculator_handlesLarge5000SampleSession() {
        val samples = ArrayList<MeasurementSample>(5000)
        for (i in 0 until 5000) {
            val db = 45.0f + (i % 40).toFloat() // 45..84 dB
            samples.add(
                MeasurementSample(
                    timestampMs = 1_700_000_000_000L + i * 200L,
                    elapsedTimeMs = i * 200L,
                    db = db,
                    sampleIntervalMs = 200L,
                    calibrationOffset = 1.5f,
                    responseSpeedName = "Fast",
                    weightingModeCode = "A"
                )
            )
        }
        val summary = NoiseStatisticsCalculator.calculate(samples, observedPeakDb = 86.2f)
        assertEquals(5000, summary.sampleCount)
        assertEquals(5000, summary.validSampleCount)
        assertEquals(1_000_000L, summary.durationMs)
        assertEquals(45.0f, summary.lminDb, 0.01f)
        assertEquals(84.0f, summary.lmaxDb, 0.01f)
        assertEquals(86.2f, summary.peakDb, 0.01f)
        assertNotNull(summary.laeqDb)
        assertTrue(summary.laeqDb!! > summary.averageDb)
        assertTrue(summary.l10Db!! >= summary.l50Db!! && summary.l50Db!! >= summary.l90Db!!)
    }
}

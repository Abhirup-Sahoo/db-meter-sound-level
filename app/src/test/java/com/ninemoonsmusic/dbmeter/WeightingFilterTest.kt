package com.ninemoonsmusic.dbmeter

import com.ninemoonsmusic.dbmeter.data.audio.AudioProcessingEngine
import com.ninemoonsmusic.dbmeter.data.audio.WeightingFilter
import com.ninemoonsmusic.dbmeter.domain.model.WeightingMode
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.PI
import kotlin.math.log10
import kotlin.math.roundToInt
import kotlin.math.sin

class WeightingFilterTest {

    private fun measureRelativeGainDb(freqHz: Double, sampleRateHz: Int = 44100): Double {
        val totalSamples = sampleRateHz // 1 second so transient settles
        val settleStart = sampleRateHz / 2
        val input = ShortArray(totalSamples) { i ->
            (0.5 * 32767.0 * sin(2.0 * PI * freqHz * i / sampleRateHz)).roundToInt().toShort()
        }
        val weighted = DoubleArray(totalSamples)
        val raw = DoubleArray(totalSamples)

        val filter = WeightingFilter(sampleRateHz)
        filter.process(input, input.size, WeightingMode.A_WEIGHTED, weighted)
        filter.process(input, input.size, WeightingMode.Z_WEIGHTED, raw)

        val steadyWeighted = weighted.copyOfRange(settleStart, totalSamples)
        val steadyRaw = raw.copyOfRange(settleStart, totalSamples)
        val engine = AudioProcessingEngine()
        val rmsWeighted = engine.calculateRms(steadyWeighted, steadyWeighted.size)
        val rmsRaw = engine.calculateRms(steadyRaw, steadyRaw.size)
        return 20.0 * log10(rmsWeighted / rmsRaw)
    }

    @Test
    fun zWeighting_preservesExactInputSamples() {
        val filter = WeightingFilter(44100)
        val input = shortArrayOf(0, 1234, -5678, 32000)
        val out = DoubleArray(input.size)
        val count = filter.process(input, input.size, WeightingMode.Z_WEIGHTED, out)
        assertEquals(4, count)
        assertEquals(1234.0, out[1], 1e-6)
        assertEquals(-5678.0, out[2], 1e-6)
    }

    @Test
    fun aWeighting_matchesIecCurveAt100HzAnd1000HzAnd4000Hz() {
        val gain1k = measureRelativeGainDb(1000.0, 44100)
        val gain100 = measureRelativeGainDb(100.0, 44100)
        val gain4k = measureRelativeGainDb(4000.0, 44100)

        // IEC 61672-1 tolerances: ~0.0 dB at 1 kHz, ~-19.1 dB at 100 Hz, ~+1.0 dB at 4 kHz
        assertEquals(0.0, gain1k, 0.15)
        assertEquals(-19.1, gain100, 0.8)
        assertEquals(1.0, gain4k, 0.8)
    }
}

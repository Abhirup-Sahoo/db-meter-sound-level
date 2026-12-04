package com.ninemoonsmusic.dbmeter

import com.ninemoonsmusic.dbmeter.data.audio.FftProcessor
import com.ninemoonsmusic.dbmeter.data.audio.FrequencyAnalyzer
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

class FrequencyAnalyzerTest {

    private fun generateSinePcm(freqHz: Double, sampleRateHz: Int, sampleCount: Int, amplitude: Double = 0.5): ShortArray {
        val pcm = ShortArray(sampleCount)
        for (i in 0 until sampleCount) {
            val sample = amplitude * sin(2.0 * PI * freqHz * i.toDouble() / sampleRateHz.toDouble())
            pcm[i] = (sample * 32767.0).roundToInt().coerceIn(-32768, 32767).toShort()
        }
        return pcm
    }

    @Test
    fun hannWindow_hasZeroEndpointsAndUnityCenter() {
        val fft = FftProcessor(1024)
        assertEquals(0.0, fft.windowSampleAt(0), 1e-6)
        assertEquals(0.0, fft.windowSampleAt(1023), 1e-6)
        assertTrue(fft.windowSampleAt(512) > 0.999)
    }

    @Test
    fun zeroSignal_producesNoiseFloorAndZeroPeakFrequency() {
        val analyzer = FrequencyAnalyzer(initialFftSize = 2048, initialSampleRateHz = 44100)
        val zeros = ShortArray(2048)
        analyzer.pushPcm(zeros, zeros.size, 44100)
        val snapshot = analyzer.computeSnapshotIfReady(nowMs = 1000L, minIntervalMs = 0L)
        assertNotNull(snapshot)
        assertEquals(0f, snapshot!!.peakFrequencyHz, 0.01f)
        assertTrue(snapshot.peakMagnitudeDbFs <= -118f)
    }

    @Test
    fun pure1000HzSine_detectsAccuratePeakAndMidBandDominance() {
        val sampleRate = 44100
        val fftSize = 2048
        val analyzer = FrequencyAnalyzer(initialFftSize = fftSize, initialSampleRateHz = sampleRate)
        val sine = generateSinePcm(1000.0, sampleRate, fftSize, amplitude = 0.7)
        analyzer.pushPcm(sine, sine.size, sampleRate)

        val snapshot = analyzer.computeSnapshotIfReady(nowMs = 1000L, minIntervalMs = 0L)
        assertNotNull(snapshot)
        val binRes = sampleRate.toFloat() / fftSize.toFloat()
        assertTrue(
            "Expected peak near 1000 Hz, got ${snapshot!!.peakFrequencyHz}",
            abs(snapshot.peakFrequencyHz - 1000f) <= binRes
        )
        assertTrue(snapshot.bandLevels.midDbFs > snapshot.bandLevels.bassDbFs + 20f)
        assertTrue(snapshot.bandLevels.midDbFs > snapshot.bandLevels.trebleDbFs + 20f)
    }

    @Test
    fun dualTone200HzAnd5000Hz_separatesBothRegions() {
        val sampleRate = 48000
        val fftSize = 4096
        val analyzer = FrequencyAnalyzer(initialFftSize = fftSize, initialSampleRateHz = sampleRate)
        val pcm = ShortArray(fftSize)
        for (i in 0 until fftSize) {
            val v = 0.35 * sin(2.0 * PI * 200.0 * i / sampleRate) +
                0.35 * sin(2.0 * PI * 5000.0 * i / sampleRate)
            pcm[i] = (v * 32767.0).roundToInt().toShort()
        }
        analyzer.pushPcm(pcm, pcm.size, sampleRate)
        val snapshot = analyzer.computeSnapshotIfReady(nowMs = 1000L, minIntervalMs = 0L)!!

        assertTrue(snapshot.bandLevels.bassDbFs > snapshot.bandLevels.midDbFs + 15f)
        assertTrue(snapshot.bandLevels.trebleDbFs > snapshot.bandLevels.midDbFs + 15f)
    }

    @Test
    fun nyquistClamping_andUnsupportedFftSizes() {
        assertEquals(2048, FrequencyAnalyzer.normalizeFftSize(123))
        assertEquals(listOf(1024, 2048), FrequencyAnalyzer.practicalFftSizesForSampleRate(8000))

        val analyzer = FrequencyAnalyzer(initialFftSize = 1024, initialSampleRateHz = 16000)
        val sine = generateSinePcm(3000.0, 16000, 1024)
        analyzer.pushPcm(sine, sine.size, 16000)
        val snap = analyzer.computeSnapshotIfReady(nowMs = 500L, minIntervalMs = 0L)!!

        assertEquals(8000f, snap.nyquistHz, 0.01f)
        assertEquals(8000f, snap.maxFrequencyHz, 0.01f)
        assertTrue(snap.logPoints.all { it.frequencyHz <= 8000.1f })
    }
}

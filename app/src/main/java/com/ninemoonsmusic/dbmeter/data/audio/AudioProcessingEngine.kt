package com.ninemoonsmusic.dbmeter.data.audio

import com.ninemoonsmusic.dbmeter.domain.model.ResponseSpeed
import kotlin.math.exp
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.sqrt

class AudioProcessingEngine {
    private var smoothedDb: Float = 30.0f
    private var lastSampleTimeMs: Long = 0L

    companion object {
        private const val REFERENCE_SPL_OFFSET: Float = 94.0f
        private const val MAX_PCM_16BIT: Double = 32767.0
        private const val MIN_SAMPLE_VALUE: Double = 1.0
        const val MIN_DB: Float = 0.0f
        const val MAX_DB: Float = 130.0f
    }

    fun calculateRms(buffer: ShortArray, readSize: Int): Double {
        if (readSize <= 0) return 0.0
        var sumSquare = 0.0
        for (i in 0 until readSize) {
            val sample = buffer[i].toDouble()
            sumSquare += sample * sample
        }
        val meanSquare = sumSquare / readSize
        return sqrt(meanSquare)
    }

    fun calculateRms(buffer: DoubleArray, readSize: Int): Double {
        if (readSize <= 0) return 0.0
        val count = readSize.coerceAtMost(buffer.size)
        if (count <= 0) return 0.0
        var sumSquare = 0.0
        for (i in 0 until count) {
            val sample = buffer[i]
            if (sample.isFinite()) {
                sumSquare += sample * sample
            }
        }
        val meanSquare = sumSquare / count
        return sqrt(meanSquare)
    }

    fun rmsToInstantaneousDb(rms: Double, calibrationOffset: Float): Float {
        val safeRms = max(rms, MIN_SAMPLE_VALUE)
        val dbFs = 20.0 * log10(safeRms / MAX_PCM_16BIT)
        val rawDb = (dbFs + REFERENCE_SPL_OFFSET + calibrationOffset).toFloat()
        return rawDb.coerceIn(MIN_DB, MAX_DB)
    }

    fun applyTimeWeighting(
        instantaneousDb: Float,
        speed: ResponseSpeed,
        currentTimeMs: Long = System.currentTimeMillis()
    ): Float {
        if (lastSampleTimeMs == 0L) {
            lastSampleTimeMs = currentTimeMs
            smoothedDb = instantaneousDb
            return smoothedDb
        }
        val deltaMs = (currentTimeMs - lastSampleTimeMs).coerceIn(10L, 500L)
        lastSampleTimeMs = currentTimeMs
        val tau = speed.timeConstantMs.toDouble()
        val alpha = (1.0 - exp(-deltaMs.toDouble() / tau)).toFloat().coerceIn(0.01f, 1.0f)
        smoothedDb += alpha * (instantaneousDb - smoothedDb)
        return smoothedDb.coerceIn(MIN_DB, MAX_DB)
    }

    fun reset(initialDb: Float = 30.0f) {
        smoothedDb = initialDb
        lastSampleTimeMs = 0L
    }
}

package com.ninemoonsmusic.dbmeter.data.audio

import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.pow

data class SpectrumBandLevels(
    val bassDbFs: Float = -120f,
    val midDbFs: Float = -120f,
    val trebleDbFs: Float = -120f
)

data class LogSpectrumPoint(
    val frequencyHz: Float,
    val magnitudeDbFs: Float
)

data class SpectrumSnapshot(
    val sampleRateHz: Int = 44100,
    val fftSize: Int = 2048,
    val resolutionHz: Float = 44100f / 2048f,
    val minFrequencyHz: Float = 20f,
    val maxFrequencyHz: Float = 20000f,
    val nyquistHz: Float = 22050f,
    val peakFrequencyHz: Float = 0f,
    val peakMagnitudeDbFs: Float = -120f,
    val bandLevels: SpectrumBandLevels = SpectrumBandLevels(),
    val logPoints: List<LogSpectrumPoint> = emptyList(),
    val timestampMs: Long = 0L
)

/**
 * Thread-safe, zero-allocation hot-path real-time PCM frequency spectrum analyzer.
 *
 * Accumulates incoming 16-bit PCM buffers into a circular ring buffer and executes
 * Hann-windowed Radix-2 FFTs only on valid signal frames without touching the UI thread.
 */
class FrequencyAnalyzer(
    initialFftSize: Int = DEFAULT_FFT_SIZE,
    initialSampleRateHz: Int = 44100
) {
    private val lock = Any()
    private val ringBuffer = FloatArray(MAX_FFT_SIZE)
    private var ringWritePos = 0
    private var totalWritten = 0L

    private var currentFftSize: Int = normalizeFftSize(initialFftSize)
    private var currentSampleRateHz: Int = initialSampleRateHz.coerceAtLeast(8000)

    private val processors = mapOf(
        1024 to FftProcessor(1024),
        2048 to FftProcessor(2048),
        4096 to FftProcessor(4096)
    )

    private val extractWindow = FloatArray(MAX_FFT_SIZE)
    private val rawDbFs = FloatArray(MAX_FFT_SIZE / 2 + 1)
    private val smoothedDbFs = FloatArray(MAX_FFT_SIZE / 2 + 1) { -120f }
    private var hasSmoothedHistory = false
    private var lastComputeTimeMs = 0L

    companion object {
        const val DEFAULT_FFT_SIZE = 2048
        const val MAX_FFT_SIZE = 4096
        val SUPPORTED_FFT_SIZES = listOf(1024, 2048, 4096)
        private const val DISPLAY_LOG_POINT_COUNT = 96
        private const val SMOOTHING_ALPHA = 0.35f

        fun normalizeFftSize(size: Int): Int =
            if (size in SUPPORTED_FFT_SIZES) size else DEFAULT_FFT_SIZE

        fun practicalFftSizesForSampleRate(sampleRateHz: Int): List<Int> =
            if (sampleRateHz >= 16000) SUPPORTED_FFT_SIZES else listOf(1024, 2048)
    }

    fun configure(fftSize: Int, sampleRateHz: Int) {
        synchronized(lock) {
            val safeRate = sampleRateHz.coerceAtLeast(8000)
            val safeSize = if (fftSize in practicalFftSizesForSampleRate(safeRate)) {
                fftSize
            } else {
                practicalFftSizesForSampleRate(safeRate).last()
            }
            if (safeSize != currentFftSize || safeRate != currentSampleRateHz) {
                currentFftSize = safeSize
                currentSampleRateHz = safeRate
                hasSmoothedHistory = false
                smoothedDbFs.fill(-120f)
            }
        }
    }

    fun reset() {
        synchronized(lock) {
            ringBuffer.fill(0f)
            ringWritePos = 0
            totalWritten = 0L
            hasSmoothedHistory = false
            smoothedDbFs.fill(-120f)
            lastComputeTimeMs = 0L
        }
    }

    /** Appends incoming 16-bit PCM audio samples to the ring buffer. */
    fun pushPcm(buffer: ShortArray, readSize: Int, sampleRateHz: Int) {
        if (readSize <= 0) return
        val count = readSize.coerceAtMost(buffer.size)
        synchronized(lock) {
            if (sampleRateHz > 0 && sampleRateHz != currentSampleRateHz) {
                configure(currentFftSize, sampleRateHz)
            }
            for (i in 0 until count) {
                ringBuffer[ringWritePos] = buffer[i].toFloat() / 32768.0f
                ringWritePos = (ringWritePos + 1) % MAX_FFT_SIZE
            }
            totalWritten += count
        }
    }

    /**
     * Computes a smoothed spectrum snapshot if enough samples are queued and [minIntervalMs]
     * has elapsed since the previous computation.
     */
    fun computeSnapshotIfReady(
        nowMs: Long = System.currentTimeMillis(),
        minIntervalMs: Long = 45L
    ): SpectrumSnapshot? {
        val processor: FftProcessor
        val fftSize: Int
        val sampleRate: Int

        synchronized(lock) {
            if (nowMs - lastComputeTimeMs < minIntervalMs) return null
            if (totalWritten < currentFftSize.toLong()) return null

            fftSize = currentFftSize
            sampleRate = currentSampleRateHz
            processor = processors.getValue(fftSize)

            var readPos = (ringWritePos - fftSize + MAX_FFT_SIZE) % MAX_FFT_SIZE
            for (i in 0 until fftSize) {
                extractWindow[i] = ringBuffer[readPos]
                readPos = (readPos + 1) % MAX_FFT_SIZE
            }
            lastComputeTimeMs = nowMs
        }

        processor.computeMagnitudeDbFs(extractWindow, rawDbFs, applyWindow = true)

        val binCount = processor.halfSize + 1
        val resolutionHz = processor.resolutionHz(sampleRate)
        val nyquistHz = sampleRate / 2.0f
        val maxDisplayFreqHz = minOf(20000f, nyquistHz)
        val minDisplayFreqHz = maxOf(20f, resolutionHz)

        var peakBin = 1
        var peakMag = -120f
        var bassMax = -120f
        var midMax = -120f
        var trebleMax = -120f

        for (k in 0 until binCount) {
            val raw = rawDbFs[k]
            val smoothed = if (hasSmoothedHistory) {
                smoothedDbFs[k] + SMOOTHING_ALPHA * (raw - smoothedDbFs[k])
            } else {
                raw
            }
            smoothedDbFs[k] = smoothed

            val freq = k * resolutionHz
            if (k >= 1 && freq in minDisplayFreqHz..maxDisplayFreqHz) {
                if (smoothed > peakMag) {
                    peakMag = smoothed
                    peakBin = k
                }
                when {
                    freq < 250f -> if (smoothed > bassMax) bassMax = smoothed
                    freq <= 4000f -> if (smoothed > midMax) midMax = smoothed
                    else -> if (smoothed > trebleMax) trebleMax = smoothed
                }
            }
        }
        hasSmoothedHistory = true

        // Quadratic (parabolic) bin interpolation around peakBin for accurate sub-bin frequency estimation
        val peakFreqHz = if (peakBin in 1 until (binCount - 1)) {
            val left = smoothedDbFs[peakBin - 1]
            val center = smoothedDbFs[peakBin]
            val right = smoothedDbFs[peakBin + 1]
            val denom = left - 2f * center + right
            val shift = if (kotlin.math.abs(denom) > 1e-6f) {
                (0.5f * (left - right) / denom).coerceIn(-0.5f, 0.5f)
            } else 0f
            ((peakBin + shift) * resolutionHz).coerceIn(minDisplayFreqHz, maxDisplayFreqHz)
        } else {
            (peakBin * resolutionHz).coerceIn(minDisplayFreqHz, maxDisplayFreqHz)
        }

        val logPoints = buildLogSpectrumPoints(
            smoothedBins = smoothedDbFs,
            binCount = binCount,
            resolutionHz = resolutionHz,
            minFreqHz = minDisplayFreqHz,
            maxFreqHz = maxDisplayFreqHz
        )

        return SpectrumSnapshot(
            sampleRateHz = sampleRate,
            fftSize = fftSize,
            resolutionHz = resolutionHz,
            minFrequencyHz = minDisplayFreqHz,
            maxFrequencyHz = maxDisplayFreqHz,
            nyquistHz = nyquistHz,
            peakFrequencyHz = if (peakMag > -118f) peakFreqHz else 0f,
            peakMagnitudeDbFs = peakMag,
            bandLevels = SpectrumBandLevels(
                bassDbFs = bassMax,
                midDbFs = midMax,
                trebleDbFs = trebleMax
            ),
            logPoints = logPoints,
            timestampMs = nowMs
        )
    }

    private fun buildLogSpectrumPoints(
        smoothedBins: FloatArray,
        binCount: Int,
        resolutionHz: Float,
        minFreqHz: Float,
        maxFreqHz: Float
    ): List<LogSpectrumPoint> {
        if (maxFreqHz <= minFreqHz || binCount <= 2) return emptyList()
        val points = ArrayList<LogSpectrumPoint>(DISPLAY_LOG_POINT_COUNT)
        val logMin = ln(minFreqHz.toDouble())
        val logMax = ln(maxFreqHz.toDouble())

        for (i in 0 until DISPLAY_LOG_POINT_COUNT) {
            val frac = i.toDouble() / (DISPLAY_LOG_POINT_COUNT - 1).toDouble()
            val freq = exp(logMin + frac * (logMax - logMin)).toFloat()
            val nextFrac = ((i + 0.5).coerceAtMost((DISPLAY_LOG_POINT_COUNT - 1).toDouble())) /
                (DISPLAY_LOG_POINT_COUNT - 1).toDouble()
            val prevFrac = ((i - 0.5).coerceAtLeast(0.0)) / (DISPLAY_LOG_POINT_COUNT - 1).toDouble()
            val fLow = exp(logMin + prevFrac * (logMax - logMin)).toFloat()
            val fHigh = exp(logMin + nextFrac * (logMax - logMin)).toFloat()

            val kStart = (fLow / resolutionHz).toInt().coerceIn(1, binCount - 1)
            val kEnd = (fHigh / resolutionHz).toInt().coerceIn(kStart, binCount - 1)

            var dbVal = -120f
            if (kStart == kEnd) {
                // Linear interpolation when bin spacing exceeds log step at low frequencies
                val exactBin = (freq / resolutionHz).coerceIn(1f, (binCount - 1).toFloat())
                val k0 = exactBin.toInt().coerceIn(1, binCount - 1)
                val k1 = (k0 + 1).coerceAtMost(binCount - 1)
                val t = exactBin - k0
                dbVal = smoothedBins[k0] * (1f - t) + smoothedBins[k1] * t
            } else {
                for (k in kStart..kEnd) {
                    if (smoothedBins[k] > dbVal) dbVal = smoothedBins[k]
                }
            }
            points.add(LogSpectrumPoint(freq, dbVal))
        }
        return points
    }
}

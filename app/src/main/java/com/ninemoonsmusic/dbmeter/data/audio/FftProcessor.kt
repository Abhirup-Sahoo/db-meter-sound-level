package com.ninemoonsmusic.dbmeter.data.audio

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.log10
import kotlin.math.sin

/**
 * Preallocated iterative Radix-2 Cooley-Tukey FFT processor with Hann windowing.
 *
 * Uses a Hann window `w[n] = 0.5 * (1 - cos(2*pi*n / (N - 1)))` to suppress spectral
 * leakage between adjacent frequency bins (~-31.5 dB first sidelobe) while maintaining
 * clean main-lobe peak accuracy for real-time audio spectrum visualization.
 */
class FftProcessor(val size: Int) {

    init {
        require(size >= 64 && (size and (size - 1)) == 0) {
            "FFT size must be a power of 2 >= 64, got $size"
        }
    }

    val halfSize: Int = size / 2
    private val bits: Int = Integer.numberOfTrailingZeros(size)

    private val hannWindow = DoubleArray(size)
    private val windowSum: Double
    private val bitReverseTable = IntArray(size)
    private val real = DoubleArray(size)
    private val imag = DoubleArray(size)
    private val twiddleCos = DoubleArray(size / 2)
    private val twiddleSin = DoubleArray(size / 2)

    init {
        var sum = 0.0
        val denom = (size - 1).toDouble()
        for (i in 0 until size) {
            val w = 0.5 * (1.0 - cos(2.0 * PI * i / denom))
            hannWindow[i] = w
            sum += w

            var rev = 0
            var x = i
            for (b in 0 until bits) {
                rev = (rev shl 1) or (x and 1)
                x = x ushr 1
            }
            bitReverseTable[i] = rev
        }
        windowSum = sum.coerceAtLeast(1.0)

        for (k in 0 until halfSize) {
            val angle = -2.0 * PI * k / size.toDouble()
            twiddleCos[k] = cos(angle)
            twiddleSin[k] = sin(angle)
        }
    }

    /**
     * Computes single-sided relative dBFS spectrum magnitudes for normalized input [windowSamples]
     * (in -1.0..1.0 float range) and writes `halfSize + 1` bins (DC..Nyquist) into [outDbFs].
     *
     * Performs zero heap allocations per call.
     */
    fun computeMagnitudeDbFs(
        windowSamples: FloatArray,
        outDbFs: FloatArray,
        applyWindow: Boolean = true
    ) {
        val count = minOf(size, windowSamples.size)
        for (i in 0 until size) {
            val s = if (i < count) {
                val raw = windowSamples[i].toDouble()
                if (raw.isFinite()) raw else 0.0
            } else {
                0.0
            }
            val windowed = if (applyWindow) s * hannWindow[i] else s
            val revIdx = bitReverseTable[i]
            real[revIdx] = windowed
            imag[revIdx] = 0.0
        }

        // Iterative Cooley-Tukey butterfly stages
        var step = 2
        while (step <= size) {
            val halfStep = step ushr 1
            val twiddleStep = size / step
            var group = 0
            while (group < size) {
                var twIdx = 0
                for (pair in 0 until halfStep) {
                    val even = group + pair
                    val odd = even + halfStep
                    val c = twiddleCos[twIdx]
                    val s = twiddleSin[twIdx]
                    val rOdd = real[odd]
                    val iOdd = imag[odd]
                    val tRe = rOdd * c - iOdd * s
                    val tIm = rOdd * s + iOdd * c

                    real[odd] = real[even] - tRe
                    imag[odd] = imag[even] - tIm
                    real[even] += tRe
                    imag[even] += tIm
                    twIdx += twiddleStep
                }
                group += step
            }
            step = step shl 1
        }

        val normOneSided = if (applyWindow) windowSum / 2.0 else size / 2.0
        val normDcNyquist = normOneSided * 2.0
        val outLimit = minOf(outDbFs.size, halfSize + 1)

        for (k in 0 until outLimit) {
            val mag = hypot(real[k], imag[k])
            val denom = if (k == 0 || k == halfSize) normDcNyquist else normOneSided
            val ratio = (mag / denom).coerceAtLeast(1e-6)
            val dbFs = (20.0 * log10(ratio)).toFloat().coerceIn(-120.0f, 0.0f)
            outDbFs[k] = dbFs
        }
    }

    fun resolutionHz(sampleRateHz: Int): Float =
        sampleRateHz.coerceAtLeast(1).toFloat() / size.toFloat()

    fun windowSampleAt(index: Int): Double = hannWindow[index]
}

package com.ninemoonsmusic.dbmeter.data.audio

import com.ninemoonsmusic.dbmeter.domain.model.WeightingMode
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.tan

/**
 * Real-time IEC 61672-1 A-weighting IIR cascade filter (bilinear transform of analog poles/zeros)
 * with exact unity (0.0 dB) gain normalization at 1000 Hz for the active sample rate.
 *
 * Transfer function:
 * H_A(s) = K * s^4 / ((s + w1)^2 * (s + w2) * (s + w3) * (s + w4)^2)
 * where f1 = 20.598997 Hz, f2 = 107.65265 Hz, f3 = 737.86223 Hz, f4 = 12194.217 Hz.
 */
class WeightingFilter(sampleRateHz: Int = 44100) {

    private data class Biquad(
        val b0: Double,
        val b1: Double,
        val b2: Double,
        val a1: Double,
        val a2: Double
    ) {
        private var z1 = 0.0
        private var z2 = 0.0

        fun process(x: Double): Double {
            val y = b0 * x + z1
            z1 = b1 * x - a1 * y + z2
            z2 = b2 * x - a2 * y
            return y
        }

        fun reset() {
            z1 = 0.0
            z2 = 0.0
        }

        fun magnitudeAt(omega: Double): Double {
            val cos1 = cos(omega)
            val sin1 = sin(omega)
            val cos2 = cos(2.0 * omega)
            val sin2 = sin(2.0 * omega)

            val numRe = b0 + b1 * cos1 + b2 * cos2
            val numIm = -(b1 * sin1 + b2 * sin2)
            val denRe = 1.0 + a1 * cos1 + a2 * cos2
            val denIm = -(a1 * sin1 + a2 * sin2)

            return hypot(numRe, numIm) / hypot(denRe, denIm)
        }
    }

    private var currentSampleRate: Int = sampleRateHz.coerceAtLeast(8000)
    private var stage1: Biquad
    private var stage2: Biquad
    private var stage3: Biquad
    private var normGain: Double

    init {
        val stages = designAWeightingStages(currentSampleRate)
        stage1 = stages[0]
        stage2 = stages[1]
        stage3 = stages[2]
        normGain = compute1kHzNormalizationGain(currentSampleRate, stage1, stage2, stage3)
    }

    fun configureSampleRate(sampleRateHz: Int) {
        val safeRate = sampleRateHz.coerceAtLeast(8000)
        if (safeRate == currentSampleRate) return
        currentSampleRate = safeRate
        val stages = designAWeightingStages(safeRate)
        stage1 = stages[0]
        stage2 = stages[1]
        stage3 = stages[2]
        normGain = compute1kHzNormalizationGain(safeRate, stage1, stage2, stage3)
    }

    fun reset() {
        stage1.reset()
        stage2.reset()
        stage3.reset()
    }

    /**
     * Filters [input] (first [readSize] samples) into [output] (as normalized -32768..32767 scale doubles)
     * according to [mode], without allocating temporary arrays.
     */
    fun process(input: ShortArray, readSize: Int, mode: WeightingMode, output: DoubleArray): Int {
        val count = readSize.coerceAtMost(input.size).coerceAtMost(output.size)
        if (count <= 0) return 0
        if (mode == WeightingMode.Z_WEIGHTED) {
            for (i in 0 until count) {
                output[i] = input[i].toDouble()
            }
            return count
        }

        val s1 = stage1
        val s2 = stage2
        val s3 = stage3
        val g = normGain
        for (i in 0 until count) {
            var v = input[i].toDouble() * g
            v = s1.process(v)
            v = s2.process(v)
            v = s3.process(v)
            output[i] = v
        }
        return count
    }

    private companion object {
        private const val F1 = 20.598997
        private const val F2 = 107.65265
        private const val F3 = 737.86223
        private const val F4 = 12194.217

        private fun prewarp(freqHz: Double, sampleRate: Double): Double {
            val capped = freqHz.coerceAtMost(sampleRate * 0.45)
            return 2.0 * sampleRate * tan(PI * capped / sampleRate)
        }

        private fun designAWeightingStages(sampleRateHz: Int): Array<Biquad> {
            val fs = sampleRateHz.toDouble()
            val c = 2.0 * fs
            val c2 = c * c

            val w1 = prewarp(F1, fs)
            val w2 = prewarp(F2, fs)
            val w3 = prewarp(F3, fs)
            val w4 = prewarp(F4, fs)

            // Stage 1: s^2 / (s + w1)^2  (double real pole high-pass)
            val d1 = c2 + 2.0 * w1 * c + w1 * w1
            val biquad1 = Biquad(
                b0 = c2 / d1,
                b1 = (-2.0 * c2) / d1,
                b2 = c2 / d1,
                a1 = (2.0 * (w1 * w1 - c2)) / d1,
                a2 = (c2 - 2.0 * w1 * c + w1 * w1) / d1
            )

            // Stage 2: s^2 / ((s + w2)(s + w3))  (two zeros at 0, distinct poles w2 & w3)
            val sum23 = w2 + w3
            val prod23 = w2 * w3
            val d2 = c2 + sum23 * c + prod23
            val biquad2 = Biquad(
                b0 = c2 / d2,
                b1 = (-2.0 * c2) / d2,
                b2 = c2 / d2,
                a1 = (2.0 * (prod23 - c2)) / d2,
                a2 = (c2 - sum23 * c + prod23) / d2
            )

            // Stage 3: w4^2 / (s + w4)^2  (double real pole low-pass)
            val w4sq = w4 * w4
            val d3 = c2 + 2.0 * w4 * c + w4sq
            val biquad3 = Biquad(
                b0 = w4sq / d3,
                b1 = (2.0 * w4sq) / d3,
                b2 = w4sq / d3,
                a1 = (2.0 * (w4sq - c2)) / d3,
                a2 = (c2 - 2.0 * w4 * c + w4sq) / d3
            )

            return arrayOf(biquad1, biquad2, biquad3)
        }

        private fun compute1kHzNormalizationGain(
            sampleRateHz: Int,
            s1: Biquad,
            s2: Biquad,
            s3: Biquad
        ): Double {
            val omega1k = 2.0 * PI * 1000.0 / sampleRateHz.toDouble()
            val mag1k = s1.magnitudeAt(omega1k) * s2.magnitudeAt(omega1k) * s3.magnitudeAt(omega1k)
            return if (mag1k > 1e-12) 1.0 / mag1k else 1.0
        }
    }
}

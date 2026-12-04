package com.ninemoonsmusic.dbmeter.domain.analytics

import com.ninemoonsmusic.dbmeter.domain.model.MeasurementSample
import kotlin.math.log10
import kotlin.math.pow

/**
 * Computes Equivalent Continuous Sound Level (LAeq / Leq) via logarithmic energy averaging:
 *
 * LAeq = 10 * log10( sum(delta_t[i] * 10^(L[i] / 10)) / sum(delta_t[i]) )
 *
 * Invalid samples (NaN, infinity, non-positive durations, or non-finite values) are excluded.
 */
object LeqCalculator {

    private const val MIN_VALID_DB = -20.0f
    private const val MAX_VALID_DB = 180.0f

    fun calculate(samples: List<MeasurementSample>): Float? {
        if (samples.isEmpty()) return null

        var totalDurationMs = 0.0
        var totalEnergyWeighted = 0.0

        for (sample in samples) {
            val db = sample.db
            val dt = sample.sampleIntervalMs
            if (!db.isFinite() || dt <= 0L || db < MIN_VALID_DB || db > MAX_VALID_DB) {
                continue
            }
            val linearPower = 10.0.pow(db.toDouble() / 10.0)
            if (!linearPower.isFinite()) continue
            totalDurationMs += dt.toDouble()
            totalEnergyWeighted += dt.toDouble() * linearPower
        }

        if (totalDurationMs <= 0.0 || totalEnergyWeighted <= 0.0) {
            return null
        }

        val leq = 10.0 * log10(totalEnergyWeighted / totalDurationMs)
        return if (leq.isFinite()) leq.toFloat() else null
    }
}

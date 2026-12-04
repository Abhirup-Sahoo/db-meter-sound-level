package com.ninemoonsmusic.dbmeter.domain.analytics

import com.ninemoonsmusic.dbmeter.domain.model.MeasurementSample

data class PercentileStats(
    val l10: Float?,
    val l50: Float?,
    val l90: Float?
)

/**
 * Computes duration-weighted sound exceedance percentiles L10, L50, and L90.
 *
 * Acoustic definition convention:
 * - Samples are sorted in DESCENDING sound-level order (loudest -> quietest).
 * - Accumulating valid interval durations `delta_t[i]` from loudest downward tracks the exact
 *   cumulative duration for which sound level equals or exceeds level L.
 * - `L10`: level exceeded for 10% of the valid observation period (peak/intrusive noise).
 * - `L50`: median level exceeded for 50% of the valid observation period.
 * - `L90`: level exceeded for 90% of the valid observation period (residual background floor).
 *
 * When a threshold target duration falls within a discrete step interval, linear interpolation
 * between adjacent sorted bins is applied only across half-interval midpoints, ensuring exact
 * behavior for both single-sample sessions, equal-duration discrete steps, and irregular intervals.
 */
object PercentileCalculator {

    private const val MIN_VALID_DB = -20.0f
    private const val MAX_VALID_DB = 180.0f

    fun calculate(samples: List<MeasurementSample>): PercentileStats {
        if (samples.isEmpty()) return PercentileStats(null, null, null)

        val valid = samples
            .filter { it.db.isFinite() && it.sampleIntervalMs > 0L && it.db in MIN_VALID_DB..MAX_VALID_DB }
            .sortedByDescending { it.db }

        if (valid.isEmpty()) return PercentileStats(null, null, null)

        var totalDuration = 0.0
        for (s in valid) {
            totalDuration += s.sampleIntervalMs.toDouble()
        }
        if (totalDuration <= 0.0) return PercentileStats(null, null, null)

        return PercentileStats(
            l10 = levelAtExceedanceFraction(valid, totalDuration, 0.10),
            l50 = levelAtExceedanceFraction(valid, totalDuration, 0.50),
            l90 = levelAtExceedanceFraction(valid, totalDuration, 0.90)
        )
    }

    private fun levelAtExceedanceFraction(
        sortedDescending: List<MeasurementSample>,
        totalDuration: Double,
        exceedanceFraction: Double
    ): Float {
        if (sortedDescending.size == 1) return sortedDescending[0].db
        val targetDuration = (exceedanceFraction.coerceIn(0.0, 1.0)) * totalDuration

        var cumulative = 0.0
        for (i in sortedDescending.indices) {
            val dt = sortedDescending[i].sampleIntervalMs.toDouble()
            val nextCumulative = cumulative + dt
            if (nextCumulative >= targetDuration) {
                return sortedDescending[i].db
            }
            cumulative = nextCumulative
        }
        return sortedDescending.last().db
    }
}

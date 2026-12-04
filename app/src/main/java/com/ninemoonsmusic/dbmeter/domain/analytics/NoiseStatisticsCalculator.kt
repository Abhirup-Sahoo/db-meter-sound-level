package com.ninemoonsmusic.dbmeter.domain.analytics

import com.ninemoonsmusic.dbmeter.domain.model.MeasurementSample
import com.ninemoonsmusic.dbmeter.domain.model.NoiseAnalyticsSummary

/**
 * Computes complete acoustic session statistics from recorded [MeasurementSample] records.
 */
object NoiseStatisticsCalculator {

    private const val MIN_VALID_DB = -20.0f
    private const val MAX_VALID_DB = 180.0f

    fun calculate(
        samples: List<MeasurementSample>,
        observedPeakDb: Float? = null
    ): NoiseAnalyticsSummary {
        if (samples.isEmpty()) {
            return NoiseAnalyticsSummary(
                peakDb = observedPeakDb?.takeIf { it.isFinite() && it > 0f } ?: 0.0f
            )
        }

        val valid = ArrayList<MeasurementSample>(samples.size)
        var lmin = Float.MAX_VALUE
        var lmax = -Float.MAX_VALUE
        var weightedSum = 0.0
        var totalDurationMs = 0L

        for (s in samples) {
            if (!s.db.isFinite() || s.sampleIntervalMs <= 0L || s.db < MIN_VALID_DB || s.db > MAX_VALID_DB) {
                continue
            }
            valid.add(s)
            if (s.db < lmin) lmin = s.db
            if (s.db > lmax) lmax = s.db
            weightedSum += s.db.toDouble() * s.sampleIntervalMs.toDouble()
            totalDurationMs += s.sampleIntervalMs
        }

        if (valid.isEmpty() || totalDurationMs <= 0L) {
            return NoiseAnalyticsSummary(
                sampleCount = samples.size,
                validSampleCount = 0,
                peakDb = observedPeakDb?.takeIf { it.isFinite() && it > 0f } ?: 0.0f
            )
        }

        val laeq = LeqCalculator.calculate(valid)
        val percentiles = PercentileCalculator.calculate(valid)
        val averageDb = (weightedSum / totalDurationMs.toDouble()).toFloat()
        val effectivePeak = maxOf(
            lmax,
            observedPeakDb?.takeIf { it.isFinite() && it in MIN_VALID_DB..MAX_VALID_DB } ?: lmax
        )

        return NoiseAnalyticsSummary(
            laeqDb = laeq,
            lmaxDb = lmax,
            lminDb = lmin,
            l10Db = percentiles.l10,
            l50Db = percentiles.l50,
            l90Db = percentiles.l90,
            averageDb = averageDb,
            peakDb = effectivePeak,
            durationMs = totalDurationMs,
            sampleCount = samples.size,
            validSampleCount = valid.size
        )
    }
}

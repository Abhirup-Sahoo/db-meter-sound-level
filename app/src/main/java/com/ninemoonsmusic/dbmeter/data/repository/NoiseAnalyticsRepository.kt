package com.ninemoonsmusic.dbmeter.data.repository

import com.ninemoonsmusic.dbmeter.domain.analytics.NoiseStatisticsCalculator
import com.ninemoonsmusic.dbmeter.domain.model.MeasurementSample
import com.ninemoonsmusic.dbmeter.domain.model.NoiseAnalyticsSummary
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.log10
import kotlin.math.pow

/**
 * Holds the active measurement session's time-weighted sample stream and energy-averaged
 * analytics summary (`LAeq`, `Lmax`, `Lmin`, `L10`, `L50`, `L90`, peak, duration).
 */
class NoiseAnalyticsRepository private constructor() {

    private val lock = Any()
    private val samples = ArrayList<MeasurementSample>(2048)
    private var observedPeakDb = 0.0f
    private var lastSummaryPublishMs = 0L

    private val _liveSummary = MutableStateFlow(NoiseAnalyticsSummary())
    val liveSummary: StateFlow<NoiseAnalyticsSummary> = _liveSummary.asStateFlow()

    private val _liveSamples = MutableStateFlow<List<MeasurementSample>>(emptyList())
    val liveSamples: StateFlow<List<MeasurementSample>> = _liveSamples.asStateFlow()

    fun recordSample(sample: MeasurementSample, instantaneousPeakDb: Float, forcePublish: Boolean = false) {
        if (!sample.db.isFinite() || sample.sampleIntervalMs <= 0L) return

        var snapshotSummary: NoiseAnalyticsSummary? = null
        var snapshotList: List<MeasurementSample>? = null

        synchronized(lock) {
            if (instantaneousPeakDb.isFinite() && instantaneousPeakDb > observedPeakDb) {
                observedPeakDb = instantaneousPeakDb
            }
            samples.add(sample)
            if (samples.size > MAX_IN_MEMORY_SAMPLES) {
                compactOlderPairsLocked()
            }
            val now = sample.timestampMs
            if (forcePublish || now - lastSummaryPublishMs >= SUMMARY_PUBLISH_INTERVAL_MS || samples.size <= 2) {
                lastSummaryPublishMs = now
                snapshotList = samples.toList()
                snapshotSummary = NoiseStatisticsCalculator.calculate(snapshotList!!, observedPeakDb)
            }
        }

        if (snapshotSummary != null && snapshotList != null) {
            _liveSamples.value = snapshotList!!
            _liveSummary.value = snapshotSummary!!
        }
    }

    fun getCurrentSamplesSnapshot(): List<MeasurementSample> = synchronized(lock) {
        samples.toList()
    }

    fun getCurrentSummary(): NoiseAnalyticsSummary = synchronized(lock) {
        NoiseStatisticsCalculator.calculate(samples.toList(), observedPeakDb)
    }

    fun publishLatestSummary() {
        val (snap, list) = synchronized(lock) {
            val copy = samples.toList()
            NoiseStatisticsCalculator.calculate(copy, observedPeakDb) to copy
        }
        _liveSamples.value = list
        _liveSummary.value = snap
    }

    fun resetSession() {
        synchronized(lock) {
            samples.clear()
            observedPeakDb = 0.0f
            lastSummaryPublishMs = 0L
        }
        _liveSamples.value = emptyList()
        _liveSummary.value = NoiseAnalyticsSummary()
    }

    /**
     * Energy-merges the oldest half of samples in pairs when long-running sessions exceed
     * [MAX_IN_MEMORY_SAMPLES], keeping exact total duration and exact LAeq invariant.
     */
    private fun compactOlderPairsLocked() {
        val compactCount = samples.size / 2
        if (compactCount < 2) return
        val compacted = ArrayList<MeasurementSample>(samples.size - compactCount / 2)
        var i = 0
        while (i + 1 < compactCount) {
            val a = samples[i]
            val b = samples[i + 1]
            val dtSum = a.sampleIntervalMs + b.sampleIntervalMs
            val eWeighted = (a.sampleIntervalMs * 10.0.pow(a.db / 10.0) +
                b.sampleIntervalMs * 10.0.pow(b.db / 10.0)) / dtSum.toDouble()
            val mergedDb = (10.0 * log10(eWeighted)).toFloat()
            compacted.add(
                a.copy(
                    db = mergedDb,
                    sampleIntervalMs = dtSum,
                    elapsedTimeMs = b.elapsedTimeMs
                )
            )
            i += 2
        }
        while (i < samples.size) {
            compacted.add(samples[i])
            i++
        }
        samples.clear()
        samples.addAll(compacted)
    }

    companion object {
        private const val MAX_IN_MEMORY_SAMPLES = 36000
        private const val SUMMARY_PUBLISH_INTERVAL_MS = 500L

        @Volatile
        private var instance: NoiseAnalyticsRepository? = null

        fun getInstance(): NoiseAnalyticsRepository =
            instance ?: synchronized(this) {
                instance ?: NoiseAnalyticsRepository().also { instance = it }
            }
    }
}

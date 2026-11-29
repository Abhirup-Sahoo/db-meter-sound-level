package com.ninemoonsmusic.dbmeter.data.repository

import com.ninemoonsmusic.dbmeter.data.audio.AudioProcessingEngine
import com.ninemoonsmusic.dbmeter.domain.model.HistorySample
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class HistoryPeriod(val seconds: Int, val label: String) {
    ONE_MINUTE(60, "1 min"),
    FIVE_MINUTES(300, "5 min"),
    FIFTEEN_MINUTES(900, "15 min")
}

data class HistoryWindowStats(
    val currentDb: Float = 0.0f,
    val minDb: Float = 0.0f,
    val avgDb: Float = 0.0f,
    val maxDb: Float = 0.0f,
    val count: Int = 0
)

class SoundHistoryRepository private constructor() {
    private val maxCapacity: Int = 900
    private val buffer: ArrayDeque<HistorySample> = ArrayDeque(maxCapacity)
    private val lock = Any()
    private val _updateTrigger: MutableStateFlow<Long> = MutableStateFlow(0L)
    val updateTrigger: StateFlow<Long> = _updateTrigger.asStateFlow()

    fun addSample(db: Float, timestampMs: Long = System.currentTimeMillis()) {
        if (db <= AudioProcessingEngine.MIN_DB) return
        val sample = HistorySample(timestampMs, db)
        synchronized(lock) {
            if (buffer.size >= maxCapacity) {
                buffer.removeFirst()
            }
            buffer.addLast(sample)
        }
        _updateTrigger.value = timestampMs
    }

    fun getSamplesForWindow(seconds: Int, nowMs: Long = System.currentTimeMillis()): List<HistorySample> {
        val cutoffMs = nowMs - (seconds * 1000L)
        synchronized(lock) {
            return buffer.filter { it.timestampMs >= cutoffMs }
        }
    }

    fun getStatsForWindow(seconds: Int, nowMs: Long = System.currentTimeMillis()): HistoryWindowStats {
        val samples = getSamplesForWindow(seconds, nowMs)
        if (samples.isEmpty()) {
            return HistoryWindowStats()
        }
        var min = Float.MAX_VALUE
        var max = 0.0f
        var sum = 0.0
        for (s in samples) {
            if (s.db < min) min = s.db
            if (s.db > max) max = s.db
            sum += s.db.toDouble()
        }
        val avg = (sum / samples.size).toFloat()
        val current = samples.last().db
        return HistoryWindowStats(
            currentDb = current,
            minDb = if (min == Float.MAX_VALUE) 0.0f else min,
            avgDb = avg,
            maxDb = max,
            count = samples.size
        )
    }

    fun clear() {
        synchronized(lock) {
            buffer.clear()
        }
        _updateTrigger.value = System.currentTimeMillis()
    }

    companion object {
        @Volatile
        private var instance: SoundHistoryRepository? = null

        fun getInstance(): SoundHistoryRepository {
            return instance ?: synchronized(this) {
                instance ?: SoundHistoryRepository().also { instance = it }
            }
        }
    }
}

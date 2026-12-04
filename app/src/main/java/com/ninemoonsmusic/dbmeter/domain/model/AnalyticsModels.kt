package com.ninemoonsmusic.dbmeter.domain.model

data class MeasurementSample(
    val timestampMs: Long,
    val elapsedTimeMs: Long,
    val db: Float,
    val sampleIntervalMs: Long,
    val calibrationOffset: Float,
    val responseSpeedName: String,
    val weightingModeCode: String
)

data class NoiseAnalyticsSummary(
    val laeqDb: Float? = null,
    val lmaxDb: Float = 0.0f,
    val lminDb: Float = 0.0f,
    val l10Db: Float? = null,
    val l50Db: Float? = null,
    val l90Db: Float? = null,
    val averageDb: Float = 0.0f,
    val peakDb: Float = 0.0f,
    val durationMs: Long = 0L,
    val sampleCount: Int = 0,
    val validSampleCount: Int = 0
)

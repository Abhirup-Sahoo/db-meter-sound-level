package com.ninemoonsmusic.dbmeter.domain.model

import java.util.UUID

data class SavedSession(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val timestampMs: Long = System.currentTimeMillis(),
    val durationSeconds: Long,
    val minDb: Float,
    val avgDb: Float,
    val maxDb: Float,
    val notes: String = "",
    val laeqDb: Float? = null,
    val l10Db: Float? = null,
    val l50Db: Float? = null,
    val l90Db: Float? = null,
    val peakDb: Float? = null,
    val sampleCount: Int = 0,
    val calibrationOffsetDb: Float = 0.0f,
    val responseSpeedName: String? = null,
    val weightingModeCode: String = "Z",
    val hasTimeSeries: Boolean = false
)

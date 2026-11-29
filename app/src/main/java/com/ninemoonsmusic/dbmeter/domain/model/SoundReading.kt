package com.ninemoonsmusic.dbmeter.domain.model

data class SoundReading(
    val currentDb: Float = 0.0f,
    val minDb: Float = 0.0f,
    val maxDb: Float = 0.0f,
    val avgDb: Float = 0.0f,
    val timestampMs: Long = System.currentTimeMillis(),
    val category: NoiseCategory = NoiseCategory.VERY_QUIET
)

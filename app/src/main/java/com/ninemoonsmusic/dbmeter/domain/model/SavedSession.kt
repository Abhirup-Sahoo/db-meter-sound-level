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
    val notes: String = ""
)

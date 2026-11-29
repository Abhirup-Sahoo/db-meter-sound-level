package com.ninemoonsmusic.dbmeter.domain.model

import androidx.compose.ui.graphics.Color
import com.ninemoonsmusic.dbmeter.data.audio.AudioProcessingEngine

enum class NoiseCategory(
    val title: String,
    val description: String,
    val minDb: Float,
    val maxDb: Float,
    val colorArgb: Long,
    val safetyAdvice: String
) {
    VERY_QUIET("Very Quiet", "Whisper, rustling leaves, recording studio", AudioProcessingEngine.MIN_DB, 35.0f, 0xFF00E5FF, "Safe acoustic environment. Extremely quiet."),
    QUIET("Quiet", "Library, calm residential area, quiet bedroom", 35.0f, 50.0f, 0xFF00B0FF, "Safe acoustic level. Ideal for concentration and rest."),
    MODERATE("Moderate", "Quiet office, moderate rainfall, refrigerator hum", 50.0f, 65.0f, 0xFF00E676, "Safe acoustic level. Typical indoor environment."),
    NORMAL("Normal", "Normal conversation, background TV, dishwasher", 65.0f, 75.0f, 0xFFFFD700, "Safe level. Normal daily conversational sound."),
    LOUD("Loud", "Busy street traffic, alarm clock, noisy restaurant", 75.0f, 85.0f, 0xFFFF9100, "Prolonged exposure over 8 hours can cause mild fatigue."),
    VERY_LOUD("Very Loud", "Heavy city traffic, food blender, lawn mower", 85.0f, 100.0f, 0xFFFF3D00, "Hearing damage possible with prolonged exposure. Consider protection."),
    DANGEROUS("Hazardous", "Rock concert, siren, power tools, jet takeoff", 100.0f, 140.0f, 0xFFD50000, "Hazardous noise level! Immediate hearing protection strongly advised.");

    val color: Color
        get() = Color(colorArgb)

    companion object {
        fun fromDb(db: Float): NoiseCategory {
            return when {
                db < 35.0f -> VERY_QUIET
                db < 50.0f -> QUIET
                db < 65.0f -> MODERATE
                db < 75.0f -> NORMAL
                db < 85.0f -> LOUD
                db < 100.0f -> VERY_LOUD
                else -> DANGEROUS
            }
        }
    }
}

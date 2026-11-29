package com.ninemoonsmusic.dbmeter.domain.model

enum class ResponseSpeed(
    val displayName: String,
    val timeConstantMs: Long,
    val description: String
) {
    FAST("Fast (125 ms)", 125L, "Standard fast time weighting for fluctuating sound"),
    SLOW("Slow (1000 ms)", 1000L, "Standard slow time weighting for steady ambient average")
}

enum class ThemeMode(val displayName: String) {
    SYSTEM("Follow System"),
    DARK("Dark Mode"),
    LIGHT("Light Mode")
}

data class UserPreferences(
    val calibrationOffset: Float = 0.0f,
    val responseSpeed: ResponseSpeed = ResponseSpeed.FAST,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val keepScreenOn: Boolean = true,
    val showGraphGrid: Boolean = true,
    val alertEnabled: Boolean = false,
    val alertThresholdDb: Float = 80.0f,
    val alertVibrationEnabled: Boolean = true,
    val alertCooldownSeconds: Int = 5,
    val autoCheckUpdates: Boolean = true,
    val lastUpdateCheckTimestamp: Long = 0L,
    val lastUpdateCheckStatus: String = "Not checked yet",
    val lastAcknowledgedVersionCode: Int = 0,
    val updateSourceUrl: String = "",
    val updateChannel: String = "Beta"
)

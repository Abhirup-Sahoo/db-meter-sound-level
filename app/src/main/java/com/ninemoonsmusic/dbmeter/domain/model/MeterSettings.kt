package com.ninemoonsmusic.dbmeter.domain.model

enum class ResponseSpeed(
    val displayName: String,
    val timeConstantMs: Long,
    val description: String
) {
    FAST("Fast (125 ms)", 125L, "Standard fast time weighting for fluctuating sound"),
    SLOW("Slow (1000 ms)", 1000L, "Standard slow time weighting for steady ambient average")
}

enum class WeightingMode(
    val code: String,
    val displayName: String,
    val unitLabel: String
) {
    Z_WEIGHTED("Z", "Z-Weighting (Unweighted)", "dBZ (Est.)"),
    A_WEIGHTED("A", "A-Weighting (IEC dBA)", "dBA (Est.)");

    companion object {
        fun fromCode(code: String?): WeightingMode =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: Z_WEIGHTED
    }
}

enum class ThemeMode(val displayName: String) {
    SYSTEM("Follow System"),
    DARK("Dark Mode"),
    LIGHT("Light Mode")
}

data class UserPreferences(
    val calibrationOffset: Float = 0.0f,
    val responseSpeed: ResponseSpeed = ResponseSpeed.FAST,
    val weightingMode: WeightingMode = WeightingMode.Z_WEIGHTED,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val keepScreenOn: Boolean = true,
    val showGraphGrid: Boolean = true,
    val hideWidgetMeasurements: Boolean = false,
    val alertEnabled: Boolean = false,
    val alertThresholdDb: Float = 80.0f,
    val alertVibrationEnabled: Boolean = true,
    val alertCooldownSeconds: Int = 5,
    val autoCheckUpdates: Boolean = true,
    val lastUpdateCheckTimestamp: Long = 0L,
    val lastUpdateCheckStatus: String = "Not checked yet",
    val lastAcknowledgedVersionCode: Int = 0,
    val updateChannel: String = "Release",
    val newsNotificationsEnabled: Boolean = true,
    val newsNotificationPermissionPrompted: Boolean = false
)

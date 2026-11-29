package com.ninemoonsmusic.dbmeter.domain.alert

import com.ninemoonsmusic.dbmeter.data.audio.AudioProcessingEngine

data class AlertEvent(
    val isAlertActive: Boolean = false,
    val shouldVibrate: Boolean = false,
    val currentDb: Float = 0.0f,
    val thresholdDb: Float = 0.0f
)

class AlertDetector(
    private val debouncePeriodMs: Long = 500L
) {
    private var breachStartTimeMs: Long? = null
    private var lastVibrationTimeMs: Long = 0L
    var isAlertActive: Boolean = false
        private set

    fun processReading(
        currentDb: Float,
        thresholdDb: Float,
        alertEnabled: Boolean,
        vibrationEnabled: Boolean,
        cooldownSeconds: Int,
        nowMs: Long = System.currentTimeMillis()
    ): AlertEvent {
        if (!alertEnabled || currentDb <= AudioProcessingEngine.MIN_DB) {
            reset()
            return AlertEvent(
                isAlertActive = false,
                shouldVibrate = false,
                currentDb = currentDb,
                thresholdDb = thresholdDb
            )
        }

        if (currentDb >= thresholdDb) {
            if (breachStartTimeMs == null) {
                breachStartTimeMs = nowMs
            }
            val breachDuration = nowMs - (breachStartTimeMs ?: nowMs)
            if (breachDuration >= debouncePeriodMs) {
                isAlertActive = true
                var shouldVibrate = false
                val cooldownMs = cooldownSeconds * 1000L
                if (vibrationEnabled && (lastVibrationTimeMs == 0L || nowMs - lastVibrationTimeMs >= cooldownMs)) {
                    lastVibrationTimeMs = nowMs
                    shouldVibrate = true
                }
                return AlertEvent(
                    isAlertActive = true,
                    shouldVibrate = shouldVibrate,
                    currentDb = currentDb,
                    thresholdDb = thresholdDb
                )
            }
        } else {
            breachStartTimeMs = null
            isAlertActive = false
        }

        return AlertEvent(
            isAlertActive = isAlertActive,
            shouldVibrate = false,
            currentDb = currentDb,
            thresholdDb = thresholdDb
        )
    }

    fun reset() {
        breachStartTimeMs = null
        isAlertActive = false
        lastVibrationTimeMs = 0L
    }
}

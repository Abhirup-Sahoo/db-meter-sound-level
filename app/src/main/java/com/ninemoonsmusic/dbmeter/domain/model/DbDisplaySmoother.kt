package com.ninemoonsmusic.dbmeter.domain.model

import kotlin.math.exp

/**
 * Pure presentation-only time-based EMA smoother for live dB readouts.
 *
 * - Never alters raw measurement samples, history, analytics, or calibration calculations.
 * - Initializes immediately on the first valid reading (no fake ramp from 0.0 dB).
 * - Uses faster attack than release so sudden peaks respond promptly while minor jitter stays calm.
 * - Resets cleanly to null when idle, paused, stopped, or permission-denied.
 */
class DbDisplaySmoother(
    private val attackTauMs: Double = 110.0,
    private val releaseTauMs: Double = 240.0
) {
    var displayedDb: Float? = null
        private set

    private var lastTimestampMs: Long = 0L

    fun update(
        targetDb: Float?,
        timestampMs: Long,
        reducedMotion: Boolean = false
    ): Float? {
        if (targetDb == null || !targetDb.isFinite() || targetDb <= 0f) {
            reset()
            return null
        }

        val current = displayedDb
        if (current == null || reducedMotion || lastTimestampMs <= 0L) {
            displayedDb = targetDb
            lastTimestampMs = timestampMs
            return targetDb
        }

        val dtMs = (timestampMs - lastTimestampMs).coerceIn(0L, 1_000L).toDouble()
        lastTimestampMs = timestampMs
        if (dtMs <= 0.0) {
            return current
        }

        val tau = if (targetDb > current) attackTauMs else releaseTauMs
        val alpha = (1.0 - exp(-dtMs / tau.coerceAtLeast(1.0))).coerceIn(0.0, 1.0)
        val next = (current + (targetDb - current) * alpha).toFloat()
        displayedDb = if (kotlin.math.abs(targetDb - next) < 0.05f) targetDb else next
        return displayedDb
    }

    fun reset() {
        displayedDb = null
        lastTimestampMs = 0L
    }
}

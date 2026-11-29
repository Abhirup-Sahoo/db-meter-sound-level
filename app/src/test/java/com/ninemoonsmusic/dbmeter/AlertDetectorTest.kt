package com.ninemoonsmusic.dbmeter

import com.ninemoonsmusic.dbmeter.domain.alert.AlertDetector
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class AlertDetectorTest {

    private lateinit var detector: AlertDetector

    @Before
    fun setUp() {
        detector = AlertDetector(debouncePeriodMs = 500L)
    }

    @Test
    fun testAlertDisabled_neverTriggers() {
        val event = detector.processReading(
            currentDb = 95.0f,
            thresholdDb = 80.0f,
            alertEnabled = false,
            vibrationEnabled = true,
            cooldownSeconds = 2,
            nowMs = 1000L
        )
        assertFalse(event.isAlertActive)
        assertFalse(event.shouldVibrate)
    }

    @Test
    fun testBelowThreshold_doesNotTrigger() {
        val event = detector.processReading(
            currentDb = 75.0f,
            thresholdDb = 80.0f,
            alertEnabled = true,
            vibrationEnabled = true,
            cooldownSeconds = 2,
            nowMs = 1000L
        )
        assertFalse(event.isAlertActive)
        assertFalse(event.shouldVibrate)
    }

    @Test
    fun testDebounce_requiresSustainedBreach() {
        // First reading above threshold: starts timer, not yet debounced (500ms required)
        val event1 = detector.processReading(
            currentDb = 85.0f,
            thresholdDb = 80.0f,
            alertEnabled = true,
            vibrationEnabled = true,
            cooldownSeconds = 2,
            nowMs = 1000L
        )
        assertFalse("Should not alert immediately before debounce", event1.isAlertActive)

        // Reading at +200ms: still under 500ms debounce
        val event2 = detector.processReading(
            currentDb = 86.0f,
            thresholdDb = 80.0f,
            alertEnabled = true,
            vibrationEnabled = true,
            cooldownSeconds = 2,
            nowMs = 1200L
        )
        assertFalse("Should not alert at 200ms", event2.isAlertActive)

        // Reading at +500ms: debounce met -> trigger alert & vibration
        val event3 = detector.processReading(
            currentDb = 87.0f,
            thresholdDb = 80.0f,
            alertEnabled = true,
            vibrationEnabled = true,
            cooldownSeconds = 2,
            nowMs = 1500L
        )
        assertTrue("Should be active after debounce", event3.isAlertActive)
        assertTrue("Should vibrate on first alert", event3.shouldVibrate)
    }

    @Test
    fun testVibrationCooldown() {
        // Breach and debounce satisfied
        detector.processReading(
            currentDb = 90.0f,
            thresholdDb = 80.0f,
            alertEnabled = true,
            vibrationEnabled = true,
            cooldownSeconds = 2,
            nowMs = 1000L
        )
        val eventAlert = detector.processReading(
            currentDb = 90.0f,
            thresholdDb = 80.0f,
            alertEnabled = true,
            vibrationEnabled = true,
            cooldownSeconds = 2,
            nowMs = 1500L
        )
        assertTrue(eventAlert.isAlertActive)
        assertTrue(eventAlert.shouldVibrate)

        // Reading 1 second later (within 2s cooldown) -> still active alert, but vibration suppressed
        val eventCooldown = detector.processReading(
            currentDb = 90.0f,
            thresholdDb = 80.0f,
            alertEnabled = true,
            vibrationEnabled = true,
            cooldownSeconds = 2,
            nowMs = 2500L
        )
        assertTrue(eventCooldown.isAlertActive)
        assertFalse("Vibration should be suppressed during cooldown", eventCooldown.shouldVibrate)

        // Reading 2.5 seconds later (after cooldown) -> should vibrate again
        val eventAfterCooldown = detector.processReading(
            currentDb = 90.0f,
            thresholdDb = 80.0f,
            alertEnabled = true,
            vibrationEnabled = true,
            cooldownSeconds = 2,
            nowMs = 4000L
        )
        assertTrue(eventAfterCooldown.isAlertActive)
        assertTrue("Vibration should trigger after cooldown expires", eventAfterCooldown.shouldVibrate)
    }

    @Test
    fun testDropBelowThreshold_clearsAlert() {
        detector.processReading(85f, 80f, true, true, 2, 1000L)
        detector.processReading(85f, 80f, true, true, 2, 1500L)
        assertTrue(detector.isAlertActive)

        // Reading drops below threshold
        val eventClear = detector.processReading(70f, 80f, true, true, 2, 2000L)
        assertFalse(eventClear.isAlertActive)
        assertFalse(detector.isAlertActive)
    }
}

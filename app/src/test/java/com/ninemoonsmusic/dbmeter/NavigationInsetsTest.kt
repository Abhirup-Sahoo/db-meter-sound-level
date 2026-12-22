package com.ninemoonsmusic.dbmeter

import com.ninemoonsmusic.dbmeter.ui.computeBottomDockClearance
import org.junit.Assert.assertEquals
import org.junit.Test

class NavigationInsetsTest {

    @Test
    fun usesMeasuredDockHeightWhenLargerThanFallback() {
        // 3-button nav (48dp) + dock (66dp) + padding (20dp) = 134dp; + 16dp breathing gap = 150dp
        val clearance = computeBottomDockClearance(
            measuredDockHeightDp = 134f,
            fallbackDockHeightDp = 110f,
            breathingGapDp = 16f
        )
        assertEquals(150f, clearance, 0.01f)
    }

    @Test
    fun fallsBackCleanlyBeforeFirstMeasure() {
        // Gesture nav (24dp) + dock (66dp) + padding (20dp) = 110dp; + 16dp = 126dp
        val clearance = computeBottomDockClearance(
            measuredDockHeightDp = null,
            fallbackDockHeightDp = 110f,
            breathingGapDp = 16f
        )
        assertEquals(126f, clearance, 0.01f)
    }

    @Test
    fun protectsAgainstUnderMeasuredOrInvalidHeights() {
        val clearance = computeBottomDockClearance(
            measuredDockHeightDp = Float.NaN,
            fallbackDockHeightDp = 110f,
            breathingGapDp = 16f
        )
        assertEquals(126f, clearance, 0.01f)

        val underMeasured = computeBottomDockClearance(
            measuredDockHeightDp = 40f,
            fallbackDockHeightDp = 110f,
            breathingGapDp = 16f
        )
        assertEquals(126f, underMeasured, 0.01f)
    }
}

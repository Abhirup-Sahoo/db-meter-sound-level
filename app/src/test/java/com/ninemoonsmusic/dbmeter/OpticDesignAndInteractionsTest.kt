package com.ninemoonsmusic.dbmeter

import com.ninemoonsmusic.dbmeter.data.update.DownloadPhase
import com.ninemoonsmusic.dbmeter.data.update.MonotonicProgressTracker
import com.ninemoonsmusic.dbmeter.domain.model.ThemeMode
import com.ninemoonsmusic.dbmeter.ui.components.OpticInteractionPolicy
import com.ninemoonsmusic.dbmeter.ui.components.OpticSurfaceStyle
import com.ninemoonsmusic.dbmeter.ui.glass.OpticTokens
import com.ninemoonsmusic.dbmeter.ui.glass.activeGlassTierNameForApi
import com.ninemoonsmusic.dbmeter.ui.viewmodel.DownloadSessionCoordinator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Deterministic JVM verification suite for Smoked Optical Glass II (OPTIC) design tokens,
 * rendering fallback compatibility, and the eight UI micro-interactions.
 */
class OpticDesignAndInteractionsTest {

    @Test
    fun `optic design tokens expose valid dark light and motion invariants`() {
        assertTrue(OpticTokens.MotionFastMs in 120..220)
        assertTrue(OpticTokens.MotionMediumMs in 200..300)
        assertTrue(OpticTokens.HoldToDeleteDurationMs >= 650L)
        assertTrue(OpticTokens.SearchDebounceMs in 100L..350L)
        assertTrue(OpticTokens.DarkShadowAlpha > OpticTokens.LightShadowAlpha)
    }

    @Test
    fun `glass tier fallback selection preserves API 24 to 33+ compatibility`() {
        assertTrue(activeGlassTierNameForApi(24).contains("Multi-Pass Translucent Fallback"))
        assertTrue(activeGlassTierNameForApi(30).contains("Multi-Pass Translucent Fallback"))
        assertTrue(activeGlassTierNameForApi(31).contains("RenderEffect Frosted Fallback"))
        assertTrue(activeGlassTierNameForApi(32).contains("RenderEffect Frosted Fallback"))
        assertTrue(activeGlassTierNameForApi(33).contains("GPU AGSL Optical Glass"))
    }

    @Test
    fun `liquid copy rejects idle placeholders NaN Infinity and non positive values`() {
        assertFalse(OpticInteractionPolicy.isCopyableDisplayText(null))
        assertFalse(OpticInteractionPolicy.isCopyableDisplayText(""))
        assertFalse(OpticInteractionPolicy.isCopyableDisplayText("   "))
        assertFalse(OpticInteractionPolicy.isCopyableDisplayText("--"))
        assertFalse(OpticInteractionPolicy.isCopyableDisplayText("-- dB"))
        assertFalse(OpticInteractionPolicy.isCopyableDisplayText("--.- dB"))
        assertFalse(OpticInteractionPolicy.isCopyableDisplayText("NaN"))
        assertFalse(OpticInteractionPolicy.isCopyableDisplayText("Infinity dB"))

        assertTrue(OpticInteractionPolicy.isCopyableDisplayText("62.4 dB"))
        assertTrue(OpticInteractionPolicy.isCopyableDisplayText("48.0"))
    }

    @Test
    fun `liquid copy formats valid db metrics and full analytics summary safely`() {
        assertNull(OpticInteractionPolicy.formatCopyableDbValue(0.0f, hasValidMeasurement = false))
        assertNull(OpticInteractionPolicy.formatCopyableDbValue(62.3f, hasValidMeasurement = false))
        assertNull(OpticInteractionPolicy.formatCopyableDbValue(Float.NaN, hasValidMeasurement = true))
        assertEquals("64.2 dB", OpticInteractionPolicy.formatCopyableDbValue(64.2f, hasValidMeasurement = true))
        assertEquals(
            "MIN: 41.5 dB",
            OpticInteractionPolicy.formatCopyableDbValue(41.5f, hasValidMeasurement = true, prefix = "MIN")
        )

        assertNull(
            OpticInteractionPolicy.formatAnalyticsSummaryCopy(
                sessionTitle = "Empty",
                laeqDb = 0f,
                minDb = 0f,
                avgDb = 0f,
                maxDb = 0f,
                peakDb = 0f,
                sampleCount = 0
            )
        )

        val formatted = OpticInteractionPolicy.formatAnalyticsSummaryCopy(
            sessionTitle = "Office Test",
            laeqDb = 63.4f,
            minDb = 50.2f,
            avgDb = 61.1f,
            maxDb = 72.8f,
            peakDb = 78.4f,
            sampleCount = 120
        )
        assertNotNull(formatted)
        assertTrue(formatted!!.contains("Office Test"))
        assertTrue(formatted.contains("LAeq 63.4 dB"))
        assertTrue(formatted.contains("Lmin 50.2 dB"))
        assertTrue(formatted.contains("Avg 61.1 dB"))
        assertTrue(formatted.contains("Lmax 72.8 dB"))
        assertTrue(formatted.contains("Peak 78.4 dB"))
    }

    @Test
    fun `hold to delete requires full duration and cancels safely on early release`() {
        assertEquals(0f, OpticInteractionPolicy.computeHoldProgressFraction(0L, 750L), 0.0001f)
        assertFalse(OpticInteractionPolicy.isHoldActionTriggered(0L, 750L))

        val midFraction = OpticInteractionPolicy.computeHoldProgressFraction(375L, 750L)
        assertEquals(0.5f, midFraction, 0.01f)
        assertFalse(OpticInteractionPolicy.isHoldActionTriggered(375L, 750L))
        assertFalse(OpticInteractionPolicy.isHoldActionTriggered(749L, 750L))

        assertTrue(OpticInteractionPolicy.isHoldActionTriggered(750L, 750L))
        assertEquals(1f, OpticInteractionPolicy.computeHoldProgressFraction(1100L, 750L), 0.0001f)
        assertTrue(OpticInteractionPolicy.isHoldActionTriggered(1100L, 750L))
    }

    @Test
    fun `live search matches multi token queries across fields case insensitively without nulls throwing`() {
        assertTrue(OpticInteractionPolicy.matchesSearchQuery("", "Traffic Study", null))
        assertTrue(OpticInteractionPolicy.matchesSearchQuery("   ", "WHO Report", "EU"))
        assertTrue(
            OpticInteractionPolicy.matchesSearchQuery(
                "who urban",
                "World Health Organization Urban Noise Guidelines",
                null,
                "WHO Environmental Noise"
            )
        )
        assertFalse(
            OpticInteractionPolicy.matchesSearchQuery(
                "who underwater",
                "World Health Organization Urban Noise Guidelines",
                "European cities"
            )
        )
    }

    @Test
    fun `magnetic save prevents empty saves concurrent saves and duplicate identical snapshots`() {
        val fp1 = OpticInteractionPolicy.buildSessionFingerprint(42L, 12, 48.1f, 59.4f, 70.2f)
        val fp2 = OpticInteractionPolicy.buildSessionFingerprint(55L, 16, 48.1f, 60.0f, 71.0f)

        assertFalse(
            OpticInteractionPolicy.canSaveSessionSnapshot(
                sampleCount = 0L,
                isCurrentlySaving = false,
                lastSavedFingerprint = null,
                currentFingerprint = fp1
            )
        )
        assertFalse(
            OpticInteractionPolicy.canSaveSessionSnapshot(
                sampleCount = 42L,
                isCurrentlySaving = true,
                lastSavedFingerprint = null,
                currentFingerprint = fp1
            )
        )
        assertTrue(
            OpticInteractionPolicy.canSaveSessionSnapshot(
                sampleCount = 42L,
                isCurrentlySaving = false,
                lastSavedFingerprint = null,
                currentFingerprint = fp1
            )
        )
        // Same unmodified snapshot cannot trigger accidental duplicate insert
        assertFalse(
            OpticInteractionPolicy.canSaveSessionSnapshot(
                sampleCount = 42L,
                isCurrentlySaving = false,
                lastSavedFingerprint = fp1,
                currentFingerprint = fp1
            )
        )
        // New samples advance fingerprint cleanly allowing next save
        assertTrue(
            OpticInteractionPolicy.canSaveSessionSnapshot(
                sampleCount = 55L,
                isCurrentlySaving = false,
                lastSavedFingerprint = fp1,
                currentFingerprint = fp2
            )
        )
    }

    @Test
    fun `live download formats real throughput and keeps monotonic progress`() {
        assertEquals("", OpticInteractionPolicy.formatDownloadSpeed(0L))
        assertEquals("", OpticInteractionPolicy.formatDownloadSpeed(-20L))
        assertEquals("850 B/s", OpticInteractionPolicy.formatDownloadSpeed(850L))
        assertEquals("500 KB/s", OpticInteractionPolicy.formatDownloadSpeed(500L * 1024L))
        assertEquals("2.5 MB/s", OpticInteractionPolicy.formatDownloadSpeed((2.5f * 1024f * 1024f).toLong()))

        val tracker = MonotonicProgressTracker()
        val s1 = tracker.update(250L, 1000L, bytesPerSecond = 256_000L)
        assertNotNull(s1)
        assertEquals(25, s1!!.percent)
        assertEquals(256_000L, s1.bytesPerSecond)
        assertEquals(DownloadPhase.DOWNLOADING, s1.phase)

        // Regression attempt must not emit decreasing percentage
        assertNull(tracker.update(200L, 1000L, bytesPerSecond = 200_000L))

        val coordinator = DownloadSessionCoordinator()
        val id = coordinator.tryStart("19:https://example.com/release.apk")
        assertNotNull(id)
        assertEquals(40, coordinator.acceptProgress(id!!, 40))
        // Monotonic clamping keeps highest session progress (never drops below 40)
        assertEquals(40, coordinator.acceptProgress(id, 39))
        // Stale or finished session IDs are ignored cleanly
        assertNull(coordinator.acceptProgress(id + 99L, 50))
        coordinator.finish(id)
    }

    @Test
    fun `theme switch preserves all three persisted ThemeMode choices`() {
        assertEquals(listOf(ThemeMode.SYSTEM, ThemeMode.DARK, ThemeMode.LIGHT), ThemeMode.entries)
    }

    @Test
    fun `expressive liquid and smoked optic tokens preserve translucent contrast and spring bounds`() {
        assertTrue(OpticTokens.DarkLiquidTop.alpha in 0.25f..0.60f)
        assertTrue(OpticTokens.DarkLiquidMid.alpha < OpticTokens.DarkSmokedBottom.alpha)
        assertTrue(OpticTokens.DarkBorderTop.alpha > OpticTokens.DarkBorderBottom.alpha)
        assertTrue(OpticTokens.LightBorderTop.alpha > OpticTokens.LightBorderBottom.alpha)
        assertTrue(OpticTokens.ExpressiveDamping in 0.60f..0.95f)
        assertTrue(OpticTokens.ExpressiveStiffness in 250f..600f)
        assertTrue(OpticTokens.PressSpringDamping in 0.50f..0.90f)
        assertEquals(listOf(OpticSurfaceStyle.CLEAR_LIQUID, OpticSurfaceStyle.SMOKED_OPTIC), OpticSurfaceStyle.entries)
        assertFalse(OpticInteractionPolicy.isCopyableDisplayText("-- dB • Ready"))
    }
}

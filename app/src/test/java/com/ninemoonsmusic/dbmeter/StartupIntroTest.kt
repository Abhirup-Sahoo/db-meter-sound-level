package com.ninemoonsmusic.dbmeter

import com.ninemoonsmusic.dbmeter.ui.intro.IntroPlaybackMode
import com.ninemoonsmusic.dbmeter.ui.intro.StartupIntroPolicy
import com.ninemoonsmusic.dbmeter.ui.intro.StartupIntroSession
import org.junit.Assert.*
import org.junit.Test

class StartupIntroTest {

    @Test
    fun resolvePlaybackMode_handlesVideoFallbackReducedMotionAndSkip() {
        assertEquals(
            IntroPlaybackMode.VIDEO,
            StartupIntroPolicy.resolvePlaybackMode(
                hasVideoAsset = true,
                decoderFailed = false,
                reducedMotionEnabled = false,
                userSkipped = false
            )
        )
        assertEquals(
            IntroPlaybackMode.COMPOSE_FALLBACK,
            StartupIntroPolicy.resolvePlaybackMode(
                hasVideoAsset = false,
                decoderFailed = false,
                reducedMotionEnabled = false,
                userSkipped = false
            )
        )
        assertEquals(
            IntroPlaybackMode.COMPOSE_FALLBACK,
            StartupIntroPolicy.resolvePlaybackMode(
                hasVideoAsset = true,
                decoderFailed = true,
                reducedMotionEnabled = false,
                userSkipped = false
            )
        )
        assertEquals(
            IntroPlaybackMode.REDUCED_MOTION,
            StartupIntroPolicy.resolvePlaybackMode(
                hasVideoAsset = true,
                decoderFailed = false,
                reducedMotionEnabled = true,
                userSkipped = false
            )
        )
        assertEquals(
            IntroPlaybackMode.SKIPPED,
            StartupIntroPolicy.resolvePlaybackMode(
                hasVideoAsset = true,
                decoderFailed = false,
                reducedMotionEnabled = false,
                userSkipped = true
            )
        )
    }

    @Test
    fun coldStartSessionGuard_preventsReplayOnOrientationResumeAndWidgetLaunch() {
        StartupIntroSession.resetForTest()
        assertTrue(
            StartupIntroSession.tryClaimColdStartIntro(
                hasSavedInstanceState = false,
                hasWidgetLaunchAction = false
            )
        )
        // Duplicate call in same process (e.g. background return or Activity recreate) must be blocked
        assertFalse(
            StartupIntroSession.tryClaimColdStartIntro(
                hasSavedInstanceState = false,
                hasWidgetLaunchAction = false
            )
        )

        StartupIntroSession.resetForTest()
        assertFalse(
            StartupIntroSession.tryClaimColdStartIntro(
                hasSavedInstanceState = true,
                hasWidgetLaunchAction = false
            )
        )
        assertFalse(
            StartupIntroSession.tryClaimColdStartIntro(
                hasSavedInstanceState = false,
                hasWidgetLaunchAction = true
            )
        )
    }

    @Test
    fun timelineStages_progressMonotonicallyAcrossFourPhases() {
        val p0 = StartupIntroPolicy.timelineAt(0L)
        val p1 = StartupIntroPolicy.timelineAt(800L)
        val p2 = StartupIntroPolicy.timelineAt(1800L)
        val p3 = StartupIntroPolicy.timelineAt(2800L)
        val p4 = StartupIntroPolicy.timelineAt(3800L)

        assertEquals(0f, p0.centerGlowAlpha, 0.001f)
        assertEquals(1f, p1.centerGlowAlpha, 0.001f)
        assertEquals(0f, p1.waveformRingProgress, 0.001f)
        assertEquals(1f, p2.waveformRingProgress, 0.001f)
        assertEquals(1f, p3.gaugeSegmentProgress, 0.001f)
        assertTrue(p3.needleAngleFraction > 0f)
        assertEquals(1f, p4.logoRevealAlpha, 0.001f)
    }
}

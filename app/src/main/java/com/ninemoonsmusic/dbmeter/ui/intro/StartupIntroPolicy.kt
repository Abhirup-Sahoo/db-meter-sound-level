package com.ninemoonsmusic.dbmeter.ui.intro

/**
 * Pure JVM-testable state machine & playback policy for the dB Meter cold-start intro.
 */
enum class IntroPlaybackMode {
    VIDEO,
    COMPOSE_FALLBACK,
    REDUCED_MOTION,
    SKIPPED
}

data class IntroTimelineProgress(
    val elapsedMs: Long,
    val centerGlowAlpha: Float,
    val rippleProgress: Float,
    val waveformRingProgress: Float,
    val gaugeSegmentProgress: Float,
    val needleAngleFraction: Float,
    val logoRevealAlpha: Float
)

object StartupIntroPolicy {

    const val COMPOSE_INTRO_DURATION_MS = 3800L
    const val REDUCED_MOTION_DURATION_MS = 650L
    const val VIDEO_SAFETY_TIMEOUT_MS = 5200L

    fun resolvePlaybackMode(
        hasVideoAsset: Boolean,
        decoderFailed: Boolean,
        reducedMotionEnabled: Boolean,
        userSkipped: Boolean
    ): IntroPlaybackMode {
        if (userSkipped) return IntroPlaybackMode.SKIPPED
        if (reducedMotionEnabled) return IntroPlaybackMode.REDUCED_MOTION
        return if (hasVideoAsset && !decoderFailed) {
            IntroPlaybackMode.VIDEO
        } else {
            IntroPlaybackMode.COMPOSE_FALLBACK
        }
    }

    /**
     * Determines whether the intro should play for an Activity creation event.
     * Plays strictly once on a fresh cold process start without saved instance state
     * unless bypassed by a home-screen widget action.
     */
    fun shouldPlayOnLaunch(
        alreadyPlayedInProcess: Boolean,
        hasSavedInstanceState: Boolean,
        hasWidgetLaunchAction: Boolean = false
    ): Boolean {
        if (hasWidgetLaunchAction) return false
        if (hasSavedInstanceState) return false
        return !alreadyPlayedInProcess
    }

    /**
     * Maps elapsed milliseconds [0..3800] across the 4 visual intro phases:
     * - 0.0–0.8s: midnight cyan glow + acoustic ripple
     * - 0.8–1.8s: circular sound waveform + optical reflections
     * - 1.8–2.8s: multicolor luminous dB gauge + needle sweep
     * - 2.8–3.8s: dB Meter logo reveal
     */
    fun timelineAt(elapsedMs: Long): IntroTimelineProgress {
        val t = elapsedMs.coerceIn(0L, COMPOSE_INTRO_DURATION_MS)
        val p1 = (t.toFloat() / 800f).coerceIn(0f, 1f)
        val p2 = ((t - 800f) / 1000f).coerceIn(0f, 1f)
        val p3 = ((t - 1800f) / 1000f).coerceIn(0f, 1f)
        val p4 = ((t - 2800f) / 1000f).coerceIn(0f, 1f)
        return IntroTimelineProgress(
            elapsedMs = t,
            centerGlowAlpha = p1,
            rippleProgress = p1,
            waveformRingProgress = p2,
            gaugeSegmentProgress = p3,
            needleAngleFraction = p3 * 0.72f,
            logoRevealAlpha = p4
        )
    }
}

/**
 * Process-scoped cold-start tracker preventing duplicate intro playback across
 * background resumes and Activity configuration/orientation changes.
 */
object StartupIntroSession {
    @Volatile
    private var playedInCurrentProcess: Boolean = false

    fun tryClaimColdStartIntro(
        hasSavedInstanceState: Boolean,
        hasWidgetLaunchAction: Boolean = false
    ): Boolean {
        val allow = StartupIntroPolicy.shouldPlayOnLaunch(
            alreadyPlayedInProcess = playedInCurrentProcess,
            hasSavedInstanceState = hasSavedInstanceState,
            hasWidgetLaunchAction = hasWidgetLaunchAction
        )
        if (allow) {
            playedInCurrentProcess = true
        }
        return allow
    }

    fun markCompleted() {
        playedInCurrentProcess = true
    }

    internal fun resetForTest() {
        playedInCurrentProcess = false
    }
}

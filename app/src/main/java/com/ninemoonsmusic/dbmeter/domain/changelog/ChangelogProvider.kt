package com.ninemoonsmusic.dbmeter.domain.changelog

data class ChangelogCategory(
    val title: String,
    val items: List<String>
)

data class VersionChangelog(
    val versionName: String,
    val versionCode: Int,
    val releaseChannel: String,
    val releaseDate: String,
    val categories: List<ChangelogCategory>
)

object ChangelogProvider {
    val CURRENT_VERSION_CHANGELOG = VersionChangelog(
        versionName = "1.2.6",
        versionCode = 11,
        releaseChannel = "Beta",
        releaseDate = "November 27, 2026",
        categories = listOf(
            ChangelogCategory(
                title = "NEW",
                items = listOf(
                    "Real GPU Liquid Glass rendering architecture adapted from compose-glass",
                    "AGSL edge refraction, chromatic dispersion, and engraved ink on Android 13+ (API 33+)",
                    "Sensor-driven TiltKeyLight reflections dynamically tracking device orientation",
                    "Floating circular GlassGaugeSurface lens dome with cached radial tick dial",
                    "HTTPS-enforced in-app update metadata check and verified download URL handling"
                )
            ),
            ChangelogCategory(
                title = "IMPROVED",
                items = listOf(
                    "Continuous Liquid Glass navigation dock with spring droplet indicator and haptic feedback",
                    "Progressive rendering tiers: AGSL (API 33+), RenderEffect frosted blur (API 31–32), and multi-pass glass (API 24–30)",
                    "Reduced per-frame allocations via drawWithCache and conditional GraphicsLayer allocation",
                    "Meter screen status banners for audio errors, threshold alerts, and saved sessions",
                    "Thread-safe AudioCaptureService lifecycle guarding rapid start, pause, and stop transitions"
                )
            ),
            ChangelogCategory(
                title = "FIXED",
                items = listOf(
                    "About screen version badge now reads dynamic BuildConfig version, build code, and channel",
                    "Strict HTTPS network security configuration for release builds with debug-only loopback testing",
                    "Prevented unrelated preference emissions from overwriting unsaved calibration slider adjustments",
                    "Reused cached immutable waveform history lists to avoid per-read list copies",
                    "Improved compact screen label fit across the floating bottom navigation dock"
                )
            )
        )
    )
}

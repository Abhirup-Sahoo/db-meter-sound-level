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
        versionName = "1.4.0",
        versionCode = 18,
        releaseChannel = "Release",
        releaseDate = "December 8, 2026",
        categories = listOf(
            ChangelogCategory(
                title = "NEW",
                items = listOf(
                    "Cinematic Liquid Glass cold-start launch intro featuring the approved acoustic gauge animation with smooth native fallback and Skip Intro support",
                    "Global Sound News reader aggregating verified public RSS/Atom feeds on environmental noise, acoustic research, audio technology, and hearing health with offline caching and background refresh",
                    "Developer AdMob & UMP Diagnostics report distinguishing SDK initialization, consent state, no-fill responses, and store-readiness status"
                )
            ),
            ChangelogCategory(
                title = "IMPROVED",
                items = listOf(
                    "Concurrent startup initialization keeping measurement, UMP consent, and permissions responsive without UI blocking",
                    "Hardened AdMob banner and native ad lifecycle, safe fallbacks when IDs are absent, and stricter non-repetition on no-fill states",
                    "Updated Privacy Policy disclosing Global Sound News RSS access alongside on-device audio processing and AdMob/UMP consent"
                )
            ),
            ChangelogCategory(
                title = "FIXED",
                items = listOf(
                    "Non-destructive upgrade path from v1.3.5 (Build 17) preserving all saved sessions, calibration offsets, alerts, theme, and widget settings",
                    "Reduced-motion, background resume, and orientation safeguards preventing duplicate startup intro playback"
                )
            )
        )
    )
}

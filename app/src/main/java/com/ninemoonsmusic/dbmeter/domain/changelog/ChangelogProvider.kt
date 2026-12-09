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
        versionName = "1.4.5",
        versionCode = 19,
        releaseChannel = "Release",
        releaseDate = "December 9, 2026",
        categories = listOf(
            ChangelogCategory(
                title = "NEW",
                items = listOf(
                    "Global Sound News moved directly onto the Home screen with a featured story, horizontal latest cards, thumbnail previews, and View All News navigation",
                    "Integrated Google Ad Inspector launch hook and network-state checks inside Developer AdMob Diagnostics (Debug builds)"
                )
            ),
            ChangelogCategory(
                title = "IMPROVED",
                items = listOf(
                    "Full uninterrupted Liquid Glass startup intro playing the approved acoustic sequence to completion before automatically entering the Meter home screen",
                    "Isolated Home Sound News recomposition and coroutine thumbnail caching so live audio metering stays smooth"
                )
            ),
            ChangelogCategory(
                title = "FIXED",
                items = listOf(
                    "Removed Skip Intro UI so cold launch completes the full brand animation cleanly while preventing duplicate playback on resume or rotation",
                    "Non-destructive upgrade compatibility preserving all v1.4.0 and earlier calibration, alerts, preferences, and saved sessions"
                )
            )
        )
    )
}

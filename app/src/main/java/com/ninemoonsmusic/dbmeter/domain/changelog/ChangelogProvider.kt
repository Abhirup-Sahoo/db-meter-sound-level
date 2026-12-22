package com.ninemoonsmusic.dbmeter.domain.changelog

import com.ninemoonsmusic.dbmeter.BuildConfig
import com.ninemoonsmusic.dbmeter.domain.model.UpdateChannel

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
    val CURRENT_VERSION_CHANGELOG: VersionChangelog
        get() = VersionChangelog(
            versionName = BuildConfig.VERSION_NAME,
            versionCode = BuildConfig.VERSION_CODE,
            releaseChannel = UpdateChannel.fromApiName(BuildConfig.RELEASE_CHANNEL).apiName,
            releaseDate = "December 22, 2026",
            categories = listOf(
                ChangelogCategory(
                    title = "FIXED",
                    items = listOf(
                        "Separated installed build channel (Stable Release / Beta Prerelease from BuildConfig) from the selectable update-check channel across About, What's New, update dialogs, and notifications",
                        "Added divider and spacing above the CONTINUE button on What's New so the last bullet never overlaps",
                        "Eliminated the brief 0.0 dB SPL startup flash when tapping START on Meter before the first live audio frame arrives",
                        "Added bottom navigation bar padding on News Detail and extracted shared dock-clearance calculation across all scrollable destinations"
                    )
                ),
                ChangelogCategory(
                    title = "IMPROVED",
                    items = listOf(
                        "Increased Global Sound News headline, summary, and attribution line limits to reduce truncation across Home and News",
                        "Upgraded News thumbnail fallback artwork to a size-aware editorial layout (clean circular waveform on compact cards, category badge on wide cards)",
                        "Added optional validated -PreleaseChannel=Release|Beta build property and expanded unit tests for release metadata and navigation insets"
                    )
                )
            )
        )
}

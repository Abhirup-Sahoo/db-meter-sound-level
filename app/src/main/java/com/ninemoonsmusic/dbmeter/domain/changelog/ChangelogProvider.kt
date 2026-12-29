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
            releaseDate = "December 29, 2026",
            categories = listOf(
                ChangelogCategory(
                    title = "NEW",
                    items = listOf(
                        "World Noise Map (Beta) powered by MapLibre Native and OpenFreeMap Liberty vector tiles with zero API keys",
                        "Clustered circular noise intensity markers, Live/1h/24h/7d filters, bundled offline city search, legend, and selected-area energy-average summaries",
                        "Strictly opt-in anonymous contribution using coarse ~5.5 km grid cells, weekly rotating SHA-256 hashes, and Supabase RPC backend schema requiring >= 3 distinct contributors"
                    )
                ),
                ChangelogCategory(
                    title = "SECURITY",
                    items = listOf(
                        "CSV export formula-injection neutralization and hardened XML secure-processing configuration",
                        "Bounded HTTPS-only redirect and private-host SSRF guards for news image loaders",
                        "Dynamic BuildConfig version headers in PDF exports and news network requests"
                    )
                ),
                ChangelogCategory(
                    title = "IMPROVED",
                    items = listOf(
                        "Enabled live compose-glass 2.4.0 optical rendering across Settings, About, News, History, Analytics, Calibration, and Export with refined edge depth and softer dock selection",
                        "Upgraded Live Meter to frame-synced display interpolation, monotonic DSP timing, and an honest Standby card before the first valid reading",
                        "Fixed covered World Map attribution margins and News category/thumbnail stability"
                    )
                )
            )
        )
}

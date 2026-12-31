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
            releaseDate = "December 30, 2026",
            categories = listOf(
                ChangelogCategory(
                    title = "NEW",
                    items = listOf(
                        "World Noise Map powered by MapLibre Native, OpenFreeMap Liberty vector tiles, and free read-only Noise-Planet / NoiseCapture open data (ODbL 1.0 / DbCL 1.0)",
                        "Incremental HTTP Range downloads for regional datasets (including 313 districts in India), hexagonal measured areas, tracks, LAeq/LA50 report panels, and historical year filters",
                        "Explicit Location ON/OFF toggle (defaults OFF, coarse location only, zero user noise or coordinate uploads)"
                    )
                ),
                ChangelogCategory(
                    title = "SECURITY",
                    items = listOf(
                        "ZIP Range path-traversal & zip-bomb guards, CSV formula-injection neutralization, XML secure processing, and SSRF guards for news images",
                        "Merged location permission restricted strictly to ACCESS_COARSE_LOCATION (no fine or background location)"
                    )
                ),
                ChangelogCategory(
                    title = "IMPROVED",
                    items = listOf(
                        "Live compose-glass 2.4.0 optical rendering across all screens with refined edge depth, softer dock selection, and visible MapLibre/ODbL attribution",
                        "Frame-synced Live Meter display interpolation, monotonic DSP timing, honest Standby readout, and Global Sound News category & thumbnail stability"
                    )
                )
            )
        )
}

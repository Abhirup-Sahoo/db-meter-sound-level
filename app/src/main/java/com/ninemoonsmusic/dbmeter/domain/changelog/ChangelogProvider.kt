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
            releaseDate = "December 31, 2026",
            categories = listOf(
                ChangelogCategory(
                    title = "NEW",
                    items = listOf(
                        "Data-driven World Noise Map HeatmapLayer weighted strictly by measured Noise-Planet LAeq dB(A) values (Blue → Cyan/Green → Yellow → Orange → Red → Purple), keeping unmeasured areas clear",
                        "Global Continent & Country Picker covering 38 live-verified Noise-Planet archives (ODbL 1.0 / DbCL 1.0) across Asia, Europe, North America, South America, Africa, and Oceania",
                        "Heatmap / Hexagons / Points view mode switcher, dynamic 6-band dB(A) legend, Recenter button when Location is ON, and Refresh action inside the Noise Report panel"
                    )
                ),
                ChangelogCategory(
                    title = "SECURITY",
                    items = listOf(
                        "ZIP Range path-traversal & zip-bomb guards, CSV formula-injection neutralization, XML secure processing, and SSRF guards for news images",
                        "Location remains OFF by default and strictly limited to ACCESS_COARSE_LOCATION (no fine or background location, zero user uploads)"
                    )
                ),
                ChangelogCategory(
                    title = "IMPROVED",
                    items = listOf(
                        "Removed anti-bot-blocked Nature Acoustics HTML feed from active RSS polling so all 9 active Global Sound News HTTPS sources refresh cleanly",
                        "Added honest relative cache-age labels (e.g., cached 2h ago) to Global Sound News offline/cached banners"
                    )
                )
            )
        )
}

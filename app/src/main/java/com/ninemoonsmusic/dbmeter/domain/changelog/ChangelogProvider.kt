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
            releaseDate = "January 1, 2027",
            categories = listOf(
                ChangelogCategory(
                    title = "NEW",
                    items = listOf(
                        "Full 7-continent World Noise Map overview (North America, South America, Europe, Asia, Africa, Oceania, and Antarctica) powered by 3,083 real Noise-Planet GeoJSON features via HTTP Range",
                        "Searchable global archive picker indexing 226 live Noise-Planet country directories (ODbL 1.0 / DbCL 1.0) with offline fallback and global quick-jump chips",
                        "Heatmap / Hexagons / Points view modes, dynamic 6-band dB(A) legend, and honest historical date reporting (never labelled Live)"
                    )
                ),
                ChangelogCategory(
                    title = "SECURITY",
                    items = listOf(
                        "HTML directory path-traversal rejection, ZIP Range zip-bomb guards, CSV formula-injection neutralization, XML secure processing, and SSRF guards",
                        "Location remains OFF by default and strictly limited to ACCESS_COARSE_LOCATION (zero user noise or coordinate uploads)"
                    )
                ),
                ChangelogCategory(
                    title = "IMPROVED",
                    items = listOf(
                        "Fixed MapLibre heatmapColor JNI expression using Expression.rgba(...) and tuned global zoom/intensity across zoom 0–17",
                        "Fixed RFC 1123 archive date comparison, antimeridian viewport filtering, country-picker button overlap, header/report truncation, and Pause/Resume sub-second meter duration tracking"
                    )
                )
            )
        )
}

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
        versionName = "1.4.9",
        versionCode = 22,
        releaseChannel = "Release",
        releaseDate = "December 19, 2026",
        categories = listOf(
            ChangelogCategory(
                title = "NEW",
                items = listOf(
                    "Integrated compose-glass 2.4.0 with adaptive full, frosted, and tinted rendering tiers across supported Android versions",
                    "Selectable Release (Stable) and Beta (Early Access) update channels in About → App Updates with optical update states and byte-accurate progress",
                    "Global Sound News feed with acoustic research relevance filtering and category search",
                    "compose-glass backed navigation, featured news cards and the live decibel gauge"
                )
            ),
            ChangelogCategory(
                title = "IMPROVED",
                items = listOf(
                    "Glass quality now adapts to Android version, device memory and battery saver; long News and History lists use regular surfaces for smooth scrolling",
                    "Editorial Global Sound News category cards and typography-led fallbacks instead of generic globe placeholders, hiding retry banners when cached news loads cleanly"
                )
            ),
            ChangelogCategory(
                title = "FIXED",
                items = listOf(
                    "Bottom navigation dock clearance across Meter, Analytics, Settings, About, Calibration, History, Live FFT, and Export so disclaimers and footers never clip behind the dock",
                    "Stop now ends an active measurement while Pause remains resumable; stabilized dB readout alignment and Settings/Calibration controls"
                )
            )
        )
    )
}

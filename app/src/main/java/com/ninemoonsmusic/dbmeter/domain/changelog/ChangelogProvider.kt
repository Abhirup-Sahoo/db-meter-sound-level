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
        versionName = "1.4.10",
        versionCode = 23,
        releaseChannel = "Release",
        releaseDate = "December 21, 2026",
        categories = listOf(
            ChangelogCategory(
                title = "NEW",
                items = listOf(
                    "Integrated compose-glass 2.4.0 with adaptive Full (API 33+), Frosted (API 31–32), and Tinted (API 24–30) rendering tiers",
                    "Live sibling page backdrop recording so floating navigation and top bar refract real scrolling cards, text, and graphs underneath",
                    "Selectable Release (Stable) and Beta (Early Access) update channels in About → App Updates with confirmation dialogs and channel-aware notifications"
                )
            ),
            ChangelogCategory(
                title = "IMPROVED",
                items = listOf(
                    "Refined compose-glass optical rim depth, navy-matched regular/lens/crystal presets, and restrained cyan touch lighting without white glare washout",
                    "Upgraded the calibration slider with an optical capsule thumb, clearer track contrast, and center 0 dB tick",
                    "Standardized Settings section spacing, right-edge toggle alignment, Channel Settings padding, and confirmation dialog button contrast"
                )
            ),
            ChangelogCategory(
                title = "FIXED",
                items = listOf(
                    "Removed redundant Scaffold wrapper in SoundMeterApp and eliminated UnusedMaterial3ScaffoldPaddingParameter lint error",
                    "Bottom navigation dock clearance across Meter, Analytics, Settings, About, Calibration, History, Live FFT, and Export"
                )
            )
        )
    )
}

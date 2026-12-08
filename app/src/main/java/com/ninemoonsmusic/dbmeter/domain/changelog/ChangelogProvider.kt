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
        versionName = "1.3.5",
        versionCode = 17,
        releaseChannel = "Release",
        releaseDate = "December 7, 2026",
        categories = listOf(
            ChangelogCategory(
                title = "NEW",
                items = listOf(
                    "Advanced Noise Analytics screen with energy-averaged LAeq, Lmin, Lmax, duration-weighted L10/L50/L90, peak level, timeline graph, and session comparison",
                    "Live FFT Frequency Analyzer powered by preallocated Hann-windowed Radix-2 FFT with log Hz scale up to Nyquist, cursor inspection, Bass/Mid/Treble bands, Freeze/Resume, and 1024/2048/4096 sizes",
                    "Multi-page A4 PDF report generator and UTF-8 CSV exporter (Current Session, Historical Session, Summary) using Android Storage Access Framework",
                    "Jetpack Glance Home Screen Widget in Small, Medium, and Large responsive layouts with privacy hiding toggle and WorkManager refresh",
                    "Selectable IEC 61672-1 A-Weighting (dBA) alongside Z-Weighting (Unweighted RMS) in Settings"
                )
            ),
            ChangelogCategory(
                title = "IMPROVED",
                items = listOf(
                    "Unified single AudioCaptureManager coordinating meter measurement and FFT analysis with zero duplicate AudioRecord streams",
                    "Translucent Liquid Glass floating bottom dock and adaptive launcher logo with zero-recomposition tab transitions",
                    "Floating Liquid Glass quick toolbar connecting Meter, Analytics, Live FFT, and Export workspaces",
                    "Streaming session time-series storage preserving responsive UI performance on long sessions"
                )
            ),
            ChangelogCategory(
                title = "FIXED",
                items = listOf(
                    "Seamless upgrade compatibility preserving all v1.2.6 saved sessions, calibration offsets, alerts, and display preferences",
                    "Hardened GitHub Releases updater with PackageManager version truth, sanitized release notes, monotonic download progress, and signature verification",
                    "Zero broad storage permissions required thanks to Storage Access Framework document export"
                )
            )
        )
    )
}

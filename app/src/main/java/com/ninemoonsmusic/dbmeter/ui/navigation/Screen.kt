package com.ninemoonsmusic.dbmeter.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.graphics.vector.ImageVector

sealed class Screen(
    val route: String,
    val title: String,
    val icon: ImageVector
) {
    data object Meter : Screen("meter", "Meter", Icons.Default.GraphicEq)
    data object Analytics : Screen("analytics", "Analytics", Icons.Default.Assessment)
    data object FrequencyAnalyzer : Screen("fft_analyzer", "Frequency Analyzer", Icons.Default.Equalizer)
    data object Export : Screen("export", "Export Reports", Icons.Default.FileDownload)
    data object History : Screen("history", "History", Icons.Default.Timeline)
    data object Calibration : Screen("calibration", "Calibration", Icons.Default.Tune)
    data object Settings : Screen("settings", "Settings", Icons.Default.Settings)
    data object About : Screen("about", "About", Icons.Default.Info)
    data object Privacy : Screen("privacy", "Privacy Policy", Icons.Default.PrivacyTip)
    data object WhatsNew : Screen("whats_new", "What's New", Icons.Default.NewReleases)
    data object SoundNews : Screen("sound_news", "Global Sound News", Icons.Default.Public)
    data object WorldMap : Screen("world_map", "World Noise Map", Icons.Default.Map)
    data object NewsDetail : Screen("news_detail/{articleId}", "Article Summary", Icons.AutoMirrored.Filled.Article) {
        fun routeFor(articleId: String): String = "news_detail/$articleId"
    }
    data object AdMobDiagnostics : Screen("admob_diagnostics", "AdMob Diagnostics", Icons.Default.BugReport)

    companion object {
        val bottomNavItems: List<Screen>
            get() = listOf(Meter, History, Calibration, Settings, About)
    }
}

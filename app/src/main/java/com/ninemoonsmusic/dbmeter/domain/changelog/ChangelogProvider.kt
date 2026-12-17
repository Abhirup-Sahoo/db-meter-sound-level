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
        versionCode = 21,
        releaseChannel = "Release",
        releaseDate = "December 16, 2026",
        categories = listOf(
            ChangelogCategory(
                title = "NEW",
                items = listOf(
                    "Native Optical Liquid Glass design system (`Regular`, `Clear`, and `Crystal` presets) with AGSL Snell rim refraction, spectral dispersion, Fresnel reflections, and contact rim shadows on Android 13+",
                    "Crystal optical glass showcase gauge, magnifying optical slider thumb, floating tab & navigation droplet with jelly spring physics, and dedicated Global Sound News view"
                )
            ),
            ChangelogCategory(
                title = "IMPROVED",
                items = listOf(
                    "Progressive native hardware rendering across API 24–30 Canvas, API 31–32 RenderEffect, and API 33+ AGSL without WebView wrappers or frame-blocking blur stacks",
                    "Interactive touch-glow illumination, spring modal transitions, and isolated 10 Hz sound level measurement rendering"
                )
            ),
            ChangelogCategory(
                title = "FIXED",
                items = listOf(
                    "Idle and stopped gauge states consistently show -- dB with preserved calibration, saved history, alerts, and user preferences across non-destructive upgrades"
                )
            )
        )
    )
}

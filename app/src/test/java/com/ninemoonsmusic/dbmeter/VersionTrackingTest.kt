package com.ninemoonsmusic.dbmeter

import com.ninemoonsmusic.dbmeter.domain.changelog.ChangelogProvider
import org.junit.Assert.*
import org.junit.Test

class VersionTrackingTest {

    @Test
    fun testCurrentChangelog_matchesTargetVersion126Beta() {
        val changelog = ChangelogProvider.CURRENT_VERSION_CHANGELOG

        assertEquals("1.2.6", changelog.versionName)
        assertEquals(11, changelog.versionCode)
        assertEquals("Beta", changelog.releaseChannel)
        assertTrue(changelog.releaseDate.isNotBlank())

        val categoryTitles = changelog.categories.map { it.title }
        assertTrue(categoryTitles.contains("NEW"))
        assertTrue(categoryTitles.contains("IMPROVED"))
        assertTrue(categoryTitles.contains("FIXED"))

        val newCategory = changelog.categories.first { it.title == "NEW" }
        assertTrue(newCategory.items.any { it.contains("Liquid Glass", ignoreCase = true) })
        assertTrue(newCategory.items.any { it.contains("AGSL", ignoreCase = true) })
        assertTrue(newCategory.items.any { it.contains("GlassGaugeSurface", ignoreCase = true) })

        val improvedCategory = changelog.categories.first { it.title == "IMPROVED" }
        assertTrue(improvedCategory.items.any { it.contains("droplet", ignoreCase = true) })
        assertTrue(improvedCategory.items.any { it.contains("AudioCaptureService", ignoreCase = true) })

        val fixedCategory = changelog.categories.first { it.title == "FIXED" }
        assertTrue(fixedCategory.items.any { it.contains("BuildConfig", ignoreCase = true) })
        assertTrue(fixedCategory.items.any { it.contains("HTTPS", ignoreCase = true) })
    }

    @Test
    fun testVersionUpgradeDetection_v125ToV126Simulation() {
        // Installed before update was 1.2.5 (versionCode 10)
        val installedVersionBefore = 10
        // New version is 1.2.6 (versionCode 11)
        val installedVersionAfter = 11

        var lastAcknowledgedVersionCode = installedVersionBefore

        // Check if What's New should show on startup
        fun shouldShowWhatsNew(currentCode: Int, lastAckCode: Int): Boolean {
            return lastAckCode < currentCode
        }

        assertTrue(shouldShowWhatsNew(installedVersionAfter, lastAcknowledgedVersionCode))

        // User presses Continue, acknowledging the current version
        lastAcknowledgedVersionCode = installedVersionAfter

        // Subsequent launches should not show What's New
        assertFalse(shouldShowWhatsNew(installedVersionAfter, lastAcknowledgedVersionCode))
    }
}

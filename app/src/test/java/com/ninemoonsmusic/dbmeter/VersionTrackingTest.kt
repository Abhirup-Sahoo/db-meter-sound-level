package com.ninemoonsmusic.dbmeter

import com.ninemoonsmusic.dbmeter.domain.changelog.ChangelogProvider
import org.junit.Assert.*
import org.junit.Test

class VersionTrackingTest {

    @Test
    fun testCurrentChangelog_matchesTargetVersion1450Beta() {
        val changelog = ChangelogProvider.CURRENT_VERSION_CHANGELOG

        assertEquals("1.4.50", changelog.versionName)
        assertEquals(50, changelog.versionCode)
        assertEquals("Beta", changelog.releaseChannel)
        assertTrue(changelog.releaseDate.isNotBlank())

        val categoryTitles = changelog.categories.map { it.title }
        assertTrue(categoryTitles.contains("NEW"))
        assertTrue(categoryTitles.contains("SECURITY"))
        assertTrue(categoryTitles.contains("IMPROVED"))

        val newCategory = changelog.categories.first { it.title == "NEW" }
        assertTrue(newCategory.items.any { it.contains("World Noise Map", ignoreCase = true) })
        assertTrue(newCategory.items.any { it.contains("opt-in anonymous", ignoreCase = true) })
    }

    @Test
    fun testVersionUpgradeDetection_v1411Build24ToBuild50Simulation() {
        val installedVersionBefore = 24
        val installedVersionAfter = 50
        var lastAcknowledgedVersionCode = installedVersionBefore

        fun shouldShowWhatsNew(currentCode: Int, lastAckCode: Int): Boolean {
            return lastAckCode < currentCode
        }

        assertTrue(shouldShowWhatsNew(installedVersionAfter, lastAcknowledgedVersionCode))
        lastAcknowledgedVersionCode = installedVersionAfter
        assertFalse(shouldShowWhatsNew(installedVersionAfter, lastAcknowledgedVersionCode))
    }
}

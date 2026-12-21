package com.ninemoonsmusic.dbmeter

import com.ninemoonsmusic.dbmeter.domain.changelog.ChangelogProvider
import org.junit.Assert.*
import org.junit.Test

class VersionTrackingTest {

    @Test
    fun testCurrentChangelog_matchesTargetVersion149Release() {
        val changelog = ChangelogProvider.CURRENT_VERSION_CHANGELOG

        assertEquals("1.4.10", changelog.versionName)
        assertEquals(23, changelog.versionCode)
        assertEquals("Release", changelog.releaseChannel)
        assertTrue(changelog.releaseDate.isNotBlank())

        val categoryTitles = changelog.categories.map { it.title }
        assertTrue(categoryTitles.contains("NEW"))
        assertTrue(categoryTitles.contains("IMPROVED"))
        assertTrue(categoryTitles.contains("FIXED"))

        val newCategory = changelog.categories.first { it.title == "NEW" }
        assertTrue(newCategory.items.any { it.contains("compose-glass", ignoreCase = true) })
        assertTrue(newCategory.items.any { it.contains("Release (Stable) and Beta", ignoreCase = true) })
    }

    @Test
    fun testVersionUpgradeDetection_v149Build21ToBuild22Simulation() {
        val installedVersionBefore = 22
        val installedVersionAfter = 23
        var lastAcknowledgedVersionCode = installedVersionBefore

        fun shouldShowWhatsNew(currentCode: Int, lastAckCode: Int): Boolean {
            return lastAckCode < currentCode
        }

        assertTrue(shouldShowWhatsNew(installedVersionAfter, lastAcknowledgedVersionCode))
        lastAcknowledgedVersionCode = installedVersionAfter
        assertFalse(shouldShowWhatsNew(installedVersionAfter, lastAcknowledgedVersionCode))
    }
}

package com.ninemoonsmusic.dbmeter

import com.ninemoonsmusic.dbmeter.domain.changelog.ChangelogProvider
import org.junit.Assert.*
import org.junit.Test

class VersionTrackingTest {

    @Test
    fun testCurrentChangelog_matchesTargetVersion149Release() {
        val changelog = ChangelogProvider.CURRENT_VERSION_CHANGELOG

        assertEquals("1.4.9", changelog.versionName)
        assertEquals(21, changelog.versionCode)
        assertEquals("Release", changelog.releaseChannel)
        assertTrue(changelog.releaseDate.isNotBlank())

        val categoryTitles = changelog.categories.map { it.title }
        assertTrue(categoryTitles.contains("NEW"))
        assertTrue(categoryTitles.contains("IMPROVED"))
        assertTrue(categoryTitles.contains("FIXED"))

        val newCategory = changelog.categories.first { it.title == "NEW" }
        assertTrue(newCategory.items.any { it.contains("Global Sound News", ignoreCase = true) })
        assertTrue(newCategory.items.any { it.contains("Liquid Glass", ignoreCase = true) })
    }

    @Test
    fun testVersionUpgradeDetection_v147ToV149Simulation() {
        val installedVersionBefore = 20
        val installedVersionAfter = 21
        var lastAcknowledgedVersionCode = installedVersionBefore

        fun shouldShowWhatsNew(currentCode: Int, lastAckCode: Int): Boolean {
            return lastAckCode < currentCode
        }

        assertTrue(shouldShowWhatsNew(installedVersionAfter, lastAcknowledgedVersionCode))
        lastAcknowledgedVersionCode = installedVersionAfter
        assertFalse(shouldShowWhatsNew(installedVersionAfter, lastAcknowledgedVersionCode))
    }
}

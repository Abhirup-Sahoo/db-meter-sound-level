package com.ninemoonsmusic.dbmeter

import com.ninemoonsmusic.dbmeter.domain.changelog.ChangelogProvider
import org.junit.Assert.*
import org.junit.Test

class VersionTrackingTest {

    @Test
    fun testCurrentChangelog_matchesTargetVersion130Release() {
        val changelog = ChangelogProvider.CURRENT_VERSION_CHANGELOG

        assertEquals("1.3.0", changelog.versionName)
        assertEquals(13, changelog.versionCode)
        assertEquals("Release", changelog.releaseChannel)
        assertTrue(changelog.releaseDate.isNotBlank())

        val categoryTitles = changelog.categories.map { it.title }
        assertTrue(categoryTitles.contains("NEW"))
        assertTrue(categoryTitles.contains("IMPROVED"))
        assertTrue(categoryTitles.contains("FIXED"))

        val newCategory = changelog.categories.first { it.title == "NEW" }
        assertTrue(newCategory.items.any { it.contains("LAeq", ignoreCase = true) })
        assertTrue(newCategory.items.any { it.contains("FFT", ignoreCase = true) })
        assertTrue(newCategory.items.any { it.contains("PDF", ignoreCase = true) })
        assertTrue(newCategory.items.any { it.contains("Widget", ignoreCase = true) })
    }

    @Test
    fun testVersionUpgradeDetection_v126ToV130Simulation() {
        val installedVersionBefore = 11
        val installedVersionAfter = 13
        var lastAcknowledgedVersionCode = installedVersionBefore

        fun shouldShowWhatsNew(currentCode: Int, lastAckCode: Int): Boolean {
            return lastAckCode < currentCode
        }

        assertTrue(shouldShowWhatsNew(installedVersionAfter, lastAcknowledgedVersionCode))
        lastAcknowledgedVersionCode = installedVersionAfter
        assertFalse(shouldShowWhatsNew(installedVersionAfter, lastAcknowledgedVersionCode))
    }
}

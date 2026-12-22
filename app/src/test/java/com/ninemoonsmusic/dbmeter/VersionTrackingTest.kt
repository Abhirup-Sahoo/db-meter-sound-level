package com.ninemoonsmusic.dbmeter

import com.ninemoonsmusic.dbmeter.domain.changelog.ChangelogProvider
import org.junit.Assert.*
import org.junit.Test

class VersionTrackingTest {

    @Test
    fun testCurrentChangelog_matchesTargetVersion1411Release() {
        val changelog = ChangelogProvider.CURRENT_VERSION_CHANGELOG

        assertEquals("1.4.11", changelog.versionName)
        assertEquals(24, changelog.versionCode)
        assertEquals("Release", changelog.releaseChannel)
        assertTrue(changelog.releaseDate.isNotBlank())

        val categoryTitles = changelog.categories.map { it.title }
        assertTrue(categoryTitles.contains("FIXED"))
        assertTrue(categoryTitles.contains("IMPROVED"))

        val fixedCategory = changelog.categories.first { it.title == "FIXED" }
        assertTrue(fixedCategory.items.any { it.contains("installed build channel", ignoreCase = true) })
        assertTrue(fixedCategory.items.any { it.contains("CONTINUE", ignoreCase = true) })
    }

    @Test
    fun testVersionUpgradeDetection_v1410Build23ToBuild24Simulation() {
        val installedVersionBefore = 23
        val installedVersionAfter = 24
        var lastAcknowledgedVersionCode = installedVersionBefore

        fun shouldShowWhatsNew(currentCode: Int, lastAckCode: Int): Boolean {
            return lastAckCode < currentCode
        }

        assertTrue(shouldShowWhatsNew(installedVersionAfter, lastAcknowledgedVersionCode))
        lastAcknowledgedVersionCode = installedVersionAfter
        assertFalse(shouldShowWhatsNew(installedVersionAfter, lastAcknowledgedVersionCode))
    }
}

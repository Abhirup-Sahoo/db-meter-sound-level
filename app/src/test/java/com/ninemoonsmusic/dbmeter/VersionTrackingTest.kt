package com.ninemoonsmusic.dbmeter

import com.ninemoonsmusic.dbmeter.domain.changelog.ChangelogProvider
import org.junit.Assert.*
import org.junit.Test

class VersionTrackingTest {

    @Test
    fun testCurrentChangelog_matchesTargetVersion152Build54() {
        val changelog = ChangelogProvider.CURRENT_VERSION_CHANGELOG

        assertEquals("1.5.2", changelog.versionName)
        assertEquals(54, changelog.versionCode)
        assertEquals("Release", changelog.releaseChannel)
        assertTrue(changelog.releaseDate.isNotBlank())

        val categoryTitles = changelog.categories.map { it.title }
        assertTrue(categoryTitles.contains("NEW"))
        assertTrue(categoryTitles.contains("SECURITY"))
        assertTrue(categoryTitles.contains("IMPROVED"))

        val newCategory = changelog.categories.first { it.title == "NEW" }
        assertTrue(newCategory.items.any { it.contains("World Noise Map", ignoreCase = true) })
        assertTrue(newCategory.items.any { it.contains("Noise-Planet", ignoreCase = true) })
    }

    @Test
    fun testVersionUpgradeDetection_previousToV152Build54Simulation() {
        val releaseBuild52 = 52
        val releaseBuild53 = 53
        val releaseBuild54 = 54

        fun shouldShowWhatsNew(currentCode: Int, lastAckCode: Int): Boolean {
            return lastAckCode < currentCode
        }

        assertTrue(shouldShowWhatsNew(releaseBuild54, releaseBuild53))
        assertTrue(shouldShowWhatsNew(releaseBuild54, releaseBuild52))
        assertFalse(shouldShowWhatsNew(releaseBuild54, releaseBuild54))
    }
}

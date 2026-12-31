package com.ninemoonsmusic.dbmeter

import com.ninemoonsmusic.dbmeter.domain.changelog.ChangelogProvider
import org.junit.Assert.*
import org.junit.Test

class VersionTrackingTest {

    @Test
    fun testCurrentChangelog_matchesTargetVersion151Release() {
        val changelog = ChangelogProvider.CURRENT_VERSION_CHANGELOG

        assertEquals("1.5.1", changelog.versionName)
        assertEquals(53, changelog.versionCode)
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
    fun testVersionUpgradeDetection_previousToV151Build53Simulation() {
        val releaseBuild52 = 52
        val betaBuild51 = 51
        val releaseBuild53 = 53

        fun shouldShowWhatsNew(currentCode: Int, lastAckCode: Int): Boolean {
            return lastAckCode < currentCode
        }

        assertTrue(shouldShowWhatsNew(releaseBuild53, releaseBuild52))
        assertTrue(shouldShowWhatsNew(releaseBuild53, betaBuild51))
        assertFalse(shouldShowWhatsNew(releaseBuild53, releaseBuild53))
    }
}

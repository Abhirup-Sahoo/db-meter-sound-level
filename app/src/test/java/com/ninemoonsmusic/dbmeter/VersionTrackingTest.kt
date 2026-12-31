package com.ninemoonsmusic.dbmeter

import com.ninemoonsmusic.dbmeter.domain.changelog.ChangelogProvider
import org.junit.Assert.*
import org.junit.Test

class VersionTrackingTest {

    @Test
    fun testCurrentChangelog_matchesTargetVersion150Release() {
        val changelog = ChangelogProvider.CURRENT_VERSION_CHANGELOG

        assertEquals("1.5.0", changelog.versionName)
        assertEquals(52, changelog.versionCode)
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
    fun testVersionUpgradeDetection_betaAndStableToV150Build52Simulation() {
        val betaBuild51 = 51
        val stableBuild24 = 24
        val releaseBuild52 = 52

        fun shouldShowWhatsNew(currentCode: Int, lastAckCode: Int): Boolean {
            return lastAckCode < currentCode
        }

        assertTrue(shouldShowWhatsNew(releaseBuild52, betaBuild51))
        assertTrue(shouldShowWhatsNew(releaseBuild52, stableBuild24))
        assertFalse(shouldShowWhatsNew(releaseBuild52, releaseBuild52))
    }
}

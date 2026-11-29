package com.ninemoonsmusic.dbmeter

import com.ninemoonsmusic.dbmeter.data.update.AppUpdateInfo
import org.junit.Assert.*
import org.junit.Test

class AppUpdateInfoTest {

    @Test
    fun testFromJson_validCompletePayload() {
        val json = """
            {
                "versionCode": 9,
                "versionName": "1.2.2",
                "releaseChannel": "Beta",
                "releaseDate": "November 20, 2026",
                "downloadUrl": "https://example.com/download/app.apk",
                "releasePageUrl": "https://example.com/releases/v1.2.2",
                "apkSizeMb": 10.4,
                "isMandatory": true,
                "minSdk": 24,
                "changelog": {
                    "new": ["Feature Alpha", "Feature Beta"],
                    "improved": ["Performance boost"],
                    "fixed": ["Crash fix"]
                }
            }
        """.trimIndent()

        val info = AppUpdateInfo.fromJson(json)
        assertNotNull(info)
        info!!

        assertEquals(9, info.versionCode)
        assertEquals("1.2.2", info.versionName)
        assertEquals("Beta", info.releaseChannel)
        assertEquals("November 20, 2026", info.releaseDate)
        assertEquals("https://example.com/download/app.apk", info.downloadUrl)
        assertEquals("https://example.com/releases/v1.2.2", info.releasePageUrl)
        assertEquals(10.4, info.apkSizeMb, 0.01)
        assertTrue(info.isMandatory)
        assertEquals(24, info.minSdk)

        assertEquals(2, info.changelogNew.size)
        assertEquals("Feature Alpha", info.changelogNew[0])
        assertEquals("Feature Beta", info.changelogNew[1])

        assertEquals(1, info.changelogImproved.size)
        assertEquals("Performance boost", info.changelogImproved[0])

        assertEquals(1, info.changelogFixed.size)
        assertEquals("Crash fix", info.changelogFixed[0])
    }

    @Test
    fun testIsNewerThan_correctlyComparesVersionCodes() {
        val info = AppUpdateInfo(
            versionCode = 8,
            versionName = "1.2.1",
            releaseChannel = "Beta"
        )

        assertTrue(info.isNewerThan(7))
        assertFalse(info.isNewerThan(8))
        assertFalse(info.isNewerThan(9))
    }

    @Test
    fun testFromJson_emptyOrInvalidJson_returnsNull() {
        assertNull(AppUpdateInfo.fromJson(""))
        assertNull(AppUpdateInfo.fromJson("   "))
        assertNull(AppUpdateInfo.fromJson("not-json"))
        assertNull(AppUpdateInfo.fromJson("{}"))
        assertNull(AppUpdateInfo.fromJson("""{"versionCode": 8}""")) // missing versionName
    }

    @Test
    fun testFromJson_optionalChangelogMissing_defaultsToEmptyLists() {
        val json = """
            {
                "versionCode": 8,
                "versionName": "1.2.1"
            }
        """.trimIndent()

        val info = AppUpdateInfo.fromJson(json)
        assertNotNull(info)
        info!!

        assertEquals(8, info.versionCode)
        assertEquals("1.2.1", info.versionName)
        assertEquals("Beta", info.releaseChannel)
        assertFalse(info.isMandatory)
        assertTrue(info.changelogNew.isEmpty())
        assertTrue(info.changelogImproved.isEmpty())
        assertTrue(info.changelogFixed.isEmpty())
    }
}

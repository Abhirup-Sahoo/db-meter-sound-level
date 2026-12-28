package com.ninemoonsmusic.dbmeter

import com.ninemoonsmusic.dbmeter.data.map.CoarseLocationProvider
import com.ninemoonsmusic.dbmeter.domain.map.ContributionPreferencesState
import com.ninemoonsmusic.dbmeter.ui.navigation.Screen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class WorldMapPrivacyAndPermissionTest {

    @Test
    fun manifest_requestsOnlyCoarseLocationNeverFineOrBackground() {
        val local = File("src/main/AndroidManifest.xml")
        val root = File("app/src/main/AndroidManifest.xml")
        val manifest = (if (local.exists()) local else root).readText(Charsets.UTF_8)

        assertTrue(manifest.contains("android.permission.ACCESS_COARSE_LOCATION"))
        // Only tools:node="remove" is permitted to strip MapLibre's transitive ACCESS_FINE_LOCATION merge
        val hasActiveFinePermission = Regex(
            """<uses-permission[^>]*ACCESS_FINE_LOCATION(?![^>]*tools:node="remove")[^>]*>""",
            RegexOption.DOT_MATCHES_ALL
        ).containsMatchIn(manifest)
        assertFalse("Active ACCESS_FINE_LOCATION must not be declared", hasActiveFinePermission)
        assertTrue(manifest.contains("tools:node=\"remove\""))
        assertFalse(manifest.contains("android.permission.ACCESS_BACKGROUND_LOCATION"))
        assertFalse(manifest.contains("com.mapbox"))
        assertFalse(manifest.contains("com.google.android.geo.API_KEY"))
    }

    @Test
    fun contributionDefaults_areStrictlyOptInDisabled() {
        val defaults = ContributionPreferencesState()
        assertFalse(defaults.contributionEnabled)
        assertFalse(defaults.consentPrompted)
        assertEquals("", defaults.contributorSalt)
    }

    @Test
    fun coarseLocationProvider_neverReturnsExactGpsCoordinates() {
        val exactLat = 40.748817
        val exactLon = -73.985428
        val cell = CoarseLocationProvider.toCoarseCellOnly(exactLat, exactLon)
        assertNotNull(cell)
        // Quantized to 0.05 deg grid (~5.5 km), never identical to raw GPS fix
        assertNotEquals(exactLat, cell!!.cellLat, 1e-6)
        assertNotEquals(exactLon, cell.cellLon, 1e-6)
        assertTrue(cell.cellId.startsWith("g_"))

        assertNull(CoarseLocationProvider.toCoarseCellOnly(Double.NaN, exactLon))
    }

    @Test
    fun navigation_registersWorldMapWithoutCrowdingBottomDock() {
        assertEquals("world_map", Screen.WorldMap.route)
        assertEquals("World Noise Map", Screen.WorldMap.title)
        assertEquals(5, Screen.bottomNavItems.size)
        assertFalse(Screen.bottomNavItems.contains(Screen.WorldMap))
    }
}

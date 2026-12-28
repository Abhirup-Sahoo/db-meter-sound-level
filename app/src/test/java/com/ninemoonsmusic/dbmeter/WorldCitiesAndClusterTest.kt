package com.ninemoonsmusic.dbmeter

import com.ninemoonsmusic.dbmeter.data.map.MapClusterer
import com.ninemoonsmusic.dbmeter.data.map.WorldCitiesIndex
import com.ninemoonsmusic.dbmeter.domain.map.MapTimeWindow
import com.ninemoonsmusic.dbmeter.domain.map.NoiseAggregationEngine
import com.ninemoonsmusic.dbmeter.domain.map.NoiseCell
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class WorldCitiesAndClusterTest {

    @Test
    fun worldCitiesIndex_parsesBundledTsvAndRanksSearchMatches() {
        val tsvFile = File("src/main/assets/world_cities.tsv")
        val fallbackFile = File("app/src/main/assets/world_cities.tsv")
        val actualFile = if (tsvFile.exists()) tsvFile else fallbackFile
        assertTrue("Expected bundled world_cities.tsv to exist", actualFile.exists())

        val cities = WorldCitiesIndex.parseTsv(actualFile.readText(Charsets.UTF_8))
        assertTrue("Expected >= 500 bundled world cities", cities.size >= 500)

        val nyc = WorldCitiesIndex.search(cities, "new york")
        assertTrue(nyc.isNotEmpty())
        assertEquals("New York", nyc.first().name)

        val london = WorldCitiesIndex.search(cities, "lon")
        assertTrue(london.any { it.name.equals("London", ignoreCase = true) })

        assertTrue(WorldCitiesIndex.search(cities, "   ").isEmpty())
        assertTrue(WorldCitiesIndex.parseTsv("bad\tline\nNaN\tX\tNaN\t0").isEmpty())
    }

    @Test
    fun mapClusterer_groupsLowZoomWithEnergyAverageAndExpandsAtHighZoom() {
        val now = 1_800_000_000_000L
        val c1 = NoiseCell("g_755_-2448", 37.75, -122.40, 60.0, 3, 5, MapTimeWindow.LIVE, now, "San Francisco")
        val c2 = NoiseCell("g_756_-2449", 37.80, -122.45, 80.0, 4, 5, MapTimeWindow.LIVE, now + 1000, "Oakland")
        val suppressed = NoiseCell("g_757_-2450", 37.85, -122.50, 90.0, 2, 5, MapTimeWindow.LIVE, now, "Hidden")

        val lowZoom = MapClusterer.cluster(listOf(c1, c2, suppressed), zoom = 3.0)
        assertEquals(1, lowZoom.size)
        assertTrue(lowZoom.first().isCluster)
        assertEquals(2, lowZoom.first().cellCount)
        assertEquals(7, lowZoom.first().contributorCount)
        assertEquals(10, lowZoom.first().reportCount)
        // Energy average of equal-weight 60 dB and 80 dB is ~77.03 dB, NOT arithmetic 70.0 dB
        val expected = NoiseAggregationEngine.logarithmicAverageDb(listOf(60.0, 80.0))!!
        assertEquals(expected, lowZoom.first().avgDb, 1e-4)
        assertNotEquals(70.0, lowZoom.first().avgDb, 1.0)

        val highZoom = MapClusterer.cluster(listOf(c1, c2, suppressed), zoom = 11.0)
        assertEquals(2, highZoom.size)
        assertTrue(highZoom.none { it.isCluster })
        assertFalse(highZoom.any { it.id == "g_757_-2450" })
    }
}

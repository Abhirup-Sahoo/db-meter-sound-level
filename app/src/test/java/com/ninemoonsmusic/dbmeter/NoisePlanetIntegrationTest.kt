package com.ninemoonsmusic.dbmeter

import com.ninemoonsmusic.dbmeter.data.map.NoisePlanetGeoJsonParser
import com.ninemoonsmusic.dbmeter.data.map.NoisePlanetRepository
import com.ninemoonsmusic.dbmeter.data.map.ZipRangeReader
import com.ninemoonsmusic.dbmeter.domain.map.GeoBounds
import com.ninemoonsmusic.dbmeter.domain.map.NoiseDataOrigin
import com.ninemoonsmusic.dbmeter.domain.map.NoiseDatasetKind
import com.ninemoonsmusic.dbmeter.domain.map.NoisePlanetAggregator
import com.ninemoonsmusic.dbmeter.domain.map.NoisePlanetFeature
import com.ninemoonsmusic.dbmeter.domain.map.NoisePlanetLoadResult
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class NoisePlanetIntegrationTest {

    @get:Rule
    val tempDir = TemporaryFolder()

    @Test
    fun geoJsonParser_parsesAreasTracksAndPointsWithLaeqLa50AndTimestamps() {
        val areasJson = """
            {
              "type": "FeatureCollection",
              "features": [
                {
                  "type": "Feature",
                  "geometry": {
                    "type": "Polygon",
                    "coordinates": [[[88.36, 22.57], [88.361, 22.571], [88.362, 22.57], [88.36, 22.57]]]
                  },
                  "properties": {
                    "cell_q": 321160,
                    "cell_r": 114354,
                    "laeq": 81.22,
                    "la50": 73.93,
                    "measure_count": 245,
                    "first_measure_ISO_8601": "2022-10-21T21:08:09+05:30",
                    "first_measure_epoch": 1666366689000,
                    "last_measure_ISO_8601": "2024-12-28T17:05:44+05:30",
                    "last_measure_epoch": 1735385744000
                  }
                },
                {
                  "type": "Feature",
                  "geometry": { "type": "Point", "coordinates": [250.0, 99.0] },
                  "properties": { "laeq": 55.0 }
                }
              ]
            }
        """.trimIndent()
        val areas = NoisePlanetGeoJsonParser.parse(
            jsonText = areasJson,
            kind = NoiseDatasetKind.AREA_HEXAGON,
            country = "India",
            regionName = "Kolkata, West Bengal"
        ).getOrThrow()
        assertEquals(1, areas.size)
        val a = areas.first()
        assertEquals("area_321160_114354", a.id)
        assertEquals(81.22, a.laeqDb, 0.01)
        assertEquals(73.93, a.la50Db!!, 0.01)
        assertEquals(245, a.measureCount)
        assertEquals(2024, a.latestYear)
        assertEquals(4, a.polygonRing.size)
        assertEquals(NoiseDataOrigin.MEASURED_COMMUNITY, a.origin)
        assertTrue(a.licenseName.contains("ODbL"))

        // Viewport bounds filter excludes Kolkata when looking at Europe
        val europe = GeoBounds(minLat = 40.0, minLon = -10.0, maxLat = 60.0, maxLon = 20.0)
        val filtered = NoisePlanetGeoJsonParser.parse(areasJson, NoiseDatasetKind.AREA_HEXAGON, "India", "Kolkata", bounds = europe).getOrThrow()
        assertTrue(filtered.isEmpty())

        val trackJson = """
            {
              "type": "FeatureCollection",
              "features": [{
                "type": "Feature",
                "geometry": { "type": "Point", "coordinates": [77.25, 29.09] },
                "properties": {
                  "track_uuid": "e24d77f4-6b92-4502-8e24-6bd187eb9feb",
                  "noise_level": 90.45,
                  "time_length": 50.0,
                  "time_ISO8601": "2018-11-10T11:15:42+05:30",
                  "time_epoch": 1541828742000
                }
              }]
            }
        """.trimIndent()
        val tracks = NoisePlanetGeoJsonParser.parse(trackJson, NoiseDatasetKind.TRACK_SESSION, "India", "Baghpat").getOrThrow()
        assertEquals(1, tracks.size)
        assertEquals(90.45, tracks.first().laeqDb, 0.01)
        assertNull(tracks.first().la50Db)
        assertEquals(50, tracks.first().measureCount)

        val pointJson = """
            {
              "type": "FeatureCollection",
              "features": [{
                "type": "Feature",
                "geometry": { "type": "Point", "coordinates": [86.50, 25.32, 3] },
                "properties": { "pk_track": 544973, "noise_level": 84.33, "time_ISO8601": "2024-06-24T21:36:44+05:30", "time_epoch": 1719245204000 }
              }]
            }
        """.trimIndent()
        val points = NoisePlanetGeoJsonParser.parse(pointJson, NoiseDatasetKind.POINT_SAMPLE, "India", "Munger").getOrThrow()
        assertEquals(1, points.size)
        assertEquals(84.33, points.first().laeqDb, 0.01)
    }

    @Test
    fun aggregator_computesEnergyWeightedLaeqAndHonestReportAndAttribution() {
        val f1 = NoisePlanetFeature(
            id = "a1", kind = NoiseDatasetKind.AREA_HEXAGON, country = "India", regionName = "Kolkata",
            centerLat = 22.57, centerLon = 88.36, laeqDb = 60.0, la50Db = 55.0, measureCount = 100,
            firstMeasureEpochMs = 1700000000000L, lastMeasureEpochMs = 1730000000000L,
            firstMeasureIso = "2023-11-14T10:00:00+05:30", lastMeasureIso = "2024-10-27T10:00:00+05:30"
        )
        val f2 = f1.copy(id = "a2", laeqDb = 70.0, la50Db = 65.0, measureCount = 100)
        val report = NoisePlanetAggregator.buildReport(
            title = "Kolkata, West Bengal",
            country = "India",
            regionName = "Kolkata, West Bengal",
            features = listOf(f1, f2),
            datasetUpdateDate = "Mon, 14 Jul 2025 11:26:20 GMT",
            isFromCache = false
        )
        // Energy mean of 60 dB and 70 dB is ~67.4 dB (NOT arithmetic 65.0 dB)
        assertEquals(67.40, report.avgLaeqDb!!, 0.1)
        assertEquals(60.0, report.la50Db!!, 0.01)
        assertEquals(200, report.totalMeasureSeconds)
        assertEquals("Moderate sample", report.confidenceLabel)
        assertTrue(report.sourceName.contains("Noise-Planet"))
        assertTrue(report.licenseName.contains("ODbL"))
        assertEquals(NoiseDataOrigin.MEASURED_COMMUNITY, report.origin)

        val empty = NoisePlanetAggregator.buildReport("Nowhere", "India", "Nowhere", emptyList(), "2025-07-14", false)
        assertNull(empty.avgLaeqDb)
        assertEquals("No data", empty.confidenceLabel)
    }

    @Test
    fun zipRangeReader_readsCentralDirectoryAndDecompressesAndBlocksPathTraversal() {
        val sampleGeo = """{"type":"FeatureCollection","features":[{"type":"Feature","geometry":{"type":"Point","coordinates":[88.36,22.57]},"properties":{"laeq":68.5,"la50":62.0,"measure_count":42}}]}"""
        val zipBytes = buildInMemoryZip(
            mapOf(
                "India_West Bengal_Kolkata.areas.geojson" to sampleGeo,
                "../evil.areas.geojson" to sampleGeo
            )
        )
        val pointer = ZipRangeReader.parseEndOfCentralDirectory(zipBytes)
        assertNotNull(pointer)
        val cdBytes = zipBytes.copyOfRange(pointer!!.offset.toInt(), (pointer.offset + pointer.size).toInt())
        val entries = ZipRangeReader.parseCentralDirectory(cdBytes, expectedCountry = "India")
        // Traversal entry must be rejected
        assertEquals(1, entries.size)
        val entry = entries.first()
        assertEquals("West Bengal", entry.stateName)
        assertEquals("Kolkata", entry.districtName)

        val localHeader = zipBytes.copyOfRange(entry.localHeaderOffset.toInt(), (entry.localHeaderOffset + 30).toInt())
        val dataOffset = ZipRangeReader.parseLocalDataOffset(localHeader, entry.localHeaderOffset)!!
        val payload = zipBytes.copyOfRange(dataOffset.toInt(), (dataOffset + entry.compressedSize).toInt())
        val inflated = ZipRangeReader.decompressEntry(payload, entry.compressionMethod).getOrThrow()
        assertEquals(sampleGeo, inflated.toString(Charsets.UTF_8))

        // Corrupt bytes fail gracefully
        assertNull(ZipRangeReader.parseEndOfCentralDirectory("not-a-zip".toByteArray()))
        assertTrue(ZipRangeReader.decompressEntry(byteArrayOf(1, 2, 3, 4), 8).isFailure ||
            ZipRangeReader.decompressEntry(byteArrayOf(1, 2, 3, 4), 8).getOrNull()?.isEmpty() == true)
    }

    @Test
    fun repository_supportsIncrementalEtagCacheOfflineFallbackAndHttpErrors() = runBlocking {
        val sampleGeo = """{"type":"FeatureCollection","features":[{"type":"Feature","geometry":{"type":"Polygon","coordinates":[[[88.36,22.57],[88.361,22.571],[88.362,22.57],[88.36,22.57]]]},"properties":{"cell_q":1,"cell_r":2,"laeq":72.5,"la50":66.0,"measure_count":88,"first_measure_ISO_8601":"2024-03-01T12:00:00+05:30","last_measure_ISO_8601":"2024-03-02T12:00:00+05:30"}}]}"""
        val zipBytes = buildInMemoryZip(mapOf("India_West Bengal_Kolkata.areas.geojson" to sampleGeo))
        var mode = "online"
        var rangeRequests = 0

        val mockInterceptor = Interceptor { chain ->
            val req = chain.request()
            if (mode == "offline") throw IOException("No network")
            if (mode == "500") {
                return@Interceptor Response.Builder()
                    .request(req).protocol(Protocol.HTTP_1_1).code(500).message("Server Error")
                    .body("".toResponseBody("text/plain".toMediaType())).build()
            }
            if (mode == "404") {
                return@Interceptor Response.Builder()
                    .request(req).protocol(Protocol.HTTP_1_1).code(404).message("Not Found")
                    .body("".toResponseBody("text/plain".toMediaType())).build()
            }
            if (req.method == "HEAD") {
                return@Interceptor Response.Builder()
                    .request(req).protocol(Protocol.HTTP_1_1).code(200).message("OK")
                    .header("Content-Length", zipBytes.size.toString())
                    .header("ETag", "\"etag-v1\"")
                    .header("Last-Modified", "Mon, 14 Jul 2025 11:26:20 GMT")
                    .body("".toResponseBody("application/zip".toMediaType())).build()
            }
            rangeRequests++
            val rangeHdr = req.header("Range").orEmpty().removePrefix("bytes=")
            val start = rangeHdr.substringBefore("-").toInt()
            val end = rangeHdr.substringAfter("-").toInt().coerceAtMost(zipBytes.lastIndex)
            val slice = zipBytes.copyOfRange(start, end + 1)
            Response.Builder()
                .request(req).protocol(Protocol.HTTP_1_1).code(206).message("Partial Content")
                .header("Content-Range", "bytes $start-$end/${zipBytes.size}")
                .body(slice.toResponseBody("application/zip".toMediaType())).build()
        }

        val repo = NoisePlanetRepository(
            cacheDir = tempDir.newFolder("np_cache"),
            httpClient = OkHttpClient.Builder().addInterceptor(mockInterceptor).build()
        )

        // 1. First load fetches CD via Range requests
        val idx1 = repo.loadCountryIndex("India") as NoisePlanetLoadResult.Success
        assertEquals(1, idx1.data.entries.size)
        assertEquals(2, rangeRequests)

        // 2. Force refresh with unchanged ETag skips re-downloading CD
        val idx2 = repo.loadCountryIndex("India", forceRefresh = true) as NoisePlanetLoadResult.Success
        assertTrue(idx2.fromCache)
        assertEquals(2, rangeRequests)

        // 3. Load Kolkata district via single-entry Range fetch
        val entry = idx1.data.entries.first()
        val feats1 = repo.loadRegionFeatures(idx1.data, entry) as NoisePlanetLoadResult.Success
        assertEquals(1, feats1.data.size)
        assertEquals(72.5, feats1.data.first().laeqDb, 0.01)

        // 4. Offline falls back cleanly to cached region data
        mode = "offline"
        val offlineFallback = repo.loadRegionFeatures(idx1.data, entry, forceRefresh = true) as NoisePlanetLoadResult.Success
        assertTrue(offlineFallback.fromCache)
        assertTrue(offlineFallback.isOfflineFallback)

        // 5. Missing country returns honest Empty on 404
        mode = "404"
        val missing = repo.loadCountryIndex("Atlantis")
        assertTrue(missing is NoisePlanetLoadResult.Empty)

        // 6. Server 500 without cache returns Error
        mode = "500"
        val err = repo.loadCountryIndex("Germany")
        assertTrue(err is NoisePlanetLoadResult.Error)
    }

    @Test
    fun cityAliasMatching_resolvesCommonIndianCityNames() {
        val entries = listOf(
            com.ninemoonsmusic.dbmeter.domain.map.NoisePlanetZipEntry(
                "India_Karnataka_Bangalore.areas.geojson", "India", "Karnataka", "Bangalore",
                NoiseDatasetKind.AREA_HEXAGON, 8, 1000, 5000, 0, "2025-07-14"
            ),
            com.ninemoonsmusic.dbmeter.domain.map.NoisePlanetZipEntry(
                "India_West Bengal_Kolkata.areas.geojson", "India", "West Bengal", "Kolkata",
                NoiseDatasetKind.AREA_HEXAGON, 8, 1000, 5000, 0, "2025-07-14"
            )
        )
        assertEquals("Bangalore", NoisePlanetRepository.matchEntries(entries, "Bengaluru").first().districtName)
        assertEquals("Kolkata", NoisePlanetRepository.matchEntries(entries, "Calcutta").first().districtName)
    }

    @Test
    fun thirdPartyLicensesFile_containsOdblAndNoisePlanetAttribution() {
        val file = File("THIRD_PARTY_LICENSES.md").takeIf { it.exists() } ?: File("../THIRD_PARTY_LICENSES.md")
        assertTrue("THIRD_PARTY_LICENSES.md should exist", file.exists())
        val text = file.readText(Charsets.UTF_8)
        assertTrue(text.contains("Noise-Planet"))
        assertTrue(text.contains("ODbL"))
        assertTrue(text.contains("DbCL"))
        assertTrue(text.contains("OpenStreetMap"))
    }

    @Test
    fun globalCountryCatalog_coversAllContinentsAndPaletteMapsBlueToPurple() {
        val catalog = com.ninemoonsmusic.dbmeter.domain.map.NoiseCountryCatalog.ALL
        assertTrue("Expected 30+ verified global archives", catalog.size >= 30)
        assertNotNull(com.ninemoonsmusic.dbmeter.domain.map.NoiseCountryCatalog.findByName("India"))
        assertNotNull(com.ninemoonsmusic.dbmeter.domain.map.NoiseCountryCatalog.findByName("Brazil"))
        assertNotNull(com.ninemoonsmusic.dbmeter.domain.map.NoiseCountryCatalog.findByName("Australia"))
        assertNotNull(com.ninemoonsmusic.dbmeter.domain.map.NoiseCountryCatalog.findByName("South Africa"))
        assertNotNull(com.ninemoonsmusic.dbmeter.domain.map.NoiseCountryCatalog.findByName("Antarctica"))
        assertEquals(
            com.ninemoonsmusic.dbmeter.domain.map.NoiseScalePalette.BANDS.first().hex,
            com.ninemoonsmusic.dbmeter.domain.map.NoiseScalePalette.hexForDb(35.0)
        )
        assertEquals(
            com.ninemoonsmusic.dbmeter.domain.map.NoiseScalePalette.BANDS.last().hex,
            com.ninemoonsmusic.dbmeter.domain.map.NoiseScalePalette.hexForDb(92.0)
        )
        val report = NoisePlanetAggregator.buildReport("Test", "India", "Test", emptyList(), "2025-07-14", false)
        assertNull(report.ldenDb)
        assertNull(report.lnightDb)
    }

    @Test
    fun worldOverviewSeeds_coverAllSevenContinents() {
        val expectedContinents = setOf(
            com.ninemoonsmusic.dbmeter.domain.map.NoiseContinent.NORTH_AMERICA,
            com.ninemoonsmusic.dbmeter.domain.map.NoiseContinent.SOUTH_AMERICA,
            com.ninemoonsmusic.dbmeter.domain.map.NoiseContinent.EUROPE,
            com.ninemoonsmusic.dbmeter.domain.map.NoiseContinent.ASIA,
            com.ninemoonsmusic.dbmeter.domain.map.NoiseContinent.AFRICA,
            com.ninemoonsmusic.dbmeter.domain.map.NoiseContinent.OCEANIA,
            com.ninemoonsmusic.dbmeter.domain.map.NoiseContinent.ANTARCTICA
        )
        val seeds = com.ninemoonsmusic.dbmeter.domain.map.NoiseCountryCatalog.WORLD_OVERVIEW_SEEDS
        assertEquals(expectedContinents, seeds.map { it.continent }.toSet())
        assertEquals(7, seeds.size)
        seeds.forEach { seed ->
            assertTrue("Seed country must be in catalog: ${seed.country}", com.ninemoonsmusic.dbmeter.domain.map.NoiseCountryCatalog.findByName(seed.country) != null)
            assertTrue("Seed preferred entry must end with .areas.geojson", seed.preferredEntryName.endsWith(".areas.geojson"))
        }
    }

    @Test
    fun parseDirectoryHtml_extractsSafeDecodedCountriesAndRejectsTraversal() {
        val html = """
            <html><body>
            <a href="../evil.zip">evil</a>
            <a href="sub/dir.zip">nested</a>
            <a href="dir\backslash.zip">win</a>
            <a href="readme.txt">readme</a>
            <a href="dump.zip">dump</a>
            <a href="India.zip">India.zip</a>
            <a href="United%20States.zip">United States.zip</a>
            <a href="C%C3%B4te%20d%27Ivoire.zip">Cote d'Ivoire.zip</a>
            <a href="Antarctica.zip">Antarctica.zip</a>
            <a href="India.zip">India duplicate</a>
            </body></html>
        """.trimIndent()
        val parsed = NoisePlanetRepository.parseDirectoryHtml(html)
        assertEquals(
            listOf("Antarctica", "Côte d'Ivoire", "India", "United States"),
            parsed
        )
    }

    private fun buildInMemoryZip(files: Map<String, String>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zos ->
            files.forEach { (name, content) ->
                val e = ZipEntry(name)
                zos.putNextEntry(e)
                zos.write(content.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
        }
        return out.toByteArray()
    }
}

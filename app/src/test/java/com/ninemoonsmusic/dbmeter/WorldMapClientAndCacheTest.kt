package com.ninemoonsmusic.dbmeter

import com.ninemoonsmusic.dbmeter.data.map.SupabaseClientConfig
import com.ninemoonsmusic.dbmeter.data.map.SupabaseNoiseMapRepository
import com.ninemoonsmusic.dbmeter.data.map.WorldMapCacheStore
import com.ninemoonsmusic.dbmeter.domain.map.GeoBounds
import com.ninemoonsmusic.dbmeter.domain.map.MapTimeWindow
import com.ninemoonsmusic.dbmeter.domain.map.NoiseAggregationEngine
import com.ninemoonsmusic.dbmeter.domain.map.NoiseCell
import com.ninemoonsmusic.dbmeter.domain.map.NoiseReportSubmission
import com.ninemoonsmusic.dbmeter.domain.map.ReportSubmitResult
import com.ninemoonsmusic.dbmeter.domain.map.WorldNoiseResult
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.net.InetAddress
import java.net.ServerSocket
import java.nio.file.Files
import java.util.Base64
import kotlin.concurrent.thread

class WorldMapClientAndCacheTest {

    private val worldBounds = GeoBounds(-85.0, -180.0, 85.0, 180.0)
    private val validHash = "a".repeat(64)

    private fun fakeJwtWithRole(role: String): String {
        val enc = Base64.getUrlEncoder().withoutPadding()
        val header = enc.encodeToString("""{"alg":"HS256","typ":"JWT"}""".toByteArray(Charsets.UTF_8))
        val payload = enc.encodeToString("""{"role":"$role","iss":"supabase"}""".toByteArray(Charsets.UTF_8))
        return "$header.$payload.sig"
    }

    private fun startServer(
        handler: (requestLine: String, body: String) -> Pair<String, String>
    ): Pair<Int, ServerSocket> {
        val server = ServerSocket(0, 8, InetAddress.getByName("127.0.0.1"))
        thread(isDaemon = true) {
            while (!server.isClosed) {
                try {
                    server.accept().use { client ->
                        val reader = client.getInputStream().bufferedReader(Charsets.UTF_8)
                        val requestLine = reader.readLine().orEmpty()
                        var contentLength = 0
                        while (true) {
                            val line = reader.readLine() ?: break
                            if (line.isEmpty()) break
                            if (line.startsWith("Content-Length:", ignoreCase = true)) {
                                contentLength = line.substringAfter(':').trim().toIntOrNull() ?: 0
                            }
                        }
                        val bodyChars = CharArray(contentLength)
                        var readTotal = 0
                        while (readTotal < contentLength) {
                            val r = reader.read(bodyChars, readTotal, contentLength - readTotal)
                            if (r <= 0) break
                            readTotal += r
                        }
                        val (status, respBody) = handler(requestLine, String(bodyChars, 0, readTotal))
                        val respBytes = respBody.toByteArray(Charsets.UTF_8)
                        val headers = "HTTP/1.1 $status\r\nContent-Type: application/json\r\nContent-Length: ${respBytes.size}\r\nConnection: close\r\n\r\n"
                            .toByteArray(Charsets.UTF_8)
                        client.getOutputStream().use { out ->
                            out.write(headers)
                            out.write(respBytes)
                            out.flush()
                        }
                    }
                } catch (_: Exception) {
                    if (server.isClosed) break
                }
            }
        }
        return server.localPort to server
    }

    private fun tempCacheFile(): File =
        Files.createTempFile("world_map_cache_test", ".json").toFile().apply { deleteOnExit() }

    @Test
    fun supabaseConfig_enforcesHttpsAndRejectsServiceRoleKeys() {
        val anonJwt = fakeJwtWithRole("anon")
        val serviceRoleJwt = fakeJwtWithRole("service_role")

        assertTrue(SupabaseClientConfig.isSafeBaseUrl("https://example.supabase.co"))
        assertFalse(SupabaseClientConfig.isSafeBaseUrl("http://example.supabase.co"))
        assertFalse(SupabaseClientConfig.isSafeBaseUrl("https://user:pass@example.supabase.co"))
        assertTrue(SupabaseClientConfig.isSafeBaseUrl("http://127.0.0.1:54321", allowLoopbackHttp = true))

        assertTrue(SupabaseClientConfig.isSafeAnonKey(anonJwt))
        assertFalse(SupabaseClientConfig.isSafeAnonKey(serviceRoleJwt))
        assertFalse(SupabaseClientConfig.isSafeAnonKey("sb_service_role_secret"))
        assertFalse(SupabaseClientConfig.isSafeAnonKey(""))
    }

    @Test
    fun repository_returnsUnconfiguredWhenCredentialsMissing() = runBlocking {
        val repo = SupabaseNoiseMapRepository(
            config = SupabaseClientConfig("", ""),
            cacheStore = WorldMapCacheStore(tempCacheFile())
        )
        assertFalse(repo.isConfigured)
        assertEquals(WorldNoiseResult.Unconfigured, repo.fetchNoiseCells(MapTimeWindow.LIVE, worldBounds))
        val submission = NoiseReportSubmission(
            contributorHash = validHash,
            coarseLat = 37.75,
            coarseLon = -122.40,
            estimatedDb = 60.0,
            weightingMode = "A",
            clientMeasuredAtIso = NoiseAggregationEngine.formatIso8601Utc(System.currentTimeMillis()),
            appVersion = "1.4.50",
            qualityMetaJson = "{}"
        )
        assertEquals(ReportSubmitResult.Unconfigured, repo.submitReport(submission))
    }

    @Test
    fun fetchNoiseCells_suppressesLowContributorsAndCachesValidCells() = runBlocking {
        val cacheFile = tempCacheFile()
        val nowIso = NoiseAggregationEngine.formatIso8601Utc(System.currentTimeMillis())
        val (port, server) = startServer { req, body ->
            assertTrue(req.contains("/rest/v1/rpc/get_noise_cells"))
            assertTrue(body.contains("\"p_time_window\":\"24h\""))
            "200 OK" to """
                [
                  {"cell_id":"g_755_-2448","cell_lat":37.75,"cell_lon":-122.40,"avg_db":68.4,"contributor_count":4,"report_count":7,"area_label":"San Francisco","updated_at":"$nowIso"},
                  {"cell_id":"g_0_0","cell_lat":0.0,"cell_lon":0.0,"avg_db":55.0,"contributor_count":2,"report_count":5,"area_label":"Suppressed","updated_at":"$nowIso"}
                ]
            """.trimIndent()
        }
        try {
            val repo = SupabaseNoiseMapRepository(
                config = SupabaseClientConfig("http://127.0.0.1:$port", fakeJwtWithRole("anon"), allowLoopbackHttp = true),
                cacheStore = WorldMapCacheStore(cacheFile)
            )
            val result = repo.fetchNoiseCells(MapTimeWindow.TWENTY_FOUR_HOURS, worldBounds, forceRefresh = true)
            assertTrue(result is WorldNoiseResult.Success)
            val success = result as WorldNoiseResult.Success
            assertEquals(1, success.cells.size)
            assertEquals("g_755_-2448", success.cells.first().cellId)
            assertEquals(4, success.cells.first().contributorCount)
            assertFalse(success.fromCache)

            // Subsequent non-forced call hits cache
            val cachedResult = repo.fetchNoiseCells(MapTimeWindow.TWENTY_FOUR_HOURS, worldBounds, forceRefresh = false)
            assertTrue(cachedResult is WorldNoiseResult.Success)
            assertTrue((cachedResult as WorldNoiseResult.Success).fromCache)
            assertEquals(1, cachedResult.cells.size)
        } finally {
            server.close()
        }
    }

    @Test
    fun submitReport_mapsAcceptedRateLimitedRejectedAndInvalidPrecheck() = runBlocking {
        var mode = "accept"
        var serverHits = 0
        val (port, server) = startServer { req, _ ->
            serverHits++
            assertTrue(req.contains("/rest/v1/rpc/submit_noise_report"))
            when (mode) {
                "accept" -> "200 OK" to """{"status":"accepted"}"""
                "rate_limit" -> "400 Bad Request" to """{"message":"rate_limit_exceeded: cooldown_60s"}"""
                else -> "400 Bad Request" to """{"message":"invalid_estimated_db"}"""
            }
        }
        try {
            val repo = SupabaseNoiseMapRepository(
                config = SupabaseClientConfig("http://127.0.0.1:$port", fakeJwtWithRole("anon"), allowLoopbackHttp = true),
                cacheStore = WorldMapCacheStore(tempCacheFile())
            )
            val valid = NoiseReportSubmission(
                contributorHash = validHash,
                coarseLat = 37.75,
                coarseLon = -122.40,
                estimatedDb = 63.0,
                weightingMode = "A",
                clientMeasuredAtIso = NoiseAggregationEngine.formatIso8601Utc(System.currentTimeMillis()),
                appVersion = "1.4.50",
                qualityMetaJson = """{"calibrated":false}"""
            )

            // Invalid dB blocked before hitting network
            val invalidRes = repo.submitReport(valid.copy(estimatedDb = 200.0))
            assertTrue(invalidRes is ReportSubmitResult.Rejected)
            assertEquals(0, serverHits)

            mode = "accept"
            assertEquals(ReportSubmitResult.Accepted, repo.submitReport(valid))
            mode = "rate_limit"
            assertEquals(ReportSubmitResult.RateLimited, repo.submitReport(valid))
            mode = "reject"
            assertTrue(repo.submitReport(valid) is ReportSubmitResult.Rejected)
            assertEquals(3, serverHits)
        } finally {
            server.close()
        }
    }

    @Test
    fun cacheStore_handlesTtlExpiryAndCorruption() {
        val file = tempCacheFile()
        val store = WorldMapCacheStore(file)
        val t0 = 1_800_000_000_000L
        val cell = NoiseCell("g_1_1", 0.05, 0.05, 65.0, 3, 3, MapTimeWindow.LIVE, t0, "Test Area")
        store.write(MapTimeWindow.LIVE, listOf(cell), t0)

        val fresh = store.read(MapTimeWindow.LIVE, t0 + 30_000L)
        assertNotNull(fresh)
        assertFalse(fresh!!.isExpired)
        assertEquals(1, fresh.cells.size)

        val expired = store.read(MapTimeWindow.LIVE, t0 + 5 * 60_000L)
        assertNotNull(expired)
        assertTrue(expired!!.isExpired)

        file.writeText("{corrupt-json", Charsets.UTF_8)
        assertEquals(null, store.read(MapTimeWindow.LIVE, t0))
    }
}

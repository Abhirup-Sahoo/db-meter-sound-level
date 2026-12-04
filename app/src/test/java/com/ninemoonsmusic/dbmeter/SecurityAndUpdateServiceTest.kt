package com.ninemoonsmusic.dbmeter

import com.ninemoonsmusic.dbmeter.data.update.AppUpdateService
import com.ninemoonsmusic.dbmeter.data.update.UpdateCheckResult
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.net.InetAddress
import java.net.ServerSocket
import kotlin.concurrent.thread

/**
 * JVM integration and security tests verifying HTTPS-enforced update metadata checks,
 * redirect/scheme validation, payload size bounds, and debug loopback behavior.
 */
class SecurityAndUpdateServiceTest {

    private fun startLoopbackHttpServer(
        handler: (requestLine: String) -> ByteArray
    ): Pair<Int, ServerSocket> {
        val server = ServerSocket(0, 8, InetAddress.getByName("127.0.0.1"))
        val worker = thread(isDaemon = true) {
            while (!server.isClosed) {
                try {
                    val socket = server.accept()
                    socket.use { client ->
                        val reader = client.getInputStream().bufferedReader()
                        val requestLine = reader.readLine().orEmpty()
                        while (true) {
                            val line = reader.readLine() ?: break
                            if (line.isEmpty()) break
                        }
                        val responseBytes = handler(requestLine)
                        client.getOutputStream().use { out ->
                            out.write(responseBytes)
                            out.flush()
                        }
                    }
                } catch (_: Exception) {
                    if (server.isClosed) break
                }
            }
        }
        check(worker.isAlive || !server.isClosed)
        return server.localPort to server
    }

    private fun httpResponse(status: String, body: ByteArray): ByteArray {
        val headers = "HTTP/1.1 $status\r\nContent-Type: application/json\r\nContent-Length: ${body.size}\r\nConnection: close\r\n\r\n"
            .toByteArray(Charsets.UTF_8)
        return headers + body
    }

    @Test
    fun isAllowedUrl_enforcesHttpsInReleaseAndAllowsLoopbackOnlyInDebug() {
        assertTrue(AppUpdateService.isAllowedUrl("https://raw.githubusercontent.com/org/repo/main/update.json", allowLocalhostHttp = false))
        assertFalse(AppUpdateService.isAllowedUrl("http://raw.githubusercontent.com/org/repo/main/update.json", allowLocalhostHttp = false))
        assertFalse(AppUpdateService.isAllowedUrl("http://127.0.0.1:8888/update.json", allowLocalhostHttp = false))
        assertFalse(AppUpdateService.isAllowedUrl("http://localhost:8080/update.json", allowLocalhostHttp = false))

        assertTrue(AppUpdateService.isAllowedUrl("http://127.0.0.1:8888/update.json", allowLocalhostHttp = true))
        assertTrue(AppUpdateService.isAllowedUrl("http://localhost:8080/update.json", allowLocalhostHttp = true))
        assertTrue(AppUpdateService.isAllowedUrl("http://10.0.2.2:8080/update.json", allowLocalhostHttp = true))
        assertFalse(AppUpdateService.isAllowedUrl("http://example.com/update.json", allowLocalhostHttp = true))

        assertFalse(AppUpdateService.isAllowedUrl("file:///etc/passwd", allowLocalhostHttp = true))
        assertFalse(AppUpdateService.isAllowedUrl("javascript:alert(1)", allowLocalhostHttp = true))
        assertFalse(AppUpdateService.isAllowedUrl("", allowLocalhostHttp = true))
    }

    @Test
    fun checkForUpdates_blocksHttpUrlWhenLoopbackCleartextDisabled() = runBlocking {
        val service = AppUpdateService(allowLocalhostHttp = false)
        val result = service.checkForUpdates(
            urlStr = "http://127.0.0.1:8888/update_info.json",
            currentVersionCode = 11,
            currentVersionName = "1.2.6"
        )
        assertTrue(result is UpdateCheckResult.Error)
        assertTrue((result as UpdateCheckResult.Error).message.contains("HTTPS", ignoreCase = true))
    }

    @Test
    fun checkForUpdates_detectsNewerReleaseFromLocalTestServer() = runBlocking {
        val payload = """
            {
                "versionCode": 12,
                "versionName": "1.3.0",
                "releaseChannel": "Beta",
                "downloadUrl": "https://github.com/Abhirup-Sahoo/db-meter-sound-level/releases/download/v1.3.0/dbmeter-1.3.0.apk",
                "isMandatory": true
            }
        """.trimIndent().toByteArray(Charsets.UTF_8)

        val (port, server) = startLoopbackHttpServer {
            httpResponse("200 OK", payload)
        }
        try {
            val service = AppUpdateService(allowLocalhostHttp = true)
            val result = service.checkForUpdates(
                urlStr = "http://127.0.0.1:$port/update_info.json",
                currentVersionCode = 11,
                currentVersionName = "1.2.6"
            )

            assertTrue(result is UpdateCheckResult.UpdateAvailable)
            val info = (result as UpdateCheckResult.UpdateAvailable).updateInfo
            assertEquals(12, info.versionCode)
            assertEquals("1.3.0", info.versionName)
            assertTrue(info.isMandatory)
        } finally {
            server.close()
        }
    }

    @Test
    fun checkForUpdates_returnsUpToDateWhenRemoteMatchesCurrentVersion() = runBlocking {
        val payload = """{"versionCode": 11, "versionName": "1.2.6"}""".toByteArray(Charsets.UTF_8)
        val (port, server) = startLoopbackHttpServer {
            httpResponse("200 OK", payload)
        }
        try {
            val service = AppUpdateService(allowLocalhostHttp = true)
            val result = service.checkForUpdates(
                urlStr = "http://127.0.0.1:$port/update_info.json",
                currentVersionCode = 11,
                currentVersionName = "1.2.6"
            )

            assertTrue(result is UpdateCheckResult.UpToDate)
        } finally {
            server.close()
        }
    }

    @Test
    fun checkForUpdates_rejectsOversizedPayloadBeyond512Kb() = runBlocking {
        val oversized = ByteArray(AppUpdateService.MAX_METADATA_BYTES + 1024) { ' '.code.toByte() }
        val (port, server) = startLoopbackHttpServer {
            httpResponse("200 OK", oversized)
        }
        try {
            val service = AppUpdateService(allowLocalhostHttp = true)
            val result = service.checkForUpdates(
                urlStr = "http://127.0.0.1:$port/update_info.json",
                currentVersionCode = 11,
                currentVersionName = "1.2.6"
            )

            assertTrue(result is UpdateCheckResult.Error)
            assertTrue((result as UpdateCheckResult.Error).message.contains("size", ignoreCase = true))
        } finally {
            server.close()
        }
    }

    @Test
    fun checkForUpdates_handlesHttp500AndMalformedJsonGracefully() = runBlocking {
        val (port, server) = startLoopbackHttpServer { req ->
            if (req.contains("/error")) {
                httpResponse("500 Internal Server Error", ByteArray(0))
            } else {
                httpResponse("200 OK", "not-valid-json".toByteArray(Charsets.UTF_8))
            }
        }
        try {
            val service = AppUpdateService(allowLocalhostHttp = true)
            val errResult = service.checkForUpdates("http://127.0.0.1:$port/error", 11, "1.2.6")
            assertTrue(errResult is UpdateCheckResult.Error)
            assertTrue((errResult as UpdateCheckResult.Error).message.contains("500"))

            val jsonResult = service.checkForUpdates("http://127.0.0.1:$port/badjson", 11, "1.2.6")
            assertTrue(jsonResult is UpdateCheckResult.Error)
            assertTrue((jsonResult as UpdateCheckResult.Error).message.contains("Invalid", ignoreCase = true))
        } finally {
            server.close()
        }
    }
}

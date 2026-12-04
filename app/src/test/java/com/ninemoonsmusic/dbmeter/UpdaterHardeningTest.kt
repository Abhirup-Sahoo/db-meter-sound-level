package com.ninemoonsmusic.dbmeter

import com.ninemoonsmusic.dbmeter.data.update.ApkVerificationPolicy
import com.ninemoonsmusic.dbmeter.data.update.ApkVerificationResult
import com.ninemoonsmusic.dbmeter.data.update.AppUpdateInfo
import com.ninemoonsmusic.dbmeter.data.update.AppUpdateService
import com.ninemoonsmusic.dbmeter.data.update.GitHubReleasesParseResult
import com.ninemoonsmusic.dbmeter.data.update.UpdateCheckResult
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.net.InetAddress
import java.net.ServerSocket
import kotlin.concurrent.thread

class UpdaterHardeningTest {

    private fun startHttpServer(
        handler: (requestLine: String) -> Pair<String, ByteArray>
    ): Pair<Int, ServerSocket> {
        val server = ServerSocket(0, 8, InetAddress.getByName("127.0.0.1"))
        thread(isDaemon = true) {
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
                        val (statusHeader, body) = handler(requestLine)
                        val respHeader = ("HTTP/1.1 $statusHeader\r\n" +
                            "Content-Type: application/json\r\n" +
                            "Content-Length: ${body.size}\r\n" +
                            "Connection: close\r\n\r\n").toByteArray(Charsets.UTF_8)
                        client.getOutputStream().use { out ->
                            out.write(respHeader + body)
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

    @Test
    fun authoritativeUrlPointsToOfficialGitHubRepoReleases() {
        assertEquals(
            "https://api.github.com/repos/Abhirup-Sahoo/db-meter-sound-level/releases",
            AppUpdateService.AUTHORITATIVE_RELEASES_URL
        )
        assertTrue(AppUpdateService.isAllowedApiUrl(AppUpdateService.AUTHORITATIVE_RELEASES_URL))
        assertFalse(AppUpdateService.isAllowedApiUrl("https://raw.githubusercontent.com/ninemoonsmusic/db-meter/main/release/update_info.json"))
        assertFalse(AppUpdateService.isAllowedApiUrl("https://api.github.com/repos/someone-else/repo/releases"))
        assertTrue(
            AppUpdateService.isAllowedDownloadUrl(
                "https://github.com/Abhirup-Sahoo/db-meter-sound-level/releases/download/v1.3.1/app-release.apk"
            )
        )
        assertTrue(
            AppUpdateService.isAllowedDownloadUrl(
                "https://objects.githubusercontent.com/github-production-release-asset-2e65be/12345"
            )
        )
        assertFalse(AppUpdateService.isAllowedDownloadUrl("https://evil.example.com/app.apk"))
    }

    @Test
    fun githubReleases_validPublishedReleaseSelectedCorrectly() {
        val json = """
            [
              {
                "tag_name": "v1.3.1",
                "name": "dB Meter 1.3.1 (Build 14)",
                "draft": false,
                "prerelease": false,
                "published_at": "2026-12-10T10:00:00Z",
                "html_url": "https://github.com/Abhirup-Sahoo/db-meter-sound-level/releases/tag/v1.3.1",
                "body": "### Added\n- Improved FFT zoom\n\nversionCode: 14\nSHA256: 0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef",
                "assets": [
                  {
                    "name": "dB-Meter-v1.3.1-Release.apk",
                    "content_type": "application/vnd.android.package-archive",
                    "size": 13631488,
                    "browser_download_url": "https://github.com/Abhirup-Sahoo/db-meter-sound-level/releases/download/v1.3.1/dB-Meter-v1.3.1-Release.apk"
                  }
                ]
              }
            ]
        """.trimIndent()

        val result = AppUpdateInfo.fromGitHubReleasesJson(
            jsonStr = json,
            releaseChannel = "Release",
            currentVersionCode = 13,
            currentVersionName = "1.3.0"
        )
        assertTrue(result is GitHubReleasesParseResult.UpdateAvailable)
        val info = (result as GitHubReleasesParseResult.UpdateAvailable).updateInfo
        assertEquals(14, info.versionCode)
        assertEquals("1.3.1", info.versionName)
        assertEquals("Release", info.releaseChannel)
        assertEquals(
            "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef",
            info.expectedSha256
        )
    }

    @Test
    fun githubReleases_emptyArray_andMissingApkAsset_andPrereleasePolicy() {
        val emptyResult = AppUpdateInfo.fromGitHubReleasesJson("[]", "Release", 13, "1.3.0")
        assertTrue(emptyResult is GitHubReleasesParseResult.NoCompatibleRelease)

        val missingApk = """
            [
              {
                "tag_name": "v1.4.0",
                "draft": false,
                "prerelease": false,
                "assets": [
                  {
                    "name": "notes.txt",
                    "content_type": "text/plain",
                    "size": 100,
                    "browser_download_url": "https://github.com/Abhirup-Sahoo/db-meter-sound-level/releases/download/v1.4.0/notes.txt"
                  }
                ]
              }
            ]
        """.trimIndent()
        val missingRes = AppUpdateInfo.fromGitHubReleasesJson(missingApk, "Release", 13, "1.3.0")
        assertTrue(missingRes is GitHubReleasesParseResult.NoCompatibleRelease)

        val prereleaseJson = """
            [
              {
                "tag_name": "v1.4.0-beta.1",
                "draft": false,
                "prerelease": true,
                "body": "versionCode: 15",
                "assets": [
                  {
                    "name": "dB-Meter-v1.4.0-Beta.apk",
                    "size": 12000000,
                    "browser_download_url": "https://github.com/Abhirup-Sahoo/db-meter-sound-level/releases/download/v1.4.0-beta.1/dB-Meter-v1.4.0-Beta.apk"
                  }
                ]
              }
            ]
        """.trimIndent()
        val stableChannel = AppUpdateInfo.fromGitHubReleasesJson(prereleaseJson, "Release", 13, "1.3.0")
        assertTrue(stableChannel is GitHubReleasesParseResult.NoCompatibleRelease)

        val betaChannel = AppUpdateInfo.fromGitHubReleasesJson(prereleaseJson, "Beta", 13, "1.3.0")
        assertTrue(betaChannel is GitHubReleasesParseResult.UpdateAvailable)
        assertEquals(15, (betaChannel as GitHubReleasesParseResult.UpdateAvailable).updateInfo.versionCode)
    }

    @Test
    fun githubReleases_invalidVersionStrings_areSkippedCleanly() {
        val json = """
            [
              {
                "tag_name": "latest-snapshot",
                "name": "Snapshot",
                "draft": false,
                "prerelease": false,
                "assets": [
                  {
                    "name": "app.apk",
                    "size": 1000,
                    "browser_download_url": "https://github.com/Abhirup-Sahoo/db-meter-sound-level/releases/download/latest/app.apk"
                  }
                ]
              }
            ]
        """.trimIndent()
        val result = AppUpdateInfo.fromGitHubReleasesJson(json, "Release", 13, "1.3.0")
        assertTrue(result is GitHubReleasesParseResult.NoCompatibleRelease)
    }

    @Test
    fun updateService_handlesHttp404_403RateLimit_429_NetworkUnavailable_AndEmpty200() = runBlocking {
        var mode = "404"
        val (port, server) = startHttpServer {
            when (mode) {
                "404" -> "404 Not Found" to ByteArray(0)
                "403_rate" -> "403 Forbidden\r\nX-RateLimit-Remaining: 0" to """{"message":"API rate limit exceeded"}""".toByteArray()
                "429" -> "429 Too Many Requests" to ByteArray(0)
                "empty" -> "200 OK" to "[]".toByteArray(Charsets.UTF_8)
                else -> "200 OK" to "{bad".toByteArray(Charsets.UTF_8)
            }
        }
        val service = AppUpdateService(allowLocalhostHttp = true)
        val url = "http://127.0.0.1:$port/releases"
        try {
            val res404 = service.checkForUpdates(url, 13, "1.3.0")
            assertTrue(res404 is UpdateCheckResult.Error && res404.message.contains("404"))

            mode = "403_rate"
            val res403 = service.checkForUpdates(url, 13, "1.3.0")
            assertTrue(res403 is UpdateCheckResult.Error && res403.message.contains("rate limit", ignoreCase = true))

            mode = "429"
            val res429 = service.checkForUpdates(url, 13, "1.3.0")
            assertTrue(res429 is UpdateCheckResult.Error && res429.message.contains("429"))

            mode = "empty"
            val resEmpty = service.checkForUpdates(url, 13, "1.3.0")
            assertTrue(resEmpty is UpdateCheckResult.NoUpdateAvailable)
        } finally {
            server.close()
        }

        // Network unavailable / refused port check
        val offlineRes = service.checkForUpdates(url, 13, "1.3.0")
        assertTrue(offlineRes is UpdateCheckResult.Error)
    }

    @Test
    fun apkVerificationPolicy_enforcesPackageVersionCodeSignatureAndChecksum() {
        val validCert = setOf("052a57e5a3f30b9fb73de8ce7b0bc29522cc8ca7b4eaeb29828648497d5159aa")
        val sha = "abcdef0123456789abcdef0123456789abcdef0123456789abcdef0123456789"

        // Wrong package name
        val wrongPkg = ApkVerificationPolicy.verify(
            archivePackageName = "com.evil.clone",
            archiveVersionCode = 14L,
            archiveCertDigests = validCert,
            installedPackageName = "com.ninemoonsmusic.dbmeter",
            installedVersionCode = 13L,
            installedCertDigests = validCert,
            expectedSha256 = sha,
            actualSha256 = sha
        )
        assertTrue(wrongPkg is ApkVerificationResult.Rejected && wrongPkg.reason.contains("package mismatch", ignoreCase = true))

        // Lower versionCode
        val lowerVer = ApkVerificationPolicy.verify(
            archivePackageName = "com.ninemoonsmusic.dbmeter",
            archiveVersionCode = 12L,
            archiveCertDigests = validCert,
            installedPackageName = "com.ninemoonsmusic.dbmeter",
            installedVersionCode = 13L,
            installedCertDigests = validCert,
            expectedSha256 = null,
            actualSha256 = sha
        )
        assertTrue(lowerVer is ApkVerificationResult.Rejected && lowerVer.reason.contains("not newer", ignoreCase = true))

        // Same versionCode
        val sameVer = ApkVerificationPolicy.verify(
            archivePackageName = "com.ninemoonsmusic.dbmeter",
            archiveVersionCode = 13L,
            archiveCertDigests = validCert,
            installedPackageName = "com.ninemoonsmusic.dbmeter",
            installedVersionCode = 13L,
            installedCertDigests = validCert,
            expectedSha256 = null,
            actualSha256 = sha
        )
        assertTrue(sameVer is ApkVerificationResult.Rejected && sameVer.reason.contains("not newer", ignoreCase = true))

        // Signing certificate mismatch
        val wrongCert = ApkVerificationPolicy.verify(
            archivePackageName = "com.ninemoonsmusic.dbmeter",
            archiveVersionCode = 14L,
            archiveCertDigests = setOf("deadbeef"),
            installedPackageName = "com.ninemoonsmusic.dbmeter",
            installedVersionCode = 13L,
            installedCertDigests = validCert,
            expectedSha256 = null,
            actualSha256 = sha
        )
        assertTrue(wrongCert is ApkVerificationResult.Rejected && wrongCert.reason.contains("certificate", ignoreCase = true))

        // Valid upgrade
        val ok = ApkVerificationPolicy.verify(
            archivePackageName = "com.ninemoonsmusic.dbmeter",
            archiveVersionCode = 14L,
            archiveCertDigests = validCert,
            installedPackageName = "com.ninemoonsmusic.dbmeter",
            installedVersionCode = 13L,
            installedCertDigests = validCert,
            expectedSha256 = sha,
            actualSha256 = sha
        )
        assertTrue(ok is ApkVerificationResult.Valid)
    }
}

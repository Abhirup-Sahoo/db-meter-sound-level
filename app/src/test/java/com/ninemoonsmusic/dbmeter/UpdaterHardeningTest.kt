package com.ninemoonsmusic.dbmeter

import com.ninemoonsmusic.dbmeter.data.update.ApkVerificationPolicy
import com.ninemoonsmusic.dbmeter.data.update.ApkVerificationResult
import com.ninemoonsmusic.dbmeter.data.update.AppUpdateInfo
import com.ninemoonsmusic.dbmeter.data.update.AppUpdateService
import com.ninemoonsmusic.dbmeter.data.update.GitHubReleasesParseResult
import com.ninemoonsmusic.dbmeter.data.update.MonotonicProgressTracker
import com.ninemoonsmusic.dbmeter.data.update.UpdateCheckResult
import com.ninemoonsmusic.dbmeter.data.update.UpdateEligibility
import com.ninemoonsmusic.dbmeter.ui.viewmodel.DownloadSessionCoordinator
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
    fun stableChannelRequiresExplicitStableFlag_andDoesNotOfferDowngrade() {
        val unclassifiedRelease = """
            [{
              "tag_name":"v1.5.0",
              "draft":false,
              "assets":[{"name":"app.apk","size":1000,"browser_download_url":"https://github.com/Abhirup-Sahoo/db-meter-sound-level/releases/download/v1.5.0/app.apk"}]
            }]
        """.trimIndent()
        val unclassified = AppUpdateInfo.fromGitHubReleasesJson(unclassifiedRelease, "Release", 21, "1.4.9")
        assertTrue(unclassified is GitHubReleasesParseResult.NoCompatibleRelease)

        val olderStableRelease = """
            [{
              "tag_name":"v1.4.9",
              "name":"dB Meter 1.4.9 (Build 21)",
              "draft":false,
              "prerelease":false,
              "published_at":"2026-12-17T14:08:02Z",
              "body":"versionCode: 21",
              "assets":[{"name":"dB-Meter-v1.4.9-Release.apk","size":2000,"browser_download_url":"https://github.com/Abhirup-Sahoo/db-meter-sound-level/releases/download/v1.4.9/dB-Meter-v1.4.9-Release.apk"}]
            }]
        """.trimIndent()
        val downgrade = AppUpdateInfo.fromGitHubReleasesJson(
            olderStableRelease,
            "Release",
            currentVersionCode = 22,
            currentVersionName = "1.5.0-beta.1"
        )
        assertTrue(downgrade is GitHubReleasesParseResult.NoCompatibleRelease)
        assertTrue((downgrade as GitHubReleasesParseResult.NoCompatibleRelease).reason.contains("Android blocks APK downgrades"))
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

    @Test
    fun versionEligibility_enforcesInstalledVsDownloadedBuildMatrix() {
        val cert = setOf("052a57e5a3f30b9fb73de8ce7b0bc29522cc8ca7b4eaeb29828648497d5159aa")
        val sha = "abcdef0123456789abcdef0123456789abcdef0123456789abcdef0123456789"

        // Case A: Installed 15 / APK 16 -> UPDATE AVAILABLE
        assertEquals(UpdateEligibility.UPDATE_AVAILABLE, AppUpdateInfo.evaluateEligibility(15L, 16L))
        assertTrue(
            ApkVerificationPolicy.verify("com.ninemoonsmusic.dbmeter", 16L, cert, "com.ninemoonsmusic.dbmeter", 15L, cert, sha, sha)
                is ApkVerificationResult.Valid
        )

        // Case B: Installed 16 / APK 16 -> ALREADY UP TO DATE
        assertEquals(UpdateEligibility.ALREADY_UP_TO_DATE, AppUpdateInfo.evaluateEligibility(16L, 16L))
        val caseB = ApkVerificationPolicy.verify("com.ninemoonsmusic.dbmeter", 16L, cert, "com.ninemoonsmusic.dbmeter", 16L, cert, sha, sha)
        assertTrue(caseB is ApkVerificationResult.Rejected && caseB.reason.contains("not newer", ignoreCase = true))

        // Case C: Installed 16 / APK 15 -> BLOCK DOWNGRADE
        assertEquals(UpdateEligibility.BLOCK_DOWNGRADE, AppUpdateInfo.evaluateEligibility(16L, 15L))
        val caseC = ApkVerificationPolicy.verify("com.ninemoonsmusic.dbmeter", 15L, cert, "com.ninemoonsmusic.dbmeter", 16L, cert, sha, sha)
        assertTrue(caseC is ApkVerificationResult.Rejected && caseC.reason.contains("Downgrade blocked", ignoreCase = true))

        // Case D: Installed 16 / APK 17 -> UPDATE AVAILABLE
        assertEquals(UpdateEligibility.UPDATE_AVAILABLE, AppUpdateInfo.evaluateEligibility(16L, 17L))
        assertTrue(
            ApkVerificationPolicy.verify("com.ninemoonsmusic.dbmeter", 17L, cert, "com.ninemoonsmusic.dbmeter", 16L, cert, sha, sha)
                is ApkVerificationResult.Valid
        )

        // Invalid / null archive package name rejected
        val invalidApk = ApkVerificationPolicy.verify(null, 17L, cert, "com.ninemoonsmusic.dbmeter", 16L, cert, sha, sha)
        assertTrue(invalidApk is ApkVerificationResult.Rejected)
    }

    @Test
    fun releaseNotesParser_stripsMarkdownAndExcludesMetadataAndHandlesMissingOrMalformed() {
        val rawBody = """
            # dB Meter – Sound Level v1.3.5 (Build 17)

            - **Version Name:** `1.3.5`
            - **Version Code:** `17`
            - **Package Name:** `com.ninemoonsmusic.dbmeter`
            - **SHA-256:** `52B570EACCA6264A98CE20784472181B109747B540D594EE880F64FD5FBF54B8`

            ### NEW
            - Brand-new **Liquid Glass** adaptive launcher icon and `About` branding
            - Check [Release Page](https://github.com/Abhirup-Sahoo/db-meter-sound-level) for details

            ### IMPROVED
            - Faster _dock_ transitions

            ### FIXED
            - Eliminated \"stale\" cache mismatch
        """.trimIndent()

        val (newItems, improvedItems, fixedItems) = AppUpdateInfo.parseReleaseNotes(rawBody)
        assertEquals(2, newItems.size)
        assertFalse(newItems.any { it.contains("Version Name", ignoreCase = true) || it.contains("**") || it.contains("`") })
        assertTrue(newItems[0].contains("Brand-new Liquid Glass adaptive launcher icon and About branding"))
        assertTrue(newItems[1].contains("Check Release Page for details"))
        assertEquals(listOf("Faster _dock_ transitions"), improvedItems)
        assertEquals(listOf("Eliminated \"stale\" cache mismatch"), fixedItems)

        // Missing & malformed JSON manifest notes return clean empty lists
        val emptyNotes = AppUpdateInfo.parseReleaseNotes("")
        assertTrue(emptyNotes.first.isEmpty() && emptyNotes.second.isEmpty() && emptyNotes.third.isEmpty())
        val rawJsonNotes = AppUpdateInfo.parseReleaseNotes("""{"versionCode": 17, "bad": true}""")
        assertTrue(rawJsonNotes.first.isEmpty() && rawJsonNotes.second.isEmpty() && rawJsonNotes.third.isEmpty())
        assertNull(AppUpdateInfo.fromJson("{not-json"))
        assertEquals(GitHubReleasesParseResult.InvalidJson, AppUpdateInfo.fromGitHubReleasesJson("{bad", "Release", 15, "1.3.0"))
    }

    @Test
    fun downloadCoordinatorAndMonotonicTracker_preventDuplicatesAndBackwardJumps() {
        val coordinator = DownloadSessionCoordinator()
        val s1 = coordinator.tryStart("17:https://example.com/v1.3.5.apk")
        assertNotNull(s1)
        // Duplicate download attempt rejected cleanly while active
        assertNull(coordinator.tryStart("17:https://example.com/v1.3.5.apk"))

        assertEquals(93, coordinator.acceptProgress(s1!!, 93))
        // Backward jump from 93 -> 59 is clamped cleanly to 93
        assertEquals(93, coordinator.acceptProgress(s1, 59))
        coordinator.finish(s1)

        // Explicit retry creates a fresh session that starts from 0 while ignoring stale s1 callbacks
        val s2 = coordinator.tryStart("17:https://example.com/v1.3.5.apk")
        assertNotNull(s2)
        assertNull(coordinator.acceptProgress(s1, 80))
        assertEquals(12, coordinator.acceptProgress(s2!!, 12))
        coordinator.finish(s2)

        val tracker = MonotonicProgressTracker()
        assertEquals(40, tracker.update(400L, 1000L)?.percent)
        assertEquals(93, tracker.update(930L, 1000L)?.percent)
        assertNull(tracker.update(590L, 1000L))
        assertEquals(100, tracker.update(1000L, 1000L)?.percent)

        val unknownLenTracker = MonotonicProgressTracker()
        val snap = unknownLenTracker.update(256_000L, -1L)
        assertTrue(snap != null && snap.isIndeterminate && snap.bytesDownloaded == 256_000L)
    }
}

package com.ninemoonsmusic.dbmeter

import com.ninemoonsmusic.dbmeter.data.update.AppUpdateInfo
import com.ninemoonsmusic.dbmeter.data.update.GitHubReleasesParseResult
import com.ninemoonsmusic.dbmeter.data.update.UpdateEligibility
import com.ninemoonsmusic.dbmeter.data.update.UpdateNotificationPolicy
import com.ninemoonsmusic.dbmeter.domain.model.UpdateChannel
import com.ninemoonsmusic.dbmeter.ui.viewmodel.DownloadSessionCoordinator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateChannelTest {

    @Test
    fun mapsPersistedNamesAndFallsBackToRelease() {
        assertEquals(UpdateChannel.RELEASE, UpdateChannel.fromApiName("Release"))
        assertEquals(UpdateChannel.BETA, UpdateChannel.fromApiName("beta"))
        assertEquals(UpdateChannel.BETA, UpdateChannel.fromApiName("  BETA "))
        assertEquals(UpdateChannel.RELEASE, UpdateChannel.fromApiName("unknown"))
        assertEquals(UpdateChannel.RELEASE, UpdateChannel.fromApiName(null))
    }

    @Test
    fun releaseActive_showsReleaseActiveBadgeAndSwitchToBetaAction() {
        val active = UpdateChannel.RELEASE
        assertEquals("RELEASE ACTIVE", active.activeBadgeText)
        assertEquals("Switch to Beta", active.switchActionLabel)
        assertEquals(UpdateChannel.BETA, active.destinationChannel)
        assertFalse(active.switchActionLabel.contains("Release", ignoreCase = true))
    }

    @Test
    fun betaActive_showsBetaActiveBadgeAndSwitchToReleaseAction() {
        val active = UpdateChannel.BETA
        assertEquals("BETA ACTIVE", active.activeBadgeText)
        assertEquals("Switch to Release", active.switchActionLabel)
        assertEquals(UpdateChannel.RELEASE, active.destinationChannel)
        assertFalse(active.switchActionLabel.contains("Beta", ignoreCase = true))
    }

    @Test
    fun switchingChannelsRoundTripsCleanly() {
        var persisted = UpdateChannel.RELEASE.apiName
        val afterSwitchToBeta = UpdateChannel.fromApiName(persisted).destinationChannel
        persisted = afterSwitchToBeta.apiName
        assertEquals(UpdateChannel.BETA, UpdateChannel.fromApiName(persisted))
        assertEquals("BETA ACTIVE", UpdateChannel.fromApiName(persisted).activeBadgeText)
        assertEquals("Switch to Release", UpdateChannel.fromApiName(persisted).switchActionLabel)

        val afterSwitchToRelease = UpdateChannel.fromApiName(persisted).destinationChannel
        persisted = afterSwitchToRelease.apiName
        assertEquals(UpdateChannel.RELEASE, UpdateChannel.fromApiName(persisted))
        assertEquals("RELEASE ACTIVE", UpdateChannel.fromApiName(persisted).activeBadgeText)
        assertEquals("Switch to Beta", UpdateChannel.fromApiName(persisted).switchActionLabel)
    }

    @Test
    fun notificationPolicy_strictlyRespectsChannelAndRejectsStaleTaps() {
        // Release user NEVER receives Beta notifications
        assertFalse(
            UpdateNotificationPolicy.isNotificationEligible(
                selectedChannel = UpdateChannel.RELEASE,
                candidateReleaseChannel = "Beta",
                installedVersionCode = 22L,
                candidateVersionCode = 23L
            )
        )
        assertTrue(
            UpdateNotificationPolicy.isNotificationEligible(
                selectedChannel = UpdateChannel.RELEASE,
                candidateReleaseChannel = "Release",
                installedVersionCode = 22L,
                candidateVersionCode = 23L
            )
        )
        // Beta user receives both Beta prereleases and compatible higher stable releases
        assertTrue(
            UpdateNotificationPolicy.isNotificationEligible(
                selectedChannel = UpdateChannel.BETA,
                candidateReleaseChannel = "Beta",
                installedVersionCode = 22L,
                candidateVersionCode = 23L
            )
        )
        assertTrue(
            UpdateNotificationPolicy.isNotificationEligible(
                selectedChannel = UpdateChannel.BETA,
                candidateReleaseChannel = "Release",
                installedVersionCode = 22L,
                candidateVersionCode = 24L
            )
        )
        // Downgrades are never notified
        assertFalse(
            UpdateNotificationPolicy.isNotificationEligible(
                selectedChannel = UpdateChannel.RELEASE,
                candidateReleaseChannel = "Release",
                installedVersionCode = 24L,
                candidateVersionCode = 22L
            )
        )

        // Stale Beta notification tapped after switching back to Release must be rejected
        assertFalse(
            UpdateNotificationPolicy.isTapAllowed(
                notificationExpectedChannel = UpdateChannel.BETA.apiName,
                currentSelectedChannel = UpdateChannel.RELEASE,
                candidateReleaseChannel = "Beta"
            )
        )
        assertTrue(
            UpdateNotificationPolicy.isTapAllowed(
                notificationExpectedChannel = UpdateChannel.BETA.apiName,
                currentSelectedChannel = UpdateChannel.BETA,
                candidateReleaseChannel = "Beta"
            )
        )
        assertFalse(
            UpdateNotificationPolicy.isTapAllowed(
                notificationExpectedChannel = UpdateChannel.RELEASE.apiName,
                currentSelectedChannel = UpdateChannel.BETA,
                candidateReleaseChannel = "Release"
            )
        )
    }

    @Test
    fun githubReleasesFiltering_excludesPrereleaseForReleaseAndIncludesForBeta() {
        val json = """
            [
              {
                "tag_name": "v1.5.0-beta.1",
                "name": "dB Meter v1.5.0-beta.1 (Build 24)",
                "draft": false,
                "prerelease": true,
                "published_at": "2026-12-20T10:00:00Z",
                "html_url": "https://github.com/Abhirup-Sahoo/db-meter-sound-level/releases/tag/v1.5.0-beta.1",
                "body": "Version Code: 24\n### New\n- Beta test build",
                "assets": [
                  {
                    "name": "dB-Meter-v1.5.0-beta.1-Release.apk",
                    "content_type": "application/vnd.android.package-archive",
                    "size": 22000000,
                    "browser_download_url": "https://github.com/Abhirup-Sahoo/db-meter-sound-level/releases/download/v1.5.0-beta.1/dB-Meter-v1.5.0-beta.1-Release.apk"
                  }
                ]
              },
              {
                "tag_name": "v1.4.9",
                "name": "dB Meter v1.4.9 (Build 22)",
                "draft": false,
                "prerelease": false,
                "published_at": "2026-12-17T10:00:00Z",
                "html_url": "https://github.com/Abhirup-Sahoo/db-meter-sound-level/releases/tag/v1.4.9",
                "body": "Version Code: 22\n### Fixed\n- Stable build",
                "assets": [
                  {
                    "name": "dB-Meter-v1.4.9-Release.apk",
                    "content_type": "application/vnd.android.package-archive",
                    "size": 21000000,
                    "browser_download_url": "https://github.com/Abhirup-Sahoo/db-meter-sound-level/releases/download/v1.4.9/dB-Meter-v1.4.9-Release.apk"
                  }
                ]
              }
            ]
        """.trimIndent()

        val releaseResult = AppUpdateInfo.fromGitHubReleasesJson(
            jsonStr = json,
            releaseChannel = UpdateChannel.RELEASE.apiName,
            currentVersionCode = 22,
            currentVersionName = "1.4.9"
        )
        assertTrue(releaseResult is GitHubReleasesParseResult.UpToDate)

        val betaResult = AppUpdateInfo.fromGitHubReleasesJson(
            jsonStr = json,
            releaseChannel = UpdateChannel.BETA.apiName,
            currentVersionCode = 22,
            currentVersionName = "1.4.9"
        )
        assertTrue(betaResult is GitHubReleasesParseResult.UpdateAvailable)
        val betaInfo = (betaResult as GitHubReleasesParseResult.UpdateAvailable).updateInfo
        assertEquals(24, betaInfo.versionCode)
        assertEquals("Beta", betaInfo.releaseChannel)

        // Switching back from Beta Build 24 to Stable Build 22 blocks downgrade
        assertEquals(
            UpdateEligibility.BLOCK_DOWNGRADE,
            AppUpdateInfo.evaluateEligibility(installedVersionCode = 24L, candidateVersionCode = 22L)
        )
    }

    @Test
    fun downloadSessionCoordinator_preventsDuplicateConcurrentRequests() {
        val coordinator = DownloadSessionCoordinator()
        val first = coordinator.tryStart("24:https://example.com/a.apk")
        assertNotNull(first)
        assertNull(coordinator.tryStart("24:https://example.com/a.apk"))
        assertEquals(40, coordinator.acceptProgress(first!!, 40))
        assertEquals(40, coordinator.acceptProgress(first, 15))
        coordinator.finish(first)
        assertNotNull(coordinator.tryStart("25:https://example.com/b.apk"))
    }
}

package com.ninemoonsmusic.dbmeter

import android.content.Intent
import android.net.Uri
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.ninemoonsmusic.dbmeter.data.ads.AccountEligibilityAssessment
import com.ninemoonsmusic.dbmeter.data.ads.AdsManager
import com.ninemoonsmusic.dbmeter.data.news.SoundNewsRepository
import com.ninemoonsmusic.dbmeter.data.news.SoundNewsSourceRegistry
import com.ninemoonsmusic.dbmeter.data.preferences.UserPreferencesRepository
import com.ninemoonsmusic.dbmeter.data.preferences.dataStore
import com.ninemoonsmusic.dbmeter.domain.news.NewsCategory
import com.ninemoonsmusic.dbmeter.domain.news.NewsSource
import com.ninemoonsmusic.dbmeter.ui.intro.IntroPlaybackMode
import com.ninemoonsmusic.dbmeter.ui.intro.StartupIntroPolicy
import com.ninemoonsmusic.dbmeter.ui.intro.StartupIntroSession
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class V140FeatureInstrumentedTest {

    @Test
    fun startupIntro_videoAssetExistsAndSessionPreventsDuplicateReplay() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val rawId = context.resources.getIdentifier("intro_animation", "raw", context.packageName)
        assertTrue("Expected bundled res/raw/intro_animation.mp4 resource", rawId != 0)
        context.resources.openRawResourceFd(rawId).use { afd ->
            assertTrue("Expected non-empty intro MP4 resource", afd.length > 100_000L)
        }

        StartupIntroSession.resetForTest()
        assertTrue(StartupIntroSession.tryClaimColdStartIntro(hasSavedInstanceState = false))
        assertFalse(StartupIntroSession.tryClaimColdStartIntro(hasSavedInstanceState = false))
        assertFalse(StartupIntroSession.tryClaimColdStartIntro(hasSavedInstanceState = true))

        assertEquals(
            IntroPlaybackMode.COMPOSE_FALLBACK,
            StartupIntroPolicy.resolvePlaybackMode(
                hasVideoAsset = true,
                decoderFailed = true,
                reducedMotionEnabled = false
            )
        )
        assertEquals(
            IntroPlaybackMode.VIDEO,
            StartupIntroPolicy.resolvePlaybackMode(
                hasVideoAsset = true,
                decoderFailed = false,
                reducedMotionEnabled = false
            )
        )
        assertEquals(
            IntroPlaybackMode.REDUCED_MOTION,
            StartupIntroPolicy.resolvePlaybackMode(
                hasVideoAsset = true,
                decoderFailed = false,
                reducedMotionEnabled = true
            )
        )
        assertEquals("Noise & Public Health", NewsCategory.PUBLIC_HEALTH_EXPOSURE.displayName)
        assertEquals("Government Reports", NewsCategory.GOVERNMENT_REPORTS.displayName)
    }

    @Test
    fun soundNewsRepository_cachesValidFeedsAndFallsBackOfflineWithoutFakeArticles() { runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        assertTrue(SoundNewsSourceRegistry.verifiedSources.size >= 8)
        assertTrue(SoundNewsSourceRegistry.verifiedSources.all { it.feedUrl.startsWith("https://") })

        File(context.filesDir, "sound_news_cache.json").delete()
        File(context.filesDir, "news_notification_state.json").delete()

        val testSource = NewsSource(
            id = "inst_test_src",
            name = "Acoustics Research Inst",
            organization = "ASA",
            feedUrl = "https://example.org/rss.xml",
            siteUrl = "https://example.org",
            region = "Global",
            defaultCategory = NewsCategory.ACOUSTIC_RESEARCH,
            requiresTopicFilter = false
        )

        val validXml = """
            <rss version="2.0"><channel><item>
              <title>Active Noise Cancellation Membrane Breakthrough</title>
              <link>https://example.org/anc-membrane</link>
              <description>Acoustic metamaterial panels attenuate traffic noise cleanly.</description>
              <pubDate>Tue, 08 Dec 2026 09:00:00 +0000</pubDate>
            </item></channel></rss>
        """.trimIndent()

        var failNetwork = false
        val repo = SoundNewsRepository(
            context = context,
            sources = listOf(testSource),
            feedFetcher = {
                if (failNetwork) Result.failure(IllegalStateException("Offline simulation"))
                else Result.success(validXml)
            }
        )

        val online = repo.loadNews(forceRefresh = true)
        assertEquals(1, online.articles.size)
        assertFalse(online.fromCache)
        assertEquals("Active Noise Cancellation Membrane Breakthrough", online.articles.first().headline)

        // When network fails, cached articles remain readable with offline indicator
        failNetwork = true
        val offlineWithCache = repo.loadNews(forceRefresh = true)
        assertEquals(1, offlineWithCache.articles.size)
        assertTrue(offlineWithCache.fromCache)
        assertTrue(offlineWithCache.isOfflineOrNetworkError)

        // Article external VIEW intent builds cleanly
        val viewIntent = Intent(Intent.ACTION_VIEW, Uri.parse(offlineWithCache.articles.first().originalUrl))
        assertEquals(Intent.ACTION_VIEW, viewIntent.action)
        assertEquals("https://example.org/anc-membrane", viewIntent.dataString)

        // With no cache and failing network, returns 0 articles (no fake news)
        File(context.filesDir, "sound_news_cache.json").delete()
        File(context.filesDir, "news_notification_state.json").delete()
        val offlineEmpty = repo.loadNews(forceRefresh = true)
        assertTrue(offlineEmpty.articles.isEmpty())
        assertTrue(offlineEmpty.isOfflineOrNetworkError)
    } }

    @Test
    fun v140UpgradeMigrationAndAdMobDebugConfig_verifyOnDevice() { runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val repo = UserPreferencesRepository(context)
        val before = repo.userPreferencesFlow.first()

        repo.updateCalibrationOffset(4.25f)
        val legacyKey = stringPreferencesKey("update_source_url")
        context.dataStore.edit { it[legacyKey] = "https://example.invalid/old.json" }

        repo.clearLegacyUpdateSourceUrl()

        val after = repo.userPreferencesFlow.first()
        assertEquals(4.25f, after.calibrationOffset, 0.01f)
        assertEquals(before.alertThresholdDb, after.alertThresholdDb, 0.01f)
        assertFalse(context.dataStore.data.first().contains(legacyKey))

        repo.updateCalibrationOffset(before.calibrationOffset)

        // Debug app must always use test ads mode and expose generic distribution diagnostics
        assertTrue(AdsManager.isAdsEnabled())
        assertTrue(AdsManager.isTestAdMode())
        val acct = AccountEligibilityAssessment()
        assertEquals("Third-party distribution", acct.distributionChannel)
        assertTrue(acct.requiresSupportedStoreLink)
    } }
}

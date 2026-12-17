package com.ninemoonsmusic.dbmeter

import com.ninemoonsmusic.dbmeter.data.news.NewsNotificationPolicy
import com.ninemoonsmusic.dbmeter.data.news.NewsNotificationStateStore
import com.ninemoonsmusic.dbmeter.data.news.NotificationPostEligibility
import com.ninemoonsmusic.dbmeter.data.news.SoundNewsRepository
import com.ninemoonsmusic.dbmeter.domain.news.NewsArticle
import com.ninemoonsmusic.dbmeter.domain.news.NewsCategory
import com.ninemoonsmusic.dbmeter.domain.news.NewsSource
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.nio.file.Files

class GlobalSoundNewsNotificationTest {

    private val testSource = NewsSource(
        id = "unit_acoustics",
        name = "Acoustics Lab",
        organization = "Acoustics Research",
        feedUrl = "https://example.org/rss.xml",
        siteUrl = "https://example.org",
        region = "Global",
        defaultCategory = NewsCategory.ACOUSTIC_RESEARCH,
        requiresTopicFilter = false
    )

    private fun sampleArticle(
        id: String,
        headline: String = "Headline $id",
        url: String = "https://example.org/$id",
        sourceName: String = "Acoustics Lab"
    ): NewsArticle = NewsArticle(
        id = id,
        headline = headline,
        summary = "Verified summary for $headline.",
        originalUrl = url,
        canonicalUrl = url,
        sourceId = "unit_acoustics",
        sourceName = sourceName,
        region = "Global",
        publishedAtMs = 1_765_000_000_000L,
        publishedDateLabel = "Dec 9, 2026",
        category = NewsCategory.ACOUSTIC_RESEARCH,
        thumbnailUrl = null,
        lastFetchedMs = 1_765_000_000_000L
    )

    @Test
    fun notificationPolicy_checksAndroid13PermissionAndSettingsAndSystemToggle() {
        assertEquals(
            NotificationPostEligibility.PERMISSION_DENIED,
            NewsNotificationPolicy.evaluatePostingEligibility(
                newsNotificationsEnabled = true,
                sdkInt = 33,
                hasPostNotificationsPermission = false,
                systemNotificationsEnabled = true
            )
        )
        assertEquals(
            NotificationPostEligibility.ALLOWED,
            NewsNotificationPolicy.evaluatePostingEligibility(
                newsNotificationsEnabled = true,
                sdkInt = 33,
                hasPostNotificationsPermission = true,
                systemNotificationsEnabled = true
            )
        )
        assertEquals(
            NotificationPostEligibility.ALLOWED,
            NewsNotificationPolicy.evaluatePostingEligibility(
                newsNotificationsEnabled = true,
                sdkInt = 31,
                hasPostNotificationsPermission = false,
                systemNotificationsEnabled = true
            )
        )
        assertEquals(
            NotificationPostEligibility.DISABLED_IN_SETTINGS,
            NewsNotificationPolicy.evaluatePostingEligibility(
                newsNotificationsEnabled = false,
                sdkInt = 35,
                hasPostNotificationsPermission = true,
                systemNotificationsEnabled = true
            )
        )
        assertEquals(
            NotificationPostEligibility.SYSTEM_NOTIFICATIONS_BLOCKED,
            NewsNotificationPolicy.evaluatePostingEligibility(
                newsNotificationsEnabled = true,
                sdkInt = 35,
                hasPostNotificationsPermission = true,
                systemNotificationsEnabled = false
            )
        )
    }

    @Test
    fun permissionPrompt_showsOnceOnlyAndDoesNotNagAfterDenial() {
        assertTrue(
            NewsNotificationPolicy.shouldShowInAppNotificationOptIn(
                sdkInt = 34,
                hasPostNotificationsPermission = false,
                alreadyPrompted = false,
                newsNotificationsEnabled = true,
                hasLoadedNews = true
            )
        )
        assertFalse(
            NewsNotificationPolicy.shouldShowInAppNotificationOptIn(
                sdkInt = 34,
                hasPostNotificationsPermission = false,
                alreadyPrompted = true,
                newsNotificationsEnabled = true,
                hasLoadedNews = true
            )
        )
        assertFalse(
            NewsNotificationPolicy.shouldShowInAppNotificationOptIn(
                sdkInt = 32,
                hasPostNotificationsPermission = false,
                alreadyPrompted = false,
                newsNotificationsEnabled = true,
                hasLoadedNews = true
            )
        )
    }

    @Test
    fun stateStore_seedsBaselineOnceThenDiscoversOnlyNewValidArticles() {
        val tempDir = Files.createTempDirectory("news_notif_state_test").toFile()
        try {
            val store = NewsNotificationStateStore(File(tempDir, "state.json"))
            val cachedA = sampleArticle("art_a")
            val newValidB = sampleArticle("art_b", sourceName = "WHO Noise")
            val invalidUrlArticle = sampleArticle("art_bad", url = "javascript:alert(1)")

            // Initial empty-cache fetch establishes baseline silently
            val initial = store.evaluateAndRecordDiscovery(
                freshArticles = listOf(cachedA),
                isFromCache = false,
                cachedArticlesBeforeRefresh = emptyList()
            )
            assertTrue(initial.seededBaselineOnly)
            assertTrue(initial.newArticles.isEmpty())

            // Cached read must never notify
            val offlineResult = store.evaluateAndRecordDiscovery(
                freshArticles = listOf(cachedA, newValidB),
                isFromCache = true
            )
            assertTrue(offlineResult.newArticles.isEmpty())

            // Second live fetch with cachedA + valid B + invalid URL notifies only B
            val second = store.evaluateAndRecordDiscovery(
                freshArticles = listOf(cachedA, newValidB, invalidUrlArticle),
                isFromCache = false
            )
            assertFalse(second.seededBaselineOnly)
            assertEquals(listOf("art_b"), second.newArticles.map { it.id })

            // Duplicate subsequent refresh of B suppresses repeat notification
            val third = store.evaluateAndRecordDiscovery(
                freshArticles = listOf(cachedA, newValidB),
                isFromCache = false
            )
            assertTrue(third.newArticles.isEmpty())
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun repository_discoversNewArticleOnceAndSuppressesOfflineAndDuplicateRefreshes() = runBlocking {
        val tempDir = Files.createTempDirectory("news_repo_notif_test").toFile()
        try {
            var mode = 0
            val xml1 = """
                <rss version="2.0"><channel><item>
                  <title>Baseline Urban Acoustic Study</title>
                  <link>https://example.org/baseline-acoustic</link>
                  <description>Baseline urban traffic noise survey.</description>
                  <pubDate>Mon, 07 Dec 2026 10:00:00 +0000</pubDate>
                </item></channel></rss>
            """.trimIndent()
            val xml2 = """
                <rss version="2.0"><channel>
                  <item>
                    <title>New Quiet Corridor Highway Policy</title>
                    <link>https://example.org/quiet-corridor-policy</link>
                    <description>New European quiet highway barriers lower nighttime dBA.</description>
                    <pubDate>Tue, 08 Dec 2026 12:00:00 +0000</pubDate>
                  </item>
                  <item>
                    <title>Baseline Urban Acoustic Study</title>
                    <link>https://example.org/baseline-acoustic</link>
                    <description>Baseline urban traffic noise survey.</description>
                    <pubDate>Mon, 07 Dec 2026 10:00:00 +0000</pubDate>
                  </item>
                </channel></rss>
            """.trimIndent()

            val repo = SoundNewsRepository(
                cacheFile = File(tempDir, "cache.json"),
                notificationStateFile = File(tempDir, "state.json"),
                sources = listOf(testSource),
                feedFetcher = {
                    when (mode) {
                        0 -> Result.success(xml1)
                        1, 2 -> Result.success(xml2)
                        else -> Result.failure(IllegalStateException("Offline"))
                    }
                }
            )

            // 1. First load establishes baseline silently
            val first = repo.loadNews(forceRefresh = true)
            assertEquals(1, first.articles.size)
            assertTrue(first.newlyDiscoveredArticles.isEmpty())

            // 2. Fresh refresh finds genuinely new story
            mode = 1
            val second = repo.loadNews(forceRefresh = true)
            assertEquals(2, second.articles.size)
            assertEquals(1, second.newlyDiscoveredArticles.size)
            assertEquals("New Quiet Corridor Highway Policy", second.newlyDiscoveredArticles.first().headline)

            // 3. Repeat refresh of same feed suppresses duplicates
            mode = 2
            val third = repo.loadNews(forceRefresh = true)
            assertEquals(2, third.articles.size)
            assertTrue(third.newlyDiscoveredArticles.isEmpty())

            // 4. Offline refresh failure falls back to cache with zero notifications
            mode = 3
            val offline = repo.loadNews(forceRefresh = true)
            assertTrue(offline.fromCache)
            assertTrue(offline.isOfflineOrNetworkError)
            assertTrue(offline.newlyDiscoveredArticles.isEmpty())
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun notificationIdsAndBatchGrouping_areDeterministicAndBounded() {
        val id1 = NewsNotificationPolicy.notificationIdForArticle("stable_hash_abc")
        val id2 = NewsNotificationPolicy.notificationIdForArticle("stable_hash_abc")
        assertEquals(id1, id2)
        assertTrue(id1 > NewsNotificationPolicy.DIGEST_SUMMARY_NOTIFICATION_ID)

        val batch = (1..5).map { idx -> sampleArticle("item_$idx", sourceName = "Source $idx") }
        val selected = NewsNotificationPolicy.selectArticlesForNotification(batch)
        assertEquals(3, selected.size)
        assertEquals("Source 1, Source 2 & 3 more", NewsNotificationPolicy.buildDigestSourcesSummary(batch))
    }
}

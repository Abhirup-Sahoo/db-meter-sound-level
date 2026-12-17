package com.ninemoonsmusic.dbmeter

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.ninemoonsmusic.dbmeter.data.news.NewsCacheManager
import com.ninemoonsmusic.dbmeter.data.news.NewsNotificationManager
import com.ninemoonsmusic.dbmeter.data.news.NewsNotificationPolicy
import com.ninemoonsmusic.dbmeter.data.news.NewsNotificationStateStore
import com.ninemoonsmusic.dbmeter.data.news.NewsRefreshWorker
import com.ninemoonsmusic.dbmeter.domain.news.NewsArticle
import com.ninemoonsmusic.dbmeter.domain.news.NewsCategory
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class NewsNotificationInstrumentedTest {

    @Before
    fun grantNotificationPermissionOnApi33Plus() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            instrumentation.uiAutomation.grantRuntimePermission(
                context.packageName,
                android.Manifest.permission.POST_NOTIFICATIONS
            )
        }
    }

    @After
    fun cleanupShade() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        nm?.cancelAll()
    }

    @Test
    fun channelCreatedAndWorkManagerScheduledCorrectly() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        NewsNotificationManager.ensureChannel(context)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = nm.getNotificationChannel(NewsNotificationManager.CHANNEL_ID)
            assertNotNull("Expected Global Sound News notification channel", channel)
            assertEquals("Global Sound News", channel?.name?.toString())
            assertEquals(NotificationManager.IMPORTANCE_DEFAULT, channel?.importance)
        }

        NewsRefreshWorker.schedulePeriodicRefresh(context)
        val workInfos = WorkManager.getInstance(context)
            .getWorkInfosForUniqueWorkFlow("global_sound_news_periodic_refresh")
            .first()
        assertTrue("Expected scheduled periodic WorkManager job", workInfos.isNotEmpty())
        assertTrue(workInfos.any { it.state != WorkInfo.State.CANCELLED })
    }

    @Test
    fun notificationShadeDisplaysGroupedDigestAndRespectsSettingsDisable() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.cancelAll()

        val article1 = NewsArticle(
            id = "notif_inst_1",
            headline = "European Quieter Asphalt Acoustic Trials",
            summary = "Measured 4.2 dBA reduction on suburban ring roads.",
            originalUrl = "https://example.org/asphalt-trials",
            canonicalUrl = "https://example.org/asphalt-trials",
            sourceId = "eea_news",
            sourceName = "European Environment Agency",
            region = "Europe",
            publishedAtMs = System.currentTimeMillis(),
            publishedDateLabel = "Dec 9, 2026",
            category = NewsCategory.GOVERNMENT_REPORTS,
            thumbnailUrl = null,
            lastFetchedMs = System.currentTimeMillis()
        )
        val article2 = NewsArticle(
            id = "notif_inst_2",
            headline = "WHO Acoustic Safe Listening Standard Update",
            summary = "Updated leisure venue exposure guidance.",
            originalUrl = "https://example.org/who-safe-listening",
            canonicalUrl = "https://example.org/who-safe-listening",
            sourceId = "who_news",
            sourceName = "World Health Organization",
            region = "Global",
            publishedAtMs = System.currentTimeMillis(),
            publishedDateLabel = "Dec 9, 2026",
            category = NewsCategory.PUBLIC_HEALTH_EXPOSURE,
            thumbnailUrl = null,
            lastFetchedMs = System.currentTimeMillis()
        )

        // Disabled setting must suppress posting completely
        val disabledPosted = NewsNotificationManager.showNewArticlesNotification(
            context = context,
            newlyDiscovered = listOf(article1),
            preferenceEnabled = false,
            loadThumbnail = { null }
        )
        assertEquals(0, disabledPosted)
        assertEquals(0, nm.activeNotifications.count { it.notification.channelId == NewsNotificationManager.CHANNEL_ID })

        // Enabled + permitted posts grouped articles + summary digest into Android shade
        val posted = NewsNotificationManager.showNewArticlesNotification(
            context = context,
            newlyDiscovered = listOf(article1, article2),
            preferenceEnabled = true,
            loadThumbnail = { null }
        )
        assertEquals(2, posted)

        Thread.sleep(350L)
        val active = nm.activeNotifications.filter {
            it.notification.channelId == NewsNotificationManager.CHANNEL_ID
        }
        assertTrue("Expected individual + digest notifications in shade, got ${active.size}", active.size >= 3)
        assertTrue(active.any { it.id == NewsNotificationPolicy.DIGEST_SUMMARY_NOTIFICATION_ID })
        assertTrue(active.any { it.notification.extras.getString("android.title")?.contains("Acoustic Trials") == true })
    }

    @Test
    fun notificationTapIntent_opensTargetArticleDirectlyInApp() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val cacheManager = NewsCacheManager(File(context.filesDir, "sound_news_cache.json"))
        val stateStore = NewsNotificationStateStore(File(context.filesDir, "news_notification_state.json"))
        val targetArticle = NewsArticle(
            id = "notif_tap_target_99",
            headline = "Subsea Fiber Acoustic Monitoring Study",
            summary = "Oceanic hydrophone arrays track shipping decibel corridors.",
            originalUrl = "https://example.org/subsea-acoustic",
            canonicalUrl = "https://example.org/subsea-acoustic",
            sourceId = "sciencedaily_acoustics",
            sourceName = "ScienceDaily Acoustics",
            region = "Global",
            publishedAtMs = System.currentTimeMillis(),
            publishedDateLabel = "Dec 9, 2026",
            category = NewsCategory.ACOUSTIC_RESEARCH,
            thumbnailUrl = null,
            lastFetchedMs = System.currentTimeMillis()
        )
        WorkManager.getInstance(context).cancelUniqueWork("global_sound_news_periodic_refresh")
        cacheManager.writeCache(listOf(targetArticle), System.currentTimeMillis())
        stateStore.clearState()

        val tapIntent = Intent(context, MainActivity::class.java).apply {
            action = NewsNotificationManager.ACTION_OPEN_NEWS_ARTICLE
            putExtra(NewsNotificationManager.EXTRA_NEWS_ARTICLE_ID, targetArticle.id)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }

        val info = instrumentation.uiAutomation.serviceInfo
        info.flags = info.flags or AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
        instrumentation.uiAutomation.serviceInfo = info
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            instrumentation.uiAutomation.performGlobalAction(AccessibilityService.GLOBAL_ACTION_DISMISS_NOTIFICATION_SHADE)
        }

        ActivityScenario.launch<MainActivity>(tapIntent).use { scenario ->
            var foundSummaryHeader = false
            var foundArticleHeadline = false
            var lastTexts: List<String> = emptyList()
            val deadline = System.currentTimeMillis() + 12000L
            while (System.currentTimeMillis() < deadline) {
                val texts = mutableListOf<String>()
                instrumentation.uiAutomation.windows.forEach { win ->
                    collectTexts(win.root, texts)
                }
                instrumentation.uiAutomation.rootInActiveWindow?.let { root ->
                    collectTexts(root, texts)
                }
                if (texts.isNotEmpty()) {
                    lastTexts = texts
                }
                foundSummaryHeader = texts.any { it.contains("Article Summary") }
                foundArticleHeadline = texts.any { it.contains("Subsea Fiber Acoustic Monitoring Study") }
                if (foundSummaryHeader && foundArticleHeadline) break
                Thread.sleep(300L)
            }
            assertTrue("Expected Article Summary top bar when tapping notification. Seen texts=${lastTexts.take(25)}", foundSummaryHeader)
            assertTrue("Expected tapped article headline displayed on screen. Seen texts=${lastTexts.take(25)}", foundArticleHeadline)
        }
    }

    private fun collectTexts(node: AccessibilityNodeInfo?, acc: MutableList<String> = mutableListOf()): List<String> {
        if (node == null) return acc
        node.text?.toString()?.let { acc.add(it) }
        node.contentDescription?.toString()?.let { acc.add(it) }
        for (i in 0 until node.childCount) {
            collectTexts(node.getChild(i), acc)
        }
        return acc
    }
}

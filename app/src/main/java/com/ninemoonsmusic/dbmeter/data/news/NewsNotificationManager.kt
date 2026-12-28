package com.ninemoonsmusic.dbmeter.data.news

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.ninemoonsmusic.dbmeter.BuildConfig
import com.ninemoonsmusic.dbmeter.MainActivity
import com.ninemoonsmusic.dbmeter.R
import com.ninemoonsmusic.dbmeter.domain.news.NewsArticle
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * Coordinates the Android "Global Sound News" notification channel, permission checks,
 * compact dark-navy/cyan OS-native notifications, digest grouping, and tap navigation intents.
 */
object NewsNotificationManager {

    const val CHANNEL_ID = "global_sound_news"
    const val GROUP_KEY = "com.ninemoonsmusic.dbmeter.GLOBAL_SOUND_NEWS"
    const val ACTION_OPEN_NEWS_ARTICLE = "com.ninemoonsmusic.dbmeter.action.OPEN_NEWS_ARTICLE"
    const val ACTION_OPEN_NEWS_FEED = "com.ninemoonsmusic.dbmeter.action.OPEN_NEWS_FEED"
    const val EXTRA_NEWS_ARTICLE_ID = "extra_news_article_id"
    const val EXTRA_OPEN_NEWS_FEED = "extra_open_news_feed"

    private const val BRAND_ACCENT_COLOR = 0xFF00D5E8.toInt()
    private const val MAX_IMAGE_BYTES = 1_200_000

    fun hasPostNotificationsPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun checkEligibility(context: Context, preferenceEnabled: Boolean): NotificationPostEligibility {
        val compatManager = NotificationManagerCompat.from(context)
        return NewsNotificationPolicy.evaluatePostingEligibility(
            newsNotificationsEnabled = preferenceEnabled,
            sdkInt = Build.VERSION.SDK_INT,
            hasPostNotificationsPermission = hasPostNotificationsPermission(context),
            systemNotificationsEnabled = compatManager.areNotificationsEnabled()
        )
    }

    fun canPostNotifications(context: Context, preferenceEnabled: Boolean): Boolean =
        checkEligibility(context, preferenceEnabled) == NotificationPostEligibility.ALLOWED

    fun isChannelBlocked(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return false
        val channel = manager.getNotificationChannel(CHANNEL_ID) ?: return false
        return channel.importance == NotificationManager.IMPORTANCE_NONE
    }

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return
        val existing = manager.getNotificationChannel(CHANNEL_ID)
        if (existing != null) return

        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.notif_channel_news_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = context.getString(R.string.notif_channel_news_desc)
            enableLights(true)
            lightColor = BRAND_ACCENT_COLOR
            setShowBadge(true)
        }
        manager.createNotificationChannel(channel)
    }

    fun openChannelOrAppNotificationSettings(context: Context) {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            ensureChannel(context)
            Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                putExtra(Settings.EXTRA_CHANNEL_ID, CHANNEL_ID)
            }
        } else {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            }
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }

    @SuppressLint("MissingPermission")
    fun showNewArticlesNotification(
        context: Context,
        newlyDiscovered: List<NewsArticle>,
        preferenceEnabled: Boolean = true,
        loadThumbnail: (String?) -> Bitmap? = { url -> loadSafeNotificationThumbnail(url) }
    ): Int {
        ensureChannel(context)
        if (!canPostNotifications(context, preferenceEnabled) || isChannelBlocked(context)) {
            return 0
        }

        val candidates = NewsNotificationPolicy.selectArticlesForNotification(newlyDiscovered)
        if (candidates.isEmpty()) return 0

        val manager = NotificationManagerCompat.from(context)
        val useGroup = candidates.size > 1
        var postedCount = 0

        for (article in candidates) {
            val notificationId = NewsNotificationPolicy.notificationIdForArticle(article.id)
            val thumbnail = loadThumbnail(article.thumbnailUrl)
            val timestamp = if (article.publishedAtMs > 0L) article.publishedAtMs else System.currentTimeMillis()
            val tapIntent = buildArticleTapPendingIntent(context, article.id, notificationId)

            val builder = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification_news)
                .setColor(BRAND_ACCENT_COLOR)
                .setSubText(context.getString(R.string.notif_channel_news_name))
                .setContentTitle(article.headline)
                .setContentText("${article.sourceName} — ${article.summary}")
                .setWhen(timestamp)
                .setShowWhen(true)
                .setCategory(NotificationCompat.CATEGORY_RECOMMENDATION)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true)
                .setOnlyAlertOnce(true)
                .setContentIntent(tapIntent)

            if (useGroup) {
                builder.setGroup(GROUP_KEY)
                builder.setGroupAlertBehavior(NotificationCompat.GROUP_ALERT_SUMMARY)
            }

            if (thumbnail != null) {
                builder.setLargeIcon(thumbnail)
                builder.setStyle(
                    NotificationCompat.BigPictureStyle()
                        .bigPicture(thumbnail)
                        .bigLargeIcon(null as Bitmap?)
                        .setBigContentTitle(article.headline)
                        .setSummaryText("${article.sourceName} • ${article.summary}")
                )
            } else {
                builder.setStyle(
                    NotificationCompat.BigTextStyle()
                        .setBigContentTitle("${article.sourceName}: ${article.headline}")
                        .bigText("${article.summary}\n${article.sourceName} • ${article.publishedDateLabel}")
                        .setSummaryText(context.getString(R.string.notif_channel_news_name))
                )
            }

            manager.notify(notificationId, builder.build())
            postedCount++
        }

        if (useGroup) {
            val digestTapIntent = buildFeedTapPendingIntent(context)
            val sourcesSummary = NewsNotificationPolicy.buildDigestSourcesSummary(newlyDiscovered)
            val inboxStyle = NotificationCompat.InboxStyle()
                .setBigContentTitle("${context.getString(R.string.notif_channel_news_name)} (${newlyDiscovered.size} new)")
                .setSummaryText(sourcesSummary)
            newlyDiscovered.take(5).forEach { article ->
                inboxStyle.addLine("${article.sourceName}: ${article.headline}")
            }

            val summaryNotification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification_news)
                .setColor(BRAND_ACCENT_COLOR)
                .setContentTitle(context.getString(R.string.notif_channel_news_name))
                .setContentText("${newlyDiscovered.size} new verified stories • $sourcesSummary")
                .setSubText("${newlyDiscovered.size} new articles")
                .setStyle(inboxStyle)
                .setGroup(GROUP_KEY)
                .setGroupSummary(true)
                .setGroupAlertBehavior(NotificationCompat.GROUP_ALERT_SUMMARY)
                .setAutoCancel(true)
                .setOnlyAlertOnce(true)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setContentIntent(digestTapIntent)
                .build()

            manager.notify(NewsNotificationPolicy.DIGEST_SUMMARY_NOTIFICATION_ID, summaryNotification)
        }

        return postedCount
    }

    private fun buildArticleTapPendingIntent(
        context: Context,
        articleId: String,
        requestCode: Int
    ): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            action = ACTION_OPEN_NEWS_ARTICLE
            putExtra(EXTRA_NEWS_ARTICLE_ID, articleId)
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun buildFeedTapPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            action = ACTION_OPEN_NEWS_FEED
            putExtra(EXTRA_OPEN_NEWS_FEED, true)
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            NewsNotificationPolicy.DIGEST_SUMMARY_NOTIFICATION_ID,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun loadSafeNotificationThumbnail(rawUrl: String?): Bitmap? {
        if (!RssFeedParser.isSafePublicHttpsUrl(rawUrl)) return null
        return runCatching {
            var currentUrl = rawUrl!!.trim()
            var redirectsRemaining = 2
            while (true) {
                val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 4000
                    readTimeout = 4000
                    instanceFollowRedirects = false
                    setRequestProperty("User-Agent", "dBMeter-Android/${BuildConfig.VERSION_NAME}")
                }
                try {
                    val code = conn.responseCode
                    if (code in 301..308 && redirectsRemaining > 0) {
                        val location = conn.getHeaderField("Location") ?: return@runCatching null
                        val resolved = URL(URL(currentUrl), location).toString()
                        if (!RssFeedParser.isSafePublicHttpsUrl(resolved)) return@runCatching null
                        currentUrl = resolved
                        redirectsRemaining--
                        continue
                    }
                    if (code !in 200..299) return@runCatching null
                    val contentType = conn.contentType?.lowercase().orEmpty()
                    if (contentType.isNotEmpty() && !contentType.startsWith("image/")) return@runCatching null
                    val bytes = conn.inputStream.use { input ->
                        val buf = ByteArray(4096)
                        val out = ByteArrayOutputStream()
                        var total = 0
                        while (true) {
                            val read = input.read(buf)
                            if (read <= 0) break
                            total += read
                            if (total > MAX_IMAGE_BYTES) return@runCatching null
                            out.write(buf, 0, read)
                        }
                        out.toByteArray()
                    }
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                    var sample = 1
                    while ((bounds.outWidth / sample) > 640 || (bounds.outHeight / sample) > 360) {
                        sample *= 2
                    }
                    return@runCatching BitmapFactory.decodeByteArray(
                        bytes,
                        0,
                        bytes.size,
                        BitmapFactory.Options().apply { inSampleSize = sample.coerceAtLeast(1) }
                    )
                } finally {
                    conn.disconnect()
                }
            }
            @Suppress("UNREACHABLE_CODE")
            null
        }.getOrNull()
    }
}

package com.ninemoonsmusic.dbmeter.data.news

import android.os.Build
import com.ninemoonsmusic.dbmeter.domain.news.NewsArticle
import kotlin.math.abs

enum class NotificationPostEligibility {
    ALLOWED,
    DISABLED_IN_SETTINGS,
    PERMISSION_DENIED,
    SYSTEM_NOTIFICATIONS_BLOCKED
}

/**
 * Pure JVM-testable rules for Global Sound News notification gating, batch sizing,
 * deterministic notification IDs, and one-time Android 13+ permission prompting.
 */
object NewsNotificationPolicy {

    const val MAX_INDIVIDUAL_NOTIFICATIONS_PER_BATCH: Int = 3
    const val DIGEST_SUMMARY_NOTIFICATION_ID: Int = 4100
    private const val ARTICLE_NOTIFICATION_ID_BASE: Int = 4101
    private const val ARTICLE_NOTIFICATION_ID_RANGE: Int = 4096

    fun evaluatePostingEligibility(
        newsNotificationsEnabled: Boolean,
        sdkInt: Int,
        hasPostNotificationsPermission: Boolean,
        systemNotificationsEnabled: Boolean
    ): NotificationPostEligibility {
        if (!newsNotificationsEnabled) {
            return NotificationPostEligibility.DISABLED_IN_SETTINGS
        }
        if (sdkInt >= Build.VERSION_CODES.TIRAMISU && !hasPostNotificationsPermission) {
            return NotificationPostEligibility.PERMISSION_DENIED
        }
        if (!systemNotificationsEnabled) {
            return NotificationPostEligibility.SYSTEM_NOTIFICATIONS_BLOCKED
        }
        return NotificationPostEligibility.ALLOWED
    }

    fun shouldShowInAppNotificationOptIn(
        sdkInt: Int,
        hasPostNotificationsPermission: Boolean,
        alreadyPrompted: Boolean,
        newsNotificationsEnabled: Boolean,
        hasLoadedNews: Boolean
    ): Boolean {
        return sdkInt >= Build.VERSION_CODES.TIRAMISU &&
            !hasPostNotificationsPermission &&
            !alreadyPrompted &&
            newsNotificationsEnabled &&
            hasLoadedNews
    }

    fun notificationIdForArticle(articleId: String): Int {
        val positiveHash = abs(articleId.hashCode() and 0x7FFFFFFF)
        return ARTICLE_NOTIFICATION_ID_BASE + (positiveHash % ARTICLE_NOTIFICATION_ID_RANGE)
    }

    fun selectArticlesForNotification(
        newlyDiscovered: List<NewsArticle>,
        maxIndividual: Int = MAX_INDIVIDUAL_NOTIFICATIONS_PER_BATCH
    ): List<NewsArticle> {
        return newlyDiscovered
            .filter { NewsNotificationStateStore.isValidNotifiableArticle(it) }
            .distinctBy { it.id }
            .take(maxIndividual.coerceAtLeast(1))
    }

    fun buildDigestSourcesSummary(articles: List<NewsArticle>): String {
        val sources = articles.map { it.sourceName.trim() }.filter { it.isNotEmpty() }.distinct()
        return when {
            sources.isEmpty() -> "Global Sound News"
            sources.size <= 2 -> sources.joinToString(", ")
            else -> "${sources[0]}, ${sources[1]} & ${sources.size - 2} more"
        }
    }
}

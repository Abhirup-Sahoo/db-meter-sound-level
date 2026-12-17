package com.ninemoonsmusic.dbmeter.data.news

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.ninemoonsmusic.dbmeter.data.preferences.UserPreferencesRepository
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

/**
 * WorkManager background task refreshing Global Sound News feeds conservatively (every 12 hours
 * when connected & battery not low). Periodic execution timing is managed by Android WorkManager
 * according to OS battery/Doze constraints and is not guaranteed to fire at exact clock times.
 */
class NewsRefreshWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val repository = SoundNewsRepository(applicationContext)
        val outcome = repository.loadNews(forceRefresh = true)
        if (!outcome.fromCache && outcome.newlyDiscoveredArticles.isNotEmpty()) {
            val prefs = UserPreferencesRepository(applicationContext).userPreferencesFlow.first()
            NewsNotificationManager.showNewArticlesNotification(
                context = applicationContext,
                newlyDiscovered = outcome.newlyDiscoveredArticles,
                preferenceEnabled = prefs.newsNotificationsEnabled
            )
        }
        return if (outcome.articles.isNotEmpty()) {
            Result.success()
        } else if (outcome.failedSources > 0 && runAttemptCount < 2) {
            Result.retry()
        } else {
            Result.success()
        }
    }

    companion object {
        private const val WORK_NAME = "global_sound_news_periodic_refresh"

        fun schedulePeriodicRefresh(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .setRequiresBatteryNotLow(true)
                .build()

            val request = PeriodicWorkRequestBuilder<NewsRefreshWorker>(
                repeatInterval = 12L,
                repeatIntervalTimeUnit = TimeUnit.HOURS
            )
                .setConstraints(constraints)
                .build()

            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }
    }
}

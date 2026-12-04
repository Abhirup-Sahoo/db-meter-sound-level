package com.ninemoonsmusic.dbmeter.widget

import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import androidx.glance.appwidget.updateAll
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit

/**
 * Coordinates battery-safe widget snapshot persistence and Glance refreshes when
 * measurement state transitions, sessions are saved, settings change, or scheduled work runs.
 */
object SoundWidgetUpdater {

    private const val PERIODIC_WORK_NAME = "db_meter_widget_periodic_refresh"
    private const val MIN_RUNNING_UPDATE_INTERVAL_MS = 12_000L

    @Volatile
    private var lastPushTimeMs: Long = 0L

    suspend fun publishSnapshot(
        context: Context,
        state: SoundWidgetState,
        forceImmediate: Boolean = true
    ) {
        val now = System.currentTimeMillis()
        if (!forceImmediate && (now - lastPushTimeMs) < MIN_RUNNING_UPDATE_INTERVAL_MS) {
            return
        }
        lastPushTimeMs = now
        val repo = SoundWidgetRepository(context.applicationContext)
        repo.saveState(state)
        runCatching {
            SoundMeterWidget().updateAll(context.applicationContext)
        }
    }

    suspend fun updatePrivacyAndRefresh(context: Context, hideMeasurements: Boolean) {
        val appContext = context.applicationContext
        val repo = SoundWidgetRepository(appContext)
        repo.updateHideMeasurements(hideMeasurements)
        runCatching {
            SoundMeterWidget().updateAll(appContext)
        }
    }

    suspend fun refreshAll(context: Context) {
        runCatching {
            SoundMeterWidget().updateAll(context.applicationContext)
        }
    }

    fun schedulePeriodicRefresh(context: Context) {
        val request = PeriodicWorkRequestBuilder<WidgetRefreshWorker>(30, TimeUnit.MINUTES)
            .setInitialDelay(15, TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
            PERIODIC_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    fun cancelPeriodicRefresh(context: Context) {
        WorkManager.getInstance(context.applicationContext).cancelUniqueWork(PERIODIC_WORK_NAME)
    }
}

class WidgetRefreshWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val hasMicPermission = ContextCompat.checkSelfPermission(
            applicationContext,
            android.Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        val repo = SoundWidgetRepository(applicationContext)
        val current = repo.getState()
        if (!hasMicPermission && current.meterStatus != "PERMISSION_REQUIRED") {
            repo.updateMeterStatus("PERMISSION_REQUIRED")
        } else if (hasMicPermission && current.meterStatus == "PERMISSION_REQUIRED") {
            repo.updateMeterStatus("IDLE")
        }

        SoundWidgetUpdater.refreshAll(applicationContext)
        return Result.success()
    }
}

package com.ninemoonsmusic.dbmeter.data.update

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.ninemoonsmusic.dbmeter.MainActivity
import com.ninemoonsmusic.dbmeter.R
import com.ninemoonsmusic.dbmeter.domain.model.UpdateChannel

/**
 * Pure JVM-testable policy ensuring update notifications strictly respect the user's persisted
 * [UpdateChannel] and rejecting stale notifications from a previously active channel.
 */
object UpdateNotificationPolicy {
    fun isNotificationEligible(
        selectedChannel: UpdateChannel,
        candidateReleaseChannel: String,
        installedVersionCode: Long,
        candidateVersionCode: Long
    ): Boolean {
        if (!selectedChannel.allowsReleaseChannel(candidateReleaseChannel)) return false
        return AppUpdateInfo.evaluateEligibility(installedVersionCode, candidateVersionCode) ==
            UpdateEligibility.UPDATE_AVAILABLE
    }

    fun isTapAllowed(
        notificationExpectedChannel: String?,
        currentSelectedChannel: UpdateChannel,
        candidateReleaseChannel: String?
    ): Boolean {
        val expected = UpdateChannel.fromApiName(notificationExpectedChannel)
        if (expected != currentSelectedChannel) return false
        return currentSelectedChannel.allowsReleaseChannel(candidateReleaseChannel)
    }
}

object UpdateNotificationManager {
    const val CHANNEL_ID = "app_updates"
    const val CHANNEL_NAME = "App Updates"
    const val NOTIFICATION_ID = 4101
    const val ACTION_OPEN_APP_UPDATE = "com.ninemoonsmusic.dbmeter.ACTION_OPEN_APP_UPDATE"
    const val EXTRA_UPDATE_EXPECTED_CHANNEL = "extra_update_expected_channel"
    const val EXTRA_UPDATE_RELEASE_CHANNEL = "extra_update_release_channel"
    const val EXTRA_UPDATE_VERSION_CODE = "extra_update_version_code"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val existing = nm.getNotificationChannel(CHANNEL_ID)
            if (existing == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Notifications for new dB Meter app updates matching your selected channel"
                }
                nm.createNotificationChannel(channel)
            }
        }
    }

    fun cancelUpdateNotifications(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        nm.cancel(NOTIFICATION_ID)
    }

    fun showUpdateAvailableNotification(
        context: Context,
        updateInfo: AppUpdateInfo,
        selectedChannel: UpdateChannel,
        installedVersionCode: Long
    ): Boolean {
        if (!UpdateNotificationPolicy.isNotificationEligible(
                selectedChannel = selectedChannel,
                candidateReleaseChannel = updateInfo.releaseChannel,
                installedVersionCode = installedVersionCode,
                candidateVersionCode = updateInfo.versionCode.toLong()
            )
        ) {
            return false
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }

        ensureChannel(context)
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return false

        val intent = Intent(context, MainActivity::class.java).apply {
            action = ACTION_OPEN_APP_UPDATE
            putExtra(EXTRA_UPDATE_EXPECTED_CHANNEL, selectedChannel.apiName)
            putExtra(EXTRA_UPDATE_RELEASE_CHANNEL, updateInfo.releaseChannel)
            putExtra(EXTRA_UPDATE_VERSION_CODE, updateInfo.versionCode)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        val pendingFlags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val pendingIntent = PendingIntent.getActivity(context, NOTIFICATION_ID, intent, pendingFlags)

        val channelLabel = if (updateInfo.releaseChannel.equals("Beta", ignoreCase = true)) {
            "Beta — Early Access"
        } else {
            "Release — Stable"
        }
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_news)
            .setContentTitle("Update Available • $channelLabel")
            .setContentText("Version ${updateInfo.versionName} (Build ${updateInfo.versionCode}) is ready.")
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        nm.notify(NOTIFICATION_ID, notification)
        return true
    }
}

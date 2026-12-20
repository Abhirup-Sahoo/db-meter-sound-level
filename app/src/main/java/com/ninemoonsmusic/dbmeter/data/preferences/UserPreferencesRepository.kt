package com.ninemoonsmusic.dbmeter.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import com.ninemoonsmusic.dbmeter.BuildConfig
import com.ninemoonsmusic.dbmeter.domain.model.ResponseSpeed
import com.ninemoonsmusic.dbmeter.domain.model.ThemeMode
import com.ninemoonsmusic.dbmeter.domain.model.UpdateChannel
import com.ninemoonsmusic.dbmeter.domain.model.UserPreferences
import com.ninemoonsmusic.dbmeter.domain.model.WeightingMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "sound_db_meter_prefs")

class UserPreferencesRepository(private val context: Context) {

    private object PreferenceKeys {
        val CALIBRATION_OFFSET = floatPreferencesKey("calibration_offset")
        val RESPONSE_SPEED = stringPreferencesKey("response_speed")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        val SHOW_GRAPH_GRID = booleanPreferencesKey("show_graph_grid")
        val ALERT_ENABLED = booleanPreferencesKey("alert_enabled")
        val ALERT_THRESHOLD_DB = floatPreferencesKey("alert_threshold_db")
        val ALERT_VIBRATION_ENABLED = booleanPreferencesKey("alert_vibration_enabled")
        val ALERT_COOLDOWN_SECONDS = intPreferencesKey("alert_cooldown_seconds")
        val AUTO_CHECK_UPDATES = booleanPreferencesKey("auto_check_updates")
        val LAST_UPDATE_CHECK_TIMESTAMP = longPreferencesKey("last_update_check_timestamp")
        val LAST_UPDATE_CHECK_STATUS = stringPreferencesKey("last_update_check_status")
        val LAST_ACKNOWLEDGED_VERSION_CODE = intPreferencesKey("last_acknowledged_version_code")
        val LEGACY_UPDATE_SOURCE_URL = stringPreferencesKey("update_source_url")
        val UPDATE_CHANNEL = stringPreferencesKey("update_channel")
        val WEIGHTING_MODE = stringPreferencesKey("weighting_mode")
        val HIDE_WIDGET_MEASUREMENTS = booleanPreferencesKey("hide_widget_measurements")
        val DATA_SCHEMA_VERSION = intPreferencesKey("data_schema_version")
        val NEWS_NOTIFICATIONS_ENABLED = booleanPreferencesKey("news_notifications_enabled")
        val NEWS_NOTIFICATION_PERMISSION_PROMPTED = booleanPreferencesKey("news_notification_permission_prompted")
    }

    val userPreferencesFlow: Flow<UserPreferences> = context.dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            val calibrationOffset = preferences[PreferenceKeys.CALIBRATION_OFFSET] ?: 0.0f
            val responseSpeedName = preferences[PreferenceKeys.RESPONSE_SPEED] ?: ResponseSpeed.FAST.name
            val responseSpeed = try {
                ResponseSpeed.valueOf(responseSpeedName)
            } catch (_: Exception) {
                ResponseSpeed.FAST
            }
            val themeModeName = preferences[PreferenceKeys.THEME_MODE] ?: ThemeMode.DARK.name
            val themeMode = try {
                ThemeMode.valueOf(themeModeName)
            } catch (_: Exception) {
                ThemeMode.DARK
            }
            val keepScreenOn = preferences[PreferenceKeys.KEEP_SCREEN_ON] ?: true
            val showGraphGrid = preferences[PreferenceKeys.SHOW_GRAPH_GRID] ?: true
            val alertEnabled = preferences[PreferenceKeys.ALERT_ENABLED] ?: false
            val alertThresholdDb = preferences[PreferenceKeys.ALERT_THRESHOLD_DB] ?: 80.0f
            val alertVibrationEnabled = preferences[PreferenceKeys.ALERT_VIBRATION_ENABLED] ?: true
            val alertCooldownSeconds = preferences[PreferenceKeys.ALERT_COOLDOWN_SECONDS] ?: 5
            val autoCheckUpdates = preferences[PreferenceKeys.AUTO_CHECK_UPDATES] ?: true
            val lastUpdateCheckTimestamp = preferences[PreferenceKeys.LAST_UPDATE_CHECK_TIMESTAMP] ?: 0L
            val lastUpdateCheckStatus = preferences[PreferenceKeys.LAST_UPDATE_CHECK_STATUS] ?: "Not checked yet"
            val lastAcknowledgedVersionCode = preferences[PreferenceKeys.LAST_ACKNOWLEDGED_VERSION_CODE] ?: 0
            val updateChannel = UpdateChannel.fromApiName(
                preferences[PreferenceKeys.UPDATE_CHANNEL] ?: BuildConfig.RELEASE_CHANNEL
            ).apiName
            val weightingMode = WeightingMode.fromCode(preferences[PreferenceKeys.WEIGHTING_MODE])
            val hideWidgetMeasurements = preferences[PreferenceKeys.HIDE_WIDGET_MEASUREMENTS] ?: false
            val newsNotificationsEnabled = preferences[PreferenceKeys.NEWS_NOTIFICATIONS_ENABLED] ?: true
            val newsNotificationPermissionPrompted = preferences[PreferenceKeys.NEWS_NOTIFICATION_PERMISSION_PROMPTED] ?: false

            UserPreferences(
                calibrationOffset = calibrationOffset,
                responseSpeed = responseSpeed,
                weightingMode = weightingMode,
                themeMode = themeMode,
                keepScreenOn = keepScreenOn,
                showGraphGrid = showGraphGrid,
                hideWidgetMeasurements = hideWidgetMeasurements,
                alertEnabled = alertEnabled,
                alertThresholdDb = alertThresholdDb,
                alertVibrationEnabled = alertVibrationEnabled,
                alertCooldownSeconds = alertCooldownSeconds,
                autoCheckUpdates = autoCheckUpdates,
                lastUpdateCheckTimestamp = lastUpdateCheckTimestamp,
                lastUpdateCheckStatus = lastUpdateCheckStatus,
                lastAcknowledgedVersionCode = lastAcknowledgedVersionCode,
                updateChannel = updateChannel,
                newsNotificationsEnabled = newsNotificationsEnabled,
                newsNotificationPermissionPrompted = newsNotificationPermissionPrompted
            )
        }

    suspend fun updateCalibrationOffset(offset: Float) {
        context.dataStore.edit { preferences ->
            preferences[PreferenceKeys.CALIBRATION_OFFSET] = offset
        }
    }

    suspend fun updateResponseSpeed(speed: ResponseSpeed) {
        context.dataStore.edit { preferences ->
            preferences[PreferenceKeys.RESPONSE_SPEED] = speed.name
        }
    }

    suspend fun updateThemeMode(theme: ThemeMode) {
        context.dataStore.edit { preferences ->
            preferences[PreferenceKeys.THEME_MODE] = theme.name
        }
    }

    suspend fun updateKeepScreenOn(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[PreferenceKeys.KEEP_SCREEN_ON] = enabled
        }
    }

    suspend fun updateShowGraphGrid(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[PreferenceKeys.SHOW_GRAPH_GRID] = enabled
        }
    }

    suspend fun updateAlertEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[PreferenceKeys.ALERT_ENABLED] = enabled
        }
    }

    suspend fun updateAlertThresholdDb(threshold: Float) {
        context.dataStore.edit { preferences ->
            preferences[PreferenceKeys.ALERT_THRESHOLD_DB] = threshold
        }
    }

    suspend fun updateAlertVibrationEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[PreferenceKeys.ALERT_VIBRATION_ENABLED] = enabled
        }
    }

    suspend fun updateAlertCooldownSeconds(seconds: Int) {
        context.dataStore.edit { preferences ->
            preferences[PreferenceKeys.ALERT_COOLDOWN_SECONDS] = seconds
        }
    }

    suspend fun updateAutoCheckUpdates(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[PreferenceKeys.AUTO_CHECK_UPDATES] = enabled
        }
    }

    suspend fun updateLastUpdateCheck(timestamp: Long, status: String) {
        context.dataStore.edit { preferences ->
            preferences[PreferenceKeys.LAST_UPDATE_CHECK_TIMESTAMP] = timestamp
            preferences[PreferenceKeys.LAST_UPDATE_CHECK_STATUS] = status
        }
    }

    suspend fun updateLastAcknowledgedVersionCode(code: Int) {
        context.dataStore.edit { preferences ->
            preferences[PreferenceKeys.LAST_ACKNOWLEDGED_VERSION_CODE] = code
        }
    }

    /**
     * Non-destructive upgrade migration: removes deprecated keys and records schema v2
     * while preserving all calibration offsets, alerts, weighting, themes, and sessions.
     */
    suspend fun clearLegacyUpdateSourceUrl() {
        context.dataStore.edit { preferences ->
            preferences.remove(PreferenceKeys.LEGACY_UPDATE_SOURCE_URL)
            val existingSchema = preferences[PreferenceKeys.DATA_SCHEMA_VERSION] ?: 1
            if (existingSchema < CURRENT_DATA_SCHEMA_VERSION) {
                preferences[PreferenceKeys.DATA_SCHEMA_VERSION] = CURRENT_DATA_SCHEMA_VERSION
            }
        }
    }

    companion object {
        const val CURRENT_DATA_SCHEMA_VERSION = 2
    }

    suspend fun updateUpdateChannel(channel: String) {
        val normalized = UpdateChannel.fromApiName(channel).apiName
        context.dataStore.edit { preferences ->
            preferences[PreferenceKeys.UPDATE_CHANNEL] = normalized
        }
    }

    suspend fun updateWeightingMode(mode: WeightingMode) {
        context.dataStore.edit { preferences ->
            preferences[PreferenceKeys.WEIGHTING_MODE] = mode.code
        }
    }

    suspend fun updateHideWidgetMeasurements(hidden: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[PreferenceKeys.HIDE_WIDGET_MEASUREMENTS] = hidden
        }
    }

    suspend fun updateNewsNotificationsEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[PreferenceKeys.NEWS_NOTIFICATIONS_ENABLED] = enabled
        }
    }

    suspend fun markNewsNotificationPermissionPrompted() {
        context.dataStore.edit { preferences ->
            preferences[PreferenceKeys.NEWS_NOTIFICATION_PERMISSION_PROMPTED] = true
        }
    }

    suspend fun resetToDefaults() {
        context.dataStore.edit { preferences ->
            val acknowledgedVersion = preferences[PreferenceKeys.LAST_ACKNOWLEDGED_VERSION_CODE] ?: 0
            preferences.clear()
            if (acknowledgedVersion > 0) {
                preferences[PreferenceKeys.LAST_ACKNOWLEDGED_VERSION_CODE] = acknowledgedVersion
            }
        }
    }
}

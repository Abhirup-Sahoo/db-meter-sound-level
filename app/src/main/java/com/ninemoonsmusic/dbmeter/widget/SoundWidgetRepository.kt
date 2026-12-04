package com.ninemoonsmusic.dbmeter.widget

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException
import java.util.Locale

val Context.widgetDataStore: DataStore<Preferences> by preferencesDataStore(name = "sound_meter_widget_state")

/**
 * Persists lightweight non-sensitive widget state (latest reading, min/avg/max, status,
 * mini trend bars) cleanly decoupled from audio capture and private session names/notes.
 */
class SoundWidgetRepository(private val context: Context) {

    private object Keys {
        val LATEST_DB = floatPreferencesKey("widget_latest_db")
        val MIN_DB = floatPreferencesKey("widget_min_db")
        val AVG_DB = floatPreferencesKey("widget_avg_db")
        val MAX_DB = floatPreferencesKey("widget_max_db")
        val LAEQ_DB = floatPreferencesKey("widget_laeq_db")
        val HAS_LAEQ = booleanPreferencesKey("widget_has_laeq")
        val CATEGORY_TITLE = stringPreferencesKey("widget_category_title")
        val METER_STATUS = stringPreferencesKey("widget_meter_status")
        val LAST_UPDATED_MS = longPreferencesKey("widget_last_updated_ms")
        val TREND_POINTS = stringPreferencesKey("widget_trend_points")
        val HIDE_MEASUREMENTS = booleanPreferencesKey("widget_hide_measurements")
        val WEIGHTING_MODE = stringPreferencesKey("widget_weighting_mode")
    }

    val stateFlow: Flow<SoundWidgetState> = context.widgetDataStore.data
        .catch { ex ->
            if (ex is IOException) emit(emptyPreferences()) else throw ex
        }
        .map { prefs -> mapFromPreferences(prefs) }

    suspend fun getState(): SoundWidgetState = stateFlow.first()

    suspend fun saveState(state: SoundWidgetState) {
        context.widgetDataStore.edit { prefs ->
            prefs[Keys.LATEST_DB] = state.latestDb.takeIf { it.isFinite() } ?: 0f
            prefs[Keys.MIN_DB] = state.minDb.takeIf { it.isFinite() } ?: 0f
            prefs[Keys.AVG_DB] = state.avgDb.takeIf { it.isFinite() } ?: 0f
            prefs[Keys.MAX_DB] = state.maxDb.takeIf { it.isFinite() } ?: 0f
            val laeq = state.laeqDb?.takeIf { it.isFinite() }
            if (laeq != null) {
                prefs[Keys.HAS_LAEQ] = true
                prefs[Keys.LAEQ_DB] = laeq
            } else {
                prefs[Keys.HAS_LAEQ] = false
                prefs.remove(Keys.LAEQ_DB)
            }
            prefs[Keys.CATEGORY_TITLE] = state.categoryTitle
            prefs[Keys.METER_STATUS] = state.meterStatus
            prefs[Keys.LAST_UPDATED_MS] = state.lastUpdatedMs
            prefs[Keys.TREND_POINTS] = serializeTrendPoints(state.trendPoints)
            prefs[Keys.HIDE_MEASUREMENTS] = state.hideMeasurements
            prefs[Keys.WEIGHTING_MODE] = state.weightingModeCode
        }
    }

    suspend fun updateHideMeasurements(hide: Boolean) {
        context.widgetDataStore.edit { prefs ->
            prefs[Keys.HIDE_MEASUREMENTS] = hide
        }
    }

    suspend fun updateMeterStatus(status: String) {
        context.widgetDataStore.edit { prefs ->
            prefs[Keys.METER_STATUS] = status
        }
    }

    private fun mapFromPreferences(prefs: Preferences): SoundWidgetState {
        val hasLaeq = prefs[Keys.HAS_LAEQ] ?: false
        return SoundWidgetState(
            latestDb = prefs[Keys.LATEST_DB] ?: 0.0f,
            minDb = prefs[Keys.MIN_DB] ?: 0.0f,
            avgDb = prefs[Keys.AVG_DB] ?: 0.0f,
            maxDb = prefs[Keys.MAX_DB] ?: 0.0f,
            laeqDb = if (hasLaeq) prefs[Keys.LAEQ_DB] else null,
            categoryTitle = prefs[Keys.CATEGORY_TITLE] ?: "Very Quiet",
            meterStatus = prefs[Keys.METER_STATUS] ?: "IDLE",
            lastUpdatedMs = prefs[Keys.LAST_UPDATED_MS] ?: 0L,
            trendPoints = deserializeTrendPoints(prefs[Keys.TREND_POINTS] ?: ""),
            hideMeasurements = prefs[Keys.HIDE_MEASUREMENTS] ?: false,
            weightingModeCode = prefs[Keys.WEIGHTING_MODE] ?: "Z"
        )
    }

    companion object {
        private const val MAX_TREND_POINTS = 18

        fun serializeTrendPoints(points: List<Float>): String {
            if (points.isEmpty()) return ""
            return points
                .filter { it.isFinite() }
                .takeLast(MAX_TREND_POINTS)
                .joinToString(",") { String.format(Locale.US, "%.1f", it) }
        }

        fun deserializeTrendPoints(encoded: String): List<Float> {
            if (encoded.isBlank()) return emptyList()
            return encoded.split(",")
                .mapNotNull { token -> token.trim().toFloatOrNull()?.takeIf { it.isFinite() } }
                .takeLast(MAX_TREND_POINTS)
        }
    }
}

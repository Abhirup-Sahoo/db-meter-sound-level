package com.ninemoonsmusic.dbmeter.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.ninemoonsmusic.dbmeter.domain.model.SavedSession
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

val Context.sessionDataStore: DataStore<Preferences> by preferencesDataStore(name = "saved_sound_sessions")

class SavedSessionRepository(private val context: Context) {

    private object PreferencesKeys {
        val SESSIONS_JSON = stringPreferencesKey("sessions_json_list")
    }

    val savedSessionsFlow: Flow<List<SavedSession>> = context.sessionDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            val jsonString = preferences[PreferencesKeys.SESSIONS_JSON] ?: ""
            deserializeSessions(jsonString)
        }

    suspend fun saveSession(session: SavedSession) {
        context.sessionDataStore.edit { preferences ->
            val currentJson = preferences[PreferencesKeys.SESSIONS_JSON] ?: ""
            val currentList = deserializeSessions(currentJson).toMutableList()
            currentList.add(0, session)
            preferences[PreferencesKeys.SESSIONS_JSON] = serializeSessions(currentList)
        }
    }

    suspend fun deleteSession(sessionId: String) {
        context.sessionDataStore.edit { preferences ->
            val currentJson = preferences[PreferencesKeys.SESSIONS_JSON] ?: ""
            val currentList = deserializeSessions(currentJson)
            val updatedList = currentList.filter { it.id != sessionId }
            preferences[PreferencesKeys.SESSIONS_JSON] = serializeSessions(updatedList)
        }
    }

    suspend fun clearAllSessions() {
        context.sessionDataStore.edit { preferences ->
            preferences[PreferencesKeys.SESSIONS_JSON] = ""
        }
    }

    companion object {
        fun serializeSessions(sessions: List<SavedSession>): String {
            val jsonArray = JSONArray()
            for (s in sessions) {
                val obj = JSONObject().apply {
                    put("id", s.id)
                    put("name", s.name)
                    put("timestampMs", s.timestampMs)
                    put("durationSeconds", s.durationSeconds)
                    put("minDb", s.minDb.toDouble())
                    put("avgDb", s.avgDb.toDouble())
                    put("maxDb", s.maxDb.toDouble())
                    put("notes", s.notes)
                }
                jsonArray.put(obj)
            }
            return jsonArray.toString()
        }

        fun deserializeSessions(jsonString: String): List<SavedSession> {
            if (jsonString.isBlank()) return emptyList()
            return try {
                val jsonArray = JSONArray(jsonString)
                val list = mutableListOf<SavedSession>()
                for (i in 0 until jsonArray.length()) {
                    val obj = jsonArray.getJSONObject(i)
                    list.add(
                        SavedSession(
                            id = obj.optString("id"),
                            name = obj.optString("name", "Session"),
                            timestampMs = obj.optLong("timestampMs", System.currentTimeMillis()),
                            durationSeconds = obj.optLong("durationSeconds", 0L),
                            minDb = obj.optDouble("minDb", 0.0).toFloat(),
                            avgDb = obj.optDouble("avgDb", 0.0).toFloat(),
                            maxDb = obj.optDouble("maxDb", 0.0).toFloat(),
                            notes = obj.optString("notes", "")
                        )
                    )
                }
                list
            } catch (_: Exception) {
                emptyList()
            }
        }
    }
}

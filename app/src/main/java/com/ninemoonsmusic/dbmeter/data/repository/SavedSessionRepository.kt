package com.ninemoonsmusic.dbmeter.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.ninemoonsmusic.dbmeter.domain.model.MeasurementSample
import com.ninemoonsmusic.dbmeter.domain.model.SavedSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException

val Context.sessionDataStore: DataStore<Preferences> by preferencesDataStore(name = "saved_sound_sessions")

class SavedSessionRepository(private val context: Context) {

    private object PreferencesKeys {
        val SESSIONS_JSON = stringPreferencesKey("sessions_json_list")
    }

    private val samplesDir: File
        get() = File(context.filesDir, "session_samples").apply {
            if (!exists()) mkdirs()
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

    suspend fun saveSession(session: SavedSession, samples: List<MeasurementSample> = emptyList()) {
        if (samples.isNotEmpty()) {
            withContext(Dispatchers.IO) {
                val file = File(samplesDir, "${sanitizeFileId(session.id)}.jsonl")
                file.bufferedWriter(Charsets.UTF_8).use { writer ->
                    writeSamplesJsonLines(samples, writer)
                }
            }
        }
        val persistedSession = if (samples.isNotEmpty() && !session.hasTimeSeries) {
            session.copy(hasTimeSeries = true, sampleCount = samples.size)
        } else {
            session
        }
        context.sessionDataStore.edit { preferences ->
            val currentJson = preferences[PreferencesKeys.SESSIONS_JSON] ?: ""
            val currentList = deserializeSessions(currentJson).toMutableList()
            currentList.add(0, persistedSession)
            preferences[PreferencesKeys.SESSIONS_JSON] = serializeSessions(currentList)
        }
    }

    suspend fun readSessionSamples(sessionId: String): List<MeasurementSample> = withContext(Dispatchers.IO) {
        val file = File(samplesDir, "${sanitizeFileId(sessionId)}.jsonl")
        if (!file.exists()) return@withContext emptyList()
        try {
            file.bufferedReader(Charsets.UTF_8).use { reader ->
                parseSamplesJsonLines(reader.lineSequence())
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun deleteSession(sessionId: String) {
        withContext(Dispatchers.IO) {
            val file = File(samplesDir, "${sanitizeFileId(sessionId)}.jsonl")
            if (file.exists()) {
                file.delete()
            }
        }
        context.sessionDataStore.edit { preferences ->
            val currentJson = preferences[PreferencesKeys.SESSIONS_JSON] ?: ""
            val currentList = deserializeSessions(currentJson)
            val updatedList = currentList.filter { it.id != sessionId }
            preferences[PreferencesKeys.SESSIONS_JSON] = serializeSessions(updatedList)
        }
    }

    suspend fun clearAllSessions() {
        withContext(Dispatchers.IO) {
            samplesDir.listFiles()?.forEach { it.delete() }
        }
        context.sessionDataStore.edit { preferences ->
            preferences[PreferencesKeys.SESSIONS_JSON] = ""
        }
    }

    private fun sanitizeFileId(id: String): String =
        id.replace(Regex("[^a-zA-Z0-9._-]"), "_")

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
                    s.laeqDb?.let { put("laeqDb", it.toDouble()) }
                    s.l10Db?.let { put("l10Db", it.toDouble()) }
                    s.l50Db?.let { put("l50Db", it.toDouble()) }
                    s.l90Db?.let { put("l90Db", it.toDouble()) }
                    s.peakDb?.let { put("peakDb", it.toDouble()) }
                    if (s.sampleCount > 0) put("sampleCount", s.sampleCount)
                    if (s.calibrationOffsetDb != 0.0f) put("calibrationOffsetDb", s.calibrationOffsetDb.toDouble())
                    s.responseSpeedName?.let { put("responseSpeedName", it) }
                    if (s.weightingModeCode != "Z") put("weightingModeCode", s.weightingModeCode)
                    if (s.hasTimeSeries) put("hasTimeSeries", true)
                }
                jsonArray.put(obj)
            }
            return jsonArray.toString()
        }

        /**
         * Deserializes sessions preserving v1.2.6 records strictly as-is without inventing
         * analytics fields that did not exist when legacy records were stored.
         */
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
                            notes = obj.optString("notes", ""),
                            laeqDb = obj.optNullableFloat("laeqDb"),
                            l10Db = obj.optNullableFloat("l10Db"),
                            l50Db = obj.optNullableFloat("l50Db"),
                            l90Db = obj.optNullableFloat("l90Db"),
                            peakDb = obj.optNullableFloat("peakDb"),
                            sampleCount = obj.optInt("sampleCount", 0),
                            calibrationOffsetDb = obj.optDouble("calibrationOffsetDb", 0.0).toFloat(),
                            responseSpeedName = if (obj.has("responseSpeedName") && !obj.isNull("responseSpeedName")) {
                                obj.optString("responseSpeedName")
                            } else null,
                            weightingModeCode = obj.optString("weightingModeCode", "Z"),
                            hasTimeSeries = obj.optBoolean("hasTimeSeries", false)
                        )
                    )
                }
                list
            } catch (_: Exception) {
                emptyList()
            }
        }

        private fun JSONObject.optNullableFloat(key: String): Float? {
            if (!has(key) || isNull(key)) return null
            val v = optDouble(key, Double.NaN)
            return if (v.isFinite()) v.toFloat() else null
        }

        fun writeSamplesJsonLines(samples: List<MeasurementSample>, writer: Appendable) {
            for (sample in samples) {
                val obj = JSONObject().apply {
                    put("t", sample.timestampMs)
                    put("e", sample.elapsedTimeMs)
                    put("db", sample.db.toDouble())
                    put("dt", sample.sampleIntervalMs)
                    put("cal", sample.calibrationOffset.toDouble())
                    put("spd", sample.responseSpeedName)
                    put("wt", sample.weightingModeCode)
                }
                writer.append(obj.toString()).append('\n')
            }
        }

        fun parseSamplesJsonLines(lines: Sequence<String>): List<MeasurementSample> {
            val result = mutableListOf<MeasurementSample>()
            for (line in lines) {
                if (line.isBlank()) continue
                try {
                    val obj = JSONObject(line)
                    val db = obj.optDouble("db", Double.NaN).toFloat()
                    val dt = obj.optLong("dt", 0L)
                    if (!db.isFinite() || dt <= 0L) continue
                    result.add(
                        MeasurementSample(
                            timestampMs = obj.optLong("t", 0L),
                            elapsedTimeMs = obj.optLong("e", 0L),
                            db = db,
                            sampleIntervalMs = dt,
                            calibrationOffset = obj.optDouble("cal", 0.0).toFloat(),
                            responseSpeedName = obj.optString("spd", "Fast (125 ms)"),
                            weightingModeCode = obj.optString("wt", "Z")
                        )
                    )
                } catch (_: Exception) {
                    // Skip malformed single line gracefully
                }
            }
            return result
        }
    }
}

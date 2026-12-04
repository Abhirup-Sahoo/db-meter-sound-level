package com.ninemoonsmusic.dbmeter.domain.export

import com.ninemoonsmusic.dbmeter.domain.analytics.NoiseStatisticsCalculator
import com.ninemoonsmusic.dbmeter.domain.model.MeasurementSample
import com.ninemoonsmusic.dbmeter.domain.model.NoiseAnalyticsSummary
import com.ninemoonsmusic.dbmeter.domain.model.SavedSession
import com.ninemoonsmusic.dbmeter.domain.model.UserPreferences
import com.ninemoonsmusic.dbmeter.domain.model.WeightingMode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class SessionExportPayload(
    val sessionId: String,
    val sessionName: String,
    val timestampMs: Long,
    val formattedDateTime: String,
    val durationSeconds: Long,
    val laeqDb: Float?,
    val lmaxDb: Float,
    val lminDb: Float,
    val l10Db: Float?,
    val l50Db: Float?,
    val l90Db: Float?,
    val averageDb: Float,
    val peakDb: Float?,
    val calibrationOffsetDb: Float,
    val responseSpeedLabel: String,
    val weightingModeLabel: String,
    val weightingModeCode: String,
    val sampleCount: Int,
    val deviceModel: String,
    val androidVersion: String,
    val notes: String,
    val isLegacySummaryOnly: Boolean,
    val samples: List<MeasurementSample>
)

object ExportDataMapper {

    fun formatDateTime(timestampMs: Long): String {
        val safeTs = if (timestampMs > 0L) timestampMs else System.currentTimeMillis()
        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
        return sdf.format(Date(safeTs))
    }

    fun fromCurrentSession(
        sessionName: String,
        samples: List<MeasurementSample>,
        summary: NoiseAnalyticsSummary,
        elapsedSeconds: Long,
        preferences: UserPreferences,
        deviceModel: String,
        androidVersion: String,
        notes: String = ""
    ): SessionExportPayload {
        val nowMs = System.currentTimeMillis()
        val effectiveSummary = if (summary.validSampleCount > 0 || samples.isEmpty()) {
            summary
        } else {
            NoiseStatisticsCalculator.calculate(samples)
        }
        val durationSec = maxOf(elapsedSeconds, effectiveSummary.durationMs / 1000L)

        return SessionExportPayload(
            sessionId = "current_$nowMs",
            sessionName = sessionName.ifBlank { "Live Measurement Session" },
            timestampMs = nowMs,
            formattedDateTime = formatDateTime(nowMs),
            durationSeconds = durationSec,
            laeqDb = effectiveSummary.laeqDb,
            lmaxDb = effectiveSummary.lmaxDb,
            lminDb = effectiveSummary.lminDb,
            l10Db = effectiveSummary.l10Db,
            l50Db = effectiveSummary.l50Db,
            l90Db = effectiveSummary.l90Db,
            averageDb = effectiveSummary.averageDb,
            peakDb = effectiveSummary.peakDb.takeIf { it > 0f },
            calibrationOffsetDb = preferences.calibrationOffset,
            responseSpeedLabel = preferences.responseSpeed.displayName,
            weightingModeLabel = preferences.weightingMode.displayName,
            weightingModeCode = preferences.weightingMode.code,
            sampleCount = effectiveSummary.validSampleCount,
            deviceModel = deviceModel.ifBlank { "Android Device" },
            androidVersion = androidVersion.ifBlank { "Android" },
            notes = notes,
            isLegacySummaryOnly = samples.isEmpty(),
            samples = samples
        )
    }

    fun fromSavedSession(
        session: SavedSession,
        samples: List<MeasurementSample>,
        deviceModel: String,
        androidVersion: String
    ): SessionExportPayload {
        val summary = if (samples.isNotEmpty()) {
            NoiseStatisticsCalculator.calculate(samples, session.peakDb)
        } else null

        val weighting = WeightingMode.fromCode(session.weightingModeCode)
        return SessionExportPayload(
            sessionId = session.id.ifBlank { "session_${session.timestampMs}" },
            sessionName = session.name.ifBlank { "Saved Session" },
            timestampMs = session.timestampMs,
            formattedDateTime = formatDateTime(session.timestampMs),
            durationSeconds = session.durationSeconds,
            laeqDb = summary?.laeqDb ?: session.laeqDb,
            lmaxDb = summary?.lmaxDb ?: session.maxDb,
            lminDb = summary?.lminDb ?: session.minDb,
            l10Db = summary?.l10Db ?: session.l10Db,
            l50Db = summary?.l50Db ?: session.l50Db,
            l90Db = summary?.l90Db ?: session.l90Db,
            averageDb = summary?.averageDb ?: session.avgDb,
            peakDb = summary?.peakDb ?: session.peakDb,
            calibrationOffsetDb = session.calibrationOffsetDb,
            responseSpeedLabel = session.responseSpeedName ?: "Recorded Summary",
            weightingModeLabel = weighting.displayName,
            weightingModeCode = weighting.code,
            sampleCount = if (samples.isNotEmpty()) samples.size else session.sampleCount,
            deviceModel = deviceModel.ifBlank { "Android Device" },
            androidVersion = androidVersion.ifBlank { "Android" },
            notes = session.notes,
            isLegacySummaryOnly = samples.isEmpty() && session.laeqDb == null,
            samples = samples
        )
    }
}

package com.ninemoonsmusic.dbmeter.data.export

import android.content.Context
import android.net.Uri
import com.ninemoonsmusic.dbmeter.domain.export.SessionExportPayload
import com.ninemoonsmusic.dbmeter.domain.model.SavedSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedWriter
import java.io.OutputStreamWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Streaming RFC-4180 UTF-8 CSV exporter for session time-series data and summary tables.
 * Never exports raw PCM microphone audio and relies strictly on Storage Access Framework URIs.
 */
object CsvExportManager {

    const val DETAILED_CSV_HEADER =
        "timestamp,elapsed_time_ms,estimated_db,calibration_offset,response_mode,weighting_mode,sample_interval_ms"

    const val SUMMARY_CSV_HEADER =
        "session_id,session_name,timestamp,duration_seconds,sample_count,laeq_db,lmin_db,avg_db,l50_db,l10_db,l90_db,lmax_db,peak_db,calibration_offset,response_mode,weighting_mode,notes"

    private val FORMULA_PREFIX_CHARS = setOf('=', '+', '-', '@', '\t', '\r')

    fun escapeCsv(value: String?): String {
        val raw = value ?: ""
        val text = if (raw.isNotEmpty() && raw[0] in FORMULA_PREFIX_CHARS) {
            "'$raw"
        } else {
            raw
        }
        val needsQuoting = text.any { it == ',' || it == '"' || it == '\n' || it == '\r' }
        return if (!needsQuoting) {
            text
        } else {
            buildString(text.length + 4) {
                append('"')
                for (ch in text) {
                    if (ch == '"') append("\"\"") else append(ch)
                }
                append('"')
            }
        }
    }

    fun formatIsoTimestamp(timestampMs: Long): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return sdf.format(Date(timestampMs.coerceAtLeast(0L)))
    }

    private fun formatDecimal(value: Float?): String {
        if (value == null || !value.isFinite()) return ""
        return String.format(Locale.US, "%.2f", value)
    }

    /**
     * Streams a detailed session CSV with `#` summary metadata comments followed by sample rows.
     * Returns the number of measurement sample rows written.
     */
    fun writeDetailedSessionCsv(
        payload: SessionExportPayload,
        writer: Appendable
    ): Int {
        writer.append("# dB Meter - Sound Level Export\n")
        writer.append("# Session Name: ").append(sanitizeCommentLine(payload.sessionName)).append('\n')
        writer.append("# Recorded At (UTC): ").append(formatIsoTimestamp(payload.timestampMs)).append('\n')
        writer.append("# Duration (s): ").append(payload.durationSeconds.toString()).append('\n')
        writer.append("# Estimated LAeq (dB): ").append(formatDecimal(payload.laeqDb).ifEmpty { "N/A" }).append('\n')
        writer.append("# Lmin / Avg / Lmax (dB): ")
            .append(formatDecimal(payload.lminDb)).append(" / ")
            .append(formatDecimal(payload.averageDb)).append(" / ")
            .append(formatDecimal(payload.lmaxDb)).append('\n')
        writer.append("# L10 / L50 / L90 (dB): ")
            .append(formatDecimal(payload.l10Db).ifEmpty { "N/A" }).append(" / ")
            .append(formatDecimal(payload.l50Db).ifEmpty { "N/A" }).append(" / ")
            .append(formatDecimal(payload.l90Db).ifEmpty { "N/A" }).append('\n')
        writer.append("# Disclaimer: Smartphone readings are uncertified estimates dependent on hardware/calibration.\n")

        writer.append(DETAILED_CSV_HEADER).append('\n')

        var rows = 0
        for (sample in payload.samples) {
            if (!sample.db.isFinite() || sample.sampleIntervalMs <= 0L) continue
            writer.append(escapeCsv(formatIsoTimestamp(sample.timestampMs))).append(',')
            writer.append(sample.elapsedTimeMs.toString()).append(',')
            writer.append(formatDecimal(sample.db)).append(',')
            writer.append(formatDecimal(sample.calibrationOffset)).append(',')
            writer.append(escapeCsv(sample.responseSpeedName)).append(',')
            writer.append(escapeCsv(sample.weightingModeCode)).append(',')
            writer.append(sample.sampleIntervalMs.toString()).append('\n')
            rows++
        }
        return rows
    }

    /**
     * Streams a CSV comparison summary of saved sessions. Returns the number of rows written.
     */
    fun writeSessionSummaryCsv(
        sessions: List<SavedSession>,
        writer: Appendable
    ): Int {
        writer.append(SUMMARY_CSV_HEADER).append('\n')
        var rows = 0
        for (s in sessions) {
            writer.append(escapeCsv(s.id)).append(',')
            writer.append(escapeCsv(s.name)).append(',')
            writer.append(escapeCsv(formatIsoTimestamp(s.timestampMs))).append(',')
            writer.append(s.durationSeconds.toString()).append(',')
            writer.append(s.sampleCount.toString()).append(',')
            writer.append(formatDecimal(s.laeqDb)).append(',')
            writer.append(formatDecimal(s.minDb)).append(',')
            writer.append(formatDecimal(s.avgDb)).append(',')
            writer.append(formatDecimal(s.l50Db)).append(',')
            writer.append(formatDecimal(s.l10Db)).append(',')
            writer.append(formatDecimal(s.l90Db)).append(',')
            writer.append(formatDecimal(s.maxDb)).append(',')
            writer.append(formatDecimal(s.peakDb)).append(',')
            writer.append(formatDecimal(s.calibrationOffsetDb)).append(',')
            writer.append(escapeCsv(s.responseSpeedName ?: "")).append(',')
            writer.append(escapeCsv(s.weightingModeCode)).append(',')
            writer.append(escapeCsv(s.notes)).append('\n')
            rows++
        }
        return rows
    }

    suspend fun exportDetailedSessionToUri(
        context: Context,
        uri: Uri,
        payload: SessionExportPayload
    ): Result<Int> = exportToUri(context, uri) { writer ->
        writeDetailedSessionCsv(payload, writer)
    }

    suspend fun exportSummaryToUri(
        context: Context,
        uri: Uri,
        sessions: List<SavedSession>
    ): Result<Int> = exportToUri(context, uri) { writer ->
        writeSessionSummaryCsv(sessions, writer)
    }

    private suspend fun exportToUri(
        context: Context,
        uri: Uri,
        writeBlock: (BufferedWriter) -> Int
    ): Result<Int> = withContext(Dispatchers.IO) {
        try {
            val stream = context.contentResolver.openOutputStream(uri, "wt")
                ?: return@withContext Result.failure(IllegalStateException("Unable to open destination file for writing."))
            val rows = stream.use { out ->
                BufferedWriter(OutputStreamWriter(out, Charsets.UTF_8), 16 * 1024).use { writer ->
                    val count = writeBlock(writer)
                    writer.flush()
                    count
                }
            }
            Result.success(rows)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun sanitizeCommentLine(value: String): String =
        value.replace("\r", " ").replace("\n", " ").trim()
}

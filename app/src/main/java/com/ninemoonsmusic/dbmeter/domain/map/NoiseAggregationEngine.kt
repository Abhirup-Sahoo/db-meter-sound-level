package com.ninemoonsmusic.dbmeter.domain.map

import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.log10
import kotlin.math.pow

object NoiseAggregationEngine {
    const val MIN_CONTRIBUTORS = 3
    const val MIN_DB = 15.0
    const val MAX_DB = 140.0
    const val MAX_STALE_MS = 10 * 60_000L
    const val MAX_FUTURE_MS = 2 * 60_000L
    const val MAX_CELLS_PER_QUERY = 400
    const val MAX_QUALITY_META_BYTES = 4096

    private val HASH_REGEX = Regex("^[a-f0-9]{64}$")
    private val VALID_WEIGHTING_MODES = setOf("A", "Z")
    private val ISO_8601_REGEX =
        Regex("^(\\d{4}-\\d{2}-\\d{2})T(\\d{2}:\\d{2}:\\d{2})(?:\\.(\\d{1,9}))?(Z|[+-]\\d{2}:\\d{2})$")

    /**
     * Computes logarithmic sound-energy average:
     * L_avg = 10 * log10( (1/N) * sum(10^(L_i / 10)) )
     * Returns null if input is empty or contains any non-finite value.
     */
    fun logarithmicAverageDb(dbValues: List<Double>): Double? {
        if (dbValues.isEmpty()) return null
        var energySum = 0.0
        for (db in dbValues) {
            if (!db.isFinite()) return null
            energySum += 10.0.pow(db / 10.0)
        }
        if (!energySum.isFinite() || energySum <= 0.0) return null
        val avgDb = 10.0 * log10(energySum / dbValues.size)
        return avgDb.takeIf { it.isFinite() }
    }

    /**
     * Validates a submission before network transmission (mirrored in PostgreSQL `submit_noise_report`).
     * Returns null when valid, or a non-empty rejection reason when invalid.
     */
    fun validateSubmission(
        submission: NoiseReportSubmission,
        nowMs: Long = System.currentTimeMillis()
    ): String? {
        if (!HASH_REGEX.matches(submission.contributorHash)) {
            return "Invalid contributor hash format."
        }
        if (!submission.coarseLat.isFinite() || !submission.coarseLon.isFinite()) {
            return "Coordinates must be finite."
        }
        if (!submission.estimatedDb.isFinite() || submission.estimatedDb < MIN_DB || submission.estimatedDb > MAX_DB) {
            return "Estimated dB must be finite and between $MIN_DB and $MAX_DB."
        }
        if (submission.weightingMode !in VALID_WEIGHTING_MODES) {
            return "Weighting mode must be 'A' or 'Z'."
        }
        val trimmedVersion = submission.appVersion.trim()
        if (trimmedVersion.isEmpty() || trimmedVersion.length > 32) {
            return "App version must be between 1 and 32 characters."
        }
        val measuredAtMs = parseIso8601Millis(submission.clientMeasuredAtIso)
            ?: return "Invalid client measurement timestamp."
        if (measuredAtMs < nowMs - MAX_STALE_MS || measuredAtMs > nowMs + MAX_FUTURE_MS) {
            return "Measurement timestamp outside allowed window."
        }
        val metaBytes = submission.qualityMetaJson.toByteArray(Charsets.UTF_8)
        if (metaBytes.size > MAX_QUALITY_META_BYTES) {
            return "Quality metadata exceeds size limit."
        }
        val isValidJsonObject = try {
            JSONObject(submission.qualityMetaJson)
            true
        } catch (_: Exception) {
            false
        }
        if (!isValidJsonObject) {
            return "Quality metadata must be a valid JSON object."
        }
        return null
    }

    /**
     * Pure Kotlin mirror of PostgreSQL `get_noise_cells`:
     * - Filters finite valid reports inside [nowMs - window.durationMs, nowMs + MAX_FUTURE_MS]
     * - Snaps to coarse cell grid and checks antimeridian-aware GeoBounds
     * - Suppresses any cell with fewer than MIN_CONTRIBUTORS (3) distinct contributor hashes
     * - Averages sound energy logarithmically
     */
    fun aggregateCells(
        reports: List<RawNoiseReport>,
        window: MapTimeWindow,
        bounds: GeoBounds,
        nowMs: Long = System.currentTimeMillis()
    ): List<NoiseCell> {
        val cutoffMs = nowMs - window.durationMs
        val maxAllowedMs = nowMs + MAX_FUTURE_MS

        data class SnappedReport(val cell: CoarseCell, val report: RawNoiseReport)

        val validSnapped = ArrayList<SnappedReport>(reports.size)
        for (report in reports) {
            if (!HASH_REGEX.matches(report.contributorHash)) continue
            if (!report.estimatedDb.isFinite() || report.estimatedDb < MIN_DB || report.estimatedDb > MAX_DB) continue
            if (report.weightingMode !in VALID_WEIGHTING_MODES) continue
            if (report.createdAtMs < cutoffMs || report.createdAtMs > maxAllowedMs) continue

            val cell = CoarseLocationGrid.snapToCell(report.cellLat, report.cellLon) ?: continue
            if (!bounds.contains(cell.cellLat, cell.cellLon)) continue

            validSnapped.add(SnappedReport(cell, report))
        }

        val grouped = validSnapped.groupBy { it.cell.cellId }
        val result = ArrayList<NoiseCell>(grouped.size)

        for ((_, group) in grouped) {
            val distinctContributors = HashSet<String>(group.size)
            val dbs = ArrayList<Double>(group.size)
            var maxUpdatedAtMs = Long.MIN_VALUE
            var areaLabel: String? = null

            for (item in group) {
                distinctContributors.add(item.report.contributorHash)
                dbs.add(item.report.estimatedDb)
                if (item.report.createdAtMs > maxUpdatedAtMs) {
                    maxUpdatedAtMs = item.report.createdAtMs
                }
                if (areaLabel == null) {
                    areaLabel = item.report.areaLabel?.trim()?.takeIf { it.isNotEmpty() }
                }
            }

            if (distinctContributors.size < MIN_CONTRIBUTORS) continue
            val avgDb = logarithmicAverageDb(dbs)?.coerceIn(MIN_DB, MAX_DB) ?: continue
            val cell = group.first().cell

            result.add(
                NoiseCell(
                    cellId = cell.cellId,
                    cellLat = cell.cellLat,
                    cellLon = cell.cellLon,
                    avgDb = avgDb,
                    contributorCount = distinctContributors.size,
                    reportCount = group.size,
                    timeWindow = window,
                    updatedAtMs = maxUpdatedAtMs,
                    areaLabel = areaLabel
                )
            )
        }

        return result
            .sortedByDescending { it.updatedAtMs }
            .take(MAX_CELLS_PER_QUERY)
    }

    fun formatIso8601Utc(epochMs: Long): String {
        val formatter = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return formatter.format(Date(epochMs))
    }

    fun parseIso8601Millis(iso: String): Long? {
        val match = ISO_8601_REGEX.matchEntire(iso.trim()) ?: return null
        val datePart = match.groupValues[1]
        val timePart = match.groupValues[2]
        val fracPart = match.groupValues[3]
        val tzPart = match.groupValues[4]

        val baseMillis = try {
            val parser = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
                isLenient = false
            }
            parser.parse("${datePart}T$timePart")?.time ?: return null
        } catch (_: Exception) {
            return null
        }

        val fracMillis = if (fracPart.isEmpty()) {
            0L
        } else {
            val padded = (fracPart + "000").substring(0, 3)
            padded.toLongOrNull() ?: return null
        }

        val offsetMillis = if (tzPart == "Z") {
            0L
        } else {
            val sign = if (tzPart[0] == '+') 1L else -1L
            val tzHours = tzPart.substring(1, 3).toIntOrNull() ?: return null
            val tzMinutes = tzPart.substring(4, 6).toIntOrNull() ?: return null
            if (tzHours !in 0..23 || tzMinutes !in 0..59) return null
            sign * ((tzHours * 60L + tzMinutes) * 60_000L)
        }

        return baseMillis + fracMillis - offsetMillis
    }
}

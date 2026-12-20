package com.ninemoonsmusic.dbmeter.ui.components

import com.ninemoonsmusic.dbmeter.ui.glass.AppGlassTokens
import java.util.Locale

/**
 * Pure Kotlin state & validation helpers for Smoked Optical Glass II (OPTIC) micro-interactions.
 * Kept framework-free so every edge case can be verified deterministically in JVM unit tests.
 */
object OpticInteractionPolicy {

    /**
     * Returns true when a displayed string represents an actual valid acoustic measurement
     * rather than an idle placeholder (`--`, `---`, `NaN`, empty).
     */
    fun isCopyableDisplayText(raw: String?): Boolean {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return false
        if (trimmed.contains("--")) return false
        if (trimmed.equals("nan", ignoreCase = true) || trimmed.contains("infinity", ignoreCase = true)) {
            return false
        }
        return trimmed.any { it.isDigit() }
    }

    /**
     * Formats an acoustic dB readout for clipboard copy only if at least one real sample exists
     * and the float value is finite and valid.
     */
    fun formatCopyableDbValue(
        valueDb: Float,
        hasValidMeasurement: Boolean,
        prefix: String? = null
    ): String? {
        if (!hasValidMeasurement || !valueDb.isFinite() || valueDb <= 0f) return null
        val formattedNumber = String.format(Locale.US, "%.1f dB", valueDb)
        return if (prefix.isNullOrBlank()) formattedNumber else "${prefix.trim()}: $formattedNumber"
    }

    /**
     * Builds a formatted session metrics summary string for Liquid Copy when analytics or session
     * statistics have at least one valid numeric value.
     */
    fun formatAnalyticsSummaryCopy(
        sessionTitle: String,
        laeqDb: Float,
        minDb: Float,
        avgDb: Float,
        maxDb: Float,
        peakDb: Float,
        sampleCount: Int
    ): String? {
        if (sampleCount <= 0 || !avgDb.isFinite() || avgDb <= 0f) return null
        val title = sessionTitle.trim().ifEmpty { "dB Meter Session" }
        return buildString {
            append(title)
            if (laeqDb.isFinite() && laeqDb > 0f) {
                append(String.format(Locale.US, " | LAeq %.1f dB", laeqDb))
            }
            if (minDb.isFinite() && minDb > 0f && minDb < Float.MAX_VALUE) {
                append(String.format(Locale.US, " | Lmin %.1f dB", minDb))
            }
            append(String.format(Locale.US, " | Avg %.1f dB", avgDb))
            if (maxDb.isFinite() && maxDb > 0f) {
                append(String.format(Locale.US, " | Lmax %.1f dB", maxDb))
            }
            if (peakDb.isFinite() && peakDb > 0f) {
                append(String.format(Locale.US, " | Peak %.1f dB", peakDb))
            }
        }
    }

    /**
     * Computes clamped [0f, 1f] progress for the Hold-to-Delete micro-interaction.
     */
    fun computeHoldProgressFraction(
        elapsedMs: Long,
        targetDurationMs: Long = AppGlassTokens.HoldToDeleteDurationMs
    ): Float {
        if (targetDurationMs <= 0L) return 1f
        if (elapsedMs <= 0L) return 0f
        return (elapsedMs.toFloat() / targetDurationMs.toFloat()).coerceIn(0f, 1f)
    }

    /**
     * Returns true strictly when hold duration reached [targetDurationMs]; early release cancels.
     */
    fun isHoldActionTriggered(
        elapsedMs: Long,
        targetDurationMs: Long = AppGlassTokens.HoldToDeleteDurationMs
    ): Boolean = targetDurationMs > 0L && elapsedMs >= targetDurationMs

    /**
     * Case-insensitive substring matcher across searchable text fields for debounced Live Search.
     */
    fun matchesSearchQuery(query: String, vararg fields: String?): Boolean {
        val normalized = query.trim()
        if (normalized.isEmpty()) return true
        val tokens = normalized.split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return true
        return tokens.all { token ->
            fields.any { field -> field?.contains(token, ignoreCase = true) == true }
        }
    }

    /**
     * Prevents accidental double-saves or empty saves in the Magnetic Save flow.
     */
    fun canSaveSessionSnapshot(
        sampleCount: Long,
        isCurrentlySaving: Boolean,
        lastSavedFingerprint: String?,
        currentFingerprint: String?
    ): Boolean {
        if (sampleCount <= 0L || isCurrentlySaving) return false
        if (lastSavedFingerprint != null && currentFingerprint != null && lastSavedFingerprint == currentFingerprint) {
            return false
        }
        return true
    }

    /**
     * Builds a deterministic fingerprint for the current measurement session statistics so
     * Magnetic Save ignores duplicate clicks on the same unmodified measurement state.
     */
    fun buildSessionFingerprint(
        sampleCount: Long,
        durationSeconds: Int,
        minDb: Float,
        avgDb: Float,
        maxDb: Float
    ): String = String.format(
        Locale.US,
        "%d:%d:%.1f:%.1f:%.1f",
        sampleCount,
        durationSeconds,
        if (minDb.isFinite() && minDb < Float.MAX_VALUE) minDb else 0f,
        if (avgDb.isFinite()) avgDb else 0f,
        if (maxDb.isFinite()) maxDb else 0f
    )

    /**
     * Formats real measured download throughput in B/s, KB/s, or MB/s; returns empty string when idle.
     */
    fun formatDownloadSpeed(bytesPerSecond: Long): String {
        if (bytesPerSecond <= 0L) return ""
        return when {
            bytesPerSecond < 1024L -> "$bytesPerSecond B/s"
            bytesPerSecond < 1024L * 1024L -> "${bytesPerSecond / 1024L} KB/s"
            else -> String.format(Locale.US, "%.1f MB/s", bytesPerSecond / (1024f * 1024f))
        }
    }
}

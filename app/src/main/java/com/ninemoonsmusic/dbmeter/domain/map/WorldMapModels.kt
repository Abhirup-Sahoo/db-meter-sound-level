package com.ninemoonsmusic.dbmeter.domain.map

import kotlinx.coroutines.flow.Flow

enum class MapTimeWindow(
    val apiValue: String,
    val label: String,
    val accessibilityLabel: String,
    val durationMs: Long
) {
    LIVE("live", "Live", "Live, last 15 minutes", 15 * 60_000L),
    ONE_HOUR("1h", "1h", "1 hour", 3_600_000L),
    TWENTY_FOUR_HOURS("24h", "24h", "24 hours", 86_400_000L),
    SEVEN_DAYS("7d", "7d", "7 days", 7 * 86_400_000L);

    companion object {
        fun fromApiValue(value: String?): MapTimeWindow? =
            entries.firstOrNull { it.apiValue == value }
    }
}

data class GeoBounds(
    val minLat: Double,
    val minLon: Double,
    val maxLat: Double,
    val maxLon: Double
) {
    fun contains(lat: Double, lon: Double): Boolean {
        if (!lat.isFinite() || !lon.isFinite()) return false
        if (!minLat.isFinite() || !minLon.isFinite() || !maxLat.isFinite() || !maxLon.isFinite()) {
            return false
        }
        if (minLat > maxLat) return false
        if (lat < minLat || lat > maxLat) return false
        return if (minLon <= maxLon) {
            lon in minLon..maxLon
        } else {
            // Antimeridian-wrapping viewport (e.g., 170.0 .. -170.0)
            lon >= minLon || lon <= maxLon
        }
    }
}

data class CoarseCell(
    val cellId: String,
    val cellLat: Double,
    val cellLon: Double
)

data class NoiseCell(
    val cellId: String,
    val cellLat: Double,
    val cellLon: Double,
    val avgDb: Double,
    val contributorCount: Int,
    val reportCount: Int,
    val timeWindow: MapTimeWindow,
    val updatedAtMs: Long,
    val areaLabel: String?
)

data class RawNoiseReport(
    val reportId: String = "",
    val contributorHash: String,
    val cellLat: Double,
    val cellLon: Double,
    val estimatedDb: Double,
    val weightingMode: String = "A",
    val createdAtMs: Long,
    val areaLabel: String? = null
)

data class NoiseReportSubmission(
    val contributorHash: String,
    val coarseLat: Double,
    val coarseLon: Double,
    val estimatedDb: Double,
    val weightingMode: String,
    val clientMeasuredAtIso: String,
    val appVersion: String,
    val qualityMetaJson: String
)

data class CityEntry(
    val name: String,
    val country: String,
    val lat: Double,
    val lon: Double,
    val population: Int
)

data class ContributionPreferencesState(
    val contributionEnabled: Boolean = false,
    val consentPrompted: Boolean = false,
    val contributorSalt: String = ""
)

interface ContributionPreferencesStore {
    val stateFlow: Flow<ContributionPreferencesState>
    suspend fun setContributionEnabled(enabled: Boolean)
    suspend fun markConsentPrompted()
    suspend fun ensureContributorSalt(): String
}

sealed class WorldNoiseResult {
    data class Success(
        val cells: List<NoiseCell>,
        val fetchedAtMs: Long,
        val fromCache: Boolean
    ) : WorldNoiseResult()

    data object Unconfigured : WorldNoiseResult()

    data class Error(
        val message: String,
        val cachedCells: List<NoiseCell> = emptyList()
    ) : WorldNoiseResult()
}

sealed class ReportSubmitResult {
    data object Accepted : ReportSubmitResult()
    data object RateLimited : ReportSubmitResult()
    data object Unconfigured : ReportSubmitResult()
    data class Rejected(val reason: String) : ReportSubmitResult()
    data class NetworkError(val message: String) : ReportSubmitResult()
}

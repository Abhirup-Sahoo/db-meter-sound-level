package com.ninemoonsmusic.dbmeter.domain.map

import kotlin.math.log10
import kotlin.math.pow

/**
 * Dataset type exported inside each Noise-Planet / NoiseCapture country ZIP archive.
 */
enum class NoiseDatasetKind(val suffix: String, val label: String) {
    AREA_HEXAGON(".areas.geojson", "Area hexagons (15 m)"),
    TRACK_SESSION(".tracks.geojson", "Measured tracks"),
    POINT_SAMPLE(".points.geojson", "Point samples");

    companion object {
        fun fromEntryName(name: String): NoiseDatasetKind? {
            val lower = name.lowercase()
            return entries.firstOrNull { lower.endsWith(it.suffix) }
        }
    }
}

/**
 * Explicit distinction between measured community data and modelled/estimated layers.
 */
enum class NoiseDataOrigin(val badgeLabel: String, val detailLabel: String) {
    MEASURED_COMMUNITY(
        badgeLabel = "Measured (Community)",
        detailLabel = "Historical smartphone measurement (uncertified, NoiseCapture)"
    ),
    MODELLED_ESTIMATE(
        badgeLabel = "Modelled Estimate",
        detailLabel = "Derived or modelled estimate (not directly measured)"
    )
}

/**
 * Historical filter for third-party Noise-Planet archives (never labelled "Live").
 */
enum class NoiseHistoryFilter(val label: String, val minYearInclusive: Int?) {
    ALL("All dates", null),
    SINCE_2024("2024+", 2024),
    SINCE_2023("2023+", 2023),
    SINCE_2021("2021+", 2021)
}

/**
 * A single parsed feature from a Noise-Planet GeoJSON file (`areas`, `tracks`, or `points`).
 */
data class NoisePlanetFeature(
    val id: String,
    val kind: NoiseDatasetKind,
    val country: String,
    val regionName: String,
    val centerLat: Double,
    val centerLon: Double,
    /** Closed polygon vertices as `(lon, lat)` pairs for `.areas.geojson` hexagons. */
    val polygonRing: List<Pair<Double, Double>> = emptyList(),
    val laeqDb: Double,
    val la50Db: Double? = null,
    val measureCount: Int = 1,
    val firstMeasureEpochMs: Long? = null,
    val lastMeasureEpochMs: Long? = null,
    val firstMeasureIso: String? = null,
    val lastMeasureIso: String? = null,
    val origin: NoiseDataOrigin = NoiseDataOrigin.MEASURED_COMMUNITY,
    val sourceName: String = NOISE_PLANET_SOURCE_NAME,
    val licenseName: String = NOISE_PLANET_LICENSE
) {
    val latestYear: Int?
        get() = extractYear(lastMeasureIso) ?: extractYear(firstMeasureIso)

    companion object {
        const val NOISE_PLANET_SOURCE_NAME = "Noise-Planet / NoiseCapture"
        const val NOISE_PLANET_LICENSE = "ODbL 1.0 / DbCL 1.0"
        const val NOISE_PLANET_DATA_PAGE = "https://noise-planet.org/noisecapture_data.html"
        const val NOISE_PLANET_DUMP_BASE = "https://data.noise-planet.org/dump/"

        private fun extractYear(iso: String?): Int? {
            if (iso.isNullOrBlank() || iso.length < 4) return null
            return iso.substring(0, 4).toIntOrNull()?.takeIf { it in 2000..2100 }
        }
    }
}

/**
 * Metadata for a single file inside a remote Noise-Planet country ZIP archive,
 * read solely from the ZIP Central Directory via HTTP Range requests.
 */
data class NoisePlanetZipEntry(
    val fileName: String,
    val country: String,
    val stateName: String,
    val districtName: String,
    val kind: NoiseDatasetKind,
    val compressionMethod: Int,
    val compressedSize: Long,
    val uncompressedSize: Long,
    val localHeaderOffset: Long,
    val entryDate: String
) {
    val regionDisplayName: String
        get() = when {
            districtName.isNotBlank() && stateName.isNotBlank() -> "$districtName, $stateName"
            districtName.isNotBlank() -> districtName
            stateName.isNotBlank() -> stateName
            else -> country
        }
}

/**
 * Cached index of a country ZIP archive without downloading the full multi-megabyte file.
 */
data class NoisePlanetCountryIndex(
    val country: String,
    val zipUrl: String,
    val totalBytes: Long,
    val lastModifiedHeader: String,
    val etag: String,
    val indexedAtMs: Long,
    val entries: List<NoisePlanetZipEntry>
) {
    val areaEntries: List<NoisePlanetZipEntry>
        get() = entries.filter { it.kind == NoiseDatasetKind.AREA_HEXAGON }

    val trackEntries: List<NoisePlanetZipEntry>
        get() = entries.filter { it.kind == NoiseDatasetKind.TRACK_SESSION }

    val datasetDateLabel: String
        get() = lastModifiedHeader.takeIf { it.isNotBlank() }
            ?: entries.firstOrNull { it.entryDate.isNotBlank() }?.entryDate
            ?: "Unknown date"
}

/**
 * Aggregated report for the selected area, hexagon, track, or region.
 */
data class NoisePlanetReport(
    val title: String,
    val country: String,
    val regionName: String,
    val avgLaeqDb: Double?,
    val la50Db: Double?,
    val la50IsExact: Boolean,
    val featureCount: Int,
    val totalMeasureSeconds: Int,
    val earliestIso: String?,
    val latestIso: String?,
    val datasetUpdateDate: String,
    val sourceName: String = NoisePlanetFeature.NOISE_PLANET_SOURCE_NAME,
    val licenseName: String = NoisePlanetFeature.NOISE_PLANET_LICENSE,
    val origin: NoiseDataOrigin = NoiseDataOrigin.MEASURED_COMMUNITY,
    val confidenceLabel: String,
    val confidenceDetail: String,
    val isFromCache: Boolean = false
)

/**
 * Pure aggregator building honest energy-averaged summaries from Noise-Planet features.
 * Never fabricates missing readings or labels historical data as live.
 */
object NoisePlanetAggregator {

    fun energyAverageLaeq(features: List<NoisePlanetFeature>): Double? {
        val valid = features.filter { it.laeqDb.isFinite() && it.laeqDb in 0.0..130.0 }
        if (valid.isEmpty()) return null
        val totalWeight = valid.sumOf { it.measureCount.coerceAtLeast(1).toLong() }.toDouble()
        if (totalWeight <= 0.0) return null
        val weightedEnergy = valid.sumOf { feat ->
            val w = feat.measureCount.coerceAtLeast(1).toDouble()
            w * 10.0.pow(feat.laeqDb / 10.0)
        } / totalWeight
        return (10.0 * log10(weightedEnergy.coerceAtLeast(1e-12))).coerceIn(0.0, 130.0)
    }

    fun summarizeLa50(features: List<NoisePlanetFeature>): Pair<Double?, Boolean> {
        val withLa50 = features.filter { it.la50Db != null && it.la50Db.isFinite() && it.la50Db in 0.0..130.0 }
        if (withLa50.isEmpty()) return null to false
        if (withLa50.size == 1) return withLa50.first().la50Db to true
        val totalWeight = withLa50.sumOf { it.measureCount.coerceAtLeast(1).toLong() }.toDouble()
        val weighted = withLa50.sumOf { feat ->
            feat.measureCount.coerceAtLeast(1).toDouble() * feat.la50Db!!
        } / totalWeight
        return weighted to false
    }

    fun buildReport(
        title: String,
        country: String,
        regionName: String,
        features: List<NoisePlanetFeature>,
        datasetUpdateDate: String,
        isFromCache: Boolean
    ): NoisePlanetReport {
        val avgLaeq = energyAverageLaeq(features)
        val (la50, exactLa50) = summarizeLa50(features)
        val totalSeconds = features.sumOf { it.measureCount.coerceAtLeast(0) }
        val allEpochsFirst = features.mapNotNull { it.firstMeasureEpochMs }.minOrNull()
        val allEpochsLast = features.mapNotNull { it.lastMeasureEpochMs }.maxOrNull()
        val earliestIso = features
            .filter { it.firstMeasureEpochMs != null && it.firstMeasureEpochMs == allEpochsFirst }
            .firstOrNull { !it.firstMeasureIso.isNullOrBlank() }?.firstMeasureIso
            ?: features.mapNotNull { it.firstMeasureIso }.minOrNull()
        val latestIso = features
            .filter { it.lastMeasureEpochMs != null && it.lastMeasureEpochMs == allEpochsLast }
            .firstOrNull { !it.lastMeasureIso.isNullOrBlank() }?.lastMeasureIso
            ?: features.mapNotNull { it.lastMeasureIso }.maxOrNull()

        val (confidence, detail) = when {
            features.isEmpty() -> "No data" to "No third-party noise measurements available for this area."
            totalSeconds >= 300 -> "Higher sample" to "$totalSeconds s of uncertified community measurements (historical)."
            totalSeconds >= 30 -> "Moderate sample" to "$totalSeconds s of uncertified community measurements (historical)."
            else -> "Low sample" to "Only $totalSeconds s of uncertified community measurements; interpret cautiously."
        }

        return NoisePlanetReport(
            title = title,
            country = country,
            regionName = regionName,
            avgLaeqDb = avgLaeq,
            la50Db = la50,
            la50IsExact = exactLa50,
            featureCount = features.size,
            totalMeasureSeconds = totalSeconds,
            earliestIso = earliestIso,
            latestIso = latestIso,
            datasetUpdateDate = datasetUpdateDate,
            confidenceLabel = confidence,
            confidenceDetail = detail,
            isFromCache = isFromCache
        )
    }

    /**
     * Parses a Noise-Planet entry name like `India_West Bengal_Kolkata.areas.geojson`
     * into `(country, stateName, districtName, kind)`.
     */
    fun parseEntryMetadata(fileName: String): ParsedEntryName? {
        if (fileName.contains("..") || fileName.contains('\\') || fileName.startsWith("/")) return null
        val kind = NoiseDatasetKind.fromEntryName(fileName) ?: return null
        val baseName = fileName.substringAfterLast('/').removeSuffix(kind.suffix)
        val parts = baseName.split('_')
        val country = parts.getOrNull(0)?.trim().orEmpty()
        if (country.isEmpty()) return null
        val state = parts.getOrNull(1)?.trim().orEmpty()
        val district = if (parts.size > 2) parts.drop(2).joinToString(" ").trim() else ""
        return ParsedEntryName(country = country, stateName = state, districtName = district, kind = kind)
    }

    data class ParsedEntryName(
        val country: String,
        val stateName: String,
        val districtName: String,
        val kind: NoiseDatasetKind
    )
}

sealed class NoisePlanetLoadResult<out T> {
    data class Success<T>(
        val data: T,
        val datasetDate: String,
        val fromCache: Boolean,
        val isOfflineFallback: Boolean = false
    ) : NoisePlanetLoadResult<T>()

    data class Empty(val message: String, val datasetDate: String? = null) : NoisePlanetLoadResult<Nothing>()
    data class Offline(val message: String) : NoisePlanetLoadResult<Nothing>()
    data class Error(val message: String) : NoisePlanetLoadResult<Nothing>()
}

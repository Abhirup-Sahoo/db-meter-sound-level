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
 * Rendering mode for genuine third-party noise geometries.
 * Never invents values over empty regions.
 */
enum class NoiseVisualizationMode(val label: String) {
    HEATMAP("Heatmap"),
    POLYGONS("Hexagons"),
    POINTS("Points")
}

/**
 * Continent-level navigation presets for global browsing.
 */
enum class NoiseContinent(
    val label: String,
    val centerLat: Double,
    val centerLon: Double,
    val defaultZoom: Double
) {
    WORLD("World", 12.0, 10.0, 0.45),
    NORTH_AMERICA("N. America", 40.0, -98.0, 2.7),
    SOUTH_AMERICA("S. America", -18.0, -60.0, 2.7),
    EUROPE("Europe", 50.0, 10.0, 3.6),
    ASIA("Asia", 24.0, 88.0, 3.1),
    AFRICA("Africa", 4.0, 20.0, 2.7),
    OCEANIA("Oceania", -28.0, 140.0, 3.1),
    ANTARCTICA("Antarctica", -74.5, 22.0, 2.4)
}

/**
 * Verified compact real-world starter district for each of the 7 continents on
 * `https://data.noise-planet.org/dump/`. Loaded via HTTP Range requests (~245 KB total)
 * so World Overview immediately renders genuine measurements worldwide with zero fabrication.
 */
data class WorldOverviewSeed(
    val continent: NoiseContinent,
    val country: String,
    val preferredEntryName: String,
    val shortLabel: String,
    val focusLat: Double,
    val focusLon: Double,
    val focusZoom: Double
)

/**
 * Verified live country archives available on `https://data.noise-planet.org/dump/`.
 */
data class NoiseCountryInfo(
    val name: String,
    val continent: NoiseContinent,
    val centerLat: Double,
    val centerLon: Double,
    val defaultZoom: Double
)

object NoiseCountryCatalog {
    val ALL: List<NoiseCountryInfo> = listOf(
        // Asia (verified HTTP 200 on 2026-12-31)
        NoiseCountryInfo("India", NoiseContinent.ASIA, 22.5, 79.0, 4.4),
        NoiseCountryInfo("Japan", NoiseContinent.ASIA, 36.2, 138.2, 5.2),
        NoiseCountryInfo("South Korea", NoiseContinent.ASIA, 36.2, 127.9, 6.2),
        NoiseCountryInfo("Singapore", NoiseContinent.ASIA, 1.35, 103.82, 10.5),
        NoiseCountryInfo("United Arab Emirates", NoiseContinent.ASIA, 24.4, 54.6, 6.5),
        NoiseCountryInfo("Indonesia", NoiseContinent.ASIA, -2.5, 118.0, 4.2),
        NoiseCountryInfo("Thailand", NoiseContinent.ASIA, 15.8, 100.9, 5.2),
        NoiseCountryInfo("Vietnam", NoiseContinent.ASIA, 16.0, 106.0, 5.2),
        NoiseCountryInfo("Malaysia", NoiseContinent.ASIA, 4.2, 102.0, 5.4),
        NoiseCountryInfo("Taiwan", NoiseContinent.ASIA, 23.7, 121.0, 6.8),
        NoiseCountryInfo("Philippines", NoiseContinent.ASIA, 12.8, 121.8, 5.2),
        NoiseCountryInfo("China", NoiseContinent.ASIA, 35.8, 104.2, 3.6),
        NoiseCountryInfo("Bangladesh", NoiseContinent.ASIA, 23.7, 90.4, 6.3),
        // Europe (verified HTTP 200 on 2026-12-31)
        NoiseCountryInfo("France", NoiseContinent.EUROPE, 46.6, 2.2, 5.2),
        NoiseCountryInfo("Germany", NoiseContinent.EUROPE, 51.1, 10.4, 5.4),
        NoiseCountryInfo("United Kingdom", NoiseContinent.EUROPE, 54.0, -2.5, 5.3),
        NoiseCountryInfo("Spain", NoiseContinent.EUROPE, 40.4, -3.7, 5.3),
        NoiseCountryInfo("Italy", NoiseContinent.EUROPE, 42.5, 12.5, 5.3),
        NoiseCountryInfo("Netherlands", NoiseContinent.EUROPE, 52.2, 5.3, 6.6),
        NoiseCountryInfo("Belgium", NoiseContinent.EUROPE, 50.6, 4.5, 7.0),
        NoiseCountryInfo("Switzerland", NoiseContinent.EUROPE, 46.8, 8.2, 6.8),
        NoiseCountryInfo("Austria", NoiseContinent.EUROPE, 47.5, 14.5, 6.2),
        NoiseCountryInfo("Sweden", NoiseContinent.EUROPE, 62.0, 15.0, 4.5),
        NoiseCountryInfo("Poland", NoiseContinent.EUROPE, 52.0, 19.1, 5.6),
        NoiseCountryInfo("Portugal", NoiseContinent.EUROPE, 39.6, -8.0, 6.0),
        // North America (verified HTTP 200 on 2026-12-31)
        NoiseCountryInfo("United States", NoiseContinent.NORTH_AMERICA, 39.5, -98.3, 3.6),
        NoiseCountryInfo("Canada", NoiseContinent.NORTH_AMERICA, 56.1, -106.3, 3.1),
        NoiseCountryInfo("Mexico", NoiseContinent.NORTH_AMERICA, 23.6, -102.5, 4.4),
        // South America (verified HTTP 200 on 2026-12-31)
        NoiseCountryInfo("Brazil", NoiseContinent.SOUTH_AMERICA, -14.2, -51.9, 3.6),
        NoiseCountryInfo("Argentina", NoiseContinent.SOUTH_AMERICA, -38.4, -63.6, 3.8),
        NoiseCountryInfo("Colombia", NoiseContinent.SOUTH_AMERICA, 4.6, -74.1, 5.0),
        NoiseCountryInfo("Chile", NoiseContinent.SOUTH_AMERICA, -35.6, -71.5, 4.0),
        // Africa (verified HTTP 200 on 2026-12-31)
        NoiseCountryInfo("South Africa", NoiseContinent.AFRICA, -30.5, 22.9, 4.8),
        NoiseCountryInfo("Egypt", NoiseContinent.AFRICA, 26.8, 30.8, 5.0),
        NoiseCountryInfo("Nigeria", NoiseContinent.AFRICA, 9.1, 8.7, 5.2),
        NoiseCountryInfo("Kenya", NoiseContinent.AFRICA, -0.2, 37.9, 5.4),
        // Oceania (verified HTTP 200 on 2026-12-31)
        NoiseCountryInfo("Australia", NoiseContinent.OCEANIA, -25.3, 133.8, 3.7),
        NoiseCountryInfo("New Zealand", NoiseContinent.OCEANIA, -41.3, 172.8, 5.0),
        // Antarctica (verified HTTP 200 on 2027-01-01 — 2 real NoiseCapture features)
        NoiseCountryInfo("Antarctica", NoiseContinent.ANTARCTICA, -74.5, 22.0, 2.8)
    )

    /**
     * Live-verified starter seeds covering ALL 7 continents (~245 KB total compressed via HTTP Range).
     */
    val WORLD_OVERVIEW_SEEDS: List<WorldOverviewSeed> = listOf(
        WorldOverviewSeed(NoiseContinent.NORTH_AMERICA, "United States", "United States_Florida_Bay.areas.geojson", "USA", 30.35, -85.89, 10.5),
        WorldOverviewSeed(NoiseContinent.SOUTH_AMERICA, "Brazil", "Brazil_Maranhão_São Luis.areas.geojson", "Brazil", -2.51, -44.31, 11.0),
        WorldOverviewSeed(NoiseContinent.EUROPE, "France", "France_Basse-Normandie_Orne.areas.geojson", "France", 48.79, -0.57, 10.0),
        WorldOverviewSeed(NoiseContinent.ASIA, "India", "India_Tamil Nadu_Vellore.areas.geojson", "India", 12.89, 78.90, 10.5),
        WorldOverviewSeed(NoiseContinent.AFRICA, "South Africa", "South Africa_Western Cape_City of Cape Town.areas.geojson", "S. Africa", -33.92, 18.38, 10.5),
        WorldOverviewSeed(NoiseContinent.OCEANIA, "Australia", "Australia_Victoria_Stonnington - Malvern.areas.geojson", "Australia", -37.84, 145.03, 12.0),
        WorldOverviewSeed(NoiseContinent.ANTARCTICA, "Antarctica", "Antarctica_ _ .areas.geojson", "Antarctica", -74.48, 26.13, 6.0)
    )

    fun findByName(name: String): NoiseCountryInfo? =
        ALL.firstOrNull { it.name.equals(name.trim(), ignoreCase = true) }

    fun countriesIn(continent: NoiseContinent): List<NoiseCountryInfo> =
        if (continent == NoiseContinent.WORLD) ALL else ALL.filter { it.continent == continent }
}

/**
 * Environmental noise color scale used consistently across Heatmap, Hexagons, Points, Legend,
 * and Report accents: Blue -> Cyan/Green -> Yellow -> Orange -> Red -> Purple.
 */
object NoiseScalePalette {
    data class Band(val label: String, val hex: String, val argb: Long, val minDb: Double, val maxDb: Double)

    val BANDS: List<Band> = listOf(
        Band("<45",   "#2563EB", 0xFF2563EBL, 0.0, 45.0),    // Blue (lower noise)
        Band("45–55", "#14B8A6", 0xFF14B8A6L, 45.0, 55.0),   // Cyan/Green (moderate)
        Band("55–65", "#22C55E", 0xFF22C55EL, 55.0, 65.0),   // Green (moderate-high)
        Band("65–75", "#EAB308", 0xFFEAB308L, 65.0, 75.0),   // Yellow (elevated)
        Band("75–85", "#F97316", 0xFFF97316L, 75.0, 85.0),   // Orange (high)
        Band("85+",   "#9333EA", 0xFF9333EAL, 85.0, 140.0)   // Purple/Red-violet (very high)
    )

    fun hexForDb(db: Double): String = BANDS.firstOrNull { db < it.maxDb }?.hex ?: BANDS.last().hex
    fun argbForDb(db: Double): Long = BANDS.firstOrNull { db < it.maxDb }?.argb ?: BANDS.last().argb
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
    val ldenDb: Double? = null,
    val lnightDb: Double? = null,
    val coverageLabel: String = "Third-party GeoJSON archive",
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

        val coverage = features.firstOrNull()?.kind?.label ?: "No coverage in area"
        return NoisePlanetReport(
            title = title,
            country = country,
            regionName = regionName,
            avgLaeqDb = avgLaeq,
            la50Db = la50,
            la50IsExact = exactLa50,
            ldenDb = null,
            lnightDb = null,
            coverageLabel = coverage,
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

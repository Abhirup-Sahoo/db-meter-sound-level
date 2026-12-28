package com.ninemoonsmusic.dbmeter.data.map

import com.ninemoonsmusic.dbmeter.domain.map.NoiseAggregationEngine
import com.ninemoonsmusic.dbmeter.domain.map.NoiseCell
import kotlin.math.floor

/**
 * Display item rendered on the MapLibre layer — either an individual public coarse [NoiseCell]
 * or a zoom-merged cluster combining multiple cells using logarithmic sound-energy averaging.
 */
data class MapNoiseMarker(
    val id: String,
    val lat: Double,
    val lon: Double,
    val avgDb: Double,
    val contributorCount: Int,
    val reportCount: Int,
    val cellCount: Int,
    val areaLabel: String?,
    val updatedAtMs: Long,
    val isCluster: Boolean,
    val sourceCell: NoiseCell?
)

/**
 * Pure JVM spatial clusterer for low-zoom World Noise Map views.
 * Uses logarithmic sound-energy averaging weighted by report count (never arithmetic mean of dB).
 */
object MapClusterer {

    fun gridSizeDegreesForZoom(zoom: Double): Double = when {
        zoom >= 10.5 -> 0.0   // Individual coarse cells
        zoom >= 8.0 -> 0.35
        zoom >= 6.0 -> 1.0
        zoom >= 4.0 -> 3.0
        zoom >= 2.2 -> 8.0
        else -> 16.0
    }

    fun cluster(cells: List<NoiseCell>, zoom: Double): List<MapNoiseMarker> {
        val valid = cells.filter {
            it.contributorCount >= NoiseAggregationEngine.MIN_CONTRIBUTORS &&
                it.cellLat.isFinite() &&
                it.cellLon.isFinite() &&
                it.avgDb.isFinite()
        }
        if (valid.isEmpty()) return emptyList()

        val step = gridSizeDegreesForZoom(zoom)
        if (step <= 0.0) {
            return valid.map { cell ->
                MapNoiseMarker(
                    id = cell.cellId,
                    lat = cell.cellLat,
                    lon = cell.cellLon,
                    avgDb = cell.avgDb,
                    contributorCount = cell.contributorCount,
                    reportCount = cell.reportCount,
                    cellCount = 1,
                    areaLabel = cell.areaLabel,
                    updatedAtMs = cell.updatedAtMs,
                    isCluster = false,
                    sourceCell = cell
                )
            }
        }

        val grouped = LinkedHashMap<Pair<Int, Int>, MutableList<NoiseCell>>()
        for (cell in valid) {
            val gx = floor((cell.cellLat + 90.0) / step).toInt()
            val gy = floor((cell.cellLon + 180.0) / step).toInt()
            grouped.getOrPut(gx to gy) { mutableListOf() }.add(cell)
        }

        return grouped.entries.map { (bucket, items) ->
            if (items.size == 1) {
                val cell = items.first()
                MapNoiseMarker(
                    id = cell.cellId,
                    lat = cell.cellLat,
                    lon = cell.cellLon,
                    avgDb = cell.avgDb,
                    contributorCount = cell.contributorCount,
                    reportCount = cell.reportCount,
                    cellCount = 1,
                    areaLabel = cell.areaLabel,
                    updatedAtMs = cell.updatedAtMs,
                    isCluster = false,
                    sourceCell = cell
                )
            } else {
                val totalReports = items.sumOf { it.reportCount.coerceAtLeast(1) }
                val totalContributors = items.sumOf { it.contributorCount }
                val lat = items.sumOf { it.cellLat * it.reportCount.coerceAtLeast(1) } / totalReports
                val lon = items.sumOf { it.cellLon * it.reportCount.coerceAtLeast(1) } / totalReports
                // Weighted energy average across cells (approximating combined sound energy)
                val weightedEnergy = items.sumOf { cell ->
                    cell.reportCount.coerceAtLeast(1) * Math.pow(10.0, cell.avgDb / 10.0)
                } / totalReports
                val avgDb = (10.0 * kotlin.math.log10(weightedEnergy.coerceAtLeast(1e-12)))
                    .coerceIn(NoiseAggregationEngine.MIN_DB, NoiseAggregationEngine.MAX_DB)
                val topLabel = items
                    .maxByOrNull { it.contributorCount }
                    ?.areaLabel
                val latestMs = items.maxOf { it.updatedAtMs }
                MapNoiseMarker(
                    id = "cluster_${bucket.first}_${bucket.second}",
                    lat = lat,
                    lon = lon,
                    avgDb = avgDb,
                    contributorCount = totalContributors,
                    reportCount = totalReports,
                    cellCount = items.size,
                    areaLabel = topLabel,
                    updatedAtMs = latestMs,
                    isCluster = true,
                    sourceCell = null
                )
            }
        }
    }
}

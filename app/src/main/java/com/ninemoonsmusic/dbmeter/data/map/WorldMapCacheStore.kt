package com.ninemoonsmusic.dbmeter.data.map

import com.ninemoonsmusic.dbmeter.domain.map.MapTimeWindow
import com.ninemoonsmusic.dbmeter.domain.map.NoiseCell
import com.ninemoonsmusic.dbmeter.domain.map.NoiseAggregationEngine
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class CachedNoiseCellsSnapshot(
    val timeWindow: MapTimeWindow,
    val cells: List<NoiseCell>,
    val fetchedAtMs: Long,
    val isExpired: Boolean
)

/**
 * Atomic disk-backed cache for aggregated [NoiseCell] responses keyed by [MapTimeWindow].
 * Only stores coarse public cell aggregates (>= 3 distinct contributors), never raw reports or GPS.
 */
class WorldMapCacheStore(
    private val cacheFile: File
) {
    @Synchronized
    fun read(timeWindow: MapTimeWindow, nowMs: Long = System.currentTimeMillis()): CachedNoiseCellsSnapshot? {
        if (!cacheFile.exists() || cacheFile.length() == 0L) return null
        return try {
            val root = JSONObject(cacheFile.readText(Charsets.UTF_8))
            val bucket = root.optJSONObject(timeWindow.apiValue) ?: return null
            val fetchedAtMs = bucket.optLong("fetchedAtMs", 0L)
            val arr = bucket.optJSONArray("cells") ?: JSONArray()
            val list = ArrayList<NoiseCell>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val contributorCount = obj.optInt("contributorCount", 0)
                if (contributorCount < NoiseAggregationEngine.MIN_CONTRIBUTORS) continue
                val lat = obj.optDouble("cellLat", Double.NaN)
                val lon = obj.optDouble("cellLon", Double.NaN)
                val avgDb = obj.optDouble("avgDb", Double.NaN)
                if (!lat.isFinite() || !lon.isFinite() || !avgDb.isFinite()) continue
                list.add(
                    NoiseCell(
                        cellId = obj.optString("cellId", ""),
                        cellLat = lat,
                        cellLon = lon,
                        avgDb = avgDb,
                        contributorCount = contributorCount,
                        reportCount = obj.optInt("reportCount", contributorCount),
                        timeWindow = timeWindow,
                        updatedAtMs = obj.optLong("updatedAtMs", fetchedAtMs),
                        areaLabel = obj.optString("areaLabel", "").takeIf { it.isNotBlank() }
                    )
                )
            }
            val ttlMs = ttlForWindow(timeWindow)
            val expired = fetchedAtMs <= 0L || (nowMs - fetchedAtMs) >= ttlMs
            CachedNoiseCellsSnapshot(
                timeWindow = timeWindow,
                cells = list,
                fetchedAtMs = fetchedAtMs,
                isExpired = expired
            )
        } catch (_: Exception) {
            null
        }
    }

    @Synchronized
    fun write(timeWindow: MapTimeWindow, cells: List<NoiseCell>, fetchedAtMs: Long = System.currentTimeMillis()) {
        runCatching {
            cacheFile.parentFile?.mkdirs()
            val root = if (cacheFile.exists() && cacheFile.length() > 0L) {
                runCatching { JSONObject(cacheFile.readText(Charsets.UTF_8)) }.getOrDefault(JSONObject())
            } else {
                JSONObject()
            }

            val arr = JSONArray()
            cells
                .filter { it.contributorCount >= NoiseAggregationEngine.MIN_CONTRIBUTORS }
                .take(MAX_CACHED_CELLS)
                .forEach { cell ->
                    arr.put(
                        JSONObject().apply {
                            put("cellId", cell.cellId)
                            put("cellLat", cell.cellLat)
                            put("cellLon", cell.cellLon)
                            put("avgDb", cell.avgDb)
                            put("contributorCount", cell.contributorCount)
                            put("reportCount", cell.reportCount)
                            put("updatedAtMs", cell.updatedAtMs)
                            put("areaLabel", cell.areaLabel.orEmpty())
                        }
                    )
                }

            root.put(
                timeWindow.apiValue,
                JSONObject().apply {
                    put("fetchedAtMs", fetchedAtMs)
                    put("cells", arr)
                }
            )

            val tmpFile = File(cacheFile.parentFile, "${cacheFile.name}.tmp")
            tmpFile.writeText(root.toString(), Charsets.UTF_8)
            if (cacheFile.exists()) cacheFile.delete()
            tmpFile.renameTo(cacheFile)
        }
    }

    companion object {
        const val MAX_CACHED_CELLS = 400

        fun ttlForWindow(window: MapTimeWindow): Long = when (window) {
            MapTimeWindow.LIVE -> 2 * 60_000L
            MapTimeWindow.ONE_HOUR -> 5 * 60_000L
            MapTimeWindow.TWENTY_FOUR_HOURS -> 15 * 60_000L
            MapTimeWindow.SEVEN_DAYS -> 30 * 60_000L
        }
    }
}

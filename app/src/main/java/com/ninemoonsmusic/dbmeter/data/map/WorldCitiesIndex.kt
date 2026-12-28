package com.ninemoonsmusic.dbmeter.data.map

import android.content.Context
import com.ninemoonsmusic.dbmeter.domain.map.CityEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.Locale

/**
 * Bundled offline world cities index backed by `assets/world_cities.tsv`.
 * Provides instant city/area search with zero external geocoding API keys or network calls.
 */
object WorldCitiesIndex {

    const val ASSET_PATH = "world_cities.tsv"

    fun parseTsv(tsvText: String): List<CityEntry> {
        if (tsvText.isBlank()) return emptyList()
        val results = ArrayList<CityEntry>()
        tsvText.lineSequence().forEach { rawLine ->
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("#")) return@forEach
            val parts = line.split('\t')
            if (parts.size < 4) return@forEach
            val name = parts[0].trim()
            val country = parts[1].trim()
            val lat = parts[2].trim().toDoubleOrNull() ?: return@forEach
            val lon = parts[3].trim().toDoubleOrNull() ?: return@forEach
            if (!lat.isFinite() || !lon.isFinite() || lat !in -85.0..85.0 || lon !in -180.0..180.0) {
                return@forEach
            }
            if (name.isEmpty()) return@forEach
            val pop = parts.getOrNull(4)?.trim()?.toIntOrNull()?.coerceAtLeast(0) ?: 0
            results.add(CityEntry(name = name, country = country, lat = lat, lon = lon, population = pop))
        }
        return results
    }

    suspend fun loadFromAssets(context: Context): List<CityEntry> = withContext(Dispatchers.IO) {
        runCatching {
            context.assets.open(ASSET_PATH).use { stream ->
                BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { reader ->
                    parseTsv(reader.readText())
                }
            }
        }.getOrDefault(emptyList())
    }

    fun search(
        cities: List<CityEntry>,
        query: String,
        maxResults: Int = 8
    ): List<CityEntry> {
        val needle = query.trim().lowercase(Locale.ROOT)
        if (needle.isEmpty() || cities.isEmpty() || maxResults <= 0) return emptyList()

        return cities.asSequence()
            .mapNotNull { city ->
                val cityLower = city.name.lowercase(Locale.ROOT)
                val countryLower = city.country.lowercase(Locale.ROOT)
                val rank = when {
                    cityLower == needle -> 0
                    cityLower.startsWith(needle) -> 1
                    cityLower.contains(needle) -> 2
                    countryLower.startsWith(needle) -> 3
                    countryLower.contains(needle) -> 4
                    else -> return@mapNotNull null
                }
                rank to city
            }
            .sortedWith(
                compareBy<Pair<Int, CityEntry>> { it.first }
                    .thenByDescending { it.second.population }
                    .thenBy { it.second.name }
            )
            .map { it.second }
            .take(maxResults)
            .toList()
    }
}

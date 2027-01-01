package com.ninemoonsmusic.dbmeter.data.map

import android.content.Context
import com.ninemoonsmusic.dbmeter.BuildConfig
import com.ninemoonsmusic.dbmeter.domain.map.GeoBounds
import com.ninemoonsmusic.dbmeter.domain.map.NoiseCountryCatalog
import com.ninemoonsmusic.dbmeter.domain.map.NoiseDatasetKind
import com.ninemoonsmusic.dbmeter.domain.map.NoisePlanetCountryIndex
import com.ninemoonsmusic.dbmeter.domain.map.NoisePlanetFeature
import com.ninemoonsmusic.dbmeter.domain.map.NoisePlanetLoadResult
import com.ninemoonsmusic.dbmeter.domain.map.NoisePlanetZipEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.TimeUnit

interface ThirdPartyNoiseRepository {
    suspend fun loadCountryIndex(
        country: String = DEFAULT_COUNTRY,
        forceRefresh: Boolean = false
    ): NoisePlanetLoadResult<NoisePlanetCountryIndex>

    suspend fun loadRegionFeatures(
        index: NoisePlanetCountryIndex,
        entry: NoisePlanetZipEntry,
        bounds: GeoBounds? = null,
        forceRefresh: Boolean = false
    ): NoisePlanetLoadResult<List<NoisePlanetFeature>>

    suspend fun loadAvailableCountries(
        forceRefresh: Boolean = false
    ): List<String> = NoiseCountryCatalog.ALL.map { it.name }

    fun readCachedCountryIndex(country: String = DEFAULT_COUNTRY): NoisePlanetCountryIndex?

    companion object {
        const val DEFAULT_COUNTRY = "India"
        const val WORLD_KEY = "World"
    }
}

/**
 * Fetches free, ODbL-licensed third-party NoiseCapture measurements from the official
 * Noise-Planet dump repository (`https://data.noise-planet.org/dump/`) using HTTP Range requests.
 *
 * Key properties:
 * - Never uploads user audio, readings, or coordinates.
 * - Never downloads an entire 60+ MB country archive just to inspect a single district/city.
 * - Checks `ETag` and `Last-Modified` via `HEAD` before re-reading the ZIP Central Directory.
 * - Caches country index and individual district GeoJSON files on disk for offline use.
 * - Protects against zip bombs, path traversal, corrupt ZIP headers, and oversized responses.
 */
class NoisePlanetRepository(
    private val cacheDir: File,
    private val httpClient: OkHttpClient = defaultHttpClient(),
    private val baseDumpUrl: String = DUMP_BASE_URL,
    private val userAgent: String = "dBMeter-Android/${BuildConfig.VERSION_NAME} (+https://github.com/Abhirup-Sahoo/db-meter-sound-level)"
) : ThirdPartyNoiseRepository {

    constructor(context: Context) : this(
        cacheDir = File(context.filesDir, "noise_planet")
    )

    private val indexMutex = Mutex()
    private val regionMutex = Mutex()

    override suspend fun loadAvailableCountries(
        forceRefresh: Boolean
    ): List<String> = withContext(Dispatchers.IO) {
        val dirFile = File(cacheDir, "directory_countries.json")
        val nowMs = System.currentTimeMillis()
        val cached = runCatching {
            if (!dirFile.exists() || dirFile.length() == 0L) null
            else {
                val obj = JSONObject(dirFile.readText(Charsets.UTF_8))
                val updated = obj.optLong("updatedAtMs", 0L)
                val arr = obj.optJSONArray("countries") ?: JSONArray()
                val names = (0 until arr.length()).mapNotNull { arr.optString(it).takeIf(String::isNotBlank) }
                if (names.isEmpty()) null else Triple(names, updated, (nowMs - updated) < INDEX_TTL_MS)
            }
        }.getOrNull()

        if (!forceRefresh && cached != null && cached.third) {
            return@withContext cached.first
        }

        val fetched = runCatching {
            val req = Request.Builder()
                .url(baseDumpUrl.trimEnd('/') + "/")
                .get()
                .header("User-Agent", userAgent)
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                val html = resp.body?.string().orEmpty()
                parseDirectoryHtml(html)
            }
        }.getOrNull()

        if (!fetched.isNullOrEmpty()) {
            runCatching {
                cacheDir.mkdirs()
                val root = JSONObject().apply {
                    put("updatedAtMs", nowMs)
                    put("countries", JSONArray(fetched))
                }
                dirFile.writeText(root.toString(), Charsets.UTF_8)
            }
            return@withContext fetched
        }
        cached?.first ?: NoiseCountryCatalog.ALL.map { it.name }
    }

    override fun readCachedCountryIndex(country: String): NoisePlanetCountryIndex? {
        val file = indexFileFor(country)
        if (!file.exists() || file.length() == 0L) return null
        return runCatching { deserializeIndex(file.readText(Charsets.UTF_8)) }.getOrNull()
    }

    override suspend fun loadCountryIndex(
        country: String,
        forceRefresh: Boolean
    ): NoisePlanetLoadResult<NoisePlanetCountryIndex> = withContext(Dispatchers.IO) {
        indexMutex.withLock {
            val cleanCountry = country.trim().ifBlank { ThirdPartyNoiseRepository.DEFAULT_COUNTRY }
            val cached = readCachedCountryIndex(cleanCountry)
            val nowMs = System.currentTimeMillis()
            if (!forceRefresh && cached != null && (nowMs - cached.indexedAtMs) < INDEX_TTL_MS && cached.entries.isNotEmpty()) {
                return@withLock NoisePlanetLoadResult.Success(
                    data = cached,
                    datasetDate = cached.datasetDateLabel,
                    fromCache = true
                )
            }

            val zipUrl = buildCountryZipUrl(baseDumpUrl, cleanCountry)
            val headMeta = fetchHeadMetadata(zipUrl)
            if (headMeta.isFailure) {
                if (cached != null && cached.entries.isNotEmpty()) {
                    return@withLock NoisePlanetLoadResult.Success(
                        data = cached,
                        datasetDate = cached.datasetDateLabel,
                        fromCache = true,
                        isOfflineFallback = true
                    )
                }
                val err = headMeta.exceptionOrNull()
                return@withLock if (err is HttpStatusException) {
                    if (err.code == 404) {
                        NoisePlanetLoadResult.Empty("No Noise-Planet dataset archive found for $cleanCountry.")
                    } else {
                        NoisePlanetLoadResult.Error("Noise-Planet returned HTTP ${err.code}.")
                    }
                } else {
                    NoisePlanetLoadResult.Offline("Unable to reach Noise-Planet. Check your internet connection.")
                }
            }

            val meta = headMeta.getOrThrow()
            // Incremental check: if remote ETag and Last-Modified match cached index, avoid re-fetching CD
            if (cached != null &&
                cached.entries.isNotEmpty() &&
                ((meta.etag.isNotBlank() && meta.etag == cached.etag) ||
                    (meta.lastModified.isNotBlank() && meta.lastModified == cached.lastModifiedHeader))
            ) {
                val refreshed = cached.copy(indexedAtMs = nowMs)
                writeIndexCache(refreshed)
                return@withLock NoisePlanetLoadResult.Success(
                    data = refreshed,
                    datasetDate = refreshed.datasetDateLabel,
                    fromCache = true
                )
            }

            if (meta.totalBytes < 22L) {
                return@withLock NoisePlanetLoadResult.Error("Remote dataset archive is empty or invalid.")
            }

            // 1. Read trailing 64 KB to find End-of-Central-Directory (EOCD)
            val tailStart = (meta.totalBytes - TAIL_READ_BYTES).coerceAtLeast(0L)
            val tailBytes = fetchRangeBytes(zipUrl, tailStart, meta.totalBytes - 1L)
                .getOrElse { err ->
                    return@withLock fallbackIndexOrError(cached, err, "Could not read dataset archive index.")
                }
            val pointer = ZipRangeReader.parseEndOfCentralDirectory(tailBytes)
                ?: return@withLock fallbackIndexOrError(cached, null, "Corrupt ZIP directory in Noise-Planet archive.")

            // 2. Read ONLY the Central Directory bytes (~90 KB for India.zip!)
            val cdEnd = (pointer.offset + pointer.size - 1L).coerceAtMost(meta.totalBytes - 1L)
            val cdBytes = fetchRangeBytes(zipUrl, pointer.offset, cdEnd)
                .getOrElse { err ->
                    return@withLock fallbackIndexOrError(cached, err, "Could not download dataset region index.")
                }

            val entries = ZipRangeReader.parseCentralDirectory(cdBytes, expectedCountry = cleanCountry)
            if (entries.isEmpty()) {
                return@withLock NoisePlanetLoadResult.Empty(
                    message = "No GeoJSON noise datasets found inside $cleanCountry archive.",
                    datasetDate = meta.lastModified.takeIf { it.isNotBlank() }
                )
            }

            val index = NoisePlanetCountryIndex(
                country = cleanCountry,
                zipUrl = zipUrl,
                totalBytes = meta.totalBytes,
                lastModifiedHeader = meta.lastModified,
                etag = meta.etag,
                indexedAtMs = nowMs,
                entries = entries
            )
            writeIndexCache(index)
            NoisePlanetLoadResult.Success(
                data = index,
                datasetDate = index.datasetDateLabel,
                fromCache = false
            )
        }
    }

    override suspend fun loadRegionFeatures(
        index: NoisePlanetCountryIndex,
        entry: NoisePlanetZipEntry,
        bounds: GeoBounds?,
        forceRefresh: Boolean
    ): NoisePlanetLoadResult<List<NoisePlanetFeature>> = withContext(Dispatchers.IO) {
        regionMutex.withLock {
            if (entry.compressedSize <= 0L || entry.compressedSize > ZipRangeReader.MAX_COMPRESSED_ENTRY_BYTES) {
                return@withLock NoisePlanetLoadResult.Error(
                    "Region file ${entry.regionDisplayName} exceeds mobile download cap (${entry.compressedSize / 1024} KB)."
                )
            }

            val regionCacheFile = regionFileFor(index.country, entry.fileName)
            val cachedText = readCachedRegionText(regionCacheFile, index.etag, index.lastModifiedHeader, allowStale = !forceRefresh)
            if (!forceRefresh && cachedText != null) {
                val parsed = NoisePlanetGeoJsonParser.parse(
                    jsonText = cachedText,
                    kind = entry.kind,
                    country = index.country,
                    regionName = entry.regionDisplayName,
                    bounds = bounds
                )
                if (parsed.isSuccess) {
                    val list = parsed.getOrThrow()
                    return@withLock if (list.isEmpty()) {
                        NoisePlanetLoadResult.Empty(
                            message = "No third-party noise measurements available for this area.",
                            datasetDate = index.datasetDateLabel
                        )
                    } else {
                        NoisePlanetLoadResult.Success(
                            data = list,
                            datasetDate = index.datasetDateLabel,
                            fromCache = true
                        )
                    }
                }
            }

            // 1. Read local file header (first 64 bytes) to get exact data offset
            val headerEnd = (entry.localHeaderOffset + 64L).coerceAtMost(index.totalBytes - 1L)
            val localHeader = fetchRangeBytes(index.zipUrl, entry.localHeaderOffset, headerEnd)
                .getOrElse { err ->
                    return@withLock fallbackRegionOrError(
                        regionCacheFile, entry, index, bounds, err
                    )
                }
            val dataOffset = ZipRangeReader.parseLocalDataOffset(localHeader, entry.localHeaderOffset)
                ?: return@withLock fallbackRegionOrError(regionCacheFile, entry, index, bounds, null)

            // 2. Fetch ONLY this single region's compressed bytes
            val dataEnd = (dataOffset + entry.compressedSize - 1L).coerceAtMost(index.totalBytes - 1L)
            val payloadBytes = fetchRangeBytes(index.zipUrl, dataOffset, dataEnd)
                .getOrElse { err ->
                    return@withLock fallbackRegionOrError(regionCacheFile, entry, index, bounds, err)
                }

            val inflatedBytes = ZipRangeReader.decompressEntry(
                payloadBytes = payloadBytes,
                compressionMethod = entry.compressionMethod,
                maxOutputBytes = ZipRangeReader.MAX_UNCOMPRESSED_ENTRY_BYTES
            ).getOrElse {
                return@withLock NoisePlanetLoadResult.Error("Corrupt GeoJSON payload for ${entry.regionDisplayName}.")
            }

            val jsonText = inflatedBytes.toString(Charsets.UTF_8)
            val parsed = NoisePlanetGeoJsonParser.parse(
                jsonText = jsonText,
                kind = entry.kind,
                country = index.country,
                regionName = entry.regionDisplayName,
                bounds = bounds
            )
            if (parsed.isFailure) {
                return@withLock NoisePlanetLoadResult.Error("Could not parse GeoJSON for ${entry.regionDisplayName}.")
            }

            // Persist raw GeoJSON alongside archive ETag/Last-Modified for incremental offline reuse
            writeRegionCache(regionCacheFile, jsonText, index.etag, index.lastModifiedHeader)
            val features = parsed.getOrThrow()
            if (features.isEmpty()) {
                NoisePlanetLoadResult.Empty(
                    message = "No third-party noise measurements available for this area.",
                    datasetDate = index.datasetDateLabel
                )
            } else {
                NoisePlanetLoadResult.Success(
                    data = features,
                    datasetDate = index.datasetDateLabel,
                    fromCache = false
                )
            }
        }
    }

    private fun fallbackIndexOrError(
        cached: NoisePlanetCountryIndex?,
        err: Throwable?,
        fallbackMsg: String
    ): NoisePlanetLoadResult<NoisePlanetCountryIndex> {
        if (cached != null && cached.entries.isNotEmpty()) {
            return NoisePlanetLoadResult.Success(
                data = cached,
                datasetDate = cached.datasetDateLabel,
                fromCache = true,
                isOfflineFallback = true
            )
        }
        return if (err is HttpStatusException) {
            NoisePlanetLoadResult.Error("Noise-Planet returned HTTP ${err.code}.")
        } else {
            NoisePlanetLoadResult.Error(fallbackMsg)
        }
    }

    private fun fallbackRegionOrError(
        cacheFile: File,
        entry: NoisePlanetZipEntry,
        index: NoisePlanetCountryIndex,
        bounds: GeoBounds?,
        err: Throwable?
    ): NoisePlanetLoadResult<List<NoisePlanetFeature>> {
        val staleText = readCachedRegionText(cacheFile, index.etag, index.lastModifiedHeader, allowStale = true)
        if (staleText != null) {
            val parsed = NoisePlanetGeoJsonParser.parse(
                jsonText = staleText,
                kind = entry.kind,
                country = index.country,
                regionName = entry.regionDisplayName,
                bounds = bounds
            ).getOrNull()
            if (!parsed.isNullOrEmpty()) {
                return NoisePlanetLoadResult.Success(
                    data = parsed,
                    datasetDate = index.datasetDateLabel,
                    fromCache = true,
                    isOfflineFallback = true
                )
            }
        }
        return if (err is HttpStatusException) {
            NoisePlanetLoadResult.Error("Noise-Planet returned HTTP ${err.code} loading ${entry.regionDisplayName}.")
        } else {
            NoisePlanetLoadResult.Offline("Offline — no cached measurements available for ${entry.regionDisplayName}.")
        }
    }

    private data class RemoteHeadMeta(
        val totalBytes: Long,
        val lastModified: String,
        val etag: String
    )

    private class HttpStatusException(val code: Int) : RuntimeException("HTTP $code")

    private fun fetchHeadMetadata(url: String): Result<RemoteHeadMeta> = runCatching {
        require(url.startsWith("https://", ignoreCase = true)) { "Only HTTPS endpoints allowed" }
        val req = Request.Builder()
            .url(url)
            .head()
            .header("User-Agent", userAgent)
            .build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw HttpStatusException(resp.code)
            val total = resp.header("Content-Length")?.toLongOrNull() ?: -1L
            RemoteHeadMeta(
                totalBytes = total,
                lastModified = resp.header("Last-Modified").orEmpty().trim(),
                etag = resp.header("ETag").orEmpty().trim()
            )
        }
    }

    private fun fetchRangeBytes(url: String, startInclusive: Long, endInclusive: Long): Result<ByteArray> = runCatching {
        require(url.startsWith("https://", ignoreCase = true)) { "Only HTTPS endpoints allowed" }
        require(startInclusive >= 0L && endInclusive >= startInclusive) { "Invalid byte range" }
        val expectedMax = (endInclusive - startInclusive + 1L).coerceAtMost(ZipRangeReader.MAX_COMPRESSED_ENTRY_BYTES + 128L)
        val req = Request.Builder()
            .url(url)
            .get()
            .header("User-Agent", userAgent)
            .header("Range", "bytes=$startInclusive-$endInclusive")
            .build()
        httpClient.newCall(req).execute().use { resp ->
            if (resp.code != 206 && resp.code != 200) throw HttpStatusException(resp.code)
            val body = resp.body ?: error("Empty response body")
            val source = body.source()
            source.request(expectedMax + 1L)
            if (source.buffer.size > expectedMax + 1024L) {
                error("Range response exceeded expected bounds")
            }
            source.buffer.readByteArray()
        }
    }

    private fun indexFileFor(country: String): File =
        File(cacheDir, "index_${safeKey(country)}.json")

    private fun regionFileFor(country: String, entryName: String): File =
        File(File(cacheDir, "regions"), "${safeKey(country)}_${sha256Short(entryName)}.json")

    private fun writeIndexCache(index: NoisePlanetCountryIndex) {
        runCatching {
            cacheDir.mkdirs()
            val arr = JSONArray()
            index.entries.forEach { e ->
                arr.put(
                    JSONObject().apply {
                        put("fn", e.fileName)
                        put("st", e.stateName)
                        put("dt", e.districtName)
                        put("kd", e.kind.name)
                        put("cm", e.compressionMethod)
                        put("cs", e.compressedSize)
                        put("us", e.uncompressedSize)
                        put("lo", e.localHeaderOffset)
                        put("ed", e.entryDate)
                    }
                )
            }
            val root = JSONObject().apply {
                put("country", index.country)
                put("zipUrl", index.zipUrl)
                put("totalBytes", index.totalBytes)
                put("lastModified", index.lastModifiedHeader)
                put("etag", index.etag)
                put("indexedAtMs", index.indexedAtMs)
                put("entries", arr)
            }
            val target = indexFileFor(index.country)
            val tmp = File(target.parentFile, "${target.name}.tmp")
            tmp.writeText(root.toString(), Charsets.UTF_8)
            if (target.exists()) target.delete()
            tmp.renameTo(target)
        }
    }

    private fun deserializeIndex(json: String): NoisePlanetCountryIndex {
        val root = JSONObject(json)
        val country = root.getString("country")
        val arr = root.optJSONArray("entries") ?: JSONArray()
        val entries = ArrayList<NoisePlanetZipEntry>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val kind = runCatching { NoiseDatasetKind.valueOf(o.getString("kd")) }.getOrNull() ?: continue
            entries.add(
                NoisePlanetZipEntry(
                    fileName = o.getString("fn"),
                    country = country,
                    stateName = o.optString("st", ""),
                    districtName = o.optString("dt", ""),
                    kind = kind,
                    compressionMethod = o.optInt("cm", 8),
                    compressedSize = o.optLong("cs", 0L),
                    uncompressedSize = o.optLong("us", 0L),
                    localHeaderOffset = o.optLong("lo", 0L),
                    entryDate = o.optString("ed", "")
                )
            )
        }
        return NoisePlanetCountryIndex(
            country = country,
            zipUrl = root.getString("zipUrl"),
            totalBytes = root.getLong("totalBytes"),
            lastModifiedHeader = root.optString("lastModified", ""),
            etag = root.optString("etag", ""),
            indexedAtMs = root.optLong("indexedAtMs", 0L),
            entries = entries
        )
    }

    private fun writeRegionCache(file: File, geoJson: String, etag: String, lastModified: String) {
        runCatching {
            file.parentFile?.mkdirs()
            val wrapper = JSONObject().apply {
                put("etag", etag)
                put("lastModified", lastModified)
                put("cachedAtMs", System.currentTimeMillis())
                put("geoJson", geoJson)
            }
            val tmp = File(file.parentFile, "${file.name}.tmp")
            tmp.writeText(wrapper.toString(), Charsets.UTF_8)
            if (file.exists()) file.delete()
            tmp.renameTo(file)
        }
    }

    private fun readCachedRegionText(
        file: File,
        expectedEtag: String,
        expectedLastModified: String,
        allowStale: Boolean
    ): String? {
        if (!file.exists() || file.length() == 0L) return null
        return runCatching {
            val obj = JSONObject(file.readText(Charsets.UTF_8))
            val geo = obj.optString("geoJson", "").takeIf { it.isNotBlank() } ?: return null
            if (allowStale) return geo
            val cachedEtag = obj.optString("etag", "")
            val cachedLm = obj.optString("lastModified", "")
            val matches = (expectedEtag.isNotBlank() && expectedEtag == cachedEtag) ||
                (expectedLastModified.isNotBlank() && expectedLastModified == cachedLm)
            if (matches) geo else null
        }.getOrNull()
    }

    private fun safeKey(raw: String): String =
        raw.lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "default" }

    private fun sha256Short(text: String): String =
        MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
            .take(10).joinToString("") { "%02x".format(it) }

    companion object {
        const val DUMP_BASE_URL = "https://data.noise-planet.org/dump/"
        const val INDEX_TTL_MS = 24L * 60L * 60L * 1000L
        const val TAIL_READ_BYTES = 65_536L

        val SUPPORTED_COUNTRIES: List<String> = NoiseCountryCatalog.ALL.map { it.name }

        private val DIRECTORY_LINK_REGEX = Regex("""href="([^"]+\.zip)"""", RegexOption.IGNORE_CASE)

        /**
         * Extracts clean, decoded country archive names from the Noise-Planet dump HTML directory.
         * Rejects traversal sequences, absolute paths, and nested subpaths.
         */
        fun parseDirectoryHtml(html: String): List<String> {
            val names = linkedSetOf<String>()
            for (m in DIRECTORY_LINK_REGEX.findAll(html)) {
                val rawHref = m.groupValues[1]
                if (rawHref.contains('/') || rawHref.contains('\\') || rawHref.contains("..")) continue
                val decoded = runCatching {
                    java.net.URLDecoder.decode(rawHref, "UTF-8")
                }.getOrNull()?.trim().orEmpty()
                if (!decoded.endsWith(".zip", ignoreCase = true)) continue
                val name = decoded.removeSuffix(".zip").removeSuffix(".ZIP").trim()
                if (name.isBlank() || name.contains('/') || name.contains("..")) continue
                if (name.equals("dump", ignoreCase = true)) continue
                names += name
            }
            return names.sorted()
        }

        val INDIA_CITY_ALIASES = mapOf(
            "bengaluru" to "bangalore",
            "new delhi" to "delhi",
            "bombay" to "mumbai",
            "calcutta" to "kolkata",
            "madras" to "chennai",
            "gurugram" to "gurgaon"
        )

        fun buildCountryZipUrl(baseUrl: String, country: String): String {
            val cleanBase = baseUrl.trimEnd('/') + "/"
            val encoded = URLEncoder.encode(country.trim(), "UTF-8").replace("+", "%20")
            return "$cleanBase$encoded.zip"
        }

        /**
         * Matches city/district queries (including common Indian aliases) against indexed ZIP entries.
         */
        fun matchEntries(
            entries: List<NoisePlanetZipEntry>,
            query: String,
            preferredKind: NoiseDatasetKind = NoiseDatasetKind.AREA_HEXAGON,
            maxResults: Int = 20
        ): List<NoisePlanetZipEntry> {
            val raw = query.trim().lowercase(Locale.ROOT)
            val normalized = INDIA_CITY_ALIASES[raw] ?: raw
            val pool = entries.filter { it.kind == preferredKind }
            if (normalized.isEmpty()) {
                return pool.sortedBy { it.compressedSize }.take(maxResults)
            }
            return pool.asSequence()
                .mapNotNull { entry ->
                    val district = entry.districtName.lowercase(Locale.ROOT)
                    val state = entry.stateName.lowercase(Locale.ROOT)
                    val rank = when {
                        district == normalized -> 0
                        district.startsWith(normalized) -> 1
                        district.contains(normalized) -> 2
                        state == normalized -> 3
                        state.contains(normalized) -> 4
                        else -> return@mapNotNull null
                    }
                    rank to entry
                }
                .sortedWith(compareBy<Pair<Int, NoisePlanetZipEntry>> { it.first }.thenBy { it.second.regionDisplayName })
                .map { it.second }
                .take(maxResults)
                .toList()
        }

        fun defaultHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }
}

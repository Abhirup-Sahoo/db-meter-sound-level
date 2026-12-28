package com.ninemoonsmusic.dbmeter.data.map

import android.content.Context
import com.ninemoonsmusic.dbmeter.BuildConfig
import com.ninemoonsmusic.dbmeter.domain.map.GeoBounds
import com.ninemoonsmusic.dbmeter.domain.map.MapTimeWindow
import com.ninemoonsmusic.dbmeter.domain.map.NoiseAggregationEngine
import com.ninemoonsmusic.dbmeter.domain.map.NoiseCell
import com.ninemoonsmusic.dbmeter.domain.map.NoiseReportSubmission
import com.ninemoonsmusic.dbmeter.domain.map.ReportSubmitResult
import com.ninemoonsmusic.dbmeter.domain.map.WorldNoiseResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

data class SupabaseClientConfig(
    val baseUrl: String,
    val anonKey: String,
    val allowLoopbackHttp: Boolean = false
) {
    val isConfigured: Boolean
        get() = isSafeBaseUrl(baseUrl, allowLoopbackHttp) && isSafeAnonKey(anonKey)

    companion object {
        fun fromBuildConfig(): SupabaseClientConfig = SupabaseClientConfig(
            baseUrl = BuildConfig.SUPABASE_URL.trim().trimEnd('/'),
            anonKey = BuildConfig.SUPABASE_ANON_KEY.trim(),
            allowLoopbackHttp = false
        )

        fun isSafeBaseUrl(raw: String, allowLoopbackHttp: Boolean = false): Boolean {
            val cleaned = raw.trim().trimEnd('/')
            if (cleaned.isEmpty()) return false
            if (cleaned.startsWith("https://", ignoreCase = true)) {
                return cleaned.length > "https://".length && !cleaned.contains('@')
            }
            if (allowLoopbackHttp && cleaned.startsWith("http://", ignoreCase = true)) {
                return cleaned.startsWith("http://127.0.0.1") || cleaned.startsWith("http://localhost")
            }
            return false
        }

        fun isSafeAnonKey(raw: String): Boolean {
            val cleaned = raw.trim()
            if (cleaned.isEmpty()) return false
            if (cleaned.contains("service_role", ignoreCase = true)) return false
            val parts = cleaned.split('.')
            if (parts.size >= 2) {
                val hasServiceRole = runCatching {
                    val bytes = decodeBase64Url(parts[1]) ?: return@runCatching false
                    val decoded = String(bytes, Charsets.UTF_8)
                    decoded.contains("service_role", ignoreCase = true)
                }.getOrDefault(false)
                if (hasServiceRole) return false
            }
            return true
        }

        /**
         * API 24+ & pure-JVM Base64URL decoder (avoids java.util.Base64 which requires API 26+).
         */
        internal fun decodeBase64Url(raw: String): ByteArray? {
            val cleaned = raw.trim().trimEnd('=')
            if (cleaned.isEmpty()) return ByteArray(0)
            var buffer = 0
            var bits = 0
            val out = ArrayList<Byte>((cleaned.length * 3) / 4 + 1)
            for (ch in cleaned) {
                val value = when (ch) {
                    in 'A'..'Z' -> ch - 'A'
                    in 'a'..'z' -> ch - 'a' + 26
                    in '0'..'9' -> ch - '0' + 52
                    '-', '+' -> 62
                    '_', '/' -> 63
                    else -> return null
                }
                buffer = (buffer shl 6) or value
                bits += 6
                if (bits >= 8) {
                    bits -= 8
                    out.add(((buffer ushr bits) and 0xFF).toByte())
                }
            }
            return out.toByteArray()
        }
    }
}

interface WorldNoiseMapRepository {
    val isConfigured: Boolean
    suspend fun fetchNoiseCells(
        timeWindow: MapTimeWindow,
        bounds: GeoBounds,
        forceRefresh: Boolean = false
    ): WorldNoiseResult

    suspend fun submitReport(submission: NoiseReportSubmission): ReportSubmitResult
    fun readCachedCells(timeWindow: MapTimeWindow): List<NoiseCell>
}

/**
 * Coroutine-safe Supabase PostgREST RPC client for the World Noise Map.
 * - Uses ONLY the public anon/publishable key (explicitly rejects `service_role` keys).
 * - Never prints credentials, keys, or raw coordinates.
 * - Returns [WorldNoiseResult.Unconfigured] / [ReportSubmitResult.Unconfigured] honestly when
 *   local/CI Supabase credentials are not configured.
 */
class SupabaseNoiseMapRepository(
    private val config: SupabaseClientConfig,
    private val cacheStore: WorldMapCacheStore,
    private val httpClient: OkHttpClient = defaultHttpClient()
) : WorldNoiseMapRepository {

    constructor(context: Context) : this(
        config = SupabaseClientConfig.fromBuildConfig(),
        cacheStore = WorldMapCacheStore(File(context.filesDir, "world_noise_cells_cache.json"))
    )

    override val isConfigured: Boolean
        get() = config.isConfigured

    override fun readCachedCells(timeWindow: MapTimeWindow): List<NoiseCell> =
        cacheStore.read(timeWindow)?.cells.orEmpty()

    override suspend fun fetchNoiseCells(
        timeWindow: MapTimeWindow,
        bounds: GeoBounds,
        forceRefresh: Boolean
    ): WorldNoiseResult = withContext(Dispatchers.IO) {
        if (!config.isConfigured) {
            return@withContext WorldNoiseResult.Unconfigured
        }

        val nowMs = System.currentTimeMillis()
        val cached = cacheStore.read(timeWindow, nowMs)
        if (!forceRefresh && cached != null && !cached.isExpired && cached.cells.isNotEmpty()) {
            return@withContext WorldNoiseResult.Success(
                cells = cached.cells.filter { bounds.contains(it.cellLat, it.cellLon) },
                fetchedAtMs = cached.fetchedAtMs,
                fromCache = true
            )
        }

        val payload = JSONObject().apply {
            put("p_time_window", timeWindow.apiValue)
            put("p_min_lat", bounds.minLat.coerceIn(-85.0, 85.0))
            put("p_min_lon", bounds.minLon.coerceIn(-180.0, 180.0))
            put("p_max_lat", bounds.maxLat.coerceIn(-85.0, 85.0))
            put("p_max_lon", bounds.maxLon.coerceIn(-180.0, 180.0))
        }.toString()

        val request = Request.Builder()
            .url("${config.baseUrl.trimEnd('/')}/rest/v1/rpc/get_noise_cells")
            .post(payload.toRequestBody(JSON_MEDIA_TYPE))
            .header("apikey", config.anonKey)
            .header("Authorization", "Bearer ${config.anonKey}")
            .header("Accept", "application/json")
            .build()

        try {
            httpClient.newCall(request).execute().use { response ->
                val body = readBoundedBody(response, MAX_RESPONSE_BYTES)
                if (!response.isSuccessful) {
                    val fallback = cached?.cells?.filter { bounds.contains(it.cellLat, it.cellLon) }.orEmpty()
                    val msg = when (response.code) {
                        401, 403 -> "Community map backend denied access (HTTP ${response.code})."
                        429 -> "Community map rate limit reached. Please try again shortly."
                        in 500..599 -> "Community map backend temporarily unavailable (HTTP ${response.code})."
                        else -> "Unable to load community readings (HTTP ${response.code})."
                    }
                    return@withContext WorldNoiseResult.Error(message = msg, cachedCells = fallback)
                }

                if (body == null) {
                    return@withContext WorldNoiseResult.Error(
                        message = "Backend response exceeded size limit.",
                        cachedCells = cached?.cells.orEmpty()
                    )
                }

                val parsedCells = parseCellsJson(body, timeWindow, nowMs)
                    .filter { bounds.contains(it.cellLat, it.cellLon) }
                cacheStore.write(timeWindow, parsedCells, nowMs)
                WorldNoiseResult.Success(
                    cells = parsedCells,
                    fetchedAtMs = nowMs,
                    fromCache = false
                )
            }
        } catch (_: Exception) {
            val fallback = cached?.cells?.filter { bounds.contains(it.cellLat, it.cellLon) }.orEmpty()
            WorldNoiseResult.Error(
                message = "Unable to reach community map server. Check your internet connection.",
                cachedCells = fallback
            )
        }
    }

    override suspend fun submitReport(submission: NoiseReportSubmission): ReportSubmitResult =
        withContext(Dispatchers.IO) {
            if (!config.isConfigured) {
                return@withContext ReportSubmitResult.Unconfigured
            }

            // Client-side pre-validation before any network call
            val validationError = NoiseAggregationEngine.validateSubmission(submission)
            if (validationError != null) {
                return@withContext ReportSubmitResult.Rejected(validationError)
            }

            val qualityObj = runCatching { JSONObject(submission.qualityMetaJson) }.getOrElse {
                return@withContext ReportSubmitResult.Rejected("Invalid quality metadata.")
            }

            val payload = JSONObject().apply {
                put("p_contributor_hash", submission.contributorHash)
                put("p_coarse_lat", submission.coarseLat)
                put("p_coarse_lon", submission.coarseLon)
                put("p_estimated_db", submission.estimatedDb)
                put("p_weighting_mode", submission.weightingMode)
                put("p_client_measured_at", submission.clientMeasuredAtIso)
                put("p_app_version", submission.appVersion)
                put("p_quality_meta", qualityObj)
            }.toString()

            val request = Request.Builder()
                .url("${config.baseUrl.trimEnd('/')}/rest/v1/rpc/submit_noise_report")
                .post(payload.toRequestBody(JSON_MEDIA_TYPE))
                .header("apikey", config.anonKey)
                .header("Authorization", "Bearer ${config.anonKey}")
                .header("Accept", "application/json")
                .build()

            try {
                httpClient.newCall(request).execute().use { response ->
                    val body = readBoundedBody(response, MAX_SUBMIT_RESPONSE_BYTES).orEmpty()
                    when {
                        response.isSuccessful -> ReportSubmitResult.Accepted
                        response.code == 429 || body.contains("rate_limit_exceeded", ignoreCase = true) ->
                            ReportSubmitResult.RateLimited
                        response.code == 400 || response.code == 422 ->
                            ReportSubmitResult.Rejected("Report rejected by server validation.")
                        else ->
                            ReportSubmitResult.NetworkError("Submission failed (HTTP ${response.code}).")
                    }
                }
            } catch (_: Exception) {
                ReportSubmitResult.NetworkError("Network error while submitting anonymous report.")
            }
        }

    private fun parseCellsJson(
        jsonText: String,
        timeWindow: MapTimeWindow,
        fallbackMs: Long
    ): List<NoiseCell> {
        if (jsonText.isBlank()) return emptyList()
        val array = runCatching { JSONArray(jsonText) }.getOrNull() ?: return emptyList()
        val results = ArrayList<NoiseCell>(array.length())
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val contributors = obj.optInt("contributor_count", 0)
            // Defense-in-depth: suppress any cell with fewer than 3 distinct contributors
            if (contributors < NoiseAggregationEngine.MIN_CONTRIBUTORS) continue
            val lat = obj.optDouble("cell_lat", Double.NaN)
            val lon = obj.optDouble("cell_lon", Double.NaN)
            val avgDb = obj.optDouble("avg_db", Double.NaN)
            if (!lat.isFinite() || !lon.isFinite() || !avgDb.isFinite()) continue
            if (lat !in -85.0..85.0 || lon !in -180.0..180.0) continue
            if (avgDb !in NoiseAggregationEngine.MIN_DB..NoiseAggregationEngine.MAX_DB) continue
            val updatedAt = NoiseAggregationEngine.parseIso8601Millis(obj.optString("updated_at", ""))
                ?: fallbackMs
            results.add(
                NoiseCell(
                    cellId = obj.optString("cell_id", ""),
                    cellLat = lat,
                    cellLon = lon,
                    avgDb = avgDb,
                    contributorCount = contributors,
                    reportCount = obj.optInt("report_count", contributors).coerceAtLeast(contributors),
                    timeWindow = timeWindow,
                    updatedAtMs = updatedAt,
                    areaLabel = obj.optString("area_label", "").takeIf { it.isNotBlank() && it != "null" }
                )
            )
        }
        return results
    }

    private fun readBoundedBody(response: okhttp3.Response, maxBytes: Long): String? {
        val body = response.body ?: return ""
        val declared = body.contentLength()
        if (declared > maxBytes) return null
        val source = body.source()
        source.request(maxBytes + 1)
        if (source.buffer.size > maxBytes) return null
        return source.buffer.readUtf8()
    }

    companion object {
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
        private const val MAX_RESPONSE_BYTES = 1_500_000L
        private const val MAX_SUBMIT_RESPONSE_BYTES = 64_000L

        fun defaultHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .writeTimeout(10, TimeUnit.SECONDS)
            .followRedirects(false)
            .followSslRedirects(false)
            .build()
    }
}

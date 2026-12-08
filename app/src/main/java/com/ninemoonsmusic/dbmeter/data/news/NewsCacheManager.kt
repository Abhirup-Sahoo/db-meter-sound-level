package com.ninemoonsmusic.dbmeter.data.news

import com.ninemoonsmusic.dbmeter.domain.news.NewsArticle
import com.ninemoonsmusic.dbmeter.domain.news.NewsCategory
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class CachedNewsSnapshot(
    val articles: List<NewsArticle>,
    val lastUpdatedMs: Long,
    val isExpired: Boolean
)

/**
 * Disk-backed JSON cache for Global Sound News articles supporting instant offline reads,
 * sensible TTL expiry (6 hours), and corruption-safe recovery.
 */
class NewsCacheManager(
    private val cacheFile: File,
    private val cacheTtlMs: Long = DEFAULT_CACHE_TTL_MS
) {

    @Synchronized
    fun readCache(nowMs: Long = System.currentTimeMillis()): CachedNewsSnapshot? {
        if (!cacheFile.exists() || cacheFile.length() == 0L) return null
        return try {
            val root = JSONObject(cacheFile.readText(Charsets.UTF_8))
            val lastUpdatedMs = root.optLong("lastUpdatedMs", 0L)
            val arr = root.optJSONArray("articles") ?: JSONArray()
            val list = ArrayList<NewsArticle>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val category = try {
                    NewsCategory.valueOf(obj.optString("category", NewsCategory.ACOUSTIC_RESEARCH.name))
                } catch (_: Exception) {
                    NewsCategory.ACOUSTIC_RESEARCH
                }
                val headline = obj.optString("headline", "")
                val originalUrl = obj.optString("originalUrl", "")
                if (headline.isBlank() || originalUrl.isBlank()) continue
                list.add(
                    NewsArticle(
                        id = obj.optString("id"),
                        headline = headline,
                        summary = obj.optString("summary"),
                        originalUrl = originalUrl,
                        canonicalUrl = obj.optString("canonicalUrl", originalUrl),
                        sourceId = obj.optString("sourceId"),
                        sourceName = obj.optString("sourceName"),
                        region = obj.optString("region").takeIf { it.isNotBlank() },
                        publishedAtMs = obj.optLong("publishedAtMs", 0L),
                        publishedDateLabel = obj.optString("publishedDateLabel", "Recent"),
                        category = category,
                        thumbnailUrl = obj.optString("thumbnailUrl").takeIf { it.isNotBlank() },
                        lastFetchedMs = obj.optLong("lastFetchedMs", lastUpdatedMs)
                    )
                )
            }
            val expired = lastUpdatedMs <= 0L || (nowMs - lastUpdatedMs) >= cacheTtlMs
            CachedNewsSnapshot(
                articles = list,
                lastUpdatedMs = lastUpdatedMs,
                isExpired = expired
            )
        } catch (_: Exception) {
            null
        }
    }

    @Synchronized
    fun writeCache(articles: List<NewsArticle>, updatedAtMs: Long = System.currentTimeMillis()) {
        runCatching {
            cacheFile.parentFile?.mkdirs()
            val arr = JSONArray()
            for (article in articles.take(MAX_CACHED_ARTICLES)) {
                arr.put(
                    JSONObject().apply {
                        put("id", article.id)
                        put("headline", article.headline)
                        put("summary", article.summary)
                        put("originalUrl", article.originalUrl)
                        put("canonicalUrl", article.canonicalUrl)
                        put("sourceId", article.sourceId)
                        put("sourceName", article.sourceName)
                        put("region", article.region.orEmpty())
                        put("publishedAtMs", article.publishedAtMs)
                        put("publishedDateLabel", article.publishedDateLabel)
                        put("category", article.category.name)
                        put("thumbnailUrl", article.thumbnailUrl.orEmpty())
                        put("lastFetchedMs", article.lastFetchedMs)
                    }
                )
            }
            val root = JSONObject().apply {
                put("lastUpdatedMs", updatedAtMs)
                put("articles", arr)
            }
            val tmpFile = File(cacheFile.parentFile, "${cacheFile.name}.tmp")
            tmpFile.writeText(root.toString(), Charsets.UTF_8)
            if (cacheFile.exists()) {
                cacheFile.delete()
            }
            tmpFile.renameTo(cacheFile)
        }
    }

    @Synchronized
    fun clearCache() {
        runCatching {
            if (cacheFile.exists()) cacheFile.delete()
        }
    }

    companion object {
        const val DEFAULT_CACHE_TTL_MS: Long = 6L * 60L * 60L * 1000L
        const val MAX_CACHED_ARTICLES: Int = 120
    }
}

package com.ninemoonsmusic.dbmeter.data.news

import com.ninemoonsmusic.dbmeter.domain.news.NewsArticle
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class SeenNewsState(
    val hasBaseline: Boolean = false,
    val seenIds: Set<String> = emptySet(),
    val lastNotifiedAtMs: Long = 0L
)

data class NewsDiscoveryResult(
    val newArticles: List<NewsArticle>,
    val seededBaselineOnly: Boolean
)

/**
 * Tracks canonical article IDs already observed or notified so Global Sound News
 * system notifications never repeat previously seen, cached, invalid, or initial-seed stories.
 */
class NewsNotificationStateStore(
    private val stateFile: File
) {

    @Synchronized
    fun readState(): SeenNewsState {
        if (!stateFile.exists() || stateFile.length() == 0L) {
            return SeenNewsState()
        }
        return try {
            val root = JSONObject(stateFile.readText(Charsets.UTF_8))
            val hasBaseline = root.optBoolean("hasBaseline", false)
            val lastNotifiedAtMs = root.optLong("lastNotifiedAtMs", 0L)
            val arr = root.optJSONArray("seenIds") ?: JSONArray()
            val ids = LinkedHashSet<String>(arr.length())
            for (i in 0 until arr.length()) {
                val id = arr.optString(i, "").trim()
                if (id.isNotEmpty()) {
                    ids.add(id)
                }
            }
            SeenNewsState(
                hasBaseline = hasBaseline,
                seenIds = ids,
                lastNotifiedAtMs = lastNotifiedAtMs
            )
        } catch (_: Exception) {
            SeenNewsState()
        }
    }

    @Synchronized
    fun seedBaselineIfMissing(articles: List<NewsArticle>): Boolean {
        val current = readState()
        if (current.hasBaseline) return false
        val validIds = articles.mapNotNull { it.id.takeIf(String::isNotBlank) }
        writeState(
            SeenNewsState(
                hasBaseline = true,
                seenIds = trimBounded(validIds),
                lastNotifiedAtMs = current.lastNotifiedAtMs
            )
        )
        return true
    }

    /**
     * Evaluates newly fetched [freshArticles] against persisted baseline state and
     * records all fresh IDs inside the same atomic state update so no article can ever notify twice.
     */
    @Synchronized
    fun evaluateAndRecordDiscovery(
        freshArticles: List<NewsArticle>,
        isFromCache: Boolean,
        cachedArticlesBeforeRefresh: List<NewsArticle> = emptyList(),
        nowMs: Long = System.currentTimeMillis()
    ): NewsDiscoveryResult {
        if (isFromCache || freshArticles.isEmpty()) {
            return NewsDiscoveryResult(newArticles = emptyList(), seededBaselineOnly = false)
        }

        val current = readState()
        val workingSeen = LinkedHashSet<String>(current.seenIds)

        if (!current.hasBaseline) {
            if (cachedArticlesBeforeRefresh.isNotEmpty()) {
                cachedArticlesBeforeRefresh.forEach { cached ->
                    if (cached.id.isNotBlank()) workingSeen.add(cached.id)
                }
            } else {
                // Initial baseline run: seed all fetched items silently to avoid notification flooding.
                freshArticles.forEach { article ->
                    if (article.id.isNotBlank()) workingSeen.add(article.id)
                }
                writeState(
                    SeenNewsState(
                        hasBaseline = true,
                        seenIds = trimBounded(workingSeen),
                        lastNotifiedAtMs = current.lastNotifiedAtMs
                    )
                )
                return NewsDiscoveryResult(newArticles = emptyList(), seededBaselineOnly = true)
            }
        }

        val candidates = ArrayList<NewsArticle>()
        val candidateIds = HashSet<String>()
        for (article in freshArticles) {
            if (!isValidNotifiableArticle(article)) continue
            if (article.id !in workingSeen && candidateIds.add(article.id)) {
                candidates.add(article)
            }
        }

        freshArticles.forEach { article ->
            if (article.id.isNotBlank()) {
                workingSeen.add(article.id)
            }
        }

        writeState(
            SeenNewsState(
                hasBaseline = true,
                seenIds = trimBounded(workingSeen),
                lastNotifiedAtMs = if (candidates.isNotEmpty()) nowMs else current.lastNotifiedAtMs
            )
        )

        return NewsDiscoveryResult(
            newArticles = candidates,
            seededBaselineOnly = false
        )
    }

    @Synchronized
    fun clearState() {
        runCatching {
            if (stateFile.exists()) stateFile.delete()
        }
    }

    private fun trimBounded(ids: Collection<String>): LinkedHashSet<String> {
        if (ids.size <= MAX_TRACKED_IDS) {
            return LinkedHashSet(ids)
        }
        val list = ids.toList()
        return LinkedHashSet(list.subList(list.size - MAX_TRACKED_IDS, list.size))
    }

    private fun writeState(state: SeenNewsState) {
        runCatching {
            stateFile.parentFile?.mkdirs()
            val arr = JSONArray()
            state.seenIds.forEach { arr.put(it) }
            val root = JSONObject().apply {
                put("hasBaseline", state.hasBaseline)
                put("lastNotifiedAtMs", state.lastNotifiedAtMs)
                put("seenIds", arr)
            }
            val tmpFile = File(stateFile.parentFile, "${stateFile.name}.tmp")
            tmpFile.writeText(root.toString(), Charsets.UTF_8)
            if (stateFile.exists()) {
                stateFile.delete()
            }
            tmpFile.renameTo(stateFile)
        }
    }

    companion object {
        const val MAX_TRACKED_IDS: Int = 500

        fun isValidNotifiableArticle(article: NewsArticle): Boolean {
            return article.id.isNotBlank() &&
                article.headline.isNotBlank() &&
                article.summary.isNotBlank() &&
                article.sourceName.isNotBlank() &&
                RssFeedParser.isValidHttpUrl(article.originalUrl)
        }
    }
}

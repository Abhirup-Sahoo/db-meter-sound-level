package com.ninemoonsmusic.dbmeter.data.news

import android.content.Context
import com.ninemoonsmusic.dbmeter.BuildConfig
import com.ninemoonsmusic.dbmeter.domain.news.NewsArticle
import com.ninemoonsmusic.dbmeter.domain.news.NewsFetchOutcome
import com.ninemoonsmusic.dbmeter.domain.news.NewsSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class NewsRepositoryResult(
    val articles: List<NewsArticle>,
    val fromCache: Boolean,
    val isOfflineOrNetworkError: Boolean,
    val succeededSources: Int,
    val failedSources: Int,
    val lastUpdatedMs: Long,
    val message: String? = null,
    val newlyDiscoveredArticles: List<NewsArticle> = emptyList()
)

/**
 * Coordinates curated RSS/Atom feed loading, deduplication, duplicate-request suppression,
 * offline-capable disk caching, and new-article discovery tracking off the main thread.
 */
class SoundNewsRepository internal constructor(
    cacheFile: File,
    notificationStateFile: File,
    private val sources: List<NewsSource> = SoundNewsSourceRegistry.verifiedSources,
    private val feedFetcher: suspend (NewsSource) -> Result<String> = { src -> fetchRssOverHttps(src.feedUrl) }
) {
    constructor(
        context: Context,
        sources: List<NewsSource> = SoundNewsSourceRegistry.verifiedSources,
        feedFetcher: suspend (NewsSource) -> Result<String> = { src -> fetchRssOverHttps(src.feedUrl) }
    ) : this(
        cacheFile = File(context.filesDir, "sound_news_cache.json"),
        notificationStateFile = File(context.filesDir, "news_notification_state.json"),
        sources = sources,
        feedFetcher = feedFetcher
    )

    private val cacheManager = NewsCacheManager(cacheFile)
    private val notificationStateStore = NewsNotificationStateStore(notificationStateFile)
    private val refreshMutex = Mutex()

    suspend fun getCachedArticles(): CachedNewsSnapshot? = withContext(Dispatchers.IO) {
        val snapshot = readRelevantCache()
        if (snapshot != null && snapshot.articles.isNotEmpty()) {
            notificationStateStore.seedBaselineIfMissing(snapshot.articles)
        }
        snapshot
    }

    suspend fun findArticleById(articleId: String): NewsArticle? = withContext(Dispatchers.IO) {
        readRelevantCache()?.articles?.firstOrNull { it.id == articleId }
    }

    suspend fun loadNews(forceRefresh: Boolean): NewsRepositoryResult = withContext(Dispatchers.IO) {
        refreshMutex.withLock {
            val cached = readRelevantCache()
            if (!forceRefresh && cached != null && !cached.isExpired && cached.articles.isNotEmpty()) {
                return@withLock NewsRepositoryResult(
                    articles = cached.articles,
                    fromCache = true,
                    isOfflineOrNetworkError = false,
                    succeededSources = sources.size,
                    failedSources = 0,
                    lastUpdatedMs = cached.lastUpdatedMs
                )
            }

            val outcome = fetchAllFeeds()
            if (outcome.articles.isNotEmpty()) {
                val cachedBefore = cached?.articles.orEmpty()
                val discovery = notificationStateStore.evaluateAndRecordDiscovery(
                    freshArticles = outcome.articles,
                    isFromCache = false,
                    cachedArticlesBeforeRefresh = cachedBefore,
                    nowMs = outcome.fetchedAtMs
                )
                cacheManager.writeCache(outcome.articles, outcome.fetchedAtMs)
                return@withLock NewsRepositoryResult(
                    articles = outcome.articles,
                    fromCache = false,
                    isOfflineOrNetworkError = false,
                    succeededSources = outcome.succeededSources,
                    failedSources = outcome.failedSources,
                    lastUpdatedMs = outcome.fetchedAtMs,
                    newlyDiscoveredArticles = discovery.newArticles
                )
            }

            if (cached != null && cached.articles.isNotEmpty()) {
                return@withLock NewsRepositoryResult(
                    articles = cached.articles,
                    fromCache = true,
                    isOfflineOrNetworkError = true,
                    succeededSources = outcome.succeededSources,
                    failedSources = outcome.failedSources,
                    lastUpdatedMs = cached.lastUpdatedMs,
                    message = "Fresh news could not be loaded. Showing cached stories."
                )
            }

            NewsRepositoryResult(
                articles = emptyList(),
                fromCache = false,
                isOfflineOrNetworkError = true,
                succeededSources = outcome.succeededSources,
                failedSources = outcome.failedSources,
                lastUpdatedMs = outcome.fetchedAtMs,
                message = "Unable to load Global Sound News. Check your internet connection and try again."
            )
        }
    }

    private suspend fun fetchAllFeeds(): NewsFetchOutcome = coroutineScope {
        val nowMs = System.currentTimeMillis()
        val perSource = sources.map { source ->
            async(Dispatchers.IO) {
                withTimeoutOrNull(8500L) {
                    val rawResult = feedFetcher(source)
                    if (rawResult.isFailure) {
                        runCatching {
                            android.util.Log.w("SoundNewsRepo", "Feed failed: ${source.id} (${rawResult.exceptionOrNull()?.javaClass?.simpleName ?: "error"})")
                        }
                        null
                    } else {
                        val xml = rawResult.getOrNull().orEmpty()
                        val parsed = RssFeedParser.parse(xml, source, nowMs)
                        if (parsed.isFailure) {
                            runCatching {
                                android.util.Log.w("SoundNewsRepo", "Parse failed: ${source.id} (${parsed.exceptionOrNull()?.javaClass?.simpleName ?: "error"})")
                            }
                        }
                        parsed.getOrNull()
                    }
                }
            }
        }.awaitAll()

        var succeeded = 0
        var failed = 0
        val combined = mutableListOf<NewsArticle>()
        for (items in perSource) {
            if (items != null) {
                succeeded++
                combined.addAll(items)
            } else {
                failed++
            }
        }

        NewsFetchOutcome(
            articles = RssFeedParser.deduplicateAndSort(combined),
            succeededSources = succeeded,
            failedSources = failed,
            fetchedAtMs = nowMs
        )
    }

    private fun readRelevantCache(): CachedNewsSnapshot? = cacheManager.readCache()?.let { snapshot ->
        snapshot.copy(
            articles = RssFeedParser.deduplicateAndSort(
                snapshot.articles.filter { article ->
                    RssFeedParser.isRelevantSoundResearchStory(article.headline, article.summary)
                }
            )
        )
    }

    companion object {
        private const val CONNECT_TIMEOUT_MS = 8000
        private const val READ_TIMEOUT_MS = 10000
        private const val MAX_FEED_BYTES = 2 * 1024 * 1024 // 2 MB cap per RSS feed

        fun fetchRssOverHttps(feedUrl: String): Result<String> = runCatching {
            require(feedUrl.startsWith("https://", ignoreCase = true)) {
                "Only HTTPS feeds are permitted"
            }
            var currentUrl = feedUrl
            var redirectsRemaining = 2
            while (true) {
                val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = CONNECT_TIMEOUT_MS
                    readTimeout = READ_TIMEOUT_MS
                    instanceFollowRedirects = false
                    setRequestProperty("User-Agent", "dBMeter-Android/${BuildConfig.VERSION_NAME} (+https://github.com/Abhirup-Sahoo/db-meter-sound-level)")
                    setRequestProperty("Accept", "application/rss+xml, application/atom+xml, application/xml, text/xml")
                }
                try {
                    val code = conn.responseCode
                    if (code in 301..308 && redirectsRemaining > 0) {
                        val location = conn.getHeaderField("Location")
                            ?: error("Redirect missing Location")
                        val resolved = URL(URL(currentUrl), location).toString()
                        require(resolved.startsWith("https://", ignoreCase = true)) {
                            "Blocked insecure redirect"
                        }
                        currentUrl = resolved
                        redirectsRemaining--
                        continue
                    }
                    if (code !in 200..299) {
                        error("HTTP $code from feed")
                    }
                    val buffer = ByteArray(8192)
                    val out = ByteArrayOutputStream()
                    var total = 0
                    conn.inputStream.use { input ->
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            total += read
                            require(total <= MAX_FEED_BYTES) { "Feed exceeded max payload size" }
                            out.write(buffer, 0, read)
                        }
                    }
                    return@runCatching out.toString(Charsets.UTF_8.name())
                } finally {
                    conn.disconnect()
                }
            }
            @Suppress("UNREACHABLE_CODE")
            ""
        }
    }
}

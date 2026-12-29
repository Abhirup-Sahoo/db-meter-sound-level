package com.ninemoonsmusic.dbmeter.ui.viewmodel

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ninemoonsmusic.dbmeter.data.news.NewsRefreshWorker
import com.ninemoonsmusic.dbmeter.data.news.SoundNewsRepository
import com.ninemoonsmusic.dbmeter.domain.news.NewsArticle
import com.ninemoonsmusic.dbmeter.domain.news.NewsCategory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SoundNewsUiState(
    val allArticles: List<NewsArticle> = emptyList(),
    val selectedCategory: NewsCategory? = null,
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val isOffline: Boolean = false,
    val fromCache: Boolean = false,
    val errorMessage: String? = null,
    val lastUpdatedMs: Long = 0L,
    val succeededSources: Int = 0,
    val failedSources: Int = 0
) {
    val filteredArticles: List<NewsArticle>
        get() = if (selectedCategory == null) {
            allArticles
        } else {
            allArticles.filter { it.category == selectedCategory }
        }

    val featuredArticle: NewsArticle?
        get() = filteredArticles.firstOrNull()

    val latestArticles: List<NewsArticle>
        get() = if (filteredArticles.size > 1) filteredArticles.drop(1) else emptyList()
}

class SoundNewsViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = SoundNewsRepository(application)

    private val _uiState = MutableStateFlow(SoundNewsUiState(isLoading = true))
    val uiState: StateFlow<SoundNewsUiState> = _uiState.asStateFlow()

    private var hasInitialized = false
    private var lastManualRefreshAtMs = 0L

    fun ensureLoaded() {
        if (hasInitialized) {
            refreshIfStale()
            return
        }
        hasInitialized = true
        viewModelScope.launch(Dispatchers.IO) {
            NewsRefreshWorker.schedulePeriodicRefresh(getApplication())
            val cached = repository.getCachedArticles()
            if (cached != null && cached.articles.isNotEmpty()) {
                val ageMin = ((System.currentTimeMillis() - cached.lastUpdatedMs).coerceAtLeast(0L)) / 60_000L
                Log.i(TAG, "Loaded ${cached.articles.size} cached articles (age=${ageMin}m, expired=${cached.isExpired}, offline=${!isNetworkConnected()})")
                _uiState.update {
                    it.copy(
                        allArticles = cached.articles,
                        fromCache = true,
                        isOffline = !isNetworkConnected(),
                        isLoading = cached.isExpired,
                        lastUpdatedMs = cached.lastUpdatedMs
                    )
                }
                if (!cached.isExpired) return@launch
            } else {
                Log.i(TAG, "No cached news found; fetching feeds")
            }
            fetchInternal(forceRefresh = true)
        }
    }

    /**
     * Automatically refreshes feeds when returning to foreground or opening News if cached data
     * is older than [AUTO_REFRESH_TTL_MS] and network connectivity is available.
     */
    fun refreshIfStale() {
        val current = _uiState.value
        if (current.isLoading || current.isRefreshing) return
        if (!isNetworkConnected()) return
        val ageMs = System.currentTimeMillis() - current.lastUpdatedMs
        if (current.allArticles.isEmpty() || ageMs >= AUTO_REFRESH_TTL_MS) {
            Log.i(TAG, "Auto-refresh triggered (articles=${current.allArticles.size}, ageMin=${ageMs / 60_000L})")
            viewModelScope.launch(Dispatchers.IO) {
                fetchInternal(forceRefresh = true)
            }
        }
    }

    fun refresh() {
        val current = _uiState.value
        if (current.isRefreshing || current.isLoading) return
        val now = System.currentTimeMillis()
        if (now - lastManualRefreshAtMs < MANUAL_REFRESH_DEBOUNCE_MS) return
        lastManualRefreshAtMs = now
        _uiState.update { it.copy(isRefreshing = true) }
        viewModelScope.launch(Dispatchers.IO) {
            fetchInternal(forceRefresh = true)
        }
    }

    fun selectCategory(category: NewsCategory?) {
        _uiState.update { it.copy(selectedCategory = category) }
    }

    private suspend fun fetchInternal(forceRefresh: Boolean) {
        val hadArticles = _uiState.value.allArticles.isNotEmpty()
        _uiState.update {
            it.copy(
                isLoading = !hadArticles,
                isRefreshing = hadArticles,
                isOffline = !isNetworkConnected(),
                errorMessage = null
            )
        }
        val outcome = repository.loadNews(forceRefresh = forceRefresh)
        Log.i(TAG, "Refresh complete: articles=${outcome.articles.size}, fromCache=${outcome.fromCache}, okSources=${outcome.succeededSources}, failedSources=${outcome.failedSources}, offline=${outcome.isOfflineOrNetworkError}")
        _uiState.update {
            it.copy(
                allArticles = outcome.articles,
                isLoading = false,
                isRefreshing = false,
                isOffline = outcome.isOfflineOrNetworkError || !isNetworkConnected(),
                fromCache = outcome.fromCache,
                errorMessage = outcome.message,
                lastUpdatedMs = outcome.lastUpdatedMs,
                succeededSources = outcome.succeededSources,
                failedSources = outcome.failedSources
            )
        }
    }

    private fun isNetworkConnected(): Boolean {
        val cm = getApplication<Application>().getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val activeNetwork = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(activeNetwork) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private companion object {
        const val TAG = "SoundNewsVM"
        const val MANUAL_REFRESH_DEBOUNCE_MS = 10_000L
        const val AUTO_REFRESH_TTL_MS = 30L * 60L * 1000L
    }
}

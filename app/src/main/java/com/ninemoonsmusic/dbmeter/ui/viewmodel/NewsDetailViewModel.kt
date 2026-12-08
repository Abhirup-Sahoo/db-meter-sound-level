package com.ninemoonsmusic.dbmeter.ui.viewmodel

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ninemoonsmusic.dbmeter.data.news.RssFeedParser
import com.ninemoonsmusic.dbmeter.data.news.SoundNewsRepository
import com.ninemoonsmusic.dbmeter.domain.news.NewsArticle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class NewsDetailUiState(
    val article: NewsArticle? = null,
    val isLoading: Boolean = false,
    val openErrorMessage: String? = null
)

class NewsDetailViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = SoundNewsRepository(application)

    private val _uiState = MutableStateFlow(NewsDetailUiState())
    val uiState: StateFlow<NewsDetailUiState> = _uiState.asStateFlow()

    fun setArticle(article: NewsArticle) {
        _uiState.value = NewsDetailUiState(article = article, isLoading = false, openErrorMessage = null)
    }

    fun loadArticleById(articleId: String) {
        if (_uiState.value.article?.id == articleId) return
        _uiState.value = _uiState.value.copy(isLoading = true, openErrorMessage = null)
        viewModelScope.launch {
            val found = repository.findArticleById(articleId)
            _uiState.value = NewsDetailUiState(article = found, isLoading = false)
        }
    }

    fun clearOpenError() {
        _uiState.value = _uiState.value.copy(openErrorMessage = null)
    }

    fun openOriginalArticle(context: Context, rawUrl: String): Boolean {
        if (!RssFeedParser.isValidHttpUrl(rawUrl)) {
            _uiState.value = _uiState.value.copy(
                openErrorMessage = "This article link is malformed and cannot be opened."
            )
            return false
        }
        return try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(rawUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            _uiState.value = _uiState.value.copy(
                openErrorMessage = "No browser app is available to open the article link."
            )
            false
        }
    }
}

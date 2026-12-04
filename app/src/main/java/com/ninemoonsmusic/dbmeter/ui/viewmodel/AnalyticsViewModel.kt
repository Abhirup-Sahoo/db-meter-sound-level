package com.ninemoonsmusic.dbmeter.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ninemoonsmusic.dbmeter.data.preferences.UserPreferencesRepository
import com.ninemoonsmusic.dbmeter.data.repository.NoiseAnalyticsRepository
import com.ninemoonsmusic.dbmeter.data.repository.SavedSessionRepository
import com.ninemoonsmusic.dbmeter.domain.analytics.NoiseStatisticsCalculator
import com.ninemoonsmusic.dbmeter.domain.model.MeasurementSample
import com.ninemoonsmusic.dbmeter.domain.model.NoiseAnalyticsSummary
import com.ninemoonsmusic.dbmeter.domain.model.SavedSession
import com.ninemoonsmusic.dbmeter.domain.model.UserPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AnalyticsUiState(
    val selectedSessionId: String? = null, // null = Live Session
    val selectedSavedSession: SavedSession? = null,
    val selectedSavedSamples: List<MeasurementSample> = emptyList(),
    val selectedSavedSummary: NoiseAnalyticsSummary? = null,
    val compareSession: SavedSession? = null
)

class AnalyticsViewModel(application: Application) : AndroidViewModel(application) {

    private val analyticsRepository = NoiseAnalyticsRepository.getInstance()
    private val savedSessionRepository = SavedSessionRepository(application)
    private val preferencesRepository = UserPreferencesRepository(application)

    val liveSummary: StateFlow<NoiseAnalyticsSummary> = analyticsRepository.liveSummary
    val liveSamples: StateFlow<List<MeasurementSample>> = analyticsRepository.liveSamples
    val savedSessions: StateFlow<List<SavedSession>> = savedSessionRepository.savedSessionsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val preferences: StateFlow<UserPreferences> = preferencesRepository.userPreferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPreferences())

    private val _uiState = MutableStateFlow(AnalyticsUiState())
    val uiState: StateFlow<AnalyticsUiState> = _uiState.asStateFlow()

    fun selectLiveSession() {
        _uiState.update {
            it.copy(
                selectedSessionId = null,
                selectedSavedSession = null,
                selectedSavedSamples = emptyList(),
                selectedSavedSummary = null
            )
        }
    }

    fun selectSavedSession(session: SavedSession) {
        viewModelScope.launch {
            val samples = savedSessionRepository.readSessionSamples(session.id)
            val summary = if (samples.isNotEmpty()) {
                NoiseStatisticsCalculator.calculate(samples, session.peakDb)
            } else {
                NoiseAnalyticsSummary(
                    laeqDb = session.laeqDb,
                    lmaxDb = session.maxDb,
                    lminDb = session.minDb,
                    l10Db = session.l10Db,
                    l50Db = session.l50Db,
                    l90Db = session.l90Db,
                    averageDb = session.avgDb,
                    peakDb = session.peakDb ?: session.maxDb,
                    durationMs = session.durationSeconds * 1000L,
                    sampleCount = session.sampleCount,
                    validSampleCount = samples.size
                )
            }
            _uiState.update {
                it.copy(
                    selectedSessionId = session.id,
                    selectedSavedSession = session,
                    selectedSavedSamples = samples,
                    selectedSavedSummary = summary
                )
            }
        }
    }

    fun setComparisonSession(session: SavedSession?) {
        _uiState.update { it.copy(compareSession = session) }
    }
}

package com.ninemoonsmusic.dbmeter.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ninemoonsmusic.dbmeter.data.repository.HistoryPeriod
import com.ninemoonsmusic.dbmeter.data.repository.HistoryWindowStats
import com.ninemoonsmusic.dbmeter.data.repository.SavedSessionRepository
import com.ninemoonsmusic.dbmeter.data.repository.SoundHistoryRepository
import com.ninemoonsmusic.dbmeter.domain.model.HistorySample
import com.ninemoonsmusic.dbmeter.domain.model.SavedSession
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class HistoryUiState(
    val selectedPeriod: HistoryPeriod = HistoryPeriod.ONE_MINUTE,
    val samples: List<HistorySample> = emptyList(),
    val stats: HistoryWindowStats = HistoryWindowStats(),
    val selectedSessionDetails: SavedSession? = null
)

class HistoryViewModel(application: Application) : AndroidViewModel(application) {

    private val soundHistoryRepository = SoundHistoryRepository.getInstance()
    private val savedSessionRepository = SavedSessionRepository(application)

    private val _uiState = MutableStateFlow(HistoryUiState())
    val uiState: StateFlow<HistoryUiState> = _uiState.asStateFlow()

    val savedSessions: StateFlow<List<SavedSession>> = savedSessionRepository.savedSessionsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            soundHistoryRepository.updateTrigger.collect {
                refreshWindowData()
            }
        }
    }

    fun setPeriod(period: HistoryPeriod) {
        _uiState.update { it.copy(selectedPeriod = period) }
        refreshWindowData()
    }

    private fun refreshWindowData() {
        val period = _uiState.value.selectedPeriod
        val samples = soundHistoryRepository.getSamplesForWindow(period.seconds)
        val stats = soundHistoryRepository.getStatsForWindow(period.seconds)
        _uiState.update { it.copy(samples = samples, stats = stats) }
    }

    fun selectSessionDetails(session: SavedSession?) {
        _uiState.update { it.copy(selectedSessionDetails = session) }
    }

    fun deleteSession(sessionId: String) {
        viewModelScope.launch {
            savedSessionRepository.deleteSession(sessionId)
            if (_uiState.value.selectedSessionDetails?.id == sessionId) {
                _uiState.update { it.copy(selectedSessionDetails = null) }
            }
        }
    }

    fun clearHistory() {
        soundHistoryRepository.clear()
        refreshWindowData()
    }

    fun clearAllSavedSessions() {
        viewModelScope.launch {
            savedSessionRepository.clearAllSessions()
            _uiState.update { it.copy(selectedSessionDetails = null) }
        }
    }
}

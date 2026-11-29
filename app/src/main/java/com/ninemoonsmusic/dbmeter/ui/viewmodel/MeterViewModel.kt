package com.ninemoonsmusic.dbmeter.ui.viewmodel

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ninemoonsmusic.dbmeter.data.audio.AudioCaptureService
import com.ninemoonsmusic.dbmeter.data.audio.AudioMeterState
import com.ninemoonsmusic.dbmeter.data.preferences.UserPreferencesRepository
import com.ninemoonsmusic.dbmeter.data.repository.SavedSessionRepository
import com.ninemoonsmusic.dbmeter.data.repository.SoundHistoryRepository
import com.ninemoonsmusic.dbmeter.domain.alert.AlertDetector
import com.ninemoonsmusic.dbmeter.domain.model.NoiseCategory
import com.ninemoonsmusic.dbmeter.domain.model.SavedSession
import com.ninemoonsmusic.dbmeter.domain.model.SoundReading
import com.ninemoonsmusic.dbmeter.domain.model.UserPreferences
import com.ninemoonsmusic.dbmeter.util.VibrationHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MeterUiState(
    val meterState: AudioMeterState = AudioMeterState.IDLE,
    val reading: SoundReading = SoundReading(),
    val graphHistory: List<Float> = emptyList(),
    val userPreferences: UserPreferences = UserPreferences(),
    val errorMessage: String? = null,
    val isAlertActive: Boolean = false,
    val alertMessage: String? = null,
    val elapsedSeconds: Long = 0L,
    val sessionSavedMessage: String? = null
)

class MeterViewModel(application: Application) : AndroidViewModel(application) {

    private val audioService = AudioCaptureService()
    private val preferencesRepository = UserPreferencesRepository(application)
    val savedSessionRepository = SavedSessionRepository(application)
    val soundHistoryRepository = SoundHistoryRepository.getInstance()
    private val alertDetector = AlertDetector(debouncePeriodMs = 500L)

    private val _uiState = MutableStateFlow(MeterUiState())
    val uiState: StateFlow<MeterUiState> = _uiState.asStateFlow()

    private var minDbSession: Float = Float.MAX_VALUE
    private var maxDbSession: Float = 0.0f
    private var sumDbSession: Double = 0.0
    private var countDbSession: Long = 0L

    private var sessionStartTimeMs: Long = 0L
    private var accumulatedDurationSeconds: Long = 0L
    private var lastResumeTimeMs: Long = 0L

    private val maxGraphPoints = 120
    private val historyPoints = ArrayDeque<Float>(maxGraphPoints)
    private var cachedGraphHistory: List<Float> = emptyList()
    private var lastGraphSampleTimeMs: Long = 0L
    private var lastHistory1HzSampleTimeMs: Long = 0L

    init {
        viewModelScope.launch {
            preferencesRepository.userPreferencesFlow.collect { prefs ->
                audioService.setCalibrationOffset(prefs.calibrationOffset)
                audioService.setResponseSpeed(prefs.responseSpeed)
                _uiState.update { it.copy(userPreferences = prefs) }
            }
        }

        viewModelScope.launch {
            audioService.meterState.collect { state ->
                _uiState.update { it.copy(meterState = state) }
            }
        }

        viewModelScope.launch {
            audioService.errorFlow.collect { error ->
                _uiState.update { it.copy(errorMessage = error.message) }
            }
        }

        viewModelScope.launch {
            audioService.dbFlow.collect { db ->
                updateMetrics(db)
            }
        }
    }

    private fun updateMetrics(currentDb: Float) {
        val now = SystemClock.elapsedRealtime()

        if (sessionStartTimeMs == 0L) {
            sessionStartTimeMs = now
            lastResumeTimeMs = now
        }

        if (currentDb < minDbSession) minDbSession = currentDb
        if (currentDb > maxDbSession) maxDbSession = currentDb
        sumDbSession += currentDb.toDouble()
        countDbSession++

        val avgDb = (sumDbSession / countDbSession).toFloat()
        val category = NoiseCategory.fromDb(currentDb)
        val reading = SoundReading(
            currentDb = currentDb,
            minDb = if (minDbSession == Float.MAX_VALUE) 0.0f else minDbSession,
            maxDb = maxDbSession,
            avgDb = avgDb,
            timestampMs = System.currentTimeMillis(),
            category = category
        )

        // 10 Hz graph history points (~100ms)
        if (now - lastGraphSampleTimeMs >= 100L) {
            lastGraphSampleTimeMs = now
            if (historyPoints.size >= maxGraphPoints) {
                historyPoints.removeFirst()
            }
            historyPoints.addLast(currentDb)
            cachedGraphHistory = historyPoints.toList()
        }

        // 1 Hz sound history repository (~1000ms)
        if (now - lastHistory1HzSampleTimeMs >= 1000L) {
            lastHistory1HzSampleTimeMs = now
            soundHistoryRepository.addSample(currentDb)
        }

        val prefs = _uiState.value.userPreferences
        val alertEvent = alertDetector.processReading(
            currentDb = currentDb,
            thresholdDb = prefs.alertThresholdDb,
            alertEnabled = prefs.alertEnabled,
            vibrationEnabled = prefs.alertVibrationEnabled,
            cooldownSeconds = prefs.alertCooldownSeconds
        )

        if (alertEvent.shouldVibrate) {
            VibrationHelper.vibrateAlert(getApplication())
        }

        val currentSessionDuration = accumulatedDurationSeconds + (now - lastResumeTimeMs) / 1000L

        _uiState.update { current ->
            current.copy(
                reading = reading,
                graphHistory = cachedGraphHistory,
                isAlertActive = alertEvent.isAlertActive,
                alertMessage = if (alertEvent.isAlertActive) {
                    "Alert: Sound level exceeded %.1f dB threshold!".format(prefs.alertThresholdDb)
                } else null,
                elapsedSeconds = currentSessionDuration
            )
        }
    }

    fun startMeasuring() {
        if (_uiState.value.meterState == AudioMeterState.RUNNING) return
        lastResumeTimeMs = SystemClock.elapsedRealtime()
        audioService.start(viewModelScope)
    }

    fun pauseMeasuring() {
        if (_uiState.value.meterState != AudioMeterState.RUNNING) return
        val now = SystemClock.elapsedRealtime()
        accumulatedDurationSeconds += (now - lastResumeTimeMs) / 1000L
        audioService.pause()
    }

    fun resetStatistics() {
        audioService.stop()
        minDbSession = Float.MAX_VALUE
        maxDbSession = 0.0f
        sumDbSession = 0.0
        countDbSession = 0L
        sessionStartTimeMs = 0L
        accumulatedDurationSeconds = 0L
        lastResumeTimeMs = 0L
        historyPoints.clear()
        cachedGraphHistory = emptyList()
        alertDetector.reset()

        _uiState.update {
            it.copy(
                reading = SoundReading(),
                graphHistory = emptyList(),
                isAlertActive = false,
                alertMessage = null,
                elapsedSeconds = 0L,
                errorMessage = null
            )
        }
    }

    fun saveCurrentSession(sessionName: String, notes: String) {
        viewModelScope.launch {
            val state = _uiState.value
            val duration = state.elapsedSeconds
            val minDb = state.reading.minDb
            val avgDb = state.reading.avgDb
            val maxDb = state.reading.maxDb

            val session = SavedSession(
                name = sessionName.ifBlank { "Session" },
                durationSeconds = duration,
                minDb = minDb,
                avgDb = avgDb,
                maxDb = maxDb,
                notes = notes
            )
            savedSessionRepository.saveSession(session)
            _uiState.update { it.copy(sessionSavedMessage = "Session saved successfully") }
        }
    }

    fun clearSessionSavedMessage() {
        _uiState.update { it.copy(sessionSavedMessage = null) }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun onAppPaused() {
        pauseMeasuring()
    }

    override fun onCleared() {
        super.onCleared()
        audioService.stop()
    }
}

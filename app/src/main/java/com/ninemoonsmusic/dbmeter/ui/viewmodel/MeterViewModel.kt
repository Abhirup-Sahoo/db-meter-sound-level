package com.ninemoonsmusic.dbmeter.ui.viewmodel

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ninemoonsmusic.dbmeter.data.audio.AudioCaptureManager
import com.ninemoonsmusic.dbmeter.data.audio.AudioMeasurementPacket
import com.ninemoonsmusic.dbmeter.data.audio.AudioMeterState
import com.ninemoonsmusic.dbmeter.data.preferences.UserPreferencesRepository
import com.ninemoonsmusic.dbmeter.data.repository.NoiseAnalyticsRepository
import com.ninemoonsmusic.dbmeter.data.repository.SavedSessionRepository
import com.ninemoonsmusic.dbmeter.data.repository.SoundHistoryRepository
import com.ninemoonsmusic.dbmeter.domain.alert.AlertDetector
import com.ninemoonsmusic.dbmeter.domain.model.MeasurementSample
import com.ninemoonsmusic.dbmeter.domain.model.NoiseCategory
import com.ninemoonsmusic.dbmeter.domain.model.SavedSession
import com.ninemoonsmusic.dbmeter.domain.model.SoundReading
import com.ninemoonsmusic.dbmeter.domain.model.UserPreferences
import com.ninemoonsmusic.dbmeter.util.VibrationHelper
import com.ninemoonsmusic.dbmeter.widget.SoundWidgetState
import com.ninemoonsmusic.dbmeter.widget.SoundWidgetUpdater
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
    val sessionSavedMessage: String? = null,
    val isSavingSession: Boolean = false,
    val isSessionSaved: Boolean = false,
    val sampleRateHz: Int = 44100
)

class MeterViewModel(application: Application) : AndroidViewModel(application) {

    private val audioManager = AudioCaptureManager.getInstance()
    private val preferencesRepository = UserPreferencesRepository(application)
    val savedSessionRepository = SavedSessionRepository(application)
    val soundHistoryRepository = SoundHistoryRepository.getInstance()
    val analyticsRepository = NoiseAnalyticsRepository.getInstance()
    private val alertDetector = AlertDetector(debouncePeriodMs = 500L)

    private val _uiState = MutableStateFlow(MeterUiState())
    val uiState: StateFlow<MeterUiState> = _uiState.asStateFlow()

    private var minDbSession: Float = Float.MAX_VALUE
    private var maxDbSession: Float = 0.0f
    private var sumDbSession: Double = 0.0
    private var countDbSession: Long = 0L
    private var lastSavedFingerprint: String? = null

    private var sessionStartTimeMs: Long = 0L
    private var accumulatedDurationMs: Long = 0L
    private var lastResumeTimeMs: Long = 0L

    private val maxGraphPoints = 120
    private val historyPoints = ArrayDeque<Float>(maxGraphPoints)
    private var cachedGraphHistory: List<Float> = emptyList()
    private var lastGraphSampleTimeMs: Long = 0L
    private var lastHistory1HzSampleTimeMs: Long = 0L
    private var lastAnalyticsSampleTimeMs: Long = 0L
    private var accumulatedAnalyticsIntervalMs: Long = 0L

    init {
        viewModelScope.launch {
            preferencesRepository.userPreferencesFlow.collect { prefs ->
                audioManager.setCalibrationOffset(prefs.calibrationOffset)
                audioManager.setResponseSpeed(prefs.responseSpeed)
                audioManager.setWeightingMode(prefs.weightingMode)
                _uiState.update { it.copy(userPreferences = prefs) }
            }
        }

        viewModelScope.launch {
            audioManager.meterState.collect { state ->
                _uiState.update { it.copy(meterState = state) }
                publishWidgetSnapshot(forceImmediate = true)
            }
        }

        viewModelScope.launch {
            audioManager.sampleRateHz.collect { rate ->
                _uiState.update { it.copy(sampleRateHz = rate) }
            }
        }

        viewModelScope.launch {
            audioManager.errorFlow.collect { error ->
                _uiState.update { it.copy(errorMessage = error.message) }
                publishWidgetSnapshot(forceImmediate = true)
            }
        }

        viewModelScope.launch {
            audioManager.measurementFlow.collect { packet ->
                updateMetrics(packet)
            }
        }
    }

    private fun updateMetrics(packet: AudioMeasurementPacket) {
        val currentDb = packet.smoothedDb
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
            timestampMs = packet.timestampMs,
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

        // 1 Hz rolling history repository
        if (now - lastHistory1HzSampleTimeMs >= 1000L) {
            lastHistory1HzSampleTimeMs = now
            soundHistoryRepository.addSample(currentDb)
        }

        val currentSessionDurationMs =
            accumulatedDurationMs + (now - lastResumeTimeMs).coerceAtLeast(0L)

        // ~4 Hz energy-weighted sample capture for Analytics & PDF/CSV exports
        accumulatedAnalyticsIntervalMs += packet.intervalMs
        if (now - lastAnalyticsSampleTimeMs >= 250L || lastAnalyticsSampleTimeMs == 0L) {
            lastAnalyticsSampleTimeMs = now
            val interval = accumulatedAnalyticsIntervalMs.coerceAtLeast(10L)
            accumulatedAnalyticsIntervalMs = 0L
            analyticsRepository.recordSample(
                sample = MeasurementSample(
                    timestampMs = packet.timestampMs,
                    elapsedTimeMs = currentSessionDurationMs,
                    db = currentDb,
                    sampleIntervalMs = interval,
                    calibrationOffset = packet.calibrationOffset,
                    responseSpeedName = packet.responseSpeed.displayName,
                    weightingModeCode = packet.weightingMode.code
                ),
                instantaneousPeakDb = packet.instantaneousDb
            )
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

        val currentSessionDuration = currentSessionDurationMs / 1000L

        _uiState.update { current ->
            current.copy(
                reading = reading,
                graphHistory = cachedGraphHistory,
                isAlertActive = alertEvent.isAlertActive,
                alertMessage = if (alertEvent.isAlertActive) {
                    "Alert: Sound level exceeded %.1f dB threshold!".format(prefs.alertThresholdDb)
                } else null,
                elapsedSeconds = currentSessionDuration,
                isSessionSaved = false
            )
        }

        publishWidgetSnapshot(forceImmediate = false)
    }

    fun startMeasuring() {
        if (_uiState.value.meterState == AudioMeterState.RUNNING) return
        lastResumeTimeMs = SystemClock.elapsedRealtime()
        lastAnalyticsSampleTimeMs = 0L
        accumulatedAnalyticsIntervalMs = 0L
        audioManager.start(viewModelScope)
    }

    fun pauseMeasuring() {
        if (_uiState.value.meterState != AudioMeterState.RUNNING) return
        val now = SystemClock.elapsedRealtime()
        accumulatedDurationMs += (now - lastResumeTimeMs).coerceAtLeast(0L)
        audioManager.pause()
        analyticsRepository.publishLatestSummary()
        publishWidgetSnapshot(forceImmediate = true)
    }

    fun stopMeasuring() {
        val meterState = _uiState.value.meterState
        if (meterState != AudioMeterState.RUNNING && meterState != AudioMeterState.PAUSED) return
        if (meterState == AudioMeterState.RUNNING) {
            val now = SystemClock.elapsedRealtime()
            accumulatedDurationMs += (now - lastResumeTimeMs).coerceAtLeast(0L)
        }
        lastResumeTimeMs = 0L
        audioManager.stop()
        analyticsRepository.publishLatestSummary()
        publishWidgetSnapshot(forceImmediate = true)
    }

    fun resetStatistics() {
        audioManager.stop()
        minDbSession = Float.MAX_VALUE
        maxDbSession = 0.0f
        sumDbSession = 0.0
        countDbSession = 0L
        sessionStartTimeMs = 0L
        accumulatedDurationMs = 0L
        lastResumeTimeMs = 0L
        lastGraphSampleTimeMs = 0L
        lastHistory1HzSampleTimeMs = 0L
        lastAnalyticsSampleTimeMs = 0L
        accumulatedAnalyticsIntervalMs = 0L
        historyPoints.clear()
        cachedGraphHistory = emptyList()
        alertDetector.reset()
        analyticsRepository.resetSession()
        lastSavedFingerprint = null

        _uiState.update {
            it.copy(
                reading = SoundReading(),
                graphHistory = emptyList(),
                isAlertActive = false,
                alertMessage = null,
                elapsedSeconds = 0L,
                errorMessage = null,
                isSavingSession = false,
                isSessionSaved = false
            )
        }
        publishWidgetSnapshot(forceImmediate = true)
    }

    fun saveCurrentSession(sessionName: String, notes: String) {
        val stateSnapshot = _uiState.value
        val summary = analyticsRepository.getCurrentSummary()
        val duration = maxOf(stateSnapshot.elapsedSeconds, summary.durationMs / 1000L)
        val effectiveMin = if (summary.validSampleCount > 0) summary.lminDb else stateSnapshot.reading.minDb
        val effectiveAvg = if (summary.validSampleCount > 0) summary.averageDb else stateSnapshot.reading.avgDb
        val effectiveMax = if (summary.validSampleCount > 0) summary.lmaxDb else stateSnapshot.reading.maxDb
        val effectiveSamples = maxOf(countDbSession, summary.validSampleCount.toLong())
        val fingerprint = com.ninemoonsmusic.dbmeter.ui.components.OpticInteractionPolicy.buildSessionFingerprint(
            sampleCount = effectiveSamples,
            durationSeconds = duration.toInt(),
            minDb = effectiveMin,
            avgDb = effectiveAvg,
            maxDb = effectiveMax
        )

        if (!com.ninemoonsmusic.dbmeter.ui.components.OpticInteractionPolicy.canSaveSessionSnapshot(
                sampleCount = effectiveSamples,
                isCurrentlySaving = stateSnapshot.isSavingSession,
                lastSavedFingerprint = lastSavedFingerprint,
                currentFingerprint = fingerprint
            )
        ) {
            if (lastSavedFingerprint == fingerprint && stateSnapshot.isSessionSaved) {
                _uiState.update { it.copy(sessionSavedMessage = "Current session is already saved") }
            }
            return
        }

        _uiState.update { it.copy(isSavingSession = true) }
        viewModelScope.launch {
            try {
                val samples = analyticsRepository.getCurrentSamplesSnapshot()
                val session = SavedSession(
                    name = sessionName.ifBlank { "Session" },
                    durationSeconds = duration,
                    minDb = effectiveMin,
                    avgDb = effectiveAvg,
                    maxDb = effectiveMax,
                    notes = notes,
                    laeqDb = summary.laeqDb,
                    l10Db = summary.l10Db,
                    l50Db = summary.l50Db,
                    l90Db = summary.l90Db,
                    peakDb = summary.peakDb.takeIf { it > 0f },
                    sampleCount = samples.size,
                    calibrationOffsetDb = stateSnapshot.userPreferences.calibrationOffset,
                    responseSpeedName = stateSnapshot.userPreferences.responseSpeed.displayName,
                    weightingModeCode = stateSnapshot.userPreferences.weightingMode.code,
                    hasTimeSeries = samples.isNotEmpty()
                )
                savedSessionRepository.saveSession(session, samples)
                lastSavedFingerprint = fingerprint
                _uiState.update {
                    it.copy(
                        isSavingSession = false,
                        isSessionSaved = true,
                        sessionSavedMessage = "Session saved successfully"
                    )
                }
                publishWidgetSnapshot(forceImmediate = true)
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isSavingSession = false,
                        isSessionSaved = false,
                        errorMessage = "Could not save session: ${e.localizedMessage ?: "Storage error"}"
                    )
                }
            }
        }
    }

    fun clearSessionSavedMessage() {
        _uiState.update { it.copy(sessionSavedMessage = null) }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun notifyMicPermissionMissingForWidget() {
        viewModelScope.launch {
            val state = _uiState.value
            SoundWidgetUpdater.publishSnapshot(
                context = getApplication(),
                state = SoundWidgetState(
                    latestDb = state.reading.currentDb,
                    minDb = state.reading.minDb,
                    avgDb = state.reading.avgDb,
                    maxDb = state.reading.maxDb,
                    laeqDb = analyticsRepository.liveSummary.value.laeqDb,
                    categoryTitle = state.reading.category.title,
                    meterStatus = "PERMISSION_REQUIRED",
                    lastUpdatedMs = System.currentTimeMillis(),
                    trendPoints = state.graphHistory.takeLast(18),
                    hideMeasurements = state.userPreferences.hideWidgetMeasurements,
                    weightingModeCode = state.userPreferences.weightingMode.code
                ),
                forceImmediate = true
            )
        }
    }

    private fun publishWidgetSnapshot(forceImmediate: Boolean) {
        val state = _uiState.value
        val summary = analyticsRepository.liveSummary.value
        viewModelScope.launch {
            SoundWidgetUpdater.publishSnapshot(
                context = getApplication(),
                state = SoundWidgetState(
                    latestDb = state.reading.currentDb,
                    minDb = state.reading.minDb,
                    avgDb = state.reading.avgDb,
                    maxDb = state.reading.maxDb,
                    laeqDb = summary.laeqDb,
                    categoryTitle = state.reading.category.title,
                    meterStatus = state.meterState.name,
                    lastUpdatedMs = if (state.reading.timestampMs > 0L) state.reading.timestampMs else System.currentTimeMillis(),
                    trendPoints = state.graphHistory.takeLast(18),
                    hideMeasurements = state.userPreferences.hideWidgetMeasurements,
                    weightingModeCode = state.userPreferences.weightingMode.code
                ),
                forceImmediate = forceImmediate
            )
        }
    }

    fun onAppPaused() {
        pauseMeasuring()
    }

    override fun onCleared() {
        super.onCleared()
        audioManager.stop()
    }
}

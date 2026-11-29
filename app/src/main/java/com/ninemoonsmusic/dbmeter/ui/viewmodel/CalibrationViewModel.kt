package com.ninemoonsmusic.dbmeter.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ninemoonsmusic.dbmeter.data.audio.AudioCaptureService
import com.ninemoonsmusic.dbmeter.data.preferences.UserPreferencesRepository
import com.ninemoonsmusic.dbmeter.domain.model.NoiseCategory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CalibrationUiState(
    val currentDb: Float = 0.0f,
    val offsetDb: Float = 0.0f,
    val savedOffsetDb: Float = 0.0f,
    val isTesting: Boolean = false,
    val category: NoiseCategory = NoiseCategory.VERY_QUIET,
    val saveSuccess: Boolean = false
)

class CalibrationViewModel(application: Application) : AndroidViewModel(application) {

    private val audioService = AudioCaptureService()
    private val preferencesRepository = UserPreferencesRepository(application)

    private val _uiState = MutableStateFlow(CalibrationUiState())
    val uiState: StateFlow<CalibrationUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            preferencesRepository.userPreferencesFlow
                .map { it.calibrationOffset }
                .distinctUntilChanged()
                .collect { savedOffset ->
                    audioService.setCalibrationOffset(savedOffset)
                    _uiState.update {
                        it.copy(
                            offsetDb = savedOffset,
                            savedOffsetDb = savedOffset
                        )
                    }
                }
        }

        viewModelScope.launch {
            audioService.dbFlow.collect { db ->
                _uiState.update {
                    it.copy(
                        currentDb = db,
                        category = NoiseCategory.fromDb(db)
                    )
                }
            }
        }
    }

    fun setOffset(offset: Float) {
        val clamped = offset.coerceIn(-30.0f, 30.0f)
        audioService.setCalibrationOffset(clamped)
        _uiState.update { it.copy(offsetDb = clamped, saveSuccess = false) }
    }

    fun adjustOffset(delta: Float) {
        val newOffset = (_uiState.value.offsetDb + delta).coerceIn(-30.0f, 30.0f)
        setOffset(newOffset)
    }

    fun saveCalibration() {
        viewModelScope.launch {
            val offsetToSave = _uiState.value.offsetDb
            preferencesRepository.updateCalibrationOffset(offsetToSave)
            _uiState.update {
                it.copy(savedOffsetDb = offsetToSave, saveSuccess = true)
            }
        }
    }

    fun resetCalibration() {
        setOffset(0.0f)
    }

    fun startTest() {
        if (_uiState.value.isTesting) return
        audioService.start(viewModelScope)
        _uiState.update { it.copy(isTesting = true) }
    }

    fun stopTest() {
        if (!_uiState.value.isTesting) return
        audioService.stop()
        _uiState.update { it.copy(isTesting = false, currentDb = 0.0f) }
    }

    override fun onCleared() {
        super.onCleared()
        audioService.stop()
    }
}

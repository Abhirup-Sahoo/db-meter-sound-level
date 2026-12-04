package com.ninemoonsmusic.dbmeter.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ninemoonsmusic.dbmeter.data.audio.AudioCaptureManager
import com.ninemoonsmusic.dbmeter.data.audio.AudioMeterState
import com.ninemoonsmusic.dbmeter.data.audio.FrequencyAnalyzer
import com.ninemoonsmusic.dbmeter.data.audio.SpectrumSnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class FrequencyAnalyzerUiState(
    val selectedCursorFreqHz: Float? = null
)

class FrequencyAnalyzerViewModel(application: Application) : AndroidViewModel(application) {

    private val audioManager = AudioCaptureManager.getInstance()

    val spectrum: StateFlow<SpectrumSnapshot> = audioManager.spectrumFlow
    val fftSize: StateFlow<Int> = audioManager.fftSize
    val isFrozen: StateFlow<Boolean> = audioManager.isSpectrumFrozen
    val sampleRateHz: StateFlow<Int> = audioManager.sampleRateHz
    val meterState: StateFlow<AudioMeterState> = audioManager.meterState

    private val _uiState = MutableStateFlow(FrequencyAnalyzerUiState())
    val uiState: StateFlow<FrequencyAnalyzerUiState> = _uiState.asStateFlow()

    fun onScreenVisible(visible: Boolean) {
        audioManager.setAnalyzerActive(visible)
    }

    fun startAudioCapture() {
        if (meterState.value != AudioMeterState.RUNNING) {
            audioManager.start(viewModelScope)
        }
    }

    fun pauseAudioCapture() {
        if (meterState.value == AudioMeterState.RUNNING) {
            audioManager.pause()
        }
    }

    fun setFftSize(size: Int) {
        audioManager.setFftSize(size)
    }

    fun toggleFreeze() {
        audioManager.setSpectrumFrozen(!isFrozen.value)
    }

    fun setCursorFrequency(freqHz: Float?) {
        _uiState.update { it.copy(selectedCursorFreqHz = freqHz) }
    }

    fun availableFftSizes(sampleRate: Int): List<Int> =
        FrequencyAnalyzer.practicalFftSizesForSampleRate(sampleRate)
}

package com.ninemoonsmusic.dbmeter.data.audio

import com.ninemoonsmusic.dbmeter.domain.model.ResponseSpeed
import com.ninemoonsmusic.dbmeter.domain.model.WeightingMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Coordinates the single application-wide [AudioCaptureService] and optional [FrequencyAnalyzer]
 * consumer so multiple screens (Meter, Analytics, FFT Analyzer) never open duplicate AudioRecord streams.
 */
class AudioCaptureManager private constructor() {

    private val audioService = AudioCaptureService()
    private val frequencyAnalyzer = FrequencyAnalyzer()
    private val dspScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val meterState: StateFlow<AudioMeterState> = audioService.meterState
    val sampleRateHz: StateFlow<Int> = audioService.sampleRateHz
    val dbFlow: SharedFlow<Float> = audioService.dbFlow
    val measurementFlow: SharedFlow<AudioMeasurementPacket> = audioService.measurementFlow
    val errorFlow: SharedFlow<MeterError> = audioService.errorFlow

    private val _spectrumFlow = MutableStateFlow(SpectrumSnapshot())
    val spectrumFlow: StateFlow<SpectrumSnapshot> = _spectrumFlow.asStateFlow()

    private val _fftSize = MutableStateFlow(FrequencyAnalyzer.DEFAULT_FFT_SIZE)
    val fftSize: StateFlow<Int> = _fftSize.asStateFlow()

    private val _isSpectrumFrozen = MutableStateFlow(false)
    val isSpectrumFrozen: StateFlow<Boolean> = _isSpectrumFrozen.asStateFlow()

    @Volatile private var analyzerConsumerCount = 0

    init {
        dspScope.launch {
            audioService.sampleRateHz.collect { rate ->
                frequencyAnalyzer.configure(_fftSize.value, rate)
                val practical = FrequencyAnalyzer.practicalFftSizesForSampleRate(rate)
                if (_fftSize.value !in practical) {
                    _fftSize.value = practical.last()
                }
            }
        }
    }

    fun start(scope: CoroutineScope) {
        audioService.start(scope)
    }

    fun pause() {
        audioService.pause()
    }

    fun stop() {
        audioService.stop()
        frequencyAnalyzer.reset()
        if (!_isSpectrumFrozen.value) {
            _spectrumFlow.value = SpectrumSnapshot(
                sampleRateHz = audioService.sampleRateHz.value,
                fftSize = _fftSize.value,
                resolutionHz = audioService.sampleRateHz.value.toFloat() / _fftSize.value.toFloat(),
                nyquistHz = audioService.sampleRateHz.value / 2.0f,
                maxFrequencyHz = minOf(20000f, audioService.sampleRateHz.value / 2.0f)
            )
        }
    }

    fun setCalibrationOffset(offset: Float) = audioService.setCalibrationOffset(offset)

    fun setResponseSpeed(speed: ResponseSpeed) = audioService.setResponseSpeed(speed)

    fun setWeightingMode(mode: WeightingMode) = audioService.setWeightingMode(mode)

    fun setAnalyzerActive(active: Boolean) {
        if (active) {
            analyzerConsumerCount++
            audioService.setPcmListener { buffer, readSize, sampleRate ->
                if (_isSpectrumFrozen.value) return@setPcmListener
                frequencyAnalyzer.pushPcm(buffer, readSize, sampleRate)
                val snapshot = frequencyAnalyzer.computeSnapshotIfReady(minIntervalMs = 45L)
                if (snapshot != null) {
                    _spectrumFlow.value = snapshot
                }
            }
        } else {
            analyzerConsumerCount = (analyzerConsumerCount - 1).coerceAtLeast(0)
            if (analyzerConsumerCount == 0) {
                audioService.setPcmListener(null)
            }
        }
    }

    fun setFftSize(size: Int) {
        val rate = audioService.sampleRateHz.value
        val valid = if (size in FrequencyAnalyzer.practicalFftSizesForSampleRate(rate)) {
            size
        } else {
            FrequencyAnalyzer.practicalFftSizesForSampleRate(rate).last()
        }
        _fftSize.value = valid
        frequencyAnalyzer.configure(valid, rate)
    }

    fun setSpectrumFrozen(frozen: Boolean) {
        _isSpectrumFrozen.value = frozen
    }

    companion object {
        @Volatile
        private var instance: AudioCaptureManager? = null

        fun getInstance(): AudioCaptureManager =
            instance ?: synchronized(this) {
                instance ?: AudioCaptureManager().also { instance = it }
            }
    }
}

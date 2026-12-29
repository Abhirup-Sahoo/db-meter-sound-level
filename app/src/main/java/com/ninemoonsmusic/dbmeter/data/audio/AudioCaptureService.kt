package com.ninemoonsmusic.dbmeter.data.audio

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.SystemClock
import android.util.Log
import com.ninemoonsmusic.dbmeter.domain.model.ResponseSpeed
import com.ninemoonsmusic.dbmeter.domain.model.WeightingMode
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.CancellationException

data class AudioMeasurementPacket(
    val smoothedDb: Float,
    val instantaneousDb: Float,
    val calibrationOffset: Float,
    val responseSpeed: ResponseSpeed,
    val weightingMode: WeightingMode,
    val intervalMs: Long,
    val sampleRateHz: Int,
    val timestampMs: Long
)

class AudioCaptureService {

    private val lock = Any()
    private var audioRecord: AudioRecord? = null
    private var captureJob: Job? = null
    @Volatile private var captureToken: Long = 0L
    @Volatile private var calibrationOffset: Float = 0.0f
    @Volatile private var responseSpeed: ResponseSpeed = ResponseSpeed.FAST
    @Volatile private var weightingMode: WeightingMode = WeightingMode.Z_WEIGHTED
    @Volatile private var pcmListener: ((ShortArray, Int, Int) -> Unit)? = null

    private val dspEngine = AudioProcessingEngine()
    private val weightingFilter = WeightingFilter()

    private val _meterState = MutableStateFlow(AudioMeterState.IDLE)
    val meterState: StateFlow<AudioMeterState> = _meterState.asStateFlow()

    private val _sampleRateHz = MutableStateFlow(44100)
    val sampleRateHz: StateFlow<Int> = _sampleRateHz.asStateFlow()

    private val _dbFlow = MutableSharedFlow<Float>(extraBufferCapacity = 10)
    val dbFlow: SharedFlow<Float> = _dbFlow.asSharedFlow()

    private val _measurementFlow = MutableSharedFlow<AudioMeasurementPacket>(extraBufferCapacity = 16)
    val measurementFlow: SharedFlow<AudioMeasurementPacket> = _measurementFlow.asSharedFlow()

    private val _errorFlow = MutableSharedFlow<MeterError>(extraBufferCapacity = 5)
    val errorFlow: SharedFlow<MeterError> = _errorFlow.asSharedFlow()

    companion object {
        private const val TAG = "AudioCaptureService"
        private val CANDIDATE_SAMPLE_RATES = intArrayOf(44100, 48000, 22050, 16000, 8000)
        private const val CHANNEL_CONFIG = AudioFormat.CHANNEL_IN_MONO
        private const val AUDIO_FORMAT = AudioFormat.ENCODING_PCM_16BIT
    }

    fun setCalibrationOffset(offset: Float) {
        this.calibrationOffset = offset
    }

    fun setResponseSpeed(speed: ResponseSpeed) {
        this.responseSpeed = speed
    }

    fun setWeightingMode(mode: WeightingMode) {
        if (this.weightingMode != mode) {
            this.weightingMode = mode
            weightingFilter.reset()
        }
    }

    fun setPcmListener(listener: ((ShortArray, Int, Int) -> Unit)?) {
        this.pcmListener = listener
    }

    @SuppressLint("MissingPermission")
    fun start(scope: CoroutineScope) {
        synchronized(lock) {
            if (_meterState.value == AudioMeterState.RUNNING) return
            val token = ++captureToken
            stopCaptureLocked()
            captureJob = scope.launch(Dispatchers.IO) {
                runCaptureLoop(token)
            }
        }
    }

    fun pause() {
        synchronized(lock) {
            if (_meterState.value != AudioMeterState.RUNNING) return
            captureToken++
            stopCaptureLocked()
            _meterState.value = AudioMeterState.PAUSED
        }
    }

    fun stop() {
        synchronized(lock) {
            captureToken++
            stopCaptureLocked()
            dspEngine.reset(0.0f)
            weightingFilter.reset()
            _meterState.value = AudioMeterState.IDLE
        }
    }

    private fun stopCaptureLocked() {
        captureJob?.cancel()
        captureJob = null
        releaseAudioRecordSafely(audioRecord)
        audioRecord = null
    }

    private fun releaseAudioRecordSafely(record: AudioRecord?) {
        if (record == null) return
        try {
            if (record.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                record.stop()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error stopping AudioRecord", e)
        }
        try {
            record.release()
        } catch (e: Exception) {
            Log.e(TAG, "Error releasing AudioRecord", e)
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun runCaptureLoop(token: Long) {
        var record: AudioRecord? = null
        var bufferSize = 2048
        var selectedSampleRate = 44100

        for (sampleRate in CANDIDATE_SAMPLE_RATES) {
            if (!currentCoroutineContext().isActive || token != captureToken) return
            val minBufferSize = AudioRecord.getMinBufferSize(sampleRate, CHANNEL_CONFIG, AUDIO_FORMAT)
            if (minBufferSize > 0) {
                val candidateBufferSize = minBufferSize.coerceAtLeast(2048)
                val testRecord = try {
                    AudioRecord.Builder()
                        .setAudioSource(MediaRecorder.AudioSource.MIC)
                        .setAudioFormat(
                            AudioFormat.Builder()
                                .setEncoding(AUDIO_FORMAT)
                                .setSampleRate(sampleRate)
                                .setChannelMask(CHANNEL_CONFIG)
                                .build()
                        )
                        .setBufferSizeInBytes(candidateBufferSize * 2)
                        .build()
                } catch (_: Exception) {
                    AudioRecord(
                        MediaRecorder.AudioSource.MIC,
                        sampleRate,
                        CHANNEL_CONFIG,
                        AUDIO_FORMAT,
                        candidateBufferSize * 2
                    )
                }

                if (testRecord.state == AudioRecord.STATE_INITIALIZED) {
                    record = testRecord
                    bufferSize = candidateBufferSize
                    selectedSampleRate = sampleRate
                    Log.d(TAG, "Initialized AudioRecord with sampleRate: $sampleRate, buffer: $bufferSize")
                    break
                } else {
                    testRecord.release()
                }
            }
        }

        if (record == null) {
            Log.e(TAG, "AudioRecord initialization failed on all candidate sample rates")
            synchronized(lock) {
                if (token == captureToken) {
                    _meterState.value = AudioMeterState.ERROR
                }
            }
            if (token == captureToken) {
                _errorFlow.emit(MeterError.MicInitFailed)
            }
            return
        }

        try {
            val activeBeforeLock = currentCoroutineContext().isActive
            var cancelledBeforeStart = false
            synchronized(lock) {
                if (!activeBeforeLock || token != captureToken) {
                    releaseAudioRecordSafely(record)
                    record = null
                    cancelledBeforeStart = true
                } else {
                    weightingFilter.configureSampleRate(selectedSampleRate)
                    weightingFilter.reset()
                    _sampleRateHz.value = selectedSampleRate
                    audioRecord = record
                    record?.startRecording()
                    _meterState.value = AudioMeterState.RUNNING
                }
            }
            val activeRecord = record
            if (cancelledBeforeStart || activeRecord == null) return

            val buffer = ShortArray(bufferSize)
            val weightedBuffer = DoubleArray(bufferSize)
            var lastElapsedMs = SystemClock.elapsedRealtime()

            withContext(Dispatchers.IO) {
                while (currentCoroutineContext().isActive &&
                    token == captureToken &&
                    _meterState.value == AudioMeterState.RUNNING
                ) {
                    val readSize = activeRecord.read(buffer, 0, buffer.size)
                    if (readSize > 0) {
                        val nowElapsed = SystemClock.elapsedRealtime()
                        val fallbackInterval = ((readSize.toDouble() / selectedSampleRate.toDouble()) * 1000.0)
                            .toLong()
                            .coerceAtLeast(10L)
                        val deltaMs = (nowElapsed - lastElapsedMs).let {
                            if (it in 1L..2000L) it else fallbackInterval
                        }
                        lastElapsedMs = nowElapsed

                        val activeMode = weightingMode
                        val activeOffset = calibrationOffset
                        val activeSpeed = responseSpeed

                        val filteredCount = weightingFilter.process(buffer, readSize, activeMode, weightedBuffer)
                        val rms = dspEngine.calculateRms(weightedBuffer, filteredCount)
                        val instantaneousDb = dspEngine.rmsToInstantaneousDb(rms, activeOffset)
                        val smoothedDb = dspEngine.applyTimeWeighting(instantaneousDb, activeSpeed, nowElapsed)

                        pcmListener?.invoke(buffer, readSize, selectedSampleRate)

                        _dbFlow.emit(smoothedDb)
                        _measurementFlow.emit(
                            AudioMeasurementPacket(
                                smoothedDb = smoothedDb,
                                instantaneousDb = instantaneousDb,
                                calibrationOffset = activeOffset,
                                responseSpeed = activeSpeed,
                                weightingMode = activeMode,
                                intervalMs = deltaMs,
                                sampleRateHz = selectedSampleRate,
                                timestampMs = System.currentTimeMillis()
                            )
                        )
                    } else if (readSize == AudioRecord.ERROR_INVALID_OPERATION || readSize == AudioRecord.ERROR_BAD_VALUE) {
                        Log.w(TAG, "AudioRecord read error: $readSize")
                        _errorFlow.emit(MeterError.AudioReadFailed)
                        break
                    }
                }
            }
        } catch (e: SecurityException) {
            Log.e(TAG, "SecurityException: RECORD_AUDIO permission missing or revoked", e)
            synchronized(lock) {
                if (token == captureToken) {
                    _meterState.value = AudioMeterState.ERROR
                }
            }
            _errorFlow.emit(MeterError.PermissionDenied)
        } catch (_: CancellationException) {
            Log.d(TAG, "Capture coroutine cancelled normally")
        } catch (e: Exception) {
            Log.e(TAG, "Unexpected error in AudioCaptureService", e)
            synchronized(lock) {
                if (token == captureToken) {
                    _meterState.value = AudioMeterState.ERROR
                }
            }
            _errorFlow.emit(MeterError.Unknown(e.localizedMessage ?: "Audio error"))
        } finally {
            synchronized(lock) {
                if (token == captureToken) {
                    stopCaptureLocked()
                    if (_meterState.value == AudioMeterState.RUNNING) {
                        _meterState.value = AudioMeterState.IDLE
                    }
                } else if (record != null && record !== audioRecord) {
                    releaseAudioRecordSafely(record)
                }
            }
        }
    }
}

package com.ninemoonsmusic.dbmeter.data.audio

enum class AudioMeterState {
    IDLE,
    RUNNING,
    PAUSED,
    ERROR
}

sealed class MeterError(val message: String) {
    data object PermissionDenied : MeterError("Microphone permission has not been granted.")
    data object MicInitFailed : MeterError("Failed to initialize microphone hardware. Another application may be using it.")
    data object AudioReadFailed : MeterError("Audio recording hardware read error.")
    data class Unknown(val err: String) : MeterError("Unknown error: $err")
}

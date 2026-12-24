package com.wisprflowback.app.service.stt

sealed interface SttEvent {
    data object Ready : SttEvent
    data object SpeechStarted : SttEvent
    data class RmsChanged(val normalizedLevel: Float) : SttEvent
    data class PartialResult(val text: String) : SttEvent
    data class FinalResult(val text: String, val isOffline: Boolean) : SttEvent
    data class Error(val code: Int, val message: String, val recoverable: Boolean) : SttEvent
}

interface SttEngine {
    val name: String
    val supportsOffline: Boolean
    fun isAvailable(): Boolean
    fun startListening(
        languageTag: String,
        preferOffline: Boolean,
        allowCodeSwitching: Boolean,
        listener: (SttEvent) -> Unit
    )
    fun stopListening()
    fun cancel()
    fun release()
}

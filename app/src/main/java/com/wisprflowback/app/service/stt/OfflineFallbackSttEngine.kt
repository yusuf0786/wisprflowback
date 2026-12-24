package com.wisprflowback.app.service.stt

import android.content.Context

/**
 * Extension point for bundling Vosk or whisper.cpp offline models in a future
 * release without modifying the overlay or service orchestration code.
 */
class OfflineFallbackSttEngine(
    private val delegate: AndroidSpeechRecognizerEngine
) : SttEngine {

    override val name: String = "Offline Speech Engine (On-Device)"
    override val supportsOffline: Boolean = true

    override fun isAvailable(): Boolean = delegate.isAvailable()

    override fun startListening(
        languageTag: String,
        preferOffline: Boolean,
        allowCodeSwitching: Boolean,
        listener: (SttEvent) -> Unit
    ) {
        delegate.startListening(
            languageTag = languageTag,
            preferOffline = true,
            allowCodeSwitching = allowCodeSwitching,
            listener = listener
        )
    }

    override fun stopListening() = delegate.stopListening()

    override fun cancel() = delegate.cancel()

    override fun release() = delegate.release()

    companion object {
        fun createDefault(context: Context): OfflineFallbackSttEngine =
            OfflineFallbackSttEngine(AndroidSpeechRecognizerEngine(context))
    }
}

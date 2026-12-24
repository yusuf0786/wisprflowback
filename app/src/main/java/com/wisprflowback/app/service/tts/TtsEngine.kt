package com.wisprflowback.app.service.tts

import com.wisprflowback.app.core.model.SpeechSegment
import com.wisprflowback.app.service.TtsPlaybackSnapshot

data class VoiceInfo(
    val name: String,
    val label: String,
    val localeTag: String,
    val isOfflineCapable: Boolean
)

interface TtsEngine {
    fun initialize(onReady: (Boolean) -> Unit = {})
    fun availableVoices(): List<VoiceInfo>
    fun speak(
        segments: List<SpeechSegment>,
        speed: Float,
        englishVoiceName: String?,
        hindiVoiceName: String?,
        onProgress: (TtsPlaybackSnapshot) -> Unit,
        onCompleted: () -> Unit,
        onError: (String) -> Unit
    )
    fun pause()
    fun resume()
    fun skipNext()
    fun setSpeed(speed: Float)
    fun stop()
    fun release()
}

package com.wisprflowback.app.service.tts

import java.io.File

/**
 * Optional premium cloud TTS provider interface (e.g., ElevenLabs or Google
 * Cloud TTS). When offline or unconfigured, playback automatically falls back
 * to the on-device [AndroidTtsEngine].
 */
interface CloudTtsProvider {
    val providerName: String
    fun isConfigured(): Boolean
    suspend fun synthesizeToTempFile(
        text: String,
        localeTag: String,
        voiceId: String?,
        speed: Float
    ): Result<File>
}

class UnconfiguredCloudTtsProvider : CloudTtsProvider {
    override val providerName: String = "Cloud TTS (Not Configured)"
    override fun isConfigured(): Boolean = false

    override suspend fun synthesizeToTempFile(
        text: String,
        localeTag: String,
        voiceId: String?,
        speed: Float
    ): Result<File> = Result.failure(
        IllegalStateException("Cloud TTS is not configured; falling back to on-device voice.")
    )
}

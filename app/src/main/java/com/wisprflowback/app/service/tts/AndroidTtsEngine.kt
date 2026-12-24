package com.wisprflowback.app.service.tts

import android.content.Context
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import android.util.Log
import com.wisprflowback.app.BuildConfig
import com.wisprflowback.app.core.model.SpeechSegment
import com.wisprflowback.app.service.TtsPlaybackSnapshot
import java.util.Locale

/**
 * On-device Android TextToSpeech engine with automatic per-sentence language
 * and voice switching (English vs Hindi), pause/resume, skip next, and speed
 * control (0.75x–2.0x).
 */
class AndroidTtsEngine(
    context: Context
) : TtsEngine {

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())

    private var tts: TextToSpeech? = null
    private var isReady: Boolean = false
    private var pendingInitCallbacks = mutableListOf<(Boolean) -> Unit>()

    private var segments: List<SpeechSegment> = emptyList()
    private var currentIndex: Int = 0
    private var currentSpeed: Float = 1.0f
    private var englishVoiceName: String? = null
    private var hindiVoiceName: String? = null
    private var isPaused: Boolean = false
    private var isPlaying: Boolean = false

    private var onProgress: ((TtsPlaybackSnapshot) -> Unit)? = null
    private var onCompleted: (() -> Unit)? = null
    private var onError: ((String) -> Unit)? = null

    private var generationId: Int = 0

    override fun initialize(onReady: (Boolean) -> Unit) {
        mainHandler.post {
            if (isReady && tts != null) {
                onReady(true)
                return@post
            }
            pendingInitCallbacks += onReady
            if (tts != null) return@post

            tts = TextToSpeech(appContext) { status ->
                mainHandler.post {
                    isReady = (status == TextToSpeech.SUCCESS)
                    if (BuildConfig.DEBUG) {
                        Log.d(TAG, "TextToSpeech onInit status=$status ready=$isReady")
                    }
                    if (isReady) {
                        tts?.setOnUtteranceProgressListener(progressListener)
                    }
                    val callbacks = pendingInitCallbacks.toList()
                    pendingInitCallbacks.clear()
                    callbacks.forEach { it(isReady) }
                }
            }
        }
    }

    override fun availableVoices(): List<VoiceInfo> {
        val engine = tts ?: return emptyList()
        if (!isReady) return emptyList()
        return runCatching {
            engine.voices
                .orEmpty()
                .filter { voice ->
                    val lang = voice.locale?.language.orEmpty()
                    lang == "en" || lang == "hi"
                }
                .sortedWith(compareBy({ it.locale.toLanguageTag() }, { it.name }))
                .map { voice -> voice.toVoiceInfo() }
        }.getOrDefault(emptyList())
    }

    override fun speak(
        segments: List<SpeechSegment>,
        speed: Float,
        englishVoiceName: String?,
        hindiVoiceName: String?,
        onProgress: (TtsPlaybackSnapshot) -> Unit,
        onCompleted: () -> Unit,
        onError: (String) -> Unit
    ) {
        if (segments.isEmpty()) {
            onError("No readable text found on screen.")
            return
        }
        initialize { ready ->
            if (!ready) {
                onError("Text-to-Speech engine is unavailable on this device.")
                return@initialize
            }
            this.segments = segments
            this.currentIndex = 0
            this.currentSpeed = speed.coerceIn(0.75f, 2.0f)
            this.englishVoiceName = englishVoiceName
            this.hindiVoiceName = hindiVoiceName
            this.isPaused = false
            this.isPlaying = true
            this.onProgress = onProgress
            this.onCompleted = onCompleted
            this.onError = onError
            generationId++
            speakCurrentSegment()
        }
    }

    override fun pause() {
        mainHandler.post {
            if (!isPlaying || isPaused) return@post
            isPaused = true
            generationId++
            runCatching { tts?.stop() }
            emitProgress()
        }
    }

    override fun resume() {
        mainHandler.post {
            if (!isPlaying || !isPaused) return@post
            isPaused = false
            generationId++
            speakCurrentSegment()
        }
    }

    override fun skipNext() {
        mainHandler.post {
            if (!isPlaying) return@post
            if (currentIndex + 1 < segments.size) {
                currentIndex++
                isPaused = false
                generationId++
                runCatching { tts?.stop() }
                speakCurrentSegment()
            } else {
                stop()
                onCompleted?.invoke()
            }
        }
    }

    override fun setSpeed(speed: Float) {
        mainHandler.post {
            currentSpeed = speed.coerceIn(0.75f, 2.0f)
            tts?.setSpeechRate(currentSpeed)
            if (isPlaying && !isPaused) {
                generationId++
                runCatching { tts?.stop() }
                speakCurrentSegment()
            } else {
                emitProgress()
            }
        }
    }

    override fun stop() {
        mainHandler.post {
            generationId++
            isPlaying = false
            isPaused = false
            segments = emptyList()
            currentIndex = 0
            runCatching { tts?.stop() }
        }
    }

    override fun release() {
        mainHandler.post {
            stop()
            runCatching { tts?.shutdown() }
            tts = null
            isReady = false
        }
    }

    private fun speakCurrentSegment() {
        val engine = tts ?: return
        val segment = segments.getOrNull(currentIndex) ?: run {
            isPlaying = false
            isPaused = false
            onCompleted?.invoke()
            return
        }

        applyVoiceForSegment(engine, segment)
        engine.setSpeechRate(currentSpeed)

        val utteranceId = "${generationId}_$currentIndex"
        val params = Bundle()
        emitProgress()
        val result = runCatching {
            engine.speak(segment.text, TextToSpeech.QUEUE_FLUSH, params, utteranceId)
        }.getOrDefault(TextToSpeech.ERROR)
        if (BuildConfig.DEBUG) {
            Log.d(TAG, "speak() utteranceId=$utteranceId locale=${segment.localeTag} result=$result len=${segment.text.length}")
        }

        if (result == TextToSpeech.ERROR) {
            onError?.invoke("Failed to read segment aloud.")
        }
    }

    private fun applyVoiceForSegment(engine: TextToSpeech, segment: SpeechSegment) {
        val desiredVoiceName = if (segment.localeTag.startsWith("hi")) {
            hindiVoiceName
        } else {
            englishVoiceName
        }

        val voices = runCatching { engine.voices.orEmpty() }.getOrDefault(emptyList())
        if (!desiredVoiceName.isNullOrBlank()) {
            val match = voices.firstOrNull { it.name == desiredVoiceName }
            if (match != null) {
                runCatching { engine.voice = match }
                return
            }
        }

        val preferredCandidates = buildList {
            add(Locale.forLanguageTag(segment.localeTag))
            if (segment.localeTag.startsWith("hi")) add(Locale.forLanguageTag("en-IN"))
            add(Locale.US)
            add(Locale.getDefault())
        }
        val supported = preferredCandidates.firstOrNull { candidate ->
            runCatching { engine.isLanguageAvailable(candidate) }
                .getOrDefault(TextToSpeech.LANG_MISSING_DATA) >= TextToSpeech.LANG_AVAILABLE
        }
        if (supported != null) {
            runCatching { engine.language = supported }
        } else if (BuildConfig.DEBUG) {
            Log.d(TAG, "No supported TTS locale found among $preferredCandidates")
        }
    }

    private fun emitProgress() {
        val segment = segments.getOrNull(currentIndex) ?: return
        onProgress?.invoke(
            TtsPlaybackSnapshot(
                isPlaying = isPlaying,
                isPaused = isPaused,
                currentIndex = currentIndex,
                totalSegments = segments.size,
                currentTextPreview = segment.text.take(90),
                activeScript = segment.script,
                speed = currentSpeed,
                isUsingOfflineFallback = true
            )
        )
    }

    private val progressListener = object : UtteranceProgressListener() {
        override fun onStart(utteranceId: String?) = Unit

        override fun onDone(utteranceId: String?) {
            val expectedPrefix = "${generationId}_"
            if (utteranceId == null || !utteranceId.startsWith(expectedPrefix)) return
            mainHandler.post {
                if (!isPlaying || isPaused) return@post
                if (currentIndex + 1 < segments.size) {
                    currentIndex++
                    speakCurrentSegment()
                } else {
                    isPlaying = false
                    isPaused = false
                    onCompleted?.invoke()
                }
            }
        }

        @Deprecated("Deprecated in Java")
        override fun onError(utteranceId: String?) {
            if (BuildConfig.DEBUG) {
                Log.d(TAG, "TTS onError utteranceId=$utteranceId")
            }
            mainHandler.post {
                if (!isPlaying) return@post
                onError?.invoke("TTS playback error")
            }
        }

        override fun onError(utteranceId: String?, errorCode: Int) {
            if (BuildConfig.DEBUG) {
                Log.d(TAG, "TTS onError utteranceId=$utteranceId errorCode=$errorCode")
            }
            mainHandler.post {
                if (!isPlaying) return@post
                onError?.invoke("TTS playback error ($errorCode)")
            }
        }
    }

    companion object {
        private const val TAG = "TTS_DEBUG"
    }

    private fun Voice.toVoiceInfo(): VoiceInfo {
        val langLabel = locale.getDisplayLanguage(Locale.ENGLISH)
        val country = locale.displayCountry.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
        val offline = !isNetworkConnectionRequired
        val shortName = name.substringAfterLast('-').replaceFirstChar { it.uppercaseChar() }
        return VoiceInfo(
            name = name,
            label = "$langLabel$country • $shortName",
            localeTag = locale.toLanguageTag(),
            isOfflineCapable = offline
        )
    }
}

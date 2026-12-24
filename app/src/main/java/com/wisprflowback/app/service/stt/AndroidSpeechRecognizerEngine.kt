package com.wisprflowback.app.service.stt

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer

/**
 * Default Speech-to-Text engine powered by Android's SpeechRecognizer API.
 * Uses on-device recognition when available (API 31+) or requested via offline
 * mode, and supports partial transcripts + English/Hindi/Hinglish hints.
 */
class AndroidSpeechRecognizerEngine(
    private val context: Context
) : SttEngine {

    override val name: String = "Android SpeechRecognizer"
    override val supportsOffline: Boolean = true

    private val mainHandler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var activeListener: ((SttEvent) -> Unit)? = null
    private var lastPartialText: String = ""
    private var runningOffline: Boolean = false

    override fun isAvailable(): Boolean =
        SpeechRecognizer.isRecognitionAvailable(context)

    override fun startListening(
        languageTag: String,
        preferOffline: Boolean,
        allowCodeSwitching: Boolean,
        listener: (SttEvent) -> Unit
    ) {
        mainHandler.post {
            releaseInternal()
            activeListener = listener
            lastPartialText = ""
            runningOffline = preferOffline

            val onDeviceAvailable = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                SpeechRecognizer.isOnDeviceRecognitionAvailable(context)

            val instance = try {
                if (preferOffline && onDeviceAvailable) {
                    SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
                } else {
                    SpeechRecognizer.createSpeechRecognizer(context)
                }
            } catch (_: Throwable) {
                SpeechRecognizer.createSpeechRecognizer(context)
            }

            recognizer = instance
            instance.setRecognitionListener(createRecognitionListener())

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)

                if (preferOffline) {
                    putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                }

                // Encourage mixed English/Hindi (Hinglish) recognition when supported.
                if (allowCodeSwitching && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val extras = arrayListOf("en-IN", "hi-IN")
                    putStringArrayListExtra(
                        RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE,
                        extras
                    )
                }

                // Allow slightly longer pauses during natural dictation.
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1800L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1400L)
            }

            try {
                instance.startListening(intent)
            } catch (e: Throwable) {
                listener(
                    SttEvent.Error(
                        code = -1,
                        message = e.localizedMessage ?: "Failed to start microphone recognition",
                        recoverable = false
                    )
                )
                releaseInternal()
            }
        }
    }

    override fun stopListening() {
        mainHandler.post {
            try {
                recognizer?.stopListening()
            } catch (_: Throwable) {
            }
        }
    }

    override fun cancel() {
        mainHandler.post {
            activeListener = null
            lastPartialText = ""
            try {
                recognizer?.cancel()
            } catch (_: Throwable) {
            }
            releaseInternal()
        }
    }

    override fun release() {
        mainHandler.post { releaseInternal() }
    }

    private fun releaseInternal() {
        try {
            recognizer?.destroy()
        } catch (_: Throwable) {
        }
        recognizer = null
    }

    private fun createRecognitionListener() = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            activeListener?.invoke(SttEvent.Ready)
        }

        override fun onBeginningOfSpeech() {
            activeListener?.invoke(SttEvent.SpeechStarted)
        }

        override fun onRmsChanged(rmsdB: Float) {
            // Typical speech RMS ranges from roughly -2 dB to 10 dB.
            val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
            activeListener?.invoke(SttEvent.RmsChanged(normalized))
        }

        override fun onBufferReceived(buffer: ByteArray?) = Unit

        override fun onEndOfSpeech() = Unit

        override fun onError(error: Int) {
            val listener = activeListener ?: return
            // If recognition timed out after producing partial words, salvage them cleanly.
            if (error == SpeechRecognizer.ERROR_NO_MATCH && lastPartialText.isNotBlank()) {
                val salvaged = lastPartialText
                lastPartialText = ""
                listener(SttEvent.FinalResult(salvaged, isOffline = runningOffline))
                releaseInternal()
                return
            }

            val message = when (error) {
                SpeechRecognizer.ERROR_AUDIO -> "Microphone audio error"
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission required"
                SpeechRecognizer.ERROR_NETWORK,
                SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Network unavailable — try offline mode"
                SpeechRecognizer.ERROR_NO_MATCH -> "Didn't catch that. Tap mic to try again."
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Speech recognizer is busy"
                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech detected"
                SpeechRecognizer.ERROR_SERVER -> "Speech server error"
                else -> "Speech recognition error ($error)"
            }
            val recoverable = error == SpeechRecognizer.ERROR_NO_MATCH ||
                error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT
            listener(SttEvent.Error(error, message, recoverable))
            releaseInternal()
        }

        override fun onResults(results: Bundle?) {
            val listener = activeListener ?: return
            val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            val best = matches?.firstOrNull()?.trim().orEmpty()
                .ifBlank { lastPartialText.trim() }
            lastPartialText = ""
            if (best.isNotEmpty()) {
                listener(SttEvent.FinalResult(best, isOffline = runningOffline))
            } else {
                listener(
                    SttEvent.Error(
                        code = SpeechRecognizer.ERROR_NO_MATCH,
                        message = "No speech recognized",
                        recoverable = true
                    )
                )
            }
            releaseInternal()
        }

        override fun onPartialResults(partialResults: Bundle?) {
            val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            val text = matches?.firstOrNull()?.trim().orEmpty()
            if (text.isNotEmpty()) {
                lastPartialText = text
                activeListener?.invoke(SttEvent.PartialResult(text))
            }
        }

        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }
}

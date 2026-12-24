package com.wisprflowback.app.service.stt

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import androidx.core.content.ContextCompat
import com.wisprflowback.app.BuildConfig

/**
 * Default Speech-to-Text engine powered by Android's SpeechRecognizer API.
 *
 * Key reliability fixes:
 * - Always creates/starts/destroys SpeechRecognizer on the main Looper thread.
 * - Uses String type for EXTRA_LANGUAGE_PREFERENCE (never ArrayList<String>,
 *   which breaks recognition on Android 13+).
 * - Automatically retries once with the standard SpeechRecognizer when the
 *   on-device recognizer reports missing language data (errors 12/13/14).
 * - Verbose diagnostics are strictly gated behind BuildConfig.DEBUG.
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
    private var rmsLogCounter: Int = 0
    private var retriedWithStandardEngine: Boolean = false

    private var lastLanguageTag: String = "en-IN"
    private var lastAllowCodeSwitching: Boolean = true

    override fun isAvailable(): Boolean =
        SpeechRecognizer.isRecognitionAvailable(context)

    override fun startListening(
        languageTag: String,
        preferOffline: Boolean,
        allowCodeSwitching: Boolean,
        listener: (SttEvent) -> Unit
    ) {
        mainHandler.post {
            lastLanguageTag = languageTag
            lastAllowCodeSwitching = allowCodeSwitching
            retriedWithStandardEngine = false
            startListeningInternal(
                languageTag = languageTag,
                preferOffline = preferOffline,
                allowCodeSwitching = allowCodeSwitching,
                forceStandardRecognizer = false,
                listener = listener
            )
        }
    }

    private fun startListeningInternal(
        languageTag: String,
        preferOffline: Boolean,
        allowCodeSwitching: Boolean,
        forceStandardRecognizer: Boolean,
        listener: (SttEvent) -> Unit
    ) {
        releaseInternal()
        activeListener = listener
        lastPartialText = ""
        runningOffline = preferOffline && !forceStandardRecognizer
        rmsLogCounter = 0

        val permGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        val recognitionAvailable = SpeechRecognizer.isRecognitionAvailable(context)
        val onDeviceAvailable = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            SpeechRecognizer.isOnDeviceRecognitionAvailable(context)

        debugLog(
            "startListening lang=$languageTag preferOffline=$preferOffline " +
                "forceStandard=$forceStandardRecognizer perm=$permGranted " +
                "available=$recognitionAvailable onDevice=$onDeviceAvailable"
        )

        if (!permGranted) {
            listener(
                SttEvent.Error(
                    code = SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS,
                    message = "Microphone permission required",
                    recoverable = false
                )
            )
            return
        }

        if (!recognitionAvailable && !onDeviceAvailable) {
            listener(
                SttEvent.Error(
                    code = -1,
                    message = "No speech recognition service available on this device",
                    recoverable = false
                )
            )
            return
        }

        val instance = try {
            if (preferOffline && onDeviceAvailable && !forceStandardRecognizer) {
                debugLog("Creating on-device SpeechRecognizer")
                SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
            } else {
                debugLog("Creating standard SpeechRecognizer")
                SpeechRecognizer.createSpeechRecognizer(context)
            }
        } catch (e: Throwable) {
            debugLog("Primary recognizer creation failed: ${e.message}, falling back to standard")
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
            // EXTRA_LANGUAGE_PREFERENCE must be a single String (never an ArrayList).
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, languageTag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)

            if (preferOffline && !forceStandardRecognizer) {
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            }

            // Use the proper Android 14+ multi-language detection extras for Hinglish.
            if (allowCodeSwitching && Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                putExtra(RecognizerIntent.EXTRA_ENABLE_LANGUAGE_DETECTION, true)
                putStringArrayListExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_DETECTION_ALLOWED_LANGUAGES,
                    arrayListOf("en-IN", "hi-IN")
                )
            }
        }

        try {
            instance.startListening(intent)
            debugLog("startListening() invoked successfully")
        } catch (e: Throwable) {
            debugLog("startListening() threw: ${e.message}")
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

    override fun stopListening() {
        mainHandler.post {
            debugLog("stopListening()")
            try {
                recognizer?.stopListening()
            } catch (_: Throwable) {
            }
        }
    }

    override fun cancel() {
        mainHandler.post {
            debugLog("cancel()")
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
            debugLog("onReadyForSpeech")
            activeListener?.invoke(SttEvent.Ready)
        }

        override fun onBeginningOfSpeech() {
            debugLog("onBeginningOfSpeech")
            activeListener?.invoke(SttEvent.SpeechStarted)
        }

        override fun onRmsChanged(rmsdB: Float) {
            rmsLogCounter++
            if (rmsLogCounter % 15 == 1) {
                debugLog("onRmsChanged count=$rmsLogCounter rms=$rmsdB")
            }
            val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
            activeListener?.invoke(SttEvent.RmsChanged(normalized))
        }

        override fun onBufferReceived(buffer: ByteArray?) = Unit

        override fun onEndOfSpeech() {
            debugLog("onEndOfSpeech")
        }

        override fun onError(error: Int) {
            debugLog("onError code=$error lastPartialLen=${lastPartialText.length}")
            val listener = activeListener ?: return

            // Retry once with standard recognizer if on-device model isn't downloaded.
            val isMissingLanguagePack = error == ERROR_LANGUAGE_NOT_SUPPORTED ||
                error == ERROR_LANGUAGE_UNAVAILABLE ||
                error == ERROR_CANNOT_CHECK_SUPPORT
            if (runningOffline && isMissingLanguagePack && !retriedWithStandardEngine) {
                retriedWithStandardEngine = true
                debugLog("Retrying with standard SpeechRecognizer after error=$error")
                startListeningInternal(
                    languageTag = lastLanguageTag,
                    preferOffline = false,
                    allowCodeSwitching = lastAllowCodeSwitching,
                    forceStandardRecognizer = true,
                    listener = listener
                )
                return
            }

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
                ERROR_LANGUAGE_NOT_SUPPORTED,
                ERROR_LANGUAGE_UNAVAILABLE -> "Speech language pack not available"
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
            debugLog("onResults matchCount=${matches?.size ?: 0} bestLen=${best.length}")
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

    private fun debugLog(message: String) {
        if (BuildConfig.DEBUG) {
            Log.d(TAG, message)
        }
    }

    companion object {
        private const val TAG = "STT_DEBUG"
        private const val ERROR_LANGUAGE_NOT_SUPPORTED = 12
        private const val ERROR_LANGUAGE_UNAVAILABLE = 13
        private const val ERROR_CANNOT_CHECK_SUPPORT = 14
    }
}

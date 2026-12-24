package com.wisprflowback.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.wisprflowback.app.MainActivity
import com.wisprflowback.app.R
import com.wisprflowback.app.di.AppContainer
import com.wisprflowback.app.di.appContainer
import com.wisprflowback.app.core.model.SupportedLanguages
import com.wisprflowback.app.core.model.UserPreferences
import com.wisprflowback.app.core.util.Haptics
import com.wisprflowback.app.core.util.PermissionHelper
import com.wisprflowback.app.core.util.ScriptLanguageDetector
import com.wisprflowback.app.service.stt.AndroidSpeechRecognizerEngine
import com.wisprflowback.app.service.stt.OfflineFallbackSttEngine
import com.wisprflowback.app.service.stt.SttEngine
import com.wisprflowback.app.service.stt.SttEvent
import com.wisprflowback.app.service.tts.AndroidTtsEngine
import com.wisprflowback.app.service.tts.CloudTtsProvider
import com.wisprflowback.app.service.tts.ReadScope
import com.wisprflowback.app.service.tts.UnconfiguredCloudTtsProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Persistent foreground service coordinating:
 * - Floating overlay show/hide lifecycle driven by [WisprAccessibilityService]
 * - Speech-to-Text dictation -> cleanup pass -> cursor-preserving text injection
 * - Text-to-Speech foreground text reading with per-sentence voice switching
 * - Minimal notification with one-tap Pause/Resume and Stop controls
 */
class OverlayForegroundService : Service(), OverlayWindowManager.Callbacks {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private lateinit var app: AppContainer
    private lateinit var overlayWindowManager: OverlayWindowManager
    private lateinit var onlineSttEngine: SttEngine
    private lateinit var offlineSttEngine: SttEngine
    private lateinit var ttsEngine: AndroidTtsEngine
    private val cloudTtsProvider: CloudTtsProvider = UnconfiguredCloudTtsProvider()

    private var activeSttEngine: SttEngine? = null
    private var currentPrefs: UserPreferences = UserPreferences()
    private var isOnline: Boolean = true
    private var lastNotifiedPaused: Boolean? = null
    private var statusResetJob: Job? = null
    private var startDictationJob: Job? = null

    private val speedCycle = listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f)

    override fun onCreate() {
        super.onCreate()
        app = appContainer
        createNotificationChannel()

        overlayWindowManager = OverlayWindowManager(this, this)
        onlineSttEngine = AndroidSpeechRecognizerEngine(this)
        offlineSttEngine = OfflineFallbackSttEngine.createDefault(this)
        ttsEngine = AndroidTtsEngine(this)
        ttsEngine.initialize()

        OverlayControllerState.setServiceRunning(true)
        observeRuntimeState()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                scope.launch {
                    app.settingsRepository.setServiceEnabled(false)
                    stopSelf()
                }
                return START_NOT_STICKY
            }
            ACTION_TOGGLE_PAUSE -> {
                scope.launch {
                    val nextPaused = !currentPrefs.servicePaused
                    app.settingsRepository.setServicePaused(nextPaused)
                    updateNotification(nextPaused)
                }
                return START_STICKY
            }
        }

        startForegroundSafely(currentPrefs.servicePaused)
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        statusResetJob?.cancel()
        startDictationJob?.cancel()
        activeSttEngine?.cancel()
        onlineSttEngine.release()
        offlineSttEngine.release()
        ttsEngine.release()
        overlayWindowManager.destroy()
        OverlayControllerState.setServiceRunning(false)
        OverlayControllerState.resetOverlayInteraction()
        scope.cancel()
        super.onDestroy()
    }

    private fun observeRuntimeState() {
        scope.launch {
            combine(
                app.settingsRepository.preferences,
                OverlayControllerState.focus,
                app.networkMonitor.isOnline
            ) { prefs, focus, online ->
                Triple(prefs, focus, online)
            }.collectLatest { (prefs, focus, online) ->
                currentPrefs = prefs
                isOnline = online

                val offlineEffective = prefs.offlineModeOnly || !online
                OverlayControllerState.updateOverlayUi {
                    it.copy(isOfflineMode = offlineEffective)
                }

                overlayWindowManager.updatePreferences(
                    size = prefs.overlaySize,
                    posX = prefs.overlayPositionX,
                    posY = prefs.overlayPositionY
                )
                updateNotification(prefs.servicePaused)

                val overlayPermitted = PermissionHelper.hasOverlayPermission(this@OverlayForegroundService)
                val shouldShow = prefs.serviceEnabled &&
                    !prefs.servicePaused &&
                    overlayPermitted &&
                    focus.shouldShowOverlay

                // Keep the overlay visible during active dictation or TTS playback.
                val mode = OverlayControllerState.overlayUi.value.mode
                val keepVisibleForSession = mode == OverlayMode.LISTENING ||
                    mode == OverlayMode.PROCESSING ||
                    mode == OverlayMode.SPEAKING

                if (shouldShow || (prefs.serviceEnabled && !prefs.servicePaused && overlayPermitted && keepVisibleForSession)) {
                    overlayWindowManager.showOrReposition(focus)
                } else {
                    overlayWindowManager.hide()
                    if (mode == OverlayMode.EXPANDED) {
                        OverlayControllerState.updateOverlayUi { it.copy(mode = OverlayMode.IDLE, statusMessage = null) }
                    }
                }
            }
        }

        scope.launch {
            OverlayControllerState.overlayUi.collectLatest { state ->
                overlayWindowManager.updateState(state)
            }
        }
    }

    private fun startForegroundSafely(paused: Boolean) {
        val notification = buildNotification(paused)
        val hasMic = PermissionHelper.hasMicrophonePermission(this)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                if (hasMic) {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE or ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                } else {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                }
            } else {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            }
            runCatching {
                startForeground(NOTIFICATION_ID, notification, fgsType)
            }.onFailure {
                startForeground(NOTIFICATION_ID, notification)
            }
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    // region Overlay callbacks

    override fun onBubbleTap() {
        Haptics.tap(this, currentPrefs.hapticsEnabled)
        val currentMode = OverlayControllerState.overlayUi.value.mode
        val next = if (currentMode == OverlayMode.IDLE || currentMode == OverlayMode.ERROR) {
            OverlayMode.EXPANDED
        } else {
            OverlayMode.IDLE
        }
        OverlayControllerState.updateOverlayUi { it.copy(mode = next, statusMessage = null) }
    }

    override fun onCollapse() {
        Haptics.tap(this, currentPrefs.hapticsEnabled)
        OverlayControllerState.updateOverlayUi {
            it.copy(mode = OverlayMode.IDLE, statusMessage = null, partialTranscript = "")
        }
    }

    override fun onPositionSaved(x: Int, y: Int) {
        scope.launch {
            app.settingsRepository.setOverlayPosition(x, y)
        }
    }

    override fun onStartDictation() {
        // Cancel any previous pending dictation startup or active recognizer to avoid ERROR_RECOGNIZER_BUSY.
        startDictationJob?.cancel()
        activeSttEngine?.cancel()
        activeSttEngine = null

        val prefsSnapshot = currentPrefs
        val useOffline = prefsSnapshot.offlineModeOnly || !isOnline
        val engine = if (useOffline) offlineSttEngine else onlineSttEngine

        Haptics.start(this, prefsSnapshot.hapticsEnabled)
        OverlayControllerState.updateOverlayUi {
            it.copy(
                mode = OverlayMode.LISTENING,
                partialTranscript = "",
                statusMessage = if (useOffline) "Offline mode • Listening…" else "Listening…",
                rmsLevel = 0.2f,
                isOfflineMode = useOffline
            )
        }

        // Run permission/availability binder checks off the main thread so the
        // tap-to-listening animation renders unimpeded.
        startDictationJob = scope.launch {
            val (hasMic, isAvailable) = withContext(Dispatchers.Default) {
                PermissionHelper.hasMicrophonePermission(this@OverlayForegroundService) to
                    engine.isAvailable()
            }
            if (!hasMic) {
                showTemporaryStatus("Mic permission revoked — open app to re-enable", OverlayMode.ERROR)
                return@launch
            }
            if (!isAvailable) {
                showTemporaryStatus("Speech recognition service unavailable", OverlayMode.ERROR)
                return@launch
            }

            ttsEngine.stop()
            activeSttEngine = engine

            val langOption = SupportedLanguages.fromCode(prefsSnapshot.dictationLanguageCode)
            val allowCodeSwitch = prefsSnapshot.preferHinglishHandling || langOption.supportsCodeSwitching

            engine.startListening(
                languageTag = langOption.speechRecognizerTag,
                preferOffline = useOffline,
                allowCodeSwitching = allowCodeSwitch
            ) { event ->
                handleSttEvent(event)
            }
        }
    }

    override fun onStopDictation() {
        Haptics.stop(this, currentPrefs.hapticsEnabled)
        activeSttEngine?.stopListening()
        OverlayControllerState.updateOverlayUi {
            it.copy(mode = OverlayMode.PROCESSING, statusMessage = "Finalizing…")
        }
    }

    override fun onCancelDictation() {
        Haptics.cancel(this, currentPrefs.hapticsEnabled)
        startDictationJob?.cancel()
        activeSttEngine?.cancel()
        activeSttEngine = null
        OverlayControllerState.updateOverlayUi {
            it.copy(mode = OverlayMode.IDLE, partialTranscript = "", statusMessage = null, rmsLevel = 0f)
        }
    }

    private fun handleSttEvent(event: SttEvent) {
        when (event) {
            is SttEvent.Ready, is SttEvent.SpeechStarted -> Unit
            is SttEvent.RmsChanged -> {
                OverlayControllerState.updateOverlayUi { it.copy(rmsLevel = event.normalizedLevel) }
            }
            is SttEvent.PartialResult -> {
                OverlayControllerState.updateOverlayUi {
                    it.copy(partialTranscript = event.text, statusMessage = null)
                }
            }
            is SttEvent.FinalResult -> {
                activeSttEngine = null
                processAndInjectDictation(event.text, event.isOffline)
            }
            is SttEvent.Error -> {
                activeSttEngine = null
                app.analyticsTracker.logEvent("stt_error", mapOf("code" to event.code.toString()))
                showTemporaryStatus(event.message, OverlayMode.ERROR)
            }
        }
    }

    private fun processAndInjectDictation(rawText: String, usedOffline: Boolean) {
        scope.launch {
            OverlayControllerState.updateOverlayUi {
                it.copy(mode = OverlayMode.PROCESSING, statusMessage = "Cleaning up…")
            }

            val detectedLang = ScriptLanguageDetector.recommendedLanguageCode(rawText)
            val cleaned = app.textCleanupEngine.clean(
                rawText = rawText,
                languageHint = if (currentPrefs.preferHinglishHandling) "hinglish/$detectedLang" else detectedLang,
                llmEnabled = currentPrefs.llmCleanupEnabled,
                isOnline = isOnline && !currentPrefs.offlineModeOnly,
                endpointUrl = currentPrefs.llmEndpointUrl,
                apiKey = currentPrefs.llmApiKey
            )

            val injected = WisprAccessibilityService.instance?.injectDictatedText(cleaned) ?: false
            val targetPkg = OverlayControllerState.focus.value.activePackageName

            if (currentPrefs.historyEnabled) {
                app.historyRepository.recordDictation(
                    text = cleaned,
                    rawText = rawText.takeIf { it != cleaned },
                    languageCode = detectedLang,
                    targetPackage = targetPkg,
                    isOffline = usedOffline
                )
                if (currentPrefs.cloudSyncOptIn) {
                    app.historyRepository.syncPendingIfAllowed(app.authRepository.state.value.account?.uid)
                }
            }

            app.analyticsTracker.logEvent(
                "dictation_completed",
                mapOf("lang" to detectedLang, "offline" to usedOffline.toString())
            )

            if (injected) {
                Haptics.stop(this@OverlayForegroundService, currentPrefs.hapticsEnabled)
                OverlayControllerState.updateOverlayUi {
                    it.copy(mode = OverlayMode.IDLE, partialTranscript = "", statusMessage = null, rmsLevel = 0f)
                }
            } else {
                showTemporaryStatus("Couldn't insert into this field", OverlayMode.ERROR)
            }
        }
    }

    override fun onStartReadAloud() {
        startReadAloud(scopeMode = ReadScope.VISIBLE_ONLY)
    }

    override fun onStartReadFullThread() {
        startReadAloud(scopeMode = ReadScope.FULL_THREAD)
    }

    private fun startReadAloud(scopeMode: ReadScope) {
        val accessibility = WisprAccessibilityService.instance
        if (accessibility == null) {
            showTemporaryStatus("Accessibility service disconnected", OverlayMode.ERROR)
            return
        }

        Haptics.start(this, currentPrefs.hapticsEnabled)
        val statusLabel = if (scopeMode == ReadScope.FULL_THREAD) "Reading full thread…" else "Reading screen…"
        OverlayControllerState.updateOverlayUi {
            it.copy(mode = OverlayMode.PROCESSING, statusMessage = statusLabel)
        }

        val prefsSnapshot = currentPrefs
        val onlineSnapshot = isOnline
        val targetPkg = OverlayControllerState.focus.value.activePackageName

        // Run Accessibility tree traversal and language segmentation off the main thread
        // so tap/collapse animations never drop frames.
        scope.launch {
            val extracted = withContext(Dispatchers.Default) {
                val screenText = accessibility.extractForegroundScreenText(scopeMode)
                if (screenText.isBlank()) {
                    null
                } else {
                    val segments = ScriptLanguageDetector.segmentForTts(
                        text = screenText,
                        preferredLocaleTag = prefsSnapshot.ttsLanguageCode,
                        autoDetect = prefsSnapshot.autoDetectLanguage
                    )
                    val detectedLang = ScriptLanguageDetector.recommendedLanguageCode(screenText)
                    Triple(screenText, segments, detectedLang)
                }
            }

            if (extracted == null || extracted.second.isEmpty()) {
                showTemporaryStatus("No readable chat messages found", OverlayMode.ERROR)
                return@launch
            }

            val (screenText, segments, detectedLang) = extracted

            val cloudRequested = prefsSnapshot.useCloudTts &&
                !prefsSnapshot.offlineModeOnly &&
                onlineSnapshot &&
                cloudTtsProvider.isConfigured()

            val usingOfflineFallback = !cloudRequested

            if (prefsSnapshot.historyEnabled) {
                app.historyRepository.recordReadAloud(
                    text = screenText,
                    languageCode = detectedLang,
                    targetPackage = targetPkg,
                    isOffline = usingOfflineFallback
                )
            }

            app.analyticsTracker.logEvent(
                "tts_started",
                mapOf(
                    "segments" to segments.size.toString(),
                    "offline" to usingOfflineFallback.toString(),
                    "scope" to scopeMode.name
                )
            )

            ttsEngine.speak(
                segments = segments,
                speed = prefsSnapshot.ttsSpeed,
                englishVoiceName = prefsSnapshot.englishTtsVoiceName,
                hindiVoiceName = prefsSnapshot.hindiTtsVoiceName,
                onProgress = { snapshot ->
                    OverlayControllerState.updateOverlayUi {
                        it.copy(
                            mode = OverlayMode.SPEAKING,
                            statusMessage = null,
                            tts = snapshot.copy(isUsingOfflineFallback = usingOfflineFallback)
                        )
                    }
                },
                onCompleted = {
                    OverlayControllerState.updateOverlayUi {
                        it.copy(mode = OverlayMode.IDLE, statusMessage = null, tts = TtsPlaybackSnapshot())
                    }
                },
                onError = { message ->
                    showTemporaryStatus(message, OverlayMode.ERROR)
                }
            )
        }
    }

    override fun onToggleTtsPause() {
        Haptics.tap(this, currentPrefs.hapticsEnabled)
        if (OverlayControllerState.overlayUi.value.tts.isPaused) {
            ttsEngine.resume()
        } else {
            ttsEngine.pause()
        }
    }

    override fun onSkipTtsNext() {
        Haptics.tap(this, currentPrefs.hapticsEnabled)
        ttsEngine.skipNext()
    }

    override fun onCycleTtsSpeed() {
        Haptics.tap(this, currentPrefs.hapticsEnabled)
        val current = OverlayControllerState.overlayUi.value.tts.speed
        val idx = speedCycle.indexOfFirst { kotlin.math.abs(it - current) < 0.05f }
        val next = speedCycle[(idx + 1) % speedCycle.size]
        ttsEngine.setSpeed(next)
        scope.launch { app.settingsRepository.setTtsSpeed(next) }
    }

    override fun onStopTts() {
        Haptics.stop(this, currentPrefs.hapticsEnabled)
        ttsEngine.stop()
        OverlayControllerState.updateOverlayUi {
            it.copy(mode = OverlayMode.IDLE, statusMessage = null, tts = TtsPlaybackSnapshot())
        }
    }

    // endregion

    private fun showTemporaryStatus(message: String, mode: OverlayMode) {
        statusResetJob?.cancel()
        OverlayControllerState.updateOverlayUi {
            it.copy(mode = mode, statusMessage = message, partialTranscript = "", rmsLevel = 0f)
        }
        statusResetJob = scope.launch {
            delay(2800L)
            OverlayControllerState.updateOverlayUi {
                if (it.mode == mode && it.statusMessage == message) {
                    it.copy(mode = OverlayMode.IDLE, statusMessage = null)
                } else {
                    it
                }
            }
        }
    }

    private fun createNotificationChannel() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.notification_channel_description)
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    private fun updateNotification(paused: Boolean) {
        if (lastNotifiedPaused == paused) return
        lastNotifiedPaused = paused
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(NOTIFICATION_ID, buildNotification(paused))
    }

    private fun buildNotification(paused: Boolean): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val pauseIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, OverlayForegroundService::class.java).setAction(ACTION_TOGGLE_PAUSE),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, OverlayForegroundService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_qs_tile)
            .setContentTitle(
                getString(if (paused) R.string.notification_title_paused else R.string.notification_title_active)
            )
            .setContentText(
                getString(if (paused) R.string.notification_text_paused else R.string.notification_text_active)
            )
            .setContentIntent(openAppIntent)
            .setOngoing(true)
            .setSilent(true)
            .addAction(
                0,
                getString(if (paused) R.string.notification_action_resume else R.string.notification_action_pause),
                pauseIntent
            )
            .addAction(0, getString(R.string.notification_action_stop), stopIntent)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "wispr_overlay_channel"
        private const val NOTIFICATION_ID = 4102
        const val ACTION_TOGGLE_PAUSE = "com.wisprflowback.app.action.TOGGLE_PAUSE"
        const val ACTION_STOP = "com.wisprflowback.app.action.STOP"

        fun start(context: Context) {
            val intent = Intent(context, OverlayForegroundService::class.java)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, OverlayForegroundService::class.java))
        }
    }
}

package com.wisprflowback.app.service

import android.graphics.Rect
import com.wisprflowback.app.core.model.ScriptKind
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class OverlayMode {
    IDLE,
    EXPANDED,
    LISTENING,
    PROCESSING,
    SPEAKING,
    ERROR
}

data class FocusSnapshot(
    val isEditableFocused: Boolean = false,
    val isKeyboardVisible: Boolean = false,
    val activePackageName: String? = null,
    val isExcludedApp: Boolean = false,
    val focusedFieldBounds: Rect? = null,
    val keyboardTopPx: Int = -1,
    val isScreenInteractive: Boolean = true,
    val isAccessibilityConnected: Boolean = false
) {
    val shouldShowOverlay: Boolean
        get() = isAccessibilityConnected &&
            isScreenInteractive &&
            isEditableFocused &&
            isKeyboardVisible &&
            !isExcludedApp
}

data class TtsPlaybackSnapshot(
    val isPlaying: Boolean = false,
    val isPaused: Boolean = false,
    val currentIndex: Int = 0,
    val totalSegments: Int = 0,
    val currentTextPreview: String = "",
    val activeScript: ScriptKind = ScriptKind.ENGLISH,
    val speed: Float = 1.0f,
    val isUsingOfflineFallback: Boolean = false
)

data class OverlayUiState(
    val mode: OverlayMode = OverlayMode.IDLE,
    val rmsLevel: Float = 0f,
    val partialTranscript: String = "",
    val statusMessage: String? = null,
    val isOfflineMode: Boolean = false,
    val tts: TtsPlaybackSnapshot = TtsPlaybackSnapshot()
)

/**
 * Single in-process state hub connecting AccessibilityService, ForegroundService,
 * OverlayWindowManager, Quick Settings tile, and Compose dashboard.
 */
object OverlayControllerState {
    private val _focus = MutableStateFlow(FocusSnapshot())
    val focus: StateFlow<FocusSnapshot> = _focus.asStateFlow()

    private val _overlayUi = MutableStateFlow(OverlayUiState())
    val overlayUi: StateFlow<OverlayUiState> = _overlayUi.asStateFlow()

    private val _serviceRunning = MutableStateFlow(false)
    val serviceRunning: StateFlow<Boolean> = _serviceRunning.asStateFlow()

    fun updateFocus(transform: (FocusSnapshot) -> FocusSnapshot) {
        _focus.value = transform(_focus.value)
    }

    fun updateOverlayUi(transform: (OverlayUiState) -> OverlayUiState) {
        _overlayUi.value = transform(_overlayUi.value)
    }

    fun setServiceRunning(running: Boolean) {
        _serviceRunning.value = running
    }

    fun resetOverlayInteraction() {
        _overlayUi.value = OverlayUiState(isOfflineMode = _overlayUi.value.isOfflineMode)
    }
}

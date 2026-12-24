package com.wisprflowback.app.ui.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wisprflowback.app.core.util.PermissionHelper
import com.wisprflowback.app.core.util.ScriptLanguageDetector
import com.wisprflowback.app.di.AppContainer
import com.wisprflowback.app.service.stt.AndroidSpeechRecognizerEngine
import com.wisprflowback.app.service.stt.SttEngine
import com.wisprflowback.app.service.stt.SttEvent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CalibrationUiState(
    val isListening: Boolean = false,
    val rmsLevel: Float = 0.2f,
    val partialTranscript: String = "",
    val finalCleaned: String? = null,
    val detectedScript: String? = null,
    val errorMessage: String? = null
)

class CalibrationViewModel(
    private val container: AppContainer,
    private val sttEngine: SttEngine = AndroidSpeechRecognizerEngine(container.context)
) : ViewModel() {

    private val _uiState = MutableStateFlow(CalibrationUiState())
    val uiState: StateFlow<CalibrationUiState> = _uiState.asStateFlow()

    fun toggleListening() {
        if (_uiState.value.isListening) {
            sttEngine.stopListening()
            _uiState.update { it.copy(isListening = false) }
            return
        }

        if (!PermissionHelper.hasMicrophonePermission(container.context)) {
            _uiState.update {
                it.copy(errorMessage = "Microphone permission is required for calibration.")
            }
            return
        }

        _uiState.value = CalibrationUiState(isListening = true)
        sttEngine.startListening(
            languageTag = "en-IN",
            preferOffline = !container.networkMonitor.refresh(),
            allowCodeSwitching = true
        ) { event ->
            handleEvent(event)
        }
    }

    fun markCompleted(onDone: () -> Unit) {
        viewModelScope.launch {
            container.settingsRepository.setCalibrationCompleted(true)
            onDone()
        }
    }

    private fun handleEvent(event: SttEvent) {
        when (event) {
            is SttEvent.RmsChanged -> _uiState.update { it.copy(rmsLevel = event.normalizedLevel) }
            is SttEvent.PartialResult -> _uiState.update { it.copy(partialTranscript = event.text) }
            is SttEvent.FinalResult -> {
                val cleaned = container.textCleanupEngine.localCleanup(event.text)
                val script = ScriptLanguageDetector.detectScript(cleaned).name
                _uiState.update {
                    it.copy(
                        isListening = false,
                        finalCleaned = cleaned,
                        detectedScript = script
                    )
                }
                viewModelScope.launch { container.settingsRepository.setCalibrationCompleted(true) }
            }
            is SttEvent.Error -> _uiState.update {
                it.copy(isListening = false, errorMessage = event.message)
            }
            SttEvent.Ready, SttEvent.SpeechStarted -> Unit
        }
    }

    override fun onCleared() {
        sttEngine.release()
        super.onCleared()
    }
}

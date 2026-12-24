package com.wisprflowback.app.ui.settings

import android.content.Context
import androidx.lifecycle.ViewModel
import com.wisprflowback.app.service.tts.AndroidTtsEngine
import com.wisprflowback.app.service.tts.TtsEngine
import com.wisprflowback.app.service.tts.VoiceInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class VoiceSelectionViewModel(
    context: Context,
    private val ttsEngine: TtsEngine = AndroidTtsEngine(context)
) : ViewModel() {

    private val _voices = MutableStateFlow<List<VoiceInfo>>(emptyList())
    val voices: StateFlow<List<VoiceInfo>> = _voices.asStateFlow()

    init {
        ttsEngine.initialize { ready ->
            if (ready) {
                _voices.value = ttsEngine.availableVoices()
            }
        }
    }

    override fun onCleared() {
        ttsEngine.release()
        super.onCleared()
    }
}

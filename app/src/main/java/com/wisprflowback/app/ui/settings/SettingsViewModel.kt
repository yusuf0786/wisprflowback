package com.wisprflowback.app.ui.settings

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.wisprflowback.app.WisprFlowApplication
import com.wisprflowback.app.core.model.OverlaySize
import com.wisprflowback.app.core.model.ThemeMode
import com.wisprflowback.app.core.model.UserPreferences
import com.wisprflowback.app.data.repository.InstalledAppInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as WisprFlowApplication

    val preferences: StateFlow<UserPreferences> = app.settingsRepository.preferences
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = UserPreferences()
        )

    private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppInfo>> = _installedApps.asStateFlow()

    private val _appsLoading = MutableStateFlow(false)
    val appsLoading: StateFlow<Boolean> = _appsLoading.asStateFlow()

    fun loadInstalledApps() {
        if (_installedApps.value.isNotEmpty() || _appsLoading.value) return
        viewModelScope.launch {
            _appsLoading.value = true
            _installedApps.value = app.installedAppsRepository.loadLaunchableApps()
            _appsLoading.value = false
        }
    }

    fun setDictationLanguage(code: String) = viewModelScope.launch {
        app.settingsRepository.setDictationLanguage(code)
    }

    fun setTtsLanguage(code: String) = viewModelScope.launch {
        app.settingsRepository.setTtsLanguage(code)
    }

    fun setAutoDetectLanguage(enabled: Boolean) = viewModelScope.launch {
        app.settingsRepository.setAutoDetectLanguage(enabled)
    }

    fun setPreferHinglish(enabled: Boolean) = viewModelScope.launch {
        app.settingsRepository.setPreferHinglish(enabled)
    }

    fun setOfflineMode(enabled: Boolean) = viewModelScope.launch {
        app.settingsRepository.update { it.copy(offlineModeOnly = enabled) }
    }

    fun setLlmCleanupEnabled(enabled: Boolean) = viewModelScope.launch {
        app.settingsRepository.update { it.copy(llmCleanupEnabled = enabled) }
    }

    fun setLlmConfig(endpointUrl: String, apiKey: String) = viewModelScope.launch {
        app.settingsRepository.update {
            it.copy(llmEndpointUrl = endpointUrl.trim(), llmApiKey = apiKey.trim())
        }
    }

    fun setHapticsEnabled(enabled: Boolean) = viewModelScope.launch {
        app.settingsRepository.update { it.copy(hapticsEnabled = enabled) }
    }

    fun setHistoryEnabled(enabled: Boolean) = viewModelScope.launch {
        app.settingsRepository.update { it.copy(historyEnabled = enabled) }
    }

    fun setCloudSyncOptIn(enabled: Boolean) = viewModelScope.launch {
        app.settingsRepository.update { it.copy(cloudSyncOptIn = enabled) }
        if (enabled) {
            app.historyRepository.syncPendingIfAllowed(app.authRepository.state.value.account?.uid)
        }
    }

    fun setUseCloudTts(enabled: Boolean) = viewModelScope.launch {
        app.settingsRepository.update { it.copy(useCloudTts = enabled) }
    }

    fun setTtsSpeed(speed: Float) = viewModelScope.launch {
        app.settingsRepository.setTtsSpeed(speed)
    }

    fun setEnglishVoice(name: String?) = viewModelScope.launch {
        app.settingsRepository.setEnglishVoice(name)
    }

    fun setHindiVoice(name: String?) = viewModelScope.launch {
        app.settingsRepository.setHindiVoice(name)
    }

    fun setOverlaySize(size: OverlaySize) = viewModelScope.launch {
        app.settingsRepository.setOverlaySize(size)
    }

    fun resetOverlayPosition() = viewModelScope.launch {
        app.settingsRepository.resetOverlayPosition()
    }

    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch {
        app.settingsRepository.setThemeMode(mode)
    }

    fun toggleExcludedPackage(packageName: String) = viewModelScope.launch {
        app.settingsRepository.toggleExcludedPackage(packageName)
    }

    suspend fun exportHistoryJson(): String = app.historyRepository.exportAsJson()

    fun deleteAllHistory() = viewModelScope.launch {
        app.historyRepository.deleteAll(app.authRepository.state.value.account?.uid)
    }

    fun deleteAccountAndData(onComplete: () -> Unit) = viewModelScope.launch {
        val uid = app.authRepository.state.value.account?.uid
        app.historyRepository.deleteAll(uid)
        app.authRepository.deleteAccount()
        app.settingsRepository.clearAll()
        onComplete()
    }
}

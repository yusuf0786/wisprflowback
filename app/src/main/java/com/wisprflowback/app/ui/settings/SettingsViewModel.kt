package com.wisprflowback.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wisprflowback.app.core.model.OverlaySize
import com.wisprflowback.app.core.model.ThemeMode
import com.wisprflowback.app.core.model.UserPreferences
import com.wisprflowback.app.data.firebase.AuthState
import com.wisprflowback.app.data.repository.InstalledAppInfo
import com.wisprflowback.app.di.AppContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val container: AppContainer
) : ViewModel() {

    val preferences: StateFlow<UserPreferences> = container.settingsRepository.preferences
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = UserPreferences()
        )

    val authState: StateFlow<AuthState> = container.authRepository.state

    private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppInfo>> = _installedApps.asStateFlow()

    private val _appsLoading = MutableStateFlow(false)
    val appsLoading: StateFlow<Boolean> = _appsLoading.asStateFlow()

    fun loadInstalledApps() {
        if (_installedApps.value.isNotEmpty() || _appsLoading.value) return
        viewModelScope.launch {
            _appsLoading.value = true
            _installedApps.value = container.installedAppsRepository.loadLaunchableApps()
            _appsLoading.value = false
        }
    }

    fun setDictationLanguage(code: String) = viewModelScope.launch {
        container.settingsRepository.setDictationLanguage(code)
    }

    fun setTtsLanguage(code: String) = viewModelScope.launch {
        container.settingsRepository.setTtsLanguage(code)
    }

    fun setAutoDetectLanguage(enabled: Boolean) = viewModelScope.launch {
        container.settingsRepository.setAutoDetectLanguage(enabled)
    }

    fun setPreferHinglish(enabled: Boolean) = viewModelScope.launch {
        container.settingsRepository.setPreferHinglish(enabled)
    }

    fun setOfflineMode(enabled: Boolean) = viewModelScope.launch {
        container.settingsRepository.update { it.copy(offlineModeOnly = enabled) }
    }

    fun setLlmCleanupEnabled(enabled: Boolean) = viewModelScope.launch {
        container.settingsRepository.update { it.copy(llmCleanupEnabled = enabled) }
    }

    fun setLlmConfig(endpointUrl: String, apiKey: String) = viewModelScope.launch {
        container.settingsRepository.update {
            it.copy(llmEndpointUrl = endpointUrl.trim(), llmApiKey = apiKey.trim())
        }
    }

    fun setHapticsEnabled(enabled: Boolean) = viewModelScope.launch {
        container.settingsRepository.update { it.copy(hapticsEnabled = enabled) }
    }

    fun setHistoryEnabled(enabled: Boolean) = viewModelScope.launch {
        container.settingsRepository.update { it.copy(historyEnabled = enabled) }
    }

    fun setCloudSyncOptIn(enabled: Boolean) = viewModelScope.launch {
        container.settingsRepository.update { it.copy(cloudSyncOptIn = enabled) }
        if (enabled) {
            container.historyRepository.syncPendingIfAllowed(container.authRepository.state.value.account?.uid)
        }
    }

    fun setUseCloudTts(enabled: Boolean) = viewModelScope.launch {
        container.settingsRepository.update { it.copy(useCloudTts = enabled) }
    }

    fun setTtsSpeed(speed: Float) = viewModelScope.launch {
        container.settingsRepository.setTtsSpeed(speed)
    }

    fun setEnglishVoice(name: String?) = viewModelScope.launch {
        container.settingsRepository.setEnglishVoice(name)
    }

    fun setHindiVoice(name: String?) = viewModelScope.launch {
        container.settingsRepository.setHindiVoice(name)
    }

    fun setOverlaySize(size: OverlaySize) = viewModelScope.launch {
        container.settingsRepository.setOverlaySize(size)
    }

    fun resetOverlayPosition() = viewModelScope.launch {
        container.settingsRepository.resetOverlayPosition()
    }

    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch {
        container.settingsRepository.setThemeMode(mode)
    }

    fun toggleExcludedPackage(packageName: String) = viewModelScope.launch {
        container.settingsRepository.toggleExcludedPackage(packageName)
    }

    suspend fun exportHistoryJson(): String = container.historyRepository.exportAsJson()

    fun deleteAllHistory() = viewModelScope.launch {
        container.historyRepository.deleteAll(container.authRepository.state.value.account?.uid)
    }

    fun deleteAccountAndData(onComplete: () -> Unit) = viewModelScope.launch {
        val uid = container.authRepository.state.value.account?.uid
        container.historyRepository.deleteAll(uid)
        container.authRepository.deleteAccount()
        container.settingsRepository.clearAll()
        onComplete()
    }
}

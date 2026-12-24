package com.wisprflowback.app.data.repository

import com.wisprflowback.app.core.model.OverlaySize
import com.wisprflowback.app.core.model.ThemeMode
import com.wisprflowback.app.core.model.UserPreferences
import com.wisprflowback.app.data.local.PreferencesDataStore
import kotlinx.coroutines.flow.Flow

class SettingsRepository(private val dataStore: PreferencesDataStore) {

    val preferences: Flow<UserPreferences> = dataStore.preferences

    suspend fun update(transform: (UserPreferences) -> UserPreferences) {
        dataStore.update(transform)
    }

    suspend fun setOnboardingCompleted(completed: Boolean) = update {
        it.copy(onboardingCompleted = completed)
    }

    suspend fun setCalibrationCompleted(completed: Boolean) = update {
        it.copy(calibrationCompleted = completed)
    }

    suspend fun setServiceEnabled(enabled: Boolean) = update {
        it.copy(serviceEnabled = enabled, servicePaused = if (enabled) false else it.servicePaused)
    }

    suspend fun setServicePaused(paused: Boolean) = update {
        it.copy(servicePaused = paused)
    }

    suspend fun setDictationLanguage(code: String) = update {
        it.copy(dictationLanguageCode = code)
    }

    suspend fun setTtsLanguage(code: String) = update {
        it.copy(ttsLanguageCode = code)
    }

    suspend fun setAutoDetectLanguage(enabled: Boolean) = update {
        it.copy(autoDetectLanguage = enabled)
    }

    suspend fun setPreferHinglish(enabled: Boolean) = update {
        it.copy(preferHinglishHandling = enabled)
    }

    suspend fun setTtsSpeed(speed: Float) = update {
        it.copy(ttsSpeed = speed.coerceIn(0.75f, 2.0f))
    }

    suspend fun setEnglishVoice(voiceName: String?) = update {
        it.copy(englishTtsVoiceName = voiceName)
    }

    suspend fun setHindiVoice(voiceName: String?) = update {
        it.copy(hindiTtsVoiceName = voiceName)
    }

    suspend fun setOverlaySize(size: OverlaySize) = update {
        it.copy(overlaySize = size)
    }

    suspend fun setOverlayPosition(x: Int, y: Int) = update {
        it.copy(overlayPositionX = x, overlayPositionY = y)
    }

    suspend fun resetOverlayPosition() = update {
        it.copy(overlayPositionX = -1, overlayPositionY = -1)
    }

    suspend fun setThemeMode(mode: ThemeMode) = update {
        it.copy(themeMode = mode)
    }

    suspend fun toggleExcludedPackage(packageName: String) = update { prefs ->
        val next = prefs.excludedPackages.toMutableSet()
        if (!next.add(packageName)) {
            next.remove(packageName)
        }
        prefs.copy(excludedPackages = next)
    }

    suspend fun clearAll() = dataStore.clearAll()
}

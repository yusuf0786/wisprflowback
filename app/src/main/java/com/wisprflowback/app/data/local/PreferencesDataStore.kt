package com.wisprflowback.app.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.wisprflowback.app.core.model.DefaultExcludedPackages
import com.wisprflowback.app.core.model.OverlaySize
import com.wisprflowback.app.core.model.SupportedLanguages
import com.wisprflowback.app.core.model.ThemeMode
import com.wisprflowback.app.core.model.UserPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.userPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "user_preferences"
)

class PreferencesDataStore(context: Context) {

    private val dataStore = context.applicationContext.userPreferencesDataStore

    private object Keys {
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val CALIBRATION_COMPLETED = booleanPreferencesKey("calibration_completed")
        val SERVICE_ENABLED = booleanPreferencesKey("service_enabled")
        val SERVICE_PAUSED = booleanPreferencesKey("service_paused")
        val DICTATION_LANGUAGE = stringPreferencesKey("dictation_language")
        val TTS_LANGUAGE = stringPreferencesKey("tts_language")
        val AUTO_DETECT_LANGUAGE = booleanPreferencesKey("auto_detect_language")
        val PREFER_HINGLISH = booleanPreferencesKey("prefer_hinglish")
        val ENGLISH_TTS_VOICE = stringPreferencesKey("english_tts_voice")
        val HINDI_TTS_VOICE = stringPreferencesKey("hindi_tts_voice")
        val TTS_SPEED = floatPreferencesKey("tts_speed")
        val USE_CLOUD_TTS = booleanPreferencesKey("use_cloud_tts")
        val OFFLINE_MODE_ONLY = booleanPreferencesKey("offline_mode_only")
        val LLM_CLEANUP_ENABLED = booleanPreferencesKey("llm_cleanup_enabled")
        val LLM_ENDPOINT_URL = stringPreferencesKey("llm_endpoint_url")
        val LLM_API_KEY = stringPreferencesKey("llm_api_key")
        val HISTORY_ENABLED = booleanPreferencesKey("history_enabled")
        val CLOUD_SYNC_OPT_IN = booleanPreferencesKey("cloud_sync_opt_in")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val OVERLAY_SIZE = stringPreferencesKey("overlay_size")
        val OVERLAY_POS_X = intPreferencesKey("overlay_pos_x")
        val OVERLAY_POS_Y = intPreferencesKey("overlay_pos_y")
        val EXCLUDED_PACKAGES = stringSetPreferencesKey("excluded_packages")
    }

    val preferences: Flow<UserPreferences> = dataStore.data
        .catch { error ->
            if (error is IOException) emit(emptyPreferences()) else throw error
        }
        .map { prefs ->
            UserPreferences(
                onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
                calibrationCompleted = prefs[Keys.CALIBRATION_COMPLETED] ?: false,
                serviceEnabled = prefs[Keys.SERVICE_ENABLED] ?: false,
                servicePaused = prefs[Keys.SERVICE_PAUSED] ?: false,
                dictationLanguageCode = prefs[Keys.DICTATION_LANGUAGE] ?: SupportedLanguages.AUTO_CODE,
                ttsLanguageCode = prefs[Keys.TTS_LANGUAGE] ?: SupportedLanguages.AUTO_CODE,
                autoDetectLanguage = prefs[Keys.AUTO_DETECT_LANGUAGE] ?: true,
                preferHinglishHandling = prefs[Keys.PREFER_HINGLISH] ?: true,
                englishTtsVoiceName = prefs[Keys.ENGLISH_TTS_VOICE]?.takeIf { it.isNotBlank() },
                hindiTtsVoiceName = prefs[Keys.HINDI_TTS_VOICE]?.takeIf { it.isNotBlank() },
                ttsSpeed = (prefs[Keys.TTS_SPEED] ?: 1.0f).coerceIn(0.75f, 2.0f),
                useCloudTts = prefs[Keys.USE_CLOUD_TTS] ?: false,
                offlineModeOnly = prefs[Keys.OFFLINE_MODE_ONLY] ?: false,
                llmCleanupEnabled = prefs[Keys.LLM_CLEANUP_ENABLED] ?: true,
                llmEndpointUrl = prefs[Keys.LLM_ENDPOINT_URL] ?: "",
                llmApiKey = prefs[Keys.LLM_API_KEY] ?: "",
                historyEnabled = prefs[Keys.HISTORY_ENABLED] ?: true,
                cloudSyncOptIn = prefs[Keys.CLOUD_SYNC_OPT_IN] ?: false,
                hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
                themeMode = runCatching {
                    ThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: ThemeMode.SYSTEM.name)
                }.getOrDefault(ThemeMode.SYSTEM),
                overlaySize = runCatching {
                    OverlaySize.valueOf(prefs[Keys.OVERLAY_SIZE] ?: OverlaySize.NORMAL.name)
                }.getOrDefault(OverlaySize.NORMAL),
                overlayPositionX = prefs[Keys.OVERLAY_POS_X] ?: -1,
                overlayPositionY = prefs[Keys.OVERLAY_POS_Y] ?: -1,
                excludedPackages = prefs[Keys.EXCLUDED_PACKAGES] ?: DefaultExcludedPackages.packages
            )
        }

    suspend fun update(transform: (UserPreferences) -> UserPreferences) {
        dataStore.edit { prefs ->
            val current = UserPreferences(
                onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
                calibrationCompleted = prefs[Keys.CALIBRATION_COMPLETED] ?: false,
                serviceEnabled = prefs[Keys.SERVICE_ENABLED] ?: false,
                servicePaused = prefs[Keys.SERVICE_PAUSED] ?: false,
                dictationLanguageCode = prefs[Keys.DICTATION_LANGUAGE] ?: SupportedLanguages.AUTO_CODE,
                ttsLanguageCode = prefs[Keys.TTS_LANGUAGE] ?: SupportedLanguages.AUTO_CODE,
                autoDetectLanguage = prefs[Keys.AUTO_DETECT_LANGUAGE] ?: true,
                preferHinglishHandling = prefs[Keys.PREFER_HINGLISH] ?: true,
                englishTtsVoiceName = prefs[Keys.ENGLISH_TTS_VOICE]?.takeIf { it.isNotBlank() },
                hindiTtsVoiceName = prefs[Keys.HINDI_TTS_VOICE]?.takeIf { it.isNotBlank() },
                ttsSpeed = prefs[Keys.TTS_SPEED] ?: 1.0f,
                useCloudTts = prefs[Keys.USE_CLOUD_TTS] ?: false,
                offlineModeOnly = prefs[Keys.OFFLINE_MODE_ONLY] ?: false,
                llmCleanupEnabled = prefs[Keys.LLM_CLEANUP_ENABLED] ?: true,
                llmEndpointUrl = prefs[Keys.LLM_ENDPOINT_URL] ?: "",
                llmApiKey = prefs[Keys.LLM_API_KEY] ?: "",
                historyEnabled = prefs[Keys.HISTORY_ENABLED] ?: true,
                cloudSyncOptIn = prefs[Keys.CLOUD_SYNC_OPT_IN] ?: false,
                hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
                themeMode = runCatching {
                    ThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: ThemeMode.SYSTEM.name)
                }.getOrDefault(ThemeMode.SYSTEM),
                overlaySize = runCatching {
                    OverlaySize.valueOf(prefs[Keys.OVERLAY_SIZE] ?: OverlaySize.NORMAL.name)
                }.getOrDefault(OverlaySize.NORMAL),
                overlayPositionX = prefs[Keys.OVERLAY_POS_X] ?: -1,
                overlayPositionY = prefs[Keys.OVERLAY_POS_Y] ?: -1,
                excludedPackages = prefs[Keys.EXCLUDED_PACKAGES] ?: DefaultExcludedPackages.packages
            )
            val updated = transform(current)
            prefs[Keys.ONBOARDING_COMPLETED] = updated.onboardingCompleted
            prefs[Keys.CALIBRATION_COMPLETED] = updated.calibrationCompleted
            prefs[Keys.SERVICE_ENABLED] = updated.serviceEnabled
            prefs[Keys.SERVICE_PAUSED] = updated.servicePaused
            prefs[Keys.DICTATION_LANGUAGE] = updated.dictationLanguageCode
            prefs[Keys.TTS_LANGUAGE] = updated.ttsLanguageCode
            prefs[Keys.AUTO_DETECT_LANGUAGE] = updated.autoDetectLanguage
            prefs[Keys.PREFER_HINGLISH] = updated.preferHinglishHandling
            prefs[Keys.ENGLISH_TTS_VOICE] = updated.englishTtsVoiceName.orEmpty()
            prefs[Keys.HINDI_TTS_VOICE] = updated.hindiTtsVoiceName.orEmpty()
            prefs[Keys.TTS_SPEED] = updated.ttsSpeed.coerceIn(0.75f, 2.0f)
            prefs[Keys.USE_CLOUD_TTS] = updated.useCloudTts
            prefs[Keys.OFFLINE_MODE_ONLY] = updated.offlineModeOnly
            prefs[Keys.LLM_CLEANUP_ENABLED] = updated.llmCleanupEnabled
            prefs[Keys.LLM_ENDPOINT_URL] = updated.llmEndpointUrl
            prefs[Keys.LLM_API_KEY] = updated.llmApiKey
            prefs[Keys.HISTORY_ENABLED] = updated.historyEnabled
            prefs[Keys.CLOUD_SYNC_OPT_IN] = updated.cloudSyncOptIn
            prefs[Keys.HAPTICS_ENABLED] = updated.hapticsEnabled
            prefs[Keys.THEME_MODE] = updated.themeMode.name
            prefs[Keys.OVERLAY_SIZE] = updated.overlaySize.name
            prefs[Keys.OVERLAY_POS_X] = updated.overlayPositionX
            prefs[Keys.OVERLAY_POS_Y] = updated.overlayPositionY
            prefs[Keys.EXCLUDED_PACKAGES] = updated.excludedPackages
        }
    }

    suspend fun clearAll() {
        dataStore.edit { it.clear() }
    }
}

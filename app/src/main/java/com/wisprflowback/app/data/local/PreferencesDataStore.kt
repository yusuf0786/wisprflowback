package com.wisprflowback.app.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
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
        .map { it.toUserPreferences() }

    suspend fun update(transform: (UserPreferences) -> UserPreferences) {
        dataStore.edit { prefs ->
            prefs.applyUserPreferences(transform(prefs.toUserPreferences()))
        }
    }

    suspend fun clearAll() {
        dataStore.edit { it.clear() }
    }

    private fun Preferences.toUserPreferences(): UserPreferences = UserPreferences(
        onboardingCompleted = this[Keys.ONBOARDING_COMPLETED] ?: false,
        calibrationCompleted = this[Keys.CALIBRATION_COMPLETED] ?: false,
        serviceEnabled = this[Keys.SERVICE_ENABLED] ?: false,
        servicePaused = this[Keys.SERVICE_PAUSED] ?: false,
        dictationLanguageCode = this[Keys.DICTATION_LANGUAGE] ?: SupportedLanguages.AUTO_CODE,
        ttsLanguageCode = this[Keys.TTS_LANGUAGE] ?: SupportedLanguages.AUTO_CODE,
        autoDetectLanguage = this[Keys.AUTO_DETECT_LANGUAGE] ?: true,
        preferHinglishHandling = this[Keys.PREFER_HINGLISH] ?: true,
        englishTtsVoiceName = this[Keys.ENGLISH_TTS_VOICE]?.takeIf { it.isNotBlank() },
        hindiTtsVoiceName = this[Keys.HINDI_TTS_VOICE]?.takeIf { it.isNotBlank() },
        ttsSpeed = (this[Keys.TTS_SPEED] ?: 1.0f).coerceIn(0.75f, 2.0f),
        useCloudTts = this[Keys.USE_CLOUD_TTS] ?: false,
        offlineModeOnly = this[Keys.OFFLINE_MODE_ONLY] ?: false,
        llmCleanupEnabled = this[Keys.LLM_CLEANUP_ENABLED] ?: true,
        llmEndpointUrl = this[Keys.LLM_ENDPOINT_URL] ?: "",
        llmApiKey = this[Keys.LLM_API_KEY] ?: "",
        historyEnabled = this[Keys.HISTORY_ENABLED] ?: true,
        cloudSyncOptIn = this[Keys.CLOUD_SYNC_OPT_IN] ?: false,
        hapticsEnabled = this[Keys.HAPTICS_ENABLED] ?: true,
        themeMode = enumOrDefault(this[Keys.THEME_MODE], ThemeMode.SYSTEM),
        overlaySize = enumOrDefault(this[Keys.OVERLAY_SIZE], OverlaySize.NORMAL),
        overlayPositionX = this[Keys.OVERLAY_POS_X] ?: -1,
        overlayPositionY = this[Keys.OVERLAY_POS_Y] ?: -1,
        excludedPackages = this[Keys.EXCLUDED_PACKAGES] ?: DefaultExcludedPackages.packages
    )

    private fun MutablePreferences.applyUserPreferences(updated: UserPreferences) {
        this[Keys.ONBOARDING_COMPLETED] = updated.onboardingCompleted
        this[Keys.CALIBRATION_COMPLETED] = updated.calibrationCompleted
        this[Keys.SERVICE_ENABLED] = updated.serviceEnabled
        this[Keys.SERVICE_PAUSED] = updated.servicePaused
        this[Keys.DICTATION_LANGUAGE] = updated.dictationLanguageCode
        this[Keys.TTS_LANGUAGE] = updated.ttsLanguageCode
        this[Keys.AUTO_DETECT_LANGUAGE] = updated.autoDetectLanguage
        this[Keys.PREFER_HINGLISH] = updated.preferHinglishHandling
        this[Keys.ENGLISH_TTS_VOICE] = updated.englishTtsVoiceName.orEmpty()
        this[Keys.HINDI_TTS_VOICE] = updated.hindiTtsVoiceName.orEmpty()
        this[Keys.TTS_SPEED] = updated.ttsSpeed.coerceIn(0.75f, 2.0f)
        this[Keys.USE_CLOUD_TTS] = updated.useCloudTts
        this[Keys.OFFLINE_MODE_ONLY] = updated.offlineModeOnly
        this[Keys.LLM_CLEANUP_ENABLED] = updated.llmCleanupEnabled
        this[Keys.LLM_ENDPOINT_URL] = updated.llmEndpointUrl
        this[Keys.LLM_API_KEY] = updated.llmApiKey
        this[Keys.HISTORY_ENABLED] = updated.historyEnabled
        this[Keys.CLOUD_SYNC_OPT_IN] = updated.cloudSyncOptIn
        this[Keys.HAPTICS_ENABLED] = updated.hapticsEnabled
        this[Keys.THEME_MODE] = updated.themeMode.name
        this[Keys.OVERLAY_SIZE] = updated.overlaySize.name
        this[Keys.OVERLAY_POS_X] = updated.overlayPositionX
        this[Keys.OVERLAY_POS_Y] = updated.overlayPositionY
        this[Keys.EXCLUDED_PACKAGES] = updated.excludedPackages
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(raw: String?, default: T): T =
        raw?.let { runCatching { enumValueOf<T>(it) }.getOrNull() } ?: default
}

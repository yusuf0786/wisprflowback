package com.wisprflowback.app.di

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.wisprflowback.app.WisprFlowApplication
import com.wisprflowback.app.core.util.NetworkMonitor
import com.wisprflowback.app.core.util.TextCleanupEngine
import com.wisprflowback.app.data.firebase.AnalyticsTracker
import com.wisprflowback.app.data.firebase.AuthRepository
import com.wisprflowback.app.data.firebase.CloudSyncRepository
import com.wisprflowback.app.data.local.AppDatabase
import com.wisprflowback.app.data.local.PreferencesDataStore
import com.wisprflowback.app.data.repository.HistoryRepository
import com.wisprflowback.app.data.repository.InstalledAppsRepository
import com.wisprflowback.app.data.repository.SettingsRepository

/**
 * Lightweight, reflection-free dependency container owned by [WisprFlowApplication].
 * Keeps services, ViewModels, and Compose screens decoupled from concrete wiring
 * and avoids scattered `(application as WisprFlowApplication)` casts.
 */
interface AppContainer {
    val context: Context
    val database: AppDatabase
    val settingsRepository: SettingsRepository
    val historyRepository: HistoryRepository
    val installedAppsRepository: InstalledAppsRepository
    val authRepository: AuthRepository
    val analyticsTracker: AnalyticsTracker
    val networkMonitor: NetworkMonitor
    val textCleanupEngine: TextCleanupEngine
}

class DefaultAppContainer(override val context: Context) : AppContainer {
    override val database: AppDatabase by lazy { AppDatabase.getInstance(context) }
    private val dataStore: PreferencesDataStore by lazy { PreferencesDataStore(context) }
    private val cloudSync: CloudSyncRepository by lazy { CloudSyncRepository(context) }

    override val settingsRepository: SettingsRepository by lazy { SettingsRepository(dataStore) }
    override val historyRepository: HistoryRepository by lazy {
        HistoryRepository(database.historyDao(), cloudSync)
    }
    override val installedAppsRepository: InstalledAppsRepository by lazy {
        InstalledAppsRepository(context)
    }
    override val authRepository: AuthRepository by lazy { AuthRepository(context) }
    override val analyticsTracker: AnalyticsTracker by lazy { AnalyticsTracker(context) }
    override val networkMonitor: NetworkMonitor by lazy { NetworkMonitor(context) }
    override val textCleanupEngine: TextCleanupEngine by lazy { TextCleanupEngine() }
}

val Context.appContainer: AppContainer
    get() = (applicationContext as WisprFlowApplication).container

/**
 * Inline helper to construct ViewModels directly from [AppContainer] without
 * bringing in a heavy DI framework.
 */
@Suppress("UNCHECKED_CAST")
fun <VM : ViewModel> viewModelFactory(create: () -> VM): ViewModelProvider.Factory =
    object : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T = create() as T
    }

package com.wisprflowback.app

import android.app.Application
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

class WisprFlowApplication : Application() {

    lateinit var database: AppDatabase
        private set
    lateinit var settingsRepository: SettingsRepository
        private set
    lateinit var historyRepository: HistoryRepository
        private set
    lateinit var installedAppsRepository: InstalledAppsRepository
        private set
    lateinit var authRepository: AuthRepository
        private set
    lateinit var analyticsTracker: AnalyticsTracker
        private set
    lateinit var networkMonitor: NetworkMonitor
        private set
    lateinit var textCleanupEngine: TextCleanupEngine
        private set

    override fun onCreate() {
        super.onCreate()
        database = AppDatabase.getInstance(this)
        val dataStore = PreferencesDataStore(this)
        settingsRepository = SettingsRepository(dataStore)
        val cloudSync = CloudSyncRepository(this)
        historyRepository = HistoryRepository(database.historyDao(), cloudSync)
        installedAppsRepository = InstalledAppsRepository(this)
        authRepository = AuthRepository(this)
        analyticsTracker = AnalyticsTracker(this)
        networkMonitor = NetworkMonitor(this)
        textCleanupEngine = TextCleanupEngine()
    }
}

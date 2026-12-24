package com.wisprflowback.app.ui.dashboard

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.wisprflowback.app.WisprFlowApplication
import com.wisprflowback.app.core.model.PermissionStatus
import com.wisprflowback.app.core.model.UserPreferences
import com.wisprflowback.app.core.model.WeeklyStats
import com.wisprflowback.app.core.util.PermissionHelper
import com.wisprflowback.app.service.OverlayControllerState
import com.wisprflowback.app.service.OverlayForegroundService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DashboardUiState(
    val preferences: UserPreferences = UserPreferences(),
    val weeklyStats: WeeklyStats = WeeklyStats(),
    val permissions: PermissionStatus = PermissionStatus(),
    val isOnline: Boolean = true,
    val isServiceRunning: Boolean = false
)

class DashboardViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as WisprFlowApplication
    private val _permissions = MutableStateFlow(PermissionHelper.checkAll(application))

    val uiState: StateFlow<DashboardUiState> = combine(
        app.settingsRepository.preferences,
        app.historyRepository.observeWeeklyStats(),
        _permissions,
        app.networkMonitor.isOnline,
        OverlayControllerState.serviceRunning
    ) { prefs, stats, perms, online, running ->
        DashboardUiState(
            preferences = prefs,
            weeklyStats = stats,
            permissions = perms,
            isOnline = online,
            isServiceRunning = running
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = DashboardUiState(permissions = PermissionHelper.checkAll(application))
    )

    fun refreshPermissions() {
        val status = PermissionHelper.checkAll(app)
        _permissions.value = status
        app.networkMonitor.refresh()
        // If permissions were revoked while the service was enabled, pause safely.
        if (!status.allCoreGranted && uiState.value.preferences.serviceEnabled) {
            viewModelScope.launch {
                app.settingsRepository.setServiceEnabled(false)
                OverlayForegroundService.stop(app)
            }
        }
    }

    fun toggleService(enable: Boolean) {
        val perms = PermissionHelper.checkAll(app)
        _permissions.value = perms
        if (enable && !perms.allCoreGranted) {
            return
        }
        viewModelScope.launch {
            app.settingsRepository.setServiceEnabled(enable)
            if (enable) {
                OverlayForegroundService.start(app)
                app.analyticsTracker.logEvent("overlay_enabled")
            } else {
                OverlayForegroundService.stop(app)
                app.analyticsTracker.logEvent("overlay_disabled")
            }
        }
    }

    fun togglePause() {
        viewModelScope.launch {
            val next = !uiState.value.preferences.servicePaused
            app.settingsRepository.setServicePaused(next)
        }
    }
}

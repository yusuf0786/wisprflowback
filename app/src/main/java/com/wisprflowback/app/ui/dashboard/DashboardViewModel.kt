package com.wisprflowback.app.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wisprflowback.app.core.model.PermissionStatus
import com.wisprflowback.app.core.model.UserPreferences
import com.wisprflowback.app.core.model.WeeklyStats
import com.wisprflowback.app.core.util.PermissionHelper
import com.wisprflowback.app.di.AppContainer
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

class DashboardViewModel(
    private val container: AppContainer
) : ViewModel() {

    private val _permissions = MutableStateFlow(PermissionHelper.checkAll(container.context))

    val uiState: StateFlow<DashboardUiState> = combine(
        container.settingsRepository.preferences,
        container.historyRepository.observeWeeklyStats(),
        _permissions,
        container.networkMonitor.isOnline,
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
        initialValue = DashboardUiState(permissions = PermissionHelper.checkAll(container.context))
    )

    fun refreshPermissions() {
        val status = PermissionHelper.checkAll(container.context)
        _permissions.value = status
        container.networkMonitor.refresh()
        if (!status.allCoreGranted && uiState.value.preferences.serviceEnabled) {
            viewModelScope.launch {
                container.settingsRepository.setServiceEnabled(false)
                OverlayForegroundService.stop(container.context)
            }
        }
    }

    fun toggleService(enable: Boolean) {
        val perms = PermissionHelper.checkAll(container.context)
        _permissions.value = perms
        if (enable && !perms.allCoreGranted) return

        viewModelScope.launch {
            container.settingsRepository.setServiceEnabled(enable)
            if (enable) {
                OverlayForegroundService.start(container.context)
                container.analyticsTracker.logEvent("overlay_enabled")
            } else {
                OverlayForegroundService.stop(container.context)
                container.analyticsTracker.logEvent("overlay_disabled")
            }
        }
    }

    fun togglePause() {
        viewModelScope.launch {
            container.settingsRepository.setServicePaused(!uiState.value.preferences.servicePaused)
        }
    }
}

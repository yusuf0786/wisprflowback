package com.wisprflowback.app.service

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.wisprflowback.app.WisprFlowApplication
import com.wisprflowback.app.core.util.PermissionHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Quick Settings tile so users can enable or pause the floating assistant
 * directly from the notification shade without opening the app.
 */
class WisprQuickSettingsTileService : TileService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onStartListening() {
        super.onStartListening()
        scope.launch {
            val app = application as WisprFlowApplication
            val prefs = app.settingsRepository.preferences.first()
            updateTileUi(active = prefs.serviceEnabled && !prefs.servicePaused)
        }
    }

    override fun onClick() {
        super.onClick()
        scope.launch {
            val app = application as WisprFlowApplication
            val prefs = app.settingsRepository.preferences.first()
            val perms = PermissionHelper.checkAll(this@WisprQuickSettingsTileService)
            if (!perms.allCoreGranted) {
                updateTileUi(active = false)
                return@launch
            }
            val nextEnabled = !(prefs.serviceEnabled && !prefs.servicePaused)
            app.settingsRepository.setServiceEnabled(nextEnabled)
            if (nextEnabled) {
                OverlayForegroundService.start(this@WisprQuickSettingsTileService)
            } else {
                OverlayForegroundService.stop(this@WisprQuickSettingsTileService)
            }
            updateTileUi(active = nextEnabled)
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun updateTileUi(active: Boolean) {
        val tile = qsTile ?: return
        tile.state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.subtitle = if (active) "Active" else "Off"
        tile.updateTile()
    }
}

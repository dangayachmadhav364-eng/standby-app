package com.personal.standby.tile

import android.app.PendingIntent
import android.content.Intent
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.personal.standby.overlay.LaunchTarget
import com.personal.standby.overlay.LumeLaunchRouter
import com.personal.standby.overlay.LumeOverlayService
import com.personal.standby.prefs.StandByPreferences
import com.personal.standby.ui.LumeActivity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

/**
 * One-tap Quick Settings tile for Samsung One UI / Android 14+ shade.
 */
class LumeTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        refreshTileState()
    }

    override fun onClick() {
        super.onClick()
        if (LumeOverlayService.isRunning) {
            startService(
                Intent(this, LumeOverlayService::class.java).apply {
                    action = LumeOverlayService.ACTION_STOP
                }
            )
            refreshTileState(forceInactive = true)
            return
        }

        val overlayEnabled = runBlocking {
            runCatching {
                StandByPreferences(applicationContext).settingsFlow.first().overlayLaunchEnabled
            }.getOrDefault(false)
        }

        val target = LumeLaunchRouter.resolveLaunchTarget(
            overlayEnabled = overlayEnabled,
            canDrawOverlays = LumeLaunchRouter.canDrawOverlays(this),
            isDeviceLocked = isLocked || LumeLaunchRouter.isDeviceLocked(this)
        )

        if (target == LaunchTarget.OVERLAY_SERVICE) {
            LumeLaunchRouter.launch(this, overlayEnabled = true, fromChargingPrompt = false)
            refreshTileState(forceActive = true)
        } else {
            val actIntent = Intent(this, LumeActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            val pending = PendingIntent.getActivity(
                this,
                40,
                actIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            startActivityAndCollapse(pending)
        }
    }

    private fun refreshTileState(forceActive: Boolean = false, forceInactive: Boolean = false) {
        val tile = qsTile ?: return
        val active = when {
            forceInactive -> false
            forceActive -> true
            else -> LumeOverlayService.isRunning
        }
        tile.state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = "Lume"
        tile.subtitle = if (active) "Active" else "StandBy"
        tile.updateTile()
    }
}

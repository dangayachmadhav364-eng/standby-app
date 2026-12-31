package com.personal.standby.tile

import android.content.Intent
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.personal.standby.diagnostics.SessionTrigger
import com.personal.standby.overlay.LaunchTarget
import com.personal.standby.overlay.LumeLaunchRouter
import com.personal.standby.overlay.LumeOverlayService
import com.personal.standby.prefs.StandByPreferences
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

/**
 * One-tap Quick Settings tile for Samsung One UI / Android 14+ shade.
 * Works both unlocked and directly over the lock screen via BAL-opted-in PendingIntent.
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
            try {
                StandByPreferences(applicationContext).settingsFlow.first().overlayLaunchEnabled
            } catch (_: Exception) {
                false
            }
        }

        val target = LumeLaunchRouter.resolveLaunchTarget(
            overlayEnabled = overlayEnabled,
            canDrawOverlays = LumeLaunchRouter.canDrawOverlays(this),
            isDeviceLocked = isLocked || LumeLaunchRouter.isDeviceLocked(this)
        )

        if (target == LaunchTarget.OVERLAY_SERVICE) {
            LumeLaunchRouter.launch(
                context = this,
                overlayEnabled = true,
                fromChargingPrompt = false,
                trigger = SessionTrigger.QS_TILE
            )
            refreshTileState(forceActive = true)
        } else {
            val pending = LumeLaunchRouter.buildLockScreenActivityPendingIntent(
                context = this,
                requestCode = 40,
                fromChargingPrompt = false,
                trigger = SessionTrigger.QS_TILE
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

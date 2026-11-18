package com.nowpulse.app.tile

import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.nowpulse.app.di.AppContainer
import com.nowpulse.app.service.NowBarController

/**
 * Master Quick Settings tile that toggles the entire NowPulse live engine on or off.
 */
class NowPulseTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        refresh()
    }

    override fun onClick() {
        super.onClick()
        val container = AppContainer.get(this)
        val activeCount = container.states.value.values.count { it.active }

        if (activeCount > 0) {
            NowBarController.stop(this)
        } else {
            NowBarController.start(this)
        }
        refresh()
    }

    private fun refresh() {
        val tile = qsTile ?: return
        val container = AppContainer.get(this)
        val activeCount = container.states.value.values.count { it.active }
        val isRunning = activeCount > 0

        tile.state = if (isRunning) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = "NowPulse"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = if (isRunning) "$activeCount pills active" else "Standing by"
        }
        tile.updateTile()
    }
}

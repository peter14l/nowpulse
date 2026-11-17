package com.nowpulse.app.tile

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.nowpulse.app.NowPulseConst
import com.nowpulse.app.di.AppContainer
import com.nowpulse.app.module.ModuleId
import com.nowpulse.app.service.NowBarController
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Quick Settings tile that starts / resumes the Pomodoro focus timer. */
class PomodoroTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        refresh()
    }

    override fun onClick() {
        super.onClick()
        val container = AppContainer.get(this)
        container.scope.launch {
            val prefs = container.modulePreferences.data.first()
            if (!prefs.pomodoroEnabled) {
                container.modulePreferences.setPomodoroEnabled(true)
            }
            container.clearDismissed(ModuleId.POMODORO)
            NowBarController.start(this@PomodoroTileService)
            container.engines[ModuleId.POMODORO]?.dispatch(NowPulseConst.BTN_RESUME)
            refresh()
        }
    }

    private fun refresh() {
        val tile = qsTile ?: return
        val container = AppContainer.get(this)
        val state = container.states.value[ModuleId.POMODORO]
        tile.state = if (state?.active == true) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = buildString {
            append("Pomodoro")
            state?.chipText?.let { if (it.isNotBlank()) append(" · ").append(it) }
        }
        tile.updateTile()
    }
}
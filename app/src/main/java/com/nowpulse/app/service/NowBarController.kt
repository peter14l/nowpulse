package com.nowpulse.app.service

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.nowpulse.app.NowPulseConst

/** Helper to start / message [NowBarOrchestratorService] as a foreground service. */
object NowBarController {
    fun start(context: Context) = dispatch(context, NowPulseConst.ACTION_START)

    fun stop(context: Context) = dispatch(context, NowPulseConst.ACTION_STOP_ALL)

    fun send(context: Context, action: String) = dispatch(context, action)

    fun button(context: Context, moduleKey: String, action: String) =
        dispatch(context, NowPulseConst.ACTION_BUTTON, moduleKey, action)

    private fun dispatch(context: Context, action: String, module: String? = null, button: String? = null) {
        val intent = Intent(context, NowBarOrchestratorService::class.java).setAction(action)
        module?.let { intent.putExtra(NowPulseConst.EXTRA_MODULE, it) }
        button?.let { intent.putExtra(NowPulseConst.EXTRA_ACTION, it) }
        runCatching { ContextCompat.startForegroundService(context, intent) }
    }
}
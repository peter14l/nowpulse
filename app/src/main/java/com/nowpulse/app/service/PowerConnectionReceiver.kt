package com.nowpulse.app.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.nowpulse.app.NowPulseConst
import android.os.BatteryManager

/** Auto-start the Smart Charging module on power connect / disconnect. */
class PowerConnectionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_POWER_CONNECTED ->
                NowBarController.send(context, NowPulseConst.ACTION_POWER_CONNECTED)
            Intent.ACTION_POWER_DISCONNECTED ->
                NowBarController.send(context, NowPulseConst.ACTION_POWER_DISCONNECTED)
        }
    }
}
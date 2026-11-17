package com.nowpulse.app.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Restarts the orchestrator after reboot / app update so modules resume. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_LOCKED_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            -> NowBarController.start(context)
        }
    }
}
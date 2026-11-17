package com.nowpulse.app.service

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.nowpulse.app.di.AppContainer
import com.nowpulse.app.module.BridgeModuleEngine
import com.nowpulse.app.module.ModuleId

/**
 * Listens for system notifications and relays ongoing/active activities to [BridgeModuleEngine].
 */
class NowBarNotificationListenerService : NotificationListenerService() {

    private fun bridgeEngine(): BridgeModuleEngine? =
        AppContainer.get(applicationContext).engines[ModuleId.BRIDGE] as? BridgeModuleEngine

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        sbn ?: return
        bridgeEngine()?.onNotificationPosted(sbn)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        sbn ?: return
        bridgeEngine()?.onNotificationRemoved(sbn)
    }
}

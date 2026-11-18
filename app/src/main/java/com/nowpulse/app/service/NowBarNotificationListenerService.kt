package com.nowpulse.app.service

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.nowpulse.app.di.AppContainer
import com.nowpulse.app.module.BridgeModuleEngine
import com.nowpulse.app.module.ModuleId

/**
 * Listens for system notifications and relays ongoing/active activities to [BridgeModuleEngine].
 *
 * Provides bidirectional notification lifecycle control:
 * - Listens for incoming and removed notifications.
 * - Filters out bulk "Clear All" cancellations so live pills remain in the Now Bar unless explicitly dismissed.
 * - Allows [BridgeModuleEngine] to cancel the respective system notification when its pill is dismissed.
 */
class NowBarNotificationListenerService : NotificationListenerService() {

    companion object {
        @Volatile
        var instance: NowBarNotificationListenerService? = null
            private set

        /**
         * Cancels the respective notification from the system notification shade/panel by key.
         */
        fun cancelNotificationByKey(key: String) {
            runCatching {
                instance?.cancelNotification(key)
            }
        }
    }

    private fun bridgeEngine(): BridgeModuleEngine? =
        AppContainer.get(applicationContext).engines[ModuleId.BRIDGE] as? BridgeModuleEngine

    override fun onListenerConnected() {
        super.onListenerConnected()
        instance = this
        runCatching {
            val engine = bridgeEngine() ?: return
            activeNotifications?.forEach { sbn ->
                engine.onNotificationPosted(sbn)
            }
        }
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        if (instance === this) instance = null
    }

    override fun onDestroy() {
        super.onDestroy()
        if (instance === this) instance = null
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        sbn ?: return
        bridgeEngine()?.onNotificationPosted(sbn)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        sbn ?: return
        bridgeEngine()?.onNotificationRemoved(sbn, -1)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?, rankingMap: RankingMap?, reason: Int) {
        sbn ?: return
        bridgeEngine()?.onNotificationRemoved(sbn, reason)
    }
}

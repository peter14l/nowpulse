package com.nowpulse.app.service

import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.IBinder
import androidx.core.content.ContextCompat
import com.nowpulse.app.NowPulseConst
import com.nowpulse.app.di.AppContainer
import com.nowpulse.app.notification.NowBarNotifier

/**
 * Unified, battery-efficient foreground service orchestrator.
 *
 * One FGS keeps the process (and every module engine) alive while a promoted
 * Now Bar notification is showing. Engines themselves live in [AppContainer] and
 * publish telemetry; this service only owns the foreground lifecycle and routes
 * power / screen / lock-screen button events into the orchestrator.
 */
class NowBarOrchestratorService : Service() {

    private val container by lazy { AppContainer.get(this) }
    private var screenReceiver: BroadcastReceiver? = null

    override fun onCreate() {
        super.onCreate()
        container.nowBarNotifier.ensureChannels()
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
        }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                when (intent?.action) {
                    Intent.ACTION_SCREEN_ON -> container.onScreen(true)
                    Intent.ACTION_SCREEN_OFF -> container.onScreen(false)
                    Intent.ACTION_POWER_CONNECTED -> container.onPower(true)
                    Intent.ACTION_POWER_DISCONNECTED -> container.onPower(false)
                }
            }
        }
        ContextCompat.registerReceiver(this, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        screenReceiver = receiver
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ensureForeground()
        when (intent?.action) {
            NowPulseConst.ACTION_START, null -> container.onPower(isPlugged())
            NowPulseConst.ACTION_STOP_ALL -> {
                container.stopAll()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
            NowPulseConst.ACTION_POWER_CONNECTED -> container.onPower(true)
            NowPulseConst.ACTION_POWER_DISCONNECTED -> container.onPower(false)
            NowPulseConst.ACTION_SCREEN_ON -> container.onScreen(true)
            NowPulseConst.ACTION_SCREEN_OFF -> container.onScreen(false)
            NowPulseConst.ACTION_BT_STATE -> container.onBluetoothChanged()
            NowPulseConst.ACTION_BUTTON -> container.dispatch(
                intent.getStringExtra(NowPulseConst.EXTRA_MODULE),
                intent.getStringExtra(NowPulseConst.EXTRA_ACTION),
                intent.getStringExtra(NowPulseConst.EXTRA_BRIDGE_KEY),
            )
            NowPulseConst.ACTION_TEST_PILL -> container.sendTestPill()
            NowPulseConst.ACTION_POLL_GITHUB -> container.pollGithubNow()
        }
        return START_STICKY
    }

    private fun ensureForeground() {
        val notification = container.nowBarNotifier.buildServiceNotification(container.activeCount())
        runCatching { startForeground(NowBarNotifier.SERVICE_NOTIF_ID, notification) }
            .onFailure { stopSelf() }
    }

    private fun isPlugged(): Boolean {
        val bm = getSystemService(Context.BATTERY_SERVICE) as? android.os.BatteryManager
        if (bm != null && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
            if (bm.isCharging) return true
        }
        val battery = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return false
        return battery.getIntExtra(android.os.BatteryManager.EXTRA_PLUGGED, 0) != 0
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        container.stopAll()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        screenReceiver?.let { runCatching { unregisterReceiver(it) } }
        container.nowBarNotifier.stopServiceNotification()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
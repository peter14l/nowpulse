package com.nowpulse.app.module

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import com.nowpulse.app.R
import com.nowpulse.app.data.prefs.Prefs
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Module 5 — Bluetooth Device Battery & Range Tracker.
 *
 * Listens for ACL connect/disconnect and the (hidden) ACTION_BATTERY_LEVEL
 * broadcast. Battery metadata keys (METADATA_MAIN_BATTERY / UNTETHERED_LEFT /
 * RIGHT / CASE) are OEM-gated and not part of the public SDK, so they are read
 * reflectively and gracefully ignored when unavailable. RSSI-derived proximity
 * and an optional out-of-range alert are best-effort per device.
 */
class BluetoothModuleEngine(private val ctx: ModuleContext) : NowBarModuleEngine {

    override val id = ModuleId.BLUETOOTH
    private val _state = MutableStateFlow(ModuleUiState(id = id))
    override val state = _state.asStateFlow()

    @Volatile
    private var running = false
    private var ticker: Job? = null
    private var prefsJob: Job? = null
    private var cfg: Prefs = Prefs()

    private var connected = false
    private var deviceName: String? = null
    private var batteryMain: Int? = null
    private var batteryLeft: Int? = null
    private var batteryRight: Int? = null
    private var batteryCase: Int? = null
    private var rssi: Int? = null

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent == null) return
            when (intent.action) {
                BluetoothDevice.ACTION_ACL_CONNECTED -> {
                    val device = bluetoothDevice(intent)
                    connected = true
                    deviceName = readName(device)
                    batteryMain = null; batteryLeft = null; batteryRight = null; batteryCase = null
                    rssi = device?.let(::readRssi)
                    readBattery(device)
                    refresh()
                }
                BluetoothDevice.ACTION_ACL_DISCONNECTED -> {
                    connected = false
                    batteryMain = null; batteryLeft = null; batteryRight = null; batteryCase = null; rssi = null
                    _state.value = _state.value.copy(active = false)
                }
                ACTION_BATTERY_LEVEL -> {
                    val level = intent.getIntExtra(EXTRA_BATTERY_LEVEL, -1)
                    if (level in 0..100) batteryMain = level
                    intent.getStringExtra(EXTRA_BATTERY_LEFT)?.toIntOrNull()?.let { batteryLeft = it }
                    intent.getStringExtra(EXTRA_BATTERY_RIGHT)?.toIntOrNull()?.let { batteryRight = it }
                    intent.getStringExtra(EXTRA_BATTERY_CASE)?.toIntOrNull()?.let { batteryCase = it }
                    refresh()
                }
                BluetoothAdapter.ACTION_STATE_CHANGED -> {
                    val enabled = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR) == BluetoothAdapter.STATE_ON
                    if (!enabled) { connected = false; _state.value = _state.value.copy(active = false) }
                }
            }
        }
    }

    override fun isRunning() = running

    override fun start() {
        if (running) return
        running = true
        prefsJob?.cancel()
        prefsJob = ctx.scope.launch { ctx.prefs.data.collect { cfg = it } }
        val filter = IntentFilter().apply {
            addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
            addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
            addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
            addAction(ACTION_BATTERY_LEVEL)
        }
        ContextCompat.registerReceiver(ctx.app, receiver, filter, ContextCompat.RECEIVER_EXPORTED)
        checkConnectedDevices()
        ticker = ctx.scope.launch {
            while (running) {
                if (connected) {
                    refresh()
                    delay(30_000)
                } else {
                    checkConnectedDevices()
                    delay(60_000)
                }
            }
        }
        refresh()
    }

    override fun stop() {
        running = false
        ticker?.cancel()
        prefsJob?.cancel()
        prefsJob = null
        runCatching { ctx.app.unregisterReceiver(receiver) }
        connected = false
        _state.value = _state.value.copy(active = false)
    }

    override fun dispatch(actionId: String) {
        if (actionId == "refresh") refresh()
    }

    private fun refresh() {
        if (!connected) {
            _state.value = _state.value.copy(active = false, headline = "Bluetooth", subtitle = "No device connected")
            return
        }
        val batt = batteryMain ?: batteryLeft
        val range = rangeLabel()
        val chip = if (batt != null) "${shortName()} ${batt}%" else shortName()
        val subtitle = buildString {
            append(shortName())
            if (batt != null) append("  •  $range")
        }
        val metrics = buildList {
            add(NowBarMetric("Device", deviceName ?: "Connected"))
            if (batt != null) add(NowBarMetric("Battery", "$batt%"))
            if (batteryLeft != null) add(NowBarMetric("Left", "${batteryLeft}%"))
            if (batteryRight != null) add(NowBarMetric("Right", "${batteryRight}%"))
            if (batteryCase != null) add(NowBarMetric("Case", "${batteryCase}%"))
            add(NowBarMetric("Range", range))
            rssi?.let { add(NowBarMetric("Signal", "$it dBm")) }
        }
        val rssiNow = rssi
        val alert = when {
            rssiNow != null && rssiNow < cfg.bluetoothAlertRssi -> "Weak signal (${rssiNow} dBm) — device may be far"
            batt != null && batt <= 20 -> "Low battery ($batt%)"
            else -> null
        }
        val headline = buildString {
            append(deviceName ?: "Bluetooth")
            if (batt != null) append("  •  $batt%")
        }

        _state.value = ModuleUiState(
            id = id,
            active = true,
            headline = headline,
            chipText = chip,
            subtitle = subtitle,
            percent = batt ?: 0,
            segments = listOf(NowBarSegment(100, NowColors.Cyan)),
            accent = NowColors.Cyan,
            metrics = metrics,
            actions = listOf(
                NowBarAction("refresh", "Refresh", R.drawable.ic_action_refresh),
            ),
            alert = alert,
        )
    }

    private fun checkConnectedDevices() {
        if (!hasConnectPermission()) return
        val bm = ctx.app.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager ?: return
        val adapter = bm.adapter ?: return
        if (!adapter.isEnabled) return

        val connectedGatt = runCatching {
            bm.getConnectedDevices(android.bluetooth.BluetoothProfile.GATT)
        }.getOrNull() ?: emptyList()

        val targetDevice = connectedGatt.firstOrNull() ?: runCatching {
            adapter.bondedDevices.firstOrNull { device ->
                val isConnectedMethod = device.javaClass.getMethod("isConnected")
                (isConnectedMethod.invoke(device) as? Boolean) == true
            }
        }.getOrNull()

        if (targetDevice != null) {
            connected = true
            deviceName = readName(targetDevice)
            rssi = readRssi(targetDevice)
            readBattery(targetDevice)
        }
    }

    private fun shortName(): String {
        val n = deviceName ?: return "Bluetooth"
        return when {
            n.length <= 14 -> n
            n.contains("Buds", true) -> "Buds"
            else -> n.take(14)
        }
    }

    private fun rangeLabel(): String {
        val r = rssi ?: return "Near"
        return when {
            r >= -60 -> "Strong • Near"
            r >= -75 -> "Moderate"
            else -> "Weak • Far"
        }
    }

    private fun bluetoothDevice(intent: Intent): BluetoothDevice? = runCatching {
        @Suppress("DEPRECATION")
        intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE) as? BluetoothDevice
    }.getOrNull()

    private fun hasConnectPermission(): Boolean =
        ContextCompat.checkSelfPermission(ctx.app, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED

    private fun readName(device: BluetoothDevice?): String? {
        if (device == null || !hasConnectPermission()) return null
        return runCatching { device.name }.getOrNull()
    }

    private fun readRssi(device: BluetoothDevice?): Int? {
        if (device == null) return null
        return runCatching {
            device.javaClass.getMethod("getRssi").invoke(device) as? Int
        }.getOrNull()
    }

    private fun readBattery(device: BluetoothDevice?) {
        if (device == null) return
        batteryMain = batteryMain ?: readMeta(device, "METADATA_MAIN_BATTERY")
        batteryLeft = readMeta(device, "METADATA_UNTETHERED_LEFT_BATTERY")
        batteryRight = readMeta(device, "METADATA_UNTETHERED_RIGHT_BATTERY")
        batteryCase = readMeta(device, "METADATA_UNTETHERED_CASE_BATTERY")
    }

    private fun readMeta(device: BluetoothDevice, fieldName: String): Int? {
        val key = runCatching {
            BluetoothDevice::class.java.getDeclaredField(fieldName).getInt(null)
        }.getOrNull() ?: return null
        return runCatching {
            val m = device.javaClass.getMethod("getMetadataInt", Int::class.javaPrimitiveType)
            (m.invoke(device, key) as? Int)?.takeIf { it in 0..100 }
        }.getOrNull()
    }

    companion object {
        // AOSP hidden broadcast/extra string constants (not in the public SDK).
        private const val ACTION_BATTERY_LEVEL = "android.bluetooth.device.action.BATTERY_LEVEL"
        private const val EXTRA_BATTERY_LEVEL = "android.bluetooth.device.extra.BATTERY_LEVEL"
        private const val EXTRA_BATTERY_LEFT = "android.bluetooth.device.extra.BATTERY_LEVEL_LEFT"
        private const val EXTRA_BATTERY_RIGHT = "android.bluetooth.device.extra.BATTERY_LEVEL_RIGHT"
        private const val EXTRA_BATTERY_CASE = "android.bluetooth.device.extra.BATTERY_LEVEL_CASE"
    }
}
package com.nowpulse.app.module

import android.os.BatteryManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import com.nowpulse.app.NowPulseConst
import com.nowpulse.app.data.db.ChargeSessionEntity
import com.nowpulse.app.data.prefs.Prefs
import com.nowpulse.app.util.ChargeMath
import com.nowpulse.app.util.Fmt
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Module 1 — Smart Charging & Thermal Dashboard.
 *
 * Reads BatteryManager telemetry every 3s, computes accurate wattage via
 * [ChargeMath] (µA/mA auto-detection + sign inversion), and renders a segmented
 * fast/trickle progress bar with a target-charge-limit milestone.
 */
class ChargingModuleEngine(private val ctx: ModuleContext) : NowBarModuleEngine {

    override val id = ModuleId.CHARGING
    private val _state = MutableStateFlow(ModuleUiState(id = id))
    override val state = _state.asStateFlow()

    @Volatile
    private var running = false
    private var job: Job? = null
    private var prefsJob: Job? = null
    private var cfg: Prefs = Prefs()

    private var sessionStartLevel = -1
    private var sessionStartMs = 0L
    private var peakWattage = 0.0
    private var peakTemp = 0.0
    private var lastPct = 0
    private var lastTier = "Standard USB"
    private var lastVolts = 0.0
    private var lastMilliAmps = 0.0

    @Volatile
    private var muted = false
    private var alertedTemp = false
    private var alertedTarget = false

    override fun isRunning() = running

    override fun start() {
        if (running) return
        running = true
        muted = false
        alertedTemp = false
        alertedTarget = false
        sessionStartLevel = -1
        peakWattage = 0.0
        peakTemp = 0.0
        prefsJob = ctx.scope.launch { ctx.prefs.data.collect { cfg = it } }
        job = ctx.scope.launch {
            while (running) {
                tick()
                delay(3_000)
            }
        }
        tick()
    }

    override fun stop() {
        if (!running) return
        running = false
        job?.cancel()
        prefsJob?.cancel()
        finalizeSession()
        _state.value = _state.value.copy(active = false)
    }

    override fun dispatch(actionId: String) {
        when (actionId) {
            NowPulseConst.BTN_MUTE -> { muted = !muted; tick() }
            else -> Unit
        }
    }

    private fun tick() {
        val battery = ctx.app.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = battery?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = (battery?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100).coerceAtLeast(1)
        val pct = if (level >= 0) (level * 100 / scale) else 0
        val voltageMv = battery?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, -1) ?: -1
        val tempTenths = battery?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1) ?: -1
        val temp = if (tempTenths >= 0) tempTenths / 10.0 else 0.0
        val bm = ctx.app.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        val bmIsCharging = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) bm.isCharging else false
        val pluggedType = battery?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
        val plugged = pluggedType != 0 || bmIsCharging

        if (!plugged) {
            _state.value = _state.value.copy(active = false)
            stop()
            return
        }
        val rawCurrent = runCatching {
            bm.getLongProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
        }.getOrDefault(0L)
        val milliAmps = ChargeMath.normalizeMilliAmps(rawCurrent.toDouble(), cfg.chargingUnitAuto)
        val volts = if (voltageMv > 0) voltageMv / 1000.0 else 0.0
        val watts = abs(ChargeMath.watts(voltageMv, milliAmps, invertSign = false))
        val tier = ChargeMath.chargerTier(pluggedType, watts)

        val now = System.currentTimeMillis()
        if (sessionStartLevel < 0) {
            sessionStartLevel = pct
            sessionStartMs = now
        }
        lastPct = pct
        lastTier = tier
        lastVolts = volts
        lastMilliAmps = milliAmps
        peakWattage = maxOf(peakWattage, watts)
        peakTemp = maxOf(peakTemp, temp)

        val elapsedMin = ((now - sessionStartMs) / 60_000.0)
        val gain = ChargeMath.sessionGain(sessionStartLevel, pct)
        val gainPerMin = if (elapsedMin > 0.05) gain / elapsedMin else 0.0

        val target = cfg.chargingTargetLimit
        val minutesLeft = ChargeMath.estimateMinutesRemaining(pct, target, gainPerMin)

        val alert = buildAlert(temp, pct, target)
        maybeAlert(temp, pct, target)

        val cycleCount = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            // Android 14+ (API 34+) BatteryManager.BATTERY_PROPERTY_CYCLE_COUNT; may require BATTERY_STATS on some builds
            runCatching { bm.getIntProperty(7) }.getOrDefault(-1)
        } else -1

        val chip = "${watts.roundToInt()}W  •  ${pct}%"
        val timeText = when {
            pct >= target -> "Target ${target}% reached"
            minutesLeft != null -> "${target}% in ${minutesLeft}m"
            else -> "Charging"
        }
        val headlineText = "$tier  •  ${"%.1f".format(watts)}W"
        val subtitle = "$timeText  •  ${temp.roundToInt()}°C  •  +$gain%"

        val metrics = buildList {
            add(NowBarMetric("Voltage", "${"%.1f".format(volts)} V"))
            add(NowBarMetric("Current", "${milliAmps.roundToInt()} mA"))
            add(NowBarMetric("Temp", "${"%.1f".format(temp)}°C"))
            add(NowBarMetric("Peak", "${peakWattage.roundToInt()} W"))
            add(NowBarMetric("Gain", "+$gain%"))
            add(NowBarMetric("Elapsed", Fmt.hm(elapsedMin.toLong())))
            if (cycleCount > 0) {
                add(NowBarMetric("Cycles", "$cycleCount"))
            }
        }

        _state.value = ModuleUiState(
            id = id,
            active = true,
            headline = headlineText,
            chipText = chip,
            subtitle = subtitle,
            percent = pct,
            segments = listOf(
                NowBarSegment(80, NowColors.Primary),
                NowBarSegment(20, NowColors.Amber),
            ),
            points = listOf(NowBarPoint(target.coerceIn(0, 100), NowColors.White)),
            accent = NowColors.Primary,
            metrics = metrics,
            actions = listOf(
                NowBarAction(NowPulseConst.BTN_DISMISS, "Dismiss", com.nowpulse.app.R.drawable.ic_action_dismiss),
                NowBarAction(NowPulseConst.BTN_MUTE, if (muted) "Unmute" else "Mute", com.nowpulse.app.R.drawable.ic_action_mute),
            ),
            alert = alert,
        )
    }

    private fun buildAlert(temp: Double, pct: Int, target: Int): String? {
        if (muted) return null
        return when {
            temp >= cfg.chargingTempLimit -> "Thermal: ${temp.roundToInt()}°C — remove case to cool"
            pct >= target -> "Charge limit $target% reached — unplug to preserve battery"
            else -> null
        }
    }

    private fun maybeAlert(temp: Double, pct: Int, target: Int) {
        if (muted || !cfg.chargingAlertChime) return
        if (temp >= cfg.chargingTempLimit && !alertedTemp) {
            alertedTemp = true
            vibrate()
            playChime()
        }
        if (pct >= target && !alertedTarget) {
            alertedTarget = true
            vibrate()
            playChime()
        }
    }

    private fun playChime() {
        runCatching {
            val uri = android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_NOTIFICATION)
            val ringtone = android.media.RingtoneManager.getRingtone(ctx.app, uri)
            ringtone?.play()
        }
    }

    private fun vibrate() {
        val vib = ctx.app.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vib.vibrate(VibrationEffect.createOneShot(220, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
            @Suppress("DEPRECATION")
            vib.vibrate(220)
        }
    }

    private fun finalizeSession() {
        val startLevel = sessionStartLevel
        if (startLevel < 0) return
        val session = ChargeSessionEntity(
            startedAt = sessionStartMs,
            endedAt = System.currentTimeMillis(),
            startLevel = startLevel,
            endLevel = lastPct,
            peakWattage = peakWattage,
            peakTempC = peakTemp,
            chargerTier = lastTier,
        )
        ctx.scope.launch { ctx.db.chargeDao().insert(session) }
        sessionStartLevel = -1
    }
}
package com.nowpulse.app.module

import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import android.os.Process
import android.os.VibrationEffect
import android.os.Vibrator
import com.nowpulse.app.data.db.SotSessionEntity
import com.nowpulse.app.data.prefs.Prefs
import com.nowpulse.app.util.Fmt
import com.nowpulse.app.util.SotMath
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.Calendar
import kotlin.math.roundToInt

/**
 * Module 3 — Screen-On Time & Battery Drain Pacer.
 *
 * Accumulates screen-on time from ACTION_SCREEN_ON/OFF events, tracks the
 * battery drop since the device was last unplugged, and derives live active
 * drain (%/hr) plus a remaining-battery estimate. Colours shift green -> amber
 * (80% budget) -> red (over budget).
 */
class SotModuleEngine(private val ctx: ModuleContext) : NowBarModuleEngine {

    override val id = ModuleId.SOT
    private val _state = MutableStateFlow(ModuleUiState(id = id))
    override val state = _state.asStateFlow()

    @Volatile
    private var running = false
    private var ticker: Job? = null
    private var prefsJob: Job? = null
    private var cfg: Prefs = Prefs()

    private var accumulatedOnMs = 0L
    private var screenOnStart: Long? = null
    private var sessionStartMs = 0L
    private var unpluggedAt = 0L
    private var batteryStart = 100
    private var batteryEnd = 100
    private var lastPlugged = true

    private var cachedTopApp: Pair<String, Long>? = null
    private var lastTopAppCheckMs = 0L
    private var alertedContinuous = false

    override fun isRunning() = running

    override fun start() {
        if (running) return
        running = true
        sessionStartMs = System.currentTimeMillis()
        unpluggedAt = sessionStartMs
        prefsJob?.cancel()
        prefsJob = ctx.scope.launch { ctx.prefs.data.collect { cfg = it } }
        ctx.scope.launch {
            accumulatedOnMs = ctx.db.sotDao().byDate(today())?.screenOnMs ?: 0L
            val pm = ctx.app.getSystemService(Context.POWER_SERVICE) as PowerManager
            val isScreenOn = pm.isInteractive
            if (isScreenOn) screenOnStart = System.currentTimeMillis()
            val pct = currentBattery()
            batteryEnd = pct
            batteryStart = pct
            if (isScreenOn) {
                startTicker()
            } else {
                tick()
            }
        }
    }

    override fun stop() {
        running = false
        stopTicker()
        prefsJob?.cancel()
        prefsJob = null
        persist()
        screenOnStart = null
        _state.value = _state.value.copy(active = false)
    }

    override fun dispatch(actionId: String) {
        when (actionId) {
            "screen_on" -> {
                if (running) {
                    if (screenOnStart == null) screenOnStart = System.currentTimeMillis()
                    startTicker()
                }
            }
            "screen_off" -> {
                if (running) {
                    screenOnStart?.let { accumulatedOnMs += System.currentTimeMillis() - it }
                    screenOnStart = null
                    persist()
                    stopTicker()
                }
            }
            else -> Unit
        }
    }

    private fun startTicker() {
        stopTicker()
        ticker = ctx.scope.launch {
            while (running && screenOnStart != null) {
                tick()
                delay(5_000)
            }
        }
        tick()
    }

    private fun stopTicker() {
        ticker?.cancel()
        ticker = null
    }

    private fun tick() {
        val now = System.currentTimeMillis()
        val pct = currentBattery()
        val plugged = isPlugged()
        if (lastPlugged && !plugged) {
            batteryStart = pct
            unpluggedAt = now
        }
        lastPlugged = plugged
        batteryEnd = pct

        val onMs = currentOnMs(now)
        val onMinutes = onMs / 60_000L
        val budget = cfg.sotBudgetMinutes
        val ratio = if (budget > 0) onMinutes.toDouble() / budget else 0.0
        val accent = SotMath.colorForRatio(ratio)

        val drop = (batteryStart - batteryEnd).coerceAtLeast(0)
        val hours = ((if (unpluggedAt > 0) now - unpluggedAt else 0L) / 3_600_000.0)
        val drain = if (!plugged && hours > 0.01) drop / hours else 0.0
        val remaining = SotMath.estimateRemainingMinutes(batteryEnd, drain)

        val offMs = ((now - sessionStartMs) - onMs).coerceAtLeast(0L)

        // Query top app usage (cached for 30s)
        if (now - lastTopAppCheckMs > 30_000L) {
            lastTopAppCheckMs = now
            cachedTopApp = queryTopAppToday()
        }
        val topApp = cachedTopApp

        val chip = if (onMs > 1000L) "${Fmt.hms(onMs)}" else if (drain > 0.5) "-${drain.roundToInt()}%/h" else "SOT 0m"
        val headline = "SOT ${Fmt.hms(onMs)}  •  ${batteryEnd}%"
        val subtitle = if (topApp != null) {
            "Top: ${topApp.first} (${Fmt.hm(topApp.second / 60_000L)})  •  Drain ${"%.1f".format(drain)}%/h"
        } else {
            "Budget ${Fmt.hm(budget.toLong())}  •  Drain ${"%.1f".format(drain)}%/h${remaining?.let { "  •  ${it}m left" } ?: ""}"
        }

        val metrics = buildList {
            add(NowBarMetric("SOT", Fmt.hms(onMs)))
            add(NowBarMetric("Screen-off", Fmt.hm(offMs / 60_000L)))
            add(NowBarMetric("Drain", "${"%.1f".format(drain)} %/h"))
            add(NowBarMetric("Battery", "$batteryEnd%"))
            add(NowBarMetric("Remaining", remaining?.let { "${it}m" } ?: "—"))
            if (topApp != null) {
                add(NowBarMetric("Top App", "${topApp.first} (${Fmt.hm(topApp.second / 60_000L)})"))
            }
        }

        val continuousStreakMs = screenOnStart?.let { now - it } ?: 0L
        val continuousAlertMin = cfg.sotContinuousAlertMinutes
        val continuousAlert = if (continuousAlertMin > 0 && continuousStreakMs >= continuousAlertMin * 60_000L) {
            if (!alertedContinuous) {
                alertedContinuous = true
                vibrateBreak()
            }
            "Eye break: Screen on for ${continuousStreakMs / 60_000L}m continuously (20-20-20 rule)"
        } else {
            if (continuousStreakMs == 0L) alertedContinuous = false
            null
        }

        val alert = continuousAlert ?: (if (ratio >= 1.0) "Screen-time budget exceeded by ${(ratio * 100 - 100).toInt()}%" else null)

        _state.value = ModuleUiState(
            id = id,
            active = true,
            headline = headline,
            chipText = chip,
            subtitle = subtitle,
            percent = SotMath.budgetPercent(onMinutes, budget).coerceIn(0, 100),
            segments = listOf(NowBarSegment(100, accent)),
            points = listOf(NowBarPoint(80, NowColors.WhiteDim), NowBarPoint(100, NowColors.White)),
            accent = accent,
            metrics = metrics,
            alert = alert,
        )
        persist()
    }

    private fun currentOnMs(now: Long = System.currentTimeMillis()): Long {
        val streak = screenOnStart?.let { now - it } ?: 0L
        return accumulatedOnMs + streak.coerceAtLeast(0L)
    }

    private fun currentBattery(): Int {
        val b = ctx.app.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return 0
        val level = b.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = b.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
        return if (level >= 0) level * 100 / scale else 0
    }

    private fun isPlugged(): Boolean {
        val b = ctx.app.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return false
        return (b.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)) != 0
    }

    private fun persist() {
        val now = System.currentTimeMillis()
        val entity = SotSessionEntity(
            dateKey = today(),
            screenOnMs = currentOnMs(now),
            screenOffMs = ((now - sessionStartMs) - currentOnMs(now)).coerceAtLeast(0L),
            batteryStart = batteryStart,
            batteryEnd = batteryEnd,
            updatedAt = now,
        )
        ctx.scope.launch { ctx.db.sotDao().upsert(entity) }
    }

    private fun today(): String = LocalDate.now().toString()

    private fun queryTopAppToday(): Pair<String, Long>? = runCatching {
        if (!hasUsageStatsPermission()) return@runCatching null
        val usm = ctx.app.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return@runCatching null
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, cal.timeInMillis, System.currentTimeMillis())
        if (stats.isNullOrEmpty()) return@runCatching null

        val myPkg = ctx.app.packageName
        val top = stats
            .filter { it.totalTimeInForeground > 60_000L && it.packageName != myPkg }
            .maxByOrNull { it.totalTimeInForeground } ?: return@runCatching null

        val pm = ctx.app.packageManager
        val name = runCatching {
            val ai = pm.getApplicationInfo(top.packageName, 0)
            pm.getApplicationLabel(ai).toString()
        }.getOrDefault(top.packageName.substringAfterLast('.'))

        name to top.totalTimeInForeground
    }.getOrNull()

    private fun hasUsageStatsPermission(): Boolean = runCatching {
        val appOps = ctx.app.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.app.packageName)
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.app.packageName)
        }
        mode == AppOpsManager.MODE_ALLOWED
    }.getOrDefault(false)

    private fun vibrateBreak() {
        runCatching {
            val vib = ctx.app.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vib.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 150, 100, 150), -1))
            } else {
                @Suppress("DEPRECATION")
                vib.vibrate(longArrayOf(0, 150, 100, 150), -1)
            }
        }
    }
}
package com.nowpulse.app.module

import android.os.BatteryManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.PowerManager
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
    private var cfg: Prefs = Prefs()

    private var accumulatedOnMs = 0L
    private var screenOnStart: Long? = null
    private var sessionStartMs = 0L
    private var unpluggedAt = 0L
    private var batteryStart = 100
    private var batteryEnd = 100
    private var lastPlugged = true

    override fun isRunning() = running

    override fun start() {
        if (running) return
        running = true
        sessionStartMs = System.currentTimeMillis()
        unpluggedAt = sessionStartMs
        ctx.scope.launch { ctx.prefs.data.collect { cfg = it } }
        ctx.scope.launch {
            accumulatedOnMs = ctx.db.sotDao().byDate(today())?.screenOnMs ?: 0L
            val pm = ctx.app.getSystemService(Context.POWER_SERVICE) as PowerManager
            if (pm.isInteractive) screenOnStart = System.currentTimeMillis()
            val pct = currentBattery()
            batteryEnd = pct
            batteryStart = pct
            ticker = launch {
                while (running) {
                    tick()
                    delay(5_000)
                }
            }
            tick()
        }
    }

    override fun stop() {
        running = false
        ticker?.cancel()
        persist()
        screenOnStart = null
        _state.value = _state.value.copy(active = false)
    }

    override fun dispatch(actionId: String) {
        when (actionId) {
            "screen_on" -> { if (running && screenOnStart == null) screenOnStart = System.currentTimeMillis() }
            "screen_off" -> {
                if (running) {
                    screenOnStart?.let { accumulatedOnMs += System.currentTimeMillis() - it }
                    screenOnStart = null
                    persist()
                }
            }
            else -> Unit
        }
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
        val chip = if (onMs > 1000L) "${Fmt.hms(onMinutes)}" else if (drain > 0.5) "-${drain.roundToInt()}%/h" else "SOT 0m"
        val headline = "SOT ${Fmt.hms(onMinutes)}  •  ${batteryEnd}%"
        val subtitle = "Budget ${Fmt.hm(budget.toLong())}  •  Drain ${"%.1f".format(drain)}%/h${remaining?.let { "  •  ${it}m left" } ?: ""}"
        val metrics = listOf(
            NowBarMetric("SOT", Fmt.hms(onMinutes)),
            NowBarMetric("Screen-off", Fmt.hm(offMs / 60_000L)),
            NowBarMetric("Drain", "${"%.1f".format(drain)} %/h"),
            NowBarMetric("Battery", "$batteryEnd%"),
            NowBarMetric("Remaining", remaining?.let { "${it}m" } ?: "—"),
        )
        val alert = if (ratio >= 1.0) "Screen-time budget exceeded by ${(ratio * 100 - 100).toInt()}%" else null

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
}
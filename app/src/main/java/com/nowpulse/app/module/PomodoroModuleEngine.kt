package com.nowpulse.app.module

import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import com.nowpulse.app.NowPulseConst
import com.nowpulse.app.R
import com.nowpulse.app.data.db.PomodoroLogEntity
import com.nowpulse.app.util.Fmt
import com.nowpulse.app.util.PomodoroConfig
import com.nowpulse.app.util.PomodoroLogic
import com.nowpulse.app.util.PomodoroPhase
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Module 4 — Pomodoro & Deep Work Timer.
 *
 * Drives a 25/5/15 phase cycle via [PomodoroLogic]. The engine stays idle until a
 * session is started (app, QS tile, or the lock-screen Resume action), then ticks
 * once per second and advances phases with a subtle haptic pulse.
 */
class PomodoroModuleEngine(private val ctx: ModuleContext) : NowBarModuleEngine {

    override val id = ModuleId.POMODORO
    private val _state = MutableStateFlow(ModuleUiState(id = id))
    override val state = _state.asStateFlow()

    @Volatile
    private var running = false
    private var ticker: Job? = null

    private var cfg = PomodoroConfig()
    private var phase = PomodoroPhase.FOCUS
    private var remainingMs = 25 * 60_000L
    private var completedInSet = 0
    private var started = false
    private var ticking = false
    private var taskLabel = "Deep Work"

    override fun isRunning() = running

    override fun start() {
        if (running) return
        running = true
        ctx.scope.launch {
            ctx.prefs.data.collect { p ->
                cfg = PomodoroConfig(
                    focusMin = p.pomodoroFocusMin.coerceAtLeast(1),
                    shortMin = p.pomodoroShortMin.coerceAtLeast(1),
                    longMin = p.pomodoroLongMin.coerceAtLeast(1),
                    sessionsPerSet = p.pomodoroSessionsPerSet.coerceAtLeast(1),
                )
                taskLabel = p.pomodoroTaskLabel
                if (remainingMs <= 0L) remainingMs = fullPhaseMs()
            }
        }
        ticker = ctx.scope.launch {
            while (running) {
                if (ticking && started) {
                    remainingMs -= 1_000L
                    if (remainingMs <= 0L) advancePhase(logCompletion = true)
                }
                emit()
                delay(1_000L)
            }
        }
        emit()
    }

    override fun stop() {
        running = false
        ticker?.cancel()
        ticking = false
        _state.value = _state.value.copy(active = false)
    }

    override fun dispatch(actionId: String) {
        when (actionId) {
            NowPulseConst.BTN_PAUSE -> { if (started) ticking = false }
            NowPulseConst.BTN_RESUME -> { started = true; ticking = true }
            NowPulseConst.BTN_SKIP -> { if (started) advancePhase(logCompletion = false) }
            NowPulseConst.BTN_RESET -> {
                started = false
                ticking = false
                phase = PomodoroPhase.FOCUS
                completedInSet = 0
                remainingMs = fullPhaseMs()
            }
            else -> Unit
        }
        emit()
    }

    private fun advancePhase(logCompletion: Boolean) {
        val finished = phase
        val (next, newCompleted) = PomodoroLogic.advance(finished, completedInSet, cfg)
        if (logCompletion && finished == PomodoroPhase.FOCUS) {
            val durationMs = cfg.focusMin * 60_000L
            val startAt = System.currentTimeMillis() - durationMs
            ctx.scope.launch {
                ctx.db.pomodoroDao().insert(
                    PomodoroLogEntity(
                        phase = "FOCUS",
                        startedAt = startAt,
                        endedAt = System.currentTimeMillis(),
                        durationMs = durationMs,
                        completed = true,
                        taskLabel = taskLabel,
                    )
                )
            }
            completedInSet = newCompleted
        } else if (next == PomodoroPhase.FOCUS && newCompleted == 0) {
            completedInSet = 0
        }
        phase = next
        remainingMs = fullPhaseMs()
        vibrate()
    }

    private fun fullPhaseMs(): Long = PomodoroLogic.minutes(phase, cfg).coerceAtLeast(1) * 60_000L

    private fun emit() {
        val totalMs = fullPhaseMs().coerceAtLeast(1L)
        val elapsed = (totalMs - remainingMs).coerceIn(0L, totalMs)
        val percent = (elapsed * 100 / totalMs).toInt().coerceIn(0, 100)
        val accent = PomodoroLogic.color(phase)
        val sessionNumber = when (phase) {
            PomodoroPhase.FOCUS -> (completedInSet + 1).coerceAtMost(cfg.sessionsPerSet)
            else -> completedInSet.coerceAtLeast(1).coerceAtMost(cfg.sessionsPerSet)
        }
        val subtitle = if (started) {
            "${PomodoroLogic.label(phase)} • Session $sessionNumber/${cfg.sessionsPerSet}"
        } else {
            "${PomodoroLogic.label(phase)} • Ready • Session $sessionNumber/${cfg.sessionsPerSet}"
        }
        val actions = if (started) {
            listOf(
                NowBarAction(
                    if (ticking) NowPulseConst.BTN_PAUSE else NowPulseConst.BTN_RESUME,
                    if (ticking) "Pause" else "Resume",
                    if (ticking) R.drawable.ic_action_pause else R.drawable.ic_action_resume,
                    primary = true,
                ),
                NowBarAction(NowPulseConst.BTN_SKIP, "Skip", R.drawable.ic_action_skip),
                NowBarAction(NowPulseConst.BTN_RESET, "Reset", R.drawable.ic_action_refresh),
            )
        } else {
            listOf(
                NowBarAction(NowPulseConst.BTN_RESUME, "Start", R.drawable.ic_action_resume, primary = true),
            )
        }

        _state.value = ModuleUiState(
            id = id,
            active = started,
            headline = if (started) PomodoroLogic.label(phase) else "Pomodoro Focus",
            chipText = Fmt.mmss(remainingMs),
            subtitle = subtitle,
            percent = percent,
            segments = listOf(NowBarSegment(100, accent)),
            accent = accent,
            metrics = listOf(
                NowBarMetric("Phase", PomodoroLogic.label(phase)),
                NowBarMetric("Remaining", Fmt.mmss(remainingMs)),
                NowBarMetric("Session", "$sessionNumber / ${cfg.sessionsPerSet}"),
                NowBarMetric("Task", taskLabel),
            ),
            actions = actions,
            indeterminate = false,
        )
    }

    private fun vibrate() {
        val vib = ctx.app.getSystemService(android.content.Context.VIBRATOR_SERVICE) as? Vibrator ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vib.vibrate(VibrationEffect.createOneShot(120, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
            @Suppress("DEPRECATION")
            vib.vibrate(120)
        }
    }
}
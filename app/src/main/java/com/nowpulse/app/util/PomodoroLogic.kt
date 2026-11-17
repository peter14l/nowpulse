package com.nowpulse.app.util

import com.nowpulse.app.module.NowColors

enum class PomodoroPhase { FOCUS, SHORT_BREAK, LONG_BREAK }

data class PomodoroConfig(
    val focusMin: Int = 25,
    val shortMin: Int = 5,
    val longMin: Int = 15,
    val sessionsPerSet: Int = 4,
)

/**
 * Pure Pomodoro state machine — no Android deps, unit-testable.
 *
 * A "set" is [PomodoroConfig.sessionsPerSet] focus sessions. After the Nth focus
 * session the timer enters a long break; otherwise a short break. Long break
 * resets the set counter to zero.
 */
object PomodoroLogic {

    fun minutes(phase: PomodoroPhase, cfg: PomodoroConfig): Int = when (phase) {
        PomodoroPhase.FOCUS -> cfg.focusMin
        PomodoroPhase.SHORT_BREAK -> cfg.shortMin
        PomodoroPhase.LONG_BREAK -> cfg.longMin
    }

    fun color(phase: PomodoroPhase): Long = when (phase) {
        PomodoroPhase.FOCUS -> NowColors.Primary
        PomodoroPhase.SHORT_BREAK -> NowColors.Green
        PomodoroPhase.LONG_BREAK -> NowColors.Violet
    }

    fun label(phase: PomodoroPhase): String = when (phase) {
        PomodoroPhase.FOCUS -> "Focus"
        PomodoroPhase.SHORT_BREAK -> "Short Break"
        PomodoroPhase.LONG_BREAK -> "Long Break"
    }

    /**
     * Advance the timer.
     * @param current the phase that just finished
     * @param completedFocusBefore focus sessions already completed in the current set
     * @return the next phase and the new completed-focus count for the set
     */
    fun advance(current: PomodoroPhase, completedFocusBefore: Int, cfg: PomodoroConfig): Pair<PomodoroPhase, Int> {
        return when (current) {
            PomodoroPhase.FOCUS -> {
                val done = completedFocusBefore + 1
                if (done >= cfg.sessionsPerSet.coerceAtLeast(1)) {
                    PomodoroPhase.LONG_BREAK to done
                } else {
                    PomodoroPhase.SHORT_BREAK to done
                }
            }
            PomodoroPhase.SHORT_BREAK -> PomodoroPhase.FOCUS to completedFocusBefore
            PomodoroPhase.LONG_BREAK -> PomodoroPhase.FOCUS to 0
        }
    }
}
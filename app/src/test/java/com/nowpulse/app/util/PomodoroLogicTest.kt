package com.nowpulse.app.util

import com.nowpulse.app.module.NowColors
import org.junit.Assert.assertEquals
import org.junit.Test

class PomodoroLogicTest {

    private val cfg = PomodoroConfig(focusMin = 25, shortMin = 5, longMin = 15, sessionsPerSet = 4)

    @Test
    fun minutes_perPhase() {
        assertEquals(25, PomodoroLogic.minutes(PomodoroPhase.FOCUS, cfg))
        assertEquals(5, PomodoroLogic.minutes(PomodoroPhase.SHORT_BREAK, cfg))
        assertEquals(15, PomodoroLogic.minutes(PomodoroPhase.LONG_BREAK, cfg))
    }

    @Test
    fun color_perPhase() {
        assertEquals(NowColors.Primary, PomodoroLogic.color(PomodoroPhase.FOCUS))
        assertEquals(NowColors.Green, PomodoroLogic.color(PomodoroPhase.SHORT_BREAK))
        assertEquals(NowColors.Violet, PomodoroLogic.color(PomodoroPhase.LONG_BREAK))
    }

    @Test
    fun advance_focusGoesToShortBreakBeforeSetCompletes() {
        val (next, done) = PomodoroLogic.advance(PomodoroPhase.FOCUS, completedFocusBefore = 0, cfg)
        assertEquals(PomodoroPhase.SHORT_BREAK, next)
        assertEquals(1, done)
    }

    @Test
    fun advance_lastFocusGoesToLongBreak() {
        val (next, done) = PomodoroLogic.advance(PomodoroPhase.FOCUS, completedFocusBefore = 3, cfg)
        assertEquals(PomodoroPhase.LONG_BREAK, next)
        assertEquals(4, done)
    }

    @Test
    fun advance_breakReturnsToFocus() {
        val (nextShort, doneShort) = PomodoroLogic.advance(PomodoroPhase.SHORT_BREAK, 2, cfg)
        assertEquals(PomodoroPhase.FOCUS, nextShort)
        assertEquals(2, doneShort)

        val (nextLong, doneLong) = PomodoroLogic.advance(PomodoroPhase.LONG_BREAK, 4, cfg)
        assertEquals(PomodoroPhase.FOCUS, nextLong)
        assertEquals(0, doneLong)
    }
}
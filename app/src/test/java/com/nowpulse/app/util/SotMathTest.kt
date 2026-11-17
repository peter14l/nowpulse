package com.nowpulse.app.util

import com.nowpulse.app.module.NowColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SotMathTest {

    @Test
    fun budgetPercent_canExceed100() {
        assertEquals(50, SotMath.budgetPercent(120, 240))
        assertEquals(100, SotMath.budgetPercent(240, 240))
        assertEquals(125, SotMath.budgetPercent(300, 240))
        assertEquals(0, SotMath.budgetPercent(100, 0))
    }

    @Test
    fun colorForRatio_greenAmberRed() {
        assertEquals(NowColors.Green, SotMath.colorForRatio(0.5))
        assertEquals(NowColors.Amber, SotMath.colorForRatio(0.8))
        assertEquals(NowColors.Red, SotMath.colorForRatio(1.0))
    }

    @Test
    fun drainPerHour_normalizesByHours() {
        assertEquals(20.0, SotMath.drainPerHour(20, 3_600_000), 0.0)
        assertEquals(10.0, SotMath.drainPerHour(20, 7_200_000), 0.0)
        assertEquals(0.0, SotMath.drainPerHour(10, 0), 0.0)
    }

    @Test
    fun estimateRemainingMinutes_computesOrReturnsNull() {
        assertEquals(300, SotMath.estimateRemainingMinutes(50, 10.0))
        assertNull(SotMath.estimateRemainingMinutes(50, 0.0))
    }
}
package com.nowpulse.app.util

import com.nowpulse.app.module.NowColors

/** Pure screen-on-time / drain math — no Android deps, unit-testable. */
object SotMath {

    /** Amber once the SOT budget reaches 80%, red once exceeded. */
    fun budgetPercent(screenOnMinutes: Long, budgetMinutes: Int): Int {
        if (budgetMinutes <= 0) return 0
        return (screenOnMinutes.toDouble() / budgetMinutes * 100.0).toInt()
    }

    fun colorForRatio(ratio: Double): Long = when {
        ratio >= 1.0 -> NowColors.Red
        ratio >= 0.8 -> NowColors.Amber
        else -> NowColors.Green
    }

    /** Active drain in %/hr from a battery percentage drop over an elapsed span. */
    fun drainPerHour(batteryDropPercent: Int, elapsedMs: Long): Double {
        if (elapsedMs <= 0L) return 0.0
        val hours = elapsedMs / 3_600_000.0
        return batteryDropPercent / hours
    }

    /** Estimated minutes of battery left at the current drain rate. Null if no drain. */
    fun estimateRemainingMinutes(currentPercent: Int, drainPerHour: Double): Int? {
        if (drainPerHour <= 0.0) return null
        return (currentPercent / drainPerHour * 60.0).toInt().coerceAtLeast(0)
    }
}
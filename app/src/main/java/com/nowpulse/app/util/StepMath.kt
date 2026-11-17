package com.nowpulse.app.util

import com.nowpulse.app.module.NowBarPoint

/** Pure step math — no Android deps, unit-testable. */
object StepMath {

    const val STRIDE_METERS = 0.762
    const val MILESTONE_STEP = 2_500

    fun progressPercent(steps: Int, goal: Int): Int {
        if (goal <= 0) return 0
        return (steps.toDouble() / goal.toDouble() * 100.0).toInt()
    }

    fun progressPercentBounded(steps: Int, goal: Int): Int = progressPercent(steps, goal).coerceIn(0, 100)

    fun distanceKm(steps: Int): Double = steps * STRIDE_METERS / 1000.0

    fun cadence(stepsDelta: Int, elapsedMinutes: Double): Int {
        if (elapsedMinutes <= 0.0) return 0
        return (stepsDelta / elapsedMinutes).toInt().coerceAtLeast(0)
    }

    /** Milestone markers every [MILESTONE_STEP] steps, as percent positions toward goal. */
    fun milestones(goal: Int): List<NowBarPoint> {
        if (goal <= 0) return emptyList()
        val points = mutableListOf<NowBarPoint>()
        var step = MILESTONE_STEP
        while (step < goal) {
            val position = (step.toDouble() / goal * 100.0).toInt().coerceIn(0, 100)
            points.add(NowBarPoint(position, com.nowpulse.app.module.NowColors.WhiteDim))
            step += MILESTONE_STEP
        }
        return points
    }
}
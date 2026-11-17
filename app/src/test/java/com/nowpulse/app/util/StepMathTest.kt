package com.nowpulse.app.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StepMathTest {

    @Test
    fun progressPercent_andBounded() {
        assertEquals(50, StepMath.progressPercent(5_000, 10_000))
        assertEquals(150, StepMath.progressPercent(15_000, 10_000))
        assertEquals(100, StepMath.progressPercentBounded(15_000, 10_000))
        assertEquals(0, StepMath.progressPercent(5_000, 0))
    }

    @Test
    fun distanceKm_usesStride() {
        assertEquals(0.762, StepMath.distanceKm(1_000), 0.0001)
        assertEquals(0.0, StepMath.distanceKm(0), 0.0001)
    }

    @Test
    fun cadence_perMinute() {
        assertEquals(50, StepMath.cadence(100, 2.0))
        assertEquals(0, StepMath.cadence(100, 0.0))
    }

    @Test
    fun milestones_atEvery2500Steps() {
        val positions = StepMath.milestones(10_000).map { it.position }
        assertEquals(listOf(25, 50, 75), positions)
        assertTrue(StepMath.milestones(0).isEmpty())
    }
}
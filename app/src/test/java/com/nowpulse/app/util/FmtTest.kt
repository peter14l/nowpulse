package com.nowpulse.app.util

import org.junit.Assert.assertEquals
import org.junit.Test

class FmtTest {

    @Test
    fun hm_formatsHoursAndMinutes() {
        assertEquals("0h 0m", Fmt.hm(0))
        assertEquals("0h 45m", Fmt.hm(45))
        assertEquals("1h 0m", Fmt.hm(60))
        assertEquals("1h 30m", Fmt.hm(90))
        assertEquals("12h 5m", Fmt.hm(725))
    }

    @Test
    fun hms_appendsSeconds() {
        assertEquals("0h 0m 0s", Fmt.hms(0))
        assertEquals("0h 1m 30s", Fmt.hms(90_000))
        assertEquals("1h 1m 1s", Fmt.hms(3_661_000))
    }

    @Test
    fun mmss_isZeroPadded() {
        assertEquals("00:00", Fmt.mmss(0))
        assertEquals("00:05", Fmt.mmss(5_000))
        assertEquals("01:30", Fmt.mmss(90_000))
        assertEquals("25:00", Fmt.mmss(1_500_000))
    }

    @Test
    fun compactSteps_switchesToK() {
        assertEquals("999", Fmt.compactSteps(999))
        assertEquals("1.5k", Fmt.compactSteps(1_500))
        assertEquals("10.0k", Fmt.compactSteps(10_000))
    }

    @Test
    fun elapsedShort_formatsRelativeToNow() {
        assertEquals("5s", Fmt.elapsedShort(0, 5_000))
        assertEquals("1m 30s", Fmt.elapsedShort(0, 90_000))
        assertEquals("0s", Fmt.elapsedShort(10_000, 5_000))
    }
}
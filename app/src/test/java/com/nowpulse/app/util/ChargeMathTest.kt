package com.nowpulse.app.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ChargeMathTest {

    @Test
    fun normalizeMilliAmps_detectsMicroAmps() {
        assertEquals(60.0, ChargeMath.normalizeMilliAmps(60_000.0, true), 0.0)
        assertEquals(-60.0, ChargeMath.normalizeMilliAmps(-60_000.0, true), 0.0)
        assertEquals(2_000.0, ChargeMath.normalizeMilliAmps(2_000.0, true), 0.0)
    }

    @Test
    fun normalizeMilliAmps_respectsManualMode() {
        assertEquals(60_000.0, ChargeMath.normalizeMilliAmps(60_000.0, false), 0.0)
    }

    @Test
    fun watts_isVoltageTimesAmps() {
        assertEquals(18.0, ChargeMath.watts(9_000, 2_000.0, invertSign = false), 0.0)
        assertEquals(-18.0, ChargeMath.watts(9_000, 2_000.0, invertSign = true), 0.0)
    }

    @Test
    fun chargerTier_classifiesByPlugAndWatts() {
        assertEquals("Wireless Charging", ChargeMath.chargerTier(pluggedType = 4, watts = 10.0))
        assertEquals("Super Fast Charging", ChargeMath.chargerTier(0, 30.0))
        assertEquals("Fast PD", ChargeMath.chargerTier(0, 20.0))
        assertEquals("Standard USB", ChargeMath.chargerTier(0, 10.0))
        assertEquals("Low Power", ChargeMath.chargerTier(0, 5.0))
    }

    @Test
    fun estimateMinutesRemaining_computesOrReturnsNull() {
        assertEquals(10, ChargeMath.estimateMinutesRemaining(50, 100, 5.0))
        assertNull(ChargeMath.estimateMinutesRemaining(50, 100, 0.0))
        assertNull(ChargeMath.estimateMinutesRemaining(50, 100, -1.0))
        assertNull(ChargeMath.estimateMinutesRemaining(100, 100, 5.0))
    }

    @Test
    fun sessionGain_isDifferenceInLevels() {
        assertEquals(30, ChargeMath.sessionGain(20, 50))
        assertEquals(-5, ChargeMath.sessionGain(50, 45))
    }
}
package com.nowpulse.app.util

import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Pure charging math — no Android dependencies, fully unit-testable.
 *
 * Handles the µA/mA ambiguity and sign inversion that vary between Samsung
 * devices so that wattage (W = V * A) is always correct.
 */
object ChargeMath {

    // A raw current reading below this magnitude is already in mA; above it is µA.
    private const val UA_THRESHOLD = 50_000.0

    /** Normalize a raw current reading to milliamps, honouring auto unit detection. */
    fun normalizeMilliAmps(rawMicroOrMilli: Double, unitAuto: Boolean): Double {
        return if (unitAuto) {
            if (abs(rawMicroOrMilli) >= UA_THRESHOLD) rawMicroOrMilli / 1000.0 else rawMicroOrMilli
        } else {
            rawMicroOrMilli
        }
    }

    /** Signed wattage. Positive => charging, negative => discharging. */
    fun watts(voltageMillivolts: Int, milliAmps: Double, invertSign: Boolean): Double {
        val volts = voltageMillivolts / 1000.0
        val amps = (if (invertSign) -milliAmps else milliAmps) / 1000.0
        return volts * amps
    }

    /** Human charger tier from plug type and observed wattage. */
    fun chargerTier(pluggedType: Int, watts: Double): String {
        if (pluggedType == 4) return "Wireless Charging"
        val w = abs(watts)
        return when {
            w >= 25.0 -> "Super Fast Charging"
            w >= 15.0 -> "Fast PD"
            w >= 7.0 -> "Standard USB"
            else -> "Low Power"
        }
    }

    /** Rough minutes to reach [target] at [gainPerMinute] percent/minute. Null if unknown. */
    fun estimateMinutesRemaining(pct: Int, target: Int, gainPerMinute: Double): Int? {
        if (gainPerMinute <= 0.0 || pct >= target) return null
        return ((target - pct) / gainPerMinute).roundToInt().coerceAtLeast(0)
    }

    /** Session gain percentage from start level to current level. */
    fun sessionGain(startLevel: Int, currentLevel: Int): Int = (currentLevel - startLevel)
}
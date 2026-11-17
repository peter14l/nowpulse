package com.nowpulse.app.util

/** Pure, locale-light formatting helpers shared by the module engines. */
object Fmt {

    /** 90 -> "1h 30m" */
    fun hm(minutes: Long): String = "${minutes / 60L}h ${minutes % 60L}m"

    /** 90_000 -> "0h 1m 30s" */
    fun hms(millis: Long): String {
        val totalMinutes = millis / 60_000L
        val seconds = (millis / 1_000L) % 60L
        return "${hm(totalMinutes)} ${seconds}s"
    }

    /** 90_000 -> "01:30" */
    fun mmss(millis: Long): String {
        val m = millis / 60_000L
        val s = (millis / 1_000L) % 60L
        return "%02d:%02d".format(m, s)
    }

    /** 999 -> "999", 1_500 -> "1.5k", 10_000 -> "10.0k" */
    fun compactSteps(steps: Int): String =
        if (steps >= 1_000) "%.1fk".format(steps / 1000.0) else steps.toString()

    /** Relative elapsed time: 5_000 -> "5s", 90_000 -> "1m 30s" */
    fun elapsedShort(startMs: Long, nowMs: Long = System.currentTimeMillis()): String {
        val seconds = ((nowMs - startMs) / 1_000L).coerceAtLeast(0L)
        return if (seconds < 60L) "${seconds}s" else "${seconds / 60L}m ${seconds % 60L}s"
    }
}
package com.nowpulse.app.module

/** ARGB longs for use inside notification builders (ProgressStyle colors). */
object NowColors {
    const val Primary = 0xFF0381FEL
    const val Cyan = 0xFF00E5FFL
    const val Emerald = 0xFF00E475L
    const val Amber = 0xFFFF9F0AL
    const val Violet = 0xFF9D4EDDL
    const val Red = 0xFFFF453AL
    const val Green = 0xFF30D158L
    const val White = 0xFFFFFFFFL
    const val WhiteDim = 0x99FFFFFFL
    const val SurfaceMarker = 0xFF36393FL
}

/** Duration / number formatting helpers shared by engines. */
object Fmt {
    fun hm(totalMinutes: Long): String {
        val h = totalMinutes / 60
        val m = totalMinutes % 60
        return if (h > 0) "${h}h ${m}m" else "${m}m"
    }

    fun hms(totalMinutes: Long): String {
        val h = totalMinutes / 60
        val m = totalMinutes % 60
        return "${h}h${m.toString().padStart(2, '0')}m"
    }

    /** mm:ss for a millisecond duration (timer chip). */
    fun mmss(millis: Long): String {
        val totalSec = (millis / 1000).coerceAtLeast(0)
        val m = totalSec / 60
        val s = totalSec % 60
        return "%02d:%02d".format(m, s)
    }

    fun compactSteps(steps: Int): String {
        return if (steps >= 1000) {
            val k = steps / 1000.0
            if (k >= 10) "${k.toInt()}k" else ("%.1fk".format(k))
        } else steps.toString()
    }

    fun elapsedShort(startMs: Long, nowMs: Long = System.currentTimeMillis()): String {
        val sec = ((nowMs - startMs) / 1000).coerceAtLeast(0)
        return when {
            sec < 60 -> "${sec}s"
            sec < 3600 -> "${sec / 60}m ${sec % 60}s"
            else -> "${sec / 3600}h ${(sec % 3600) / 60}m"
        }
    }
}
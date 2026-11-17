package com.nowpulse.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

private val Sans = FontFamily.Default

private fun style(
    size: Int,
    lineHeight: Int,
    weight: FontWeight,
    trackingEm: Float = 0f,
    tabular: Boolean = false,
) = TextStyle(
    fontFamily = Sans,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
    letterSpacing = trackingEm.em,
    fontFeatureSettings = if (tabular) "tnum" else null,
)

/**
 * Type scale mapped from DESIGN.md's Inter-based scale onto the platform sans
 * family, preserving the exact sizes / weights / tracking. Tabular figures
 * ("tnum") are enabled on every metric that ticks live so digits don't jitter.
 */
val NowPulseTypography = Typography(
    displayLarge = style(40, 48, FontWeight.W700, -0.03f),
    displayMedium = style(32, 40, FontWeight.W700, -0.025f),
    displaySmall = style(26, 34, FontWeight.W700, -0.02f),
    headlineLarge = style(30, 38, FontWeight.W700, -0.02f),
    headlineMedium = style(26, 34, FontWeight.W700, -0.02f),
    headlineSmall = style(18, 24, FontWeight.W600, -0.01f),
    titleLarge = style(22, 28, FontWeight.W600, -0.015f),
    titleMedium = style(18, 24, FontWeight.W600, -0.01f),
    titleSmall = style(14, 20, FontWeight.W600),
    bodyLarge = style(16, 24, FontWeight.W400, -0.005f),
    bodyMedium = style(14, 20, FontWeight.W400),
    bodySmall = style(12, 16, FontWeight.W400, 0.01f),
    labelLarge = style(13, 16, FontWeight.W600, 0.02f),
    labelMedium = style(11, 14, FontWeight.W600, 0.03f),
    labelSmall = style(10, 12, FontWeight.W700, 0.08f),
)

// Named extensions used across the UI for semantic clarity.
val NowPulseTextStyles: NowPulseNamedStyles = NowPulseNamedStyles(
    labelCaps = style(10, 12, FontWeight.W700, 0.08f),
    tabularStat = style(20, 24, FontWeight.W700, -0.02f, tabular = true),
    tabularStatLarge = style(40, 46, FontWeight.W700, -0.02f, tabular = true),
    tabularTimer = style(40, 46, FontWeight.W700, -0.02f, tabular = true),
)

data class NowPulseNamedStyles(
    val labelCaps: TextStyle,
    val tabularStat: TextStyle,
    val tabularStatLarge: TextStyle,
    val tabularTimer: TextStyle,
)
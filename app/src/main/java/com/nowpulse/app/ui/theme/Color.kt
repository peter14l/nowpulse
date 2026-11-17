package com.nowpulse.app.ui.theme

import androidx.compose.ui.graphics.Color

// ---- One UI 8 / AMOLED core tokens (from DESIGN.md) ----
val Canvas = Color(0xFF000000)
val Surface1 = Color(0xFF0B0F14)
val Surface2 = Color(0xFF121822)
val Surface3 = Color(0xFF18202C)

val Primary = Color(0xFF0381FE)
val PrimaryContainer = Color(0xFF11417A)
val OnPrimary = Color(0xFFFFFFFF)

val Cyan = Color(0xFF00E5FF)
val Emerald = Color(0xFF00E475)
val Amber = Color(0xFFFF9F0A)
val AmberDeep = Color(0xFFFF9100)
val Violet = Color(0xFF9D4EDD)
val Red = Color(0xFFFF453A)
val Green = Color(0xFF30D158)

// ---- Light-mode counterparts ----
val LightCanvas = Color(0xFFF6F6F8)
val LightSurface1 = Color(0xFFFFFFFF)
val LightSurface2 = Color(0xFFF1F1F4)
val LightSurface3 = Color(0xFFE7E7EC)
val LightTextPrimary = Color(0xFF0B0F14)
val LightTextSecondary = Color(0xFF5A5F6B)
val LightTextTertiary = Color(0xFF8A8F99)
val LightOutline = Color(0x1F000000)
val LightOutlineVariant = Color(0x14000000)

/**
 * Semantic palette resolved for the active color mode. Components should read
 * colours from [NowPulsePalette] (via CompositionLocal) rather than the raw
 * tokens so that light/dark switching is correct and consistent.
 */
data class NowPulsePalette(
    val canvas: Color,
    val surface1: Color,
    val surface2: Color,
    val surface3: Color,
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val cyan: Color,
    val emerald: Color,
    val amber: Color,
    val amberDeep: Color,
    val violet: Color,
    val red: Color,
    val green: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val outline: Color,
    val outlineVariant: Color,
    val isDark: Boolean,
) {
    // hairline frosted border for resting cards
    val hairline: Color get() = if (isDark) Color(0x14FFFFFF) else Color(0x14000000)
    val hairlineStrong: Color get() = if (isDark) Color(0x24FFFFFF) else Color(0x24000000)
}

val DarkPalette = NowPulsePalette(
    canvas = Canvas,
    surface1 = Surface1,
    surface2 = Surface2,
    surface3 = Surface3,
    primary = Primary,
    onPrimary = OnPrimary,
    primaryContainer = PrimaryContainer,
    cyan = Cyan,
    emerald = Emerald,
    amber = Amber,
    amberDeep = AmberDeep,
    violet = Violet,
    red = Red,
    green = Green,
    textPrimary = Color.White,
    textSecondary = Color(0xADFFFFFF),
    textTertiary = Color(0x66FFFFFF),
    outline = Color(0x1FFFFFFF),
    outlineVariant = Color(0x14FFFFFF),
    isDark = true,
)

val LightPalette = NowPulsePalette(
    canvas = LightCanvas,
    surface1 = LightSurface1,
    surface2 = LightSurface2,
    surface3 = LightSurface3,
    primary = Primary,
    onPrimary = OnPrimary,
    primaryContainer = PrimaryContainer,
    cyan = Color(0xFF0091A8),
    emerald = Color(0xFF00894A),
    amber = Color(0xFFB26A00),
    amberDeep = Color(0xFFB26A00),
    violet = Color(0xFF6E2E9E),
    red = Color(0xFFC7160F),
    green = Color(0xFF1F7A3A),
    textPrimary = LightTextPrimary,
    textSecondary = LightTextSecondary,
    textTertiary = LightTextTertiary,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    isDark = false,
)
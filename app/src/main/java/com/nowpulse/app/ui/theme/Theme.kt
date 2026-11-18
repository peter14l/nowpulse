package com.nowpulse.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.nowpulse.app.util.ThemePaletteHelper

val LocalNowPulsePalette: ProvidableCompositionLocal<NowPulsePalette> =
    compositionLocalOf { DarkPalette }

private val DarkMaterialColors = darkColorScheme(
    primary = Primary,
    onPrimary = OnPrimary,
    primaryContainer = PrimaryContainer,
    onPrimaryContainer = Color.White,
    secondary = Cyan,
    onSecondary = Color(0xFF00363D),
    tertiary = Emerald,
    onTertiary = Color(0xFF003918),
    background = Canvas,
    onBackground = Color.White,
    surface = Surface1,
    onSurface = Color.White,
    surfaceVariant = Surface3,
    onSurfaceVariant = Color(0xADFFFFFF),
    outline = Color(0xFF8B91A0),
    error = Red,
    onError = Color.White,
)

private val LightMaterialColors = lightColorScheme(
    primary = Primary,
    onPrimary = OnPrimary,
    primaryContainer = PrimaryContainer,
    onPrimaryContainer = Color.White,
    secondary = Color(0xFF0091A8),
    tertiary = Color(0xFF00894A),
    background = LightCanvas,
    onBackground = LightTextPrimary,
    surface = LightSurface1,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurface3,
    onSurfaceVariant = LightTextSecondary,
    outline = LightTextTertiary,
    error = Color(0xFFC7160F),
)

@Composable
fun NowPulseTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val isSystemPalette = ThemePaletteHelper.isSystemPaletteActive(context)

    val colors = when {
        isSystemPalette && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkMaterialColors
        else -> LightMaterialColors
    }
    val systemThemeLong = if (isSystemPalette) ThemePaletteHelper.getSystemThemeColor(context) else null
    val systemThemeColor = systemThemeLong?.let { Color(it.toInt()) }

    val basePalette = if (darkTheme) DarkPalette else LightPalette
    val palette = if (systemThemeColor != null) {
        basePalette.copy(primary = systemThemeColor)
    } else {
        basePalette
    }

    CompositionLocalProvider(LocalNowPulsePalette provides palette) {
        MaterialTheme(
            colorScheme = colors,
            typography = NowPulseTypography,
            shapes = NowPulseShapes,
            content = content,
        )
    }
}
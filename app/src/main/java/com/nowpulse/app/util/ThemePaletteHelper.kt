package com.nowpulse.app.util

import android.content.Context
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.nowpulse.app.data.prefs.Prefs
import com.nowpulse.app.module.NowColors

/**
 * Handles system color palette / Material You dynamic color detection
 * and system accent extraction for Samsung One UI and Android 12+.
 */
object ThemePaletteHelper {

    /**
     * Determines whether the system's colored theme palette is active:
     * 1. Enabled via NowPulse in-app preference [Prefs.coloredThemePalette]
     * 2. Or enabled in Samsung One UI (Wallpaper and style -> Color palette: ON)
     * 3. Or enabled in Android system settings (dynamic color / Monet palette active)
     */
    fun isSystemPaletteActive(context: Context, prefs: Prefs? = null): Boolean {
        if (prefs?.coloredThemePalette == true) return true

        // Check Samsung One UI specific setting for Wallpaper Color Palette:
        // wallpapertheme_state is 1 when Samsung Color Palette is enabled.
        val oneUiState = runCatching {
            Settings.System.getInt(context.contentResolver, "wallpapertheme_state", 0)
        }.getOrDefault(0)
        if (oneUiState == 1) return true

        // Check Android dynamic color customization overlays (Android 12+ / One UI 4+)
        val themeCustomization = runCatching {
            Settings.Secure.getString(context.contentResolver, "theme_customization_overlay_packages")
        }.getOrNull()

        if (!themeCustomization.isNullOrBlank()) {
            if (themeCustomization.contains("system_palette") ||
                themeCustomization.contains("color_source") ||
                themeCustomization.contains("color_index") ||
                themeCustomization.contains("android.theme.customization.accent_color")
            ) {
                return true
            }
        }

        return false
    }

    /**
     * Returns the system's primary theme accent color as an ARGB Long (0xFFAARRGGBBL).
     * On Android 12+ (API 31+), retrieves `android.R.color.system_accent1_500`.
     */
    fun getSystemThemeColor(context: Context): Long {
        return runCatching {
            val colorInt = ContextCompat.getColor(context, android.R.color.system_accent1_500)
            if (colorInt != 0) {
                (colorInt.toLong() and 0xFFFFFFFFL) or 0xFF000000L
            } else {
                NowColors.Primary
            }
        }.getOrDefault(NowColors.Primary)
    }
}

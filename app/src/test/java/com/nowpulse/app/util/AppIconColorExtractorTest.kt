package com.nowpulse.app.util

import com.nowpulse.app.module.NowColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class AppIconColorExtractorTest {

    @Test
    fun fallbackColor_famousApps() {
        assertEquals(0xFF25D366L, AppIconColorExtractor.fallbackColorForPackage("com.whatsapp"))
        assertEquals(0xFF1DB954L, AppIconColorExtractor.fallbackColorForPackage("com.spotify.music"))
        assertEquals(0xFF2AABEEL, AppIconColorExtractor.fallbackColorForPackage("org.telegram.messenger"))
        assertEquals(0xFFFF0000L, AppIconColorExtractor.fallbackColorForPackage("com.google.android.youtube"))
        assertEquals(0xFF34A853L, AppIconColorExtractor.fallbackColorForPackage("com.google.android.apps.maps"))
        assertEquals(0xFFEA4335L, AppIconColorExtractor.fallbackColorForPackage("com.google.android.gm"))
        assertEquals(0xFF4A154BL, AppIconColorExtractor.fallbackColorForPackage("com.Slack"))
        assertEquals(0xFF1DA1F2L, AppIconColorExtractor.fallbackColorForPackage("com.twitter.android"))
        assertEquals(0xFF5865F2L, AppIconColorExtractor.fallbackColorForPackage("com.discord"))
    }

    @Test
    fun fallbackColor_unknownAppDefaultsToPrimary() {
        assertEquals(NowColors.Primary, AppIconColorExtractor.fallbackColorForPackage("com.example.unknownapp"))
    }

    @Test
    fun multiPill_distinctColorsForApps() {
        val whatsappColor = AppIconColorExtractor.fallbackColorForPackage("com.whatsapp")
        val spotifyColor = AppIconColorExtractor.fallbackColorForPackage("com.spotify.music")
        val telegramColor = AppIconColorExtractor.fallbackColorForPackage("org.telegram.messenger")

        assertNotEquals(whatsappColor, spotifyColor)
        assertNotEquals(whatsappColor, telegramColor)
        assertNotEquals(spotifyColor, telegramColor)
    }
}

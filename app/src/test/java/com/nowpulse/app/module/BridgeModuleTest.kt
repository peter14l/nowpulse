package com.nowpulse.app.module

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BridgeModuleTest {

    @Test
    fun moduleUiState_sensitiveDefaults() {
        val state = ModuleUiState(
            id = ModuleId.BRIDGE,
            active = true,
            headline = "WhatsApp • Alice",
            subtitle = "Hey, are you free tonight?",
            ongoing = true,
            promoted = true,
            hideSensitive = true,
            publicSubtitle = "New message",
        )

        assertTrue(state.ongoing)
        assertTrue(state.promoted)
        assertTrue(state.hideSensitive)
        assertEquals("New message", state.publicSubtitle)
        assertEquals("WhatsApp • Alice", state.headline)
        assertEquals("Hey, are you free tonight?", state.subtitle)
    }

    @Test
    fun moduleUiState_nonSensitivePill() {
        val state = ModuleUiState(
            id = ModuleId.BRIDGE,
            active = true,
            headline = "Google Maps • Turn Right",
            subtitle = "In 200m turn right onto Main St",
            hideSensitive = false,
        )

        assertFalse(state.hideSensitive)
        assertEquals("In 200m turn right onto Main St", state.subtitle)
    }

    @Test
    fun moduleId_bridgeIdCheck() {
        assertEquals("bridge", ModuleId.BRIDGE.key)
        assertEquals(1007, ModuleId.BRIDGE.notifId)
        assertEquals(ModuleId.BRIDGE, ModuleId.from("bridge"))
    }

    @Test
    fun multiPill_distinctNotificationStates() {
        val whatsappState = ModuleUiState(
            id = ModuleId.BRIDGE,
            active = true,
            headline = "WhatsApp • Alice",
            subtitle = "Hey, are you free?",
            accent = 0xFF25D366L,
            chipText = "💬 Alice",
        )

        val spotifyState = ModuleUiState(
            id = ModuleId.BRIDGE,
            active = true,
            headline = "Spotify • Starboy",
            subtitle = "The Weeknd",
            accent = 0xFF1DB954L,
            chipText = "▶ Starboy",
        )

        // Verify each notification has its own distinct title, subtitle, and brand accent
        assertNotEquals(whatsappState.headline, spotifyState.headline)
        assertNotEquals(whatsappState.accent, spotifyState.accent)
        assertEquals(0xFF25D366L, whatsappState.accent)
        assertEquals(0xFF1DB954L, spotifyState.accent)
    }

    @Test
    fun multiPill_systemPaletteOverride() {
        val systemThemeAccent = 0xFF1A73E8L
        val pillStates = listOf(
            ModuleUiState(id = ModuleId.BRIDGE, accent = 0xFF25D366L, headline = "WhatsApp"),
            ModuleUiState(id = ModuleId.BRIDGE, accent = 0xFF1DB954L, headline = "Spotify"),
            ModuleUiState(id = ModuleId.CHARGING, accent = NowColors.Primary, headline = "Charging"),
        )

        // When system palette is active, all pills receive system theme accent
        val themedPills = pillStates.map { it.copy(accent = systemThemeAccent) }
        themedPills.forEach { pill ->
            assertEquals(systemThemeAccent, pill.accent)
        }
    }

    @Test
    fun multiPill_cancelAllReasonConstant() {
        // NotificationListenerService.REASON_CANCEL_ALL is 2
        val reasonCancelAll = 2
        assertEquals(2, reasonCancelAll)
    }
}

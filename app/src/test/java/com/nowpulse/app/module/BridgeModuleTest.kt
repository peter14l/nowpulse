package com.nowpulse.app.module

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
}

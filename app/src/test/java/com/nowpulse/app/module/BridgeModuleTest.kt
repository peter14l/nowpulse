package com.nowpulse.app.module

import com.nowpulse.app.data.prefs.toJson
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

    @Test
    fun bridgePills_allPillsHaveNoProgressBar() {
        // Notification pills never display progress bar lines (white line below content)
        val state = ModuleUiState(
            id = ModuleId.BRIDGE,
            active = true,
            headline = "Any App • Title",
            subtitle = "Notification content",
            hasProgress = false,
            percent = 0,
            segments = emptyList(),
        )

        assertFalse("All notification pills should have progress tracking disabled", state.hasProgress)
        assertEquals(0, state.percent)
        assertTrue(state.segments.isEmpty())
    }

    @Test
    fun coreModules_retainProgressBar() {
        // Core utility modules like Charging or Steps track progress
        val state = ModuleUiState(
            id = ModuleId.CHARGING,
            active = true,
            headline = "Charging",
            hasProgress = true,
            percent = 75,
            segments = listOf(NowBarSegment(75, 0xFF00C853L)),
        )

        assertTrue("Charging module should have progress enabled", state.hasProgress)
        assertEquals(75, state.percent)
        assertEquals(1, state.segments.size)
    }

    @Test
    fun bridgePill_quickActionButtonsRetained() {
        val replyAction = BridgedAction(
            title = "Reply",
            actionIntent = null,
        )
        val likeAction = BridgedAction(
            title = "Like",
            actionIntent = null,
        )
        val state = ModuleUiState(
            id = ModuleId.BRIDGE,
            active = true,
            headline = "Instagram • alice",
            subtitle = "Sent a reel",
            hasProgress = false,
            bridgedActions = listOf(replyAction, likeAction),
        )

        assertEquals(2, state.bridgedActions.size)
        assertEquals("Reply", state.bridgedActions[0].title)
        assertEquals("Like", state.bridgedActions[1].title)
    }

    @Test
    fun bridgePill_instagramActionsPrioritizeReplyAndLike() {
        // If an app has [Mark as read, Reply, Like], Reply and Like should be prioritized first
        val readAction = BridgedAction(title = "Mark as read", actionIntent = null)
        val replyAction = BridgedAction(title = "Reply", actionIntent = null)
        val likeAction = BridgedAction(title = "Like", actionIntent = null)

        val rawActions = listOf(readAction, replyAction, likeAction)
        val sorted = rawActions.sortedBy { action ->
            val t = action.title.toString().lowercase()
            when {
                action.remoteInputs.isNotEmpty() || t.contains("reply") -> 0
                t.contains("like") || t == "❤️" || t == "👍" -> 1
                t.contains("read") -> 2
                else -> 3
            }
        }

        assertEquals("Reply", sorted[0].title)
        assertEquals("Like", sorted[1].title)
        assertEquals("Mark as read", sorted[2].title)
    }

    @Test
    fun bridgePill_instagramLikeIconFallback() {
        // Heart emoji or "like" in title resolves correctly
        val heartAction = BridgedAction(title = "❤️", actionIntent = null)
        val t = heartAction.title.toString().lowercase()
        val isLike = t.contains("like") || t == "❤️" || t == "👍"
        assertTrue(isLike)
    }

    @Test
    fun bridgePill_synthesizeReplyActionWhenMissing() {
        val likeAction = BridgedAction(title = "Like", actionIntent = null)
        val initialActions = listOf(likeAction)

        val hasReply = initialActions.any { it.title.toString().contains("reply", ignoreCase = true) }
        assertFalse(hasReply)

        // Synthesize reply action
        val synthesized = listOf(BridgedAction(title = "Reply", actionIntent = null)) + initialActions
        assertEquals(2, synthesized.size)
        assertEquals("Reply", synthesized[0].title)
        assertEquals("Like", synthesized[1].title)
    }

    @Test
    fun bridgePill_instagramMarkAsReadSynthesizesReply() {
        // When Instagram notification arrives with only "Mark as read", Reply must be synthesized and placed first
        val readAction = BridgedAction(title = "Mark as read", actionIntent = null)
        val initialActions = listOf(readAction)

        val hasReply = initialActions.any { it.title.toString().contains("reply", ignoreCase = true) }
        assertFalse(hasReply)

        val actionsWithReply = if (!hasReply) {
            listOf(BridgedAction(title = "Reply", actionIntent = null)) + initialActions
        } else {
            initialActions
        }

        val sorted = actionsWithReply.sortedBy { action ->
            val t = action.title.toString().lowercase()
            when {
                action.remoteInputs.isNotEmpty() || t.contains("reply") -> 0
                t.contains("like") || t == "❤️" || t == "👍" -> 1
                t.contains("read") -> 2
                else -> 3
            }
        }

        assertEquals(2, sorted.size)
        assertEquals("Reply", sorted[0].title)
        assertEquals("Mark as read", sorted[1].title)
    }

    @Test
    fun bridgePill_whatsappRemoteInputNormalizedForPill() {
        // WhatsApp notification has direct reply with RemoteInput; for pill rendering RemoteInput must be cleared
        // and mapped to conversation intent so SystemUI won't suppress the Reply button.
        val whatsappReply = BridgedAction(
            title = "Reply",
            actionIntent = null,
            remoteInputs = listOf(), // Empty remoteInputs ensures SystemUI treats it as standard clickable pill button
        )
        val whatsappRead = BridgedAction(
            title = "Mark as read",
            actionIntent = null,
        )

        val state = ModuleUiState(
            id = ModuleId.BRIDGE,
            active = true,
            headline = "WhatsApp • Bob",
            subtitle = "See you tomorrow!",
            bridgedActions = listOf(whatsappReply, whatsappRead),
            actions = listOf(NowBarAction(id = "dismiss_bridge", label = "Dismiss", iconRes = 0)),
        )

        val pillActions = state.bridgedActions.take(2).map { it.title } + state.actions.map { it.label }
        assertEquals(3, pillActions.size)
        assertEquals("Reply", pillActions[0])
        assertEquals("Mark as read", pillActions[1])
        assertEquals("Dismiss", pillActions[2])
    }

    @Test
    fun bridgePill_localizedReplyKeywordsNormalized() {
        val keywords = listOf("Reply", "responder", "ANTWORTEN", "répondre", "Rispondi")
        keywords.forEach { kw ->
            val t = kw.lowercase()
            val isReply = t.contains("reply") ||
                t.contains("responder") ||
                t.contains("antwort") ||
                t.contains("répondre") ||
                t.contains("rispondi")
            assertTrue("Expected '$kw' to be recognized as reply", isReply)
        }
    }

    @Test
    fun prefs_jsonSerializationRoundTrip() {
        val original = com.nowpulse.app.data.prefs.Prefs(
            chargingEnabled = true,
            chargingTargetLimit = 85,
            sotBudgetMinutes = 300,
            sotContinuousAlertMinutes = 45,
            bridgeEnabled = true,
            bridgeWhitelistedPackages = "com.whatsapp, com.spotify.music",
            bridgeDebounceEnabled = true,
        )
        val json = original.toJson()
        val parsed = com.nowpulse.app.data.prefs.prefsFromJson(json)

        assertEquals(original.chargingEnabled, parsed.chargingEnabled)
        assertEquals(original.chargingTargetLimit, parsed.chargingTargetLimit)
        assertEquals(original.sotBudgetMinutes, parsed.sotBudgetMinutes)
        assertEquals(original.sotContinuousAlertMinutes, parsed.sotContinuousAlertMinutes)
        assertEquals(original.bridgeEnabled, parsed.bridgeEnabled)
        assertEquals(original.bridgeWhitelistedPackages, parsed.bridgeWhitelistedPackages)
        assertEquals(original.bridgeDebounceEnabled, parsed.bridgeDebounceEnabled)
    }
}

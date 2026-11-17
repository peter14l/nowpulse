package com.nowpulse.app.module

import android.app.Notification
import android.service.notification.StatusBarNotification
import com.nowpulse.app.R
import com.nowpulse.app.data.prefs.Prefs
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

/**
 * Module 7 — Notification Relay & Bridge.
 *
 * Mirrors incoming notifications and ongoing app activities (e.g. Media, Navigation,
 * Timers, Deliveries, Messages) into the Samsung One UI 9 Now Bar pill.
 *
 * Includes strict lock screen privacy: sensitive message bodies and chat texts
 * are masked on the lock screen pill when [Prefs.bridgeHideSensitive] is enabled,
 * using Android's native VISIBILITY_PRIVATE and sanitized publicVersion builders.
 */
class BridgeModuleEngine(private val ctx: ModuleContext) : NowBarModuleEngine {

    override val id = ModuleId.BRIDGE
    private val _state = MutableStateFlow(ModuleUiState(id = id))
    override val state = _state.asStateFlow()

    @Volatile
    private var running = false
    private var prefsJob: Job? = null
    private var currentPrefs: Prefs = Prefs()

    private val activeItems = ConcurrentHashMap<String, BridgedItem>()

    data class BridgedItem(
        val key: String,
        val packageName: String,
        val appName: String,
        val title: String,
        val text: String,
        val isOngoing: Boolean,
        val category: String?,
        val progress: Int?, // 0..100
        val isIndeterminate: Boolean,
        val postTimeMs: Long,
    )

    override fun isRunning(): Boolean = running

    override fun start() {
        if (running) return
        running = true
        prefsJob = ctx.scope.launch {
            ctx.prefs.data.collect { p ->
                currentPrefs = p
                // Re-render current active item if prefs change (e.g. toggling hide sensitive)
                renderTopItem()
            }
        }
        renderTopItem()
    }

    override fun stop() {
        running = false
        prefsJob?.cancel()
        prefsJob = null
        activeItems.clear()
        _state.value = _state.value.copy(active = false)
    }

    override fun dispatch(actionId: String) {
        if (actionId == "dismiss_bridge") {
            // Dismiss current top item
            val topKey = activeItems.values.maxByOrNull { it.postTimeMs }?.key
            if (topKey != null) {
                activeItems.remove(topKey)
            } else {
                activeItems.clear()
            }
            renderTopItem()
        }
    }

    fun onNotificationPosted(sbn: StatusBarNotification) {
        if (!running) return
        if (sbn.packageName == ctx.app.packageName) return

        val p = currentPrefs
        if (p.bridgeWhitelistedPackages.isNotBlank()) {
            val allowed = p.bridgeWhitelistedPackages.split(',').map { it.trim() }
            if (sbn.packageName !in allowed) return
        }

        val n = sbn.notification
        val extras = n.extras

        val title = (extras.getCharSequence(Notification.EXTRA_TITLE)
            ?: extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)
            ?: extras.getCharSequence(Notification.EXTRA_TITLE_BIG))?.toString().orEmpty().trim()
        val text = (extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
            ?: extras.getCharSequence(Notification.EXTRA_TEXT)
            ?: extras.getCharSequence(Notification.EXTRA_SUB_TEXT)
            ?: extras.getCharSequence(Notification.EXTRA_INFO_TEXT))?.toString().orEmpty().trim()

        val isOngoing = (n.flags and Notification.FLAG_ONGOING_EVENT) != 0

        // Skip blank non-ongoing notifications
        if (title.isBlank() && text.isBlank() && !isOngoing) return

        val progressMax = extras.getInt(Notification.EXTRA_PROGRESS_MAX, 0)
        val progressCurrent = extras.getInt(Notification.EXTRA_PROGRESS, 0)
        val progressPct = if (progressMax > 0) (progressCurrent * 100 / progressMax).coerceIn(0, 100) else null
        val isIndeterminate = extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE, false)

        val appName = runCatching {
            val pm = ctx.app.packageManager
            val ai = pm.getApplicationInfo(sbn.packageName, 0)
            pm.getApplicationLabel(ai).toString()
        }.getOrDefault(sbn.packageName.substringAfterLast('.'))

        val item = BridgedItem(
            key = sbn.key,
            packageName = sbn.packageName,
            appName = appName,
            title = title,
            text = text,
            isOngoing = isOngoing,
            category = n.category,
            progress = progressPct,
            isIndeterminate = isIndeterminate,
            postTimeMs = sbn.postTime,
        )

        activeItems[sbn.key] = item
        renderTopItem()
    }

    fun onNotificationRemoved(sbn: StatusBarNotification) {
        if (!running) return
        activeItems.remove(sbn.key)
        renderTopItem()
    }

    private fun renderTopItem() {
        if (!running) return

        val top = activeItems.values.maxByOrNull { it.postTimeMs }
        if (top == null) {
            _state.value = _state.value.copy(active = false)
            return
        }

        val isSensitiveCategory = when (top.category) {
            Notification.CATEGORY_MESSAGE,
            Notification.CATEGORY_EMAIL,
            Notification.CATEGORY_SOCIAL,
            Notification.CATEGORY_CALL -> true
            else -> {
                val pkg = top.packageName.lowercase()
                pkg.contains("message") || pkg.contains("whatsapp") ||
                    pkg.contains("telegram") || pkg.contains("signal") ||
                    pkg.contains("mail") || pkg.contains("sms")
            }
        }

        val shouldHideSensitive = currentPrefs.bridgeHideSensitive && isSensitiveCategory

        val headline = when {
            top.title.isNotBlank() && top.appName.isNotBlank() -> "${top.appName} • ${top.title}"
            top.title.isNotBlank() -> top.title
            else -> top.appName
        }

        val rawSubtitle = when {
            top.text.isNotBlank() -> top.text
            top.title.isNotBlank() -> top.title
            else -> "Notification active"
        }

        val publicSubtitle = if (shouldHideSensitive) {
            if (isSensitiveCategory) "New message" else "Notification active"
        } else {
            rawSubtitle
        }

        val glyph = when (top.category) {
            Notification.CATEGORY_MESSAGE, Notification.CATEGORY_EMAIL, Notification.CATEGORY_SOCIAL -> "💬 "
            Notification.CATEGORY_NAVIGATION -> "🧭 "
            Notification.CATEGORY_TRANSPORT -> "🚗 "
            Notification.CATEGORY_CALL -> "📞 "
            Notification.CATEGORY_PROGRESS, Notification.CATEGORY_STATUS -> "⏳ "
            else -> if (top.isOngoing) "▶ " else "🔔 "
        }

        val chipTarget = if (top.title.isNotBlank()) top.title else top.appName
        val chipText = (glyph + chipTarget).take(12)

        val pct = top.progress ?: 100
        val segments = if (top.progress != null) {
            listOf(
                NowBarSegment(pct, NowColors.Violet),
                NowBarSegment(100 - pct, NowColors.SurfaceMarker),
            )
        } else {
            listOf(NowBarSegment(100, NowColors.Violet))
        }

        val metrics = listOf(
            NowBarMetric("Source", top.appName),
            NowBarMetric(
                "Type",
                when (top.category) {
                    Notification.CATEGORY_MESSAGE -> "Message"
                    Notification.CATEGORY_NAVIGATION -> "Turn Navigation"
                    Notification.CATEGORY_TRANSPORT -> "Ride / Delivery"
                    else -> if (top.isOngoing) "Live Activity" else "Notification"
                }
            ),
            NowBarMetric("Relayed", "${activeItems.size} active"),
        )

        val actions = listOf(
            NowBarAction(
                id = "dismiss_bridge",
                label = "Dismiss",
                iconRes = R.drawable.ic_stat_nowpulse,
            )
        )

        _state.value = ModuleUiState(
            id = id,
            active = true,
            headline = headline,
            chipText = chipText,
            subtitle = rawSubtitle,
            percent = pct,
            segments = segments,
            accent = NowColors.Violet,
            metrics = metrics,
            actions = actions,
            ongoing = true,
            promoted = true,
            indeterminate = top.isIndeterminate,
            hideSensitive = shouldHideSensitive,
            publicSubtitle = publicSubtitle,
            updatedAt = System.currentTimeMillis(),
        )
    }

    /**
     * Diagnostic helper allowing immediate verification of the Now Bar pill
     * and lock screen masking directly from in-app settings.
     */
    fun simulateTestNotification(
        appName: String = "WhatsApp",
        title: String = "Alice",
        text: String = "Hey, are you free tonight?",
    ) {
        if (!running) start()
        val item = BridgedItem(
            key = "simulated_test_${System.currentTimeMillis()}",
            packageName = "com.whatsapp",
            appName = appName,
            title = title,
            text = text,
            isOngoing = true,
            category = Notification.CATEGORY_MESSAGE,
            progress = null,
            isIndeterminate = false,
            postTimeMs = System.currentTimeMillis(),
        )
        activeItems[item.key] = item
        renderTopItem()
    }
}

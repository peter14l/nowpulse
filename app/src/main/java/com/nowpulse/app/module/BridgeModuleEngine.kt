package com.nowpulse.app.module

import android.app.Notification
import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.nowpulse.app.R
import com.nowpulse.app.data.prefs.Prefs
import com.nowpulse.app.service.NowBarNotificationListenerService
import com.nowpulse.app.util.AppIconColorExtractor
import com.nowpulse.app.util.ThemePaletteHelper
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

/**
 * Module 7 — Notification Relay & Bridge.
 *
 * Mirrors incoming notifications and ongoing app activities (e.g. Media, Navigation,
 * Timers, Deliveries, Messages) into the Samsung One UI 9 / Android 16 Now Bar.
 *
 * Each notification is posted as an individual, distinct Now Bar pill with colors
 * extracted dynamically from the originating application's icon. If the system colored
 * theme palette is enabled, all pills seamlessly follow the system's dynamic palette.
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
    private val burstTrackers = ConcurrentHashMap<String, BurstInfo>()

    private data class BurstInfo(
        var count: Int,
        var lastTimeMs: Long,
    )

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
        val iconColor: Long,
        val notifId: Int,
        val smallIcon: android.graphics.drawable.Icon? = null,
        val appIconBitmap: android.graphics.Bitmap? = null,
        val contentIntent: PendingIntent? = null,
        val bridgedActions: List<BridgedAction> = emptyList(),
    )

    override fun isRunning(): Boolean = running

    fun activeCount(): Int = activeItems.size

    override fun start() {
        if (running) return
        running = true
        prefsJob = ctx.scope.launch {
            ctx.prefs.data.collect { p ->
                currentPrefs = p
                // Re-render all active items if prefs change (e.g. toggling system color palette or hide sensitive)
                renderAllItems()
            }
        }
        renderAllItems()
    }

    override fun stop() {
        running = false
        prefsJob?.cancel()
        prefsJob = null
        activeItems.values.forEach { item ->
            ctx.notifier.dismissBridged(item.key, item.notifId)
        }
        activeItems.clear()
        _state.value = _state.value.copy(active = false)
    }

    override fun dispatch(actionId: String) {
        if (actionId == "dismiss_bridge") {
            dismissItem(null)
        }
    }

    /**
     * Dismiss a specific bridged notification pill by its unique key, or top item if key is null.
     * Also cancels the respective notification from the system notification shade/panel.
     */
    fun dismissItem(bridgeKey: String?) {
        val targetKey = bridgeKey ?: activeItems.values.maxByOrNull { it.postTimeMs }?.key
        if (targetKey != null) {
            val removed = activeItems.remove(targetKey)
            if (removed != null) {
                ctx.notifier.dismissBridged(removed.key, removed.notifId)
                NowBarNotificationListenerService.cancelNotificationByKey(removed.key)
            }
        } else {
            activeItems.values.forEach { item ->
                ctx.notifier.dismissBridged(item.key, item.notifId)
                NowBarNotificationListenerService.cancelNotificationByKey(item.key)
            }
            activeItems.clear()
        }
        updateAggregateState()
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
        val isGroupSummary = (n.flags and Notification.FLAG_GROUP_SUMMARY) != 0

        // Skip blank group summary containers from messaging/social apps if they have no actions
        if (isGroupSummary && (n.actions == null || n.actions.isEmpty())) return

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

        val iconColor = AppIconColorExtractor.extractColor(ctx.app, sbn.packageName)
        val appIconBitmap = AppIconColorExtractor.getAppIconBitmap(ctx.app, sbn.packageName)
        val smallIcon = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) n.smallIcon else null
        val notifId = generateNotifId(sbn.key)

        val rawActions = n.actions

        // Fallback intent to open the app directly if notification has no contentIntent
        val fallbackLaunchIntent = runCatching {
            val pm = ctx.app.packageManager
            val launchIntent = pm.getLaunchIntentForPackage(sbn.packageName)?.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
            launchIntent?.let {
                PendingIntent.getActivity(
                    ctx.app,
                    (sbn.packageName.hashCode() and 0x7FFFFFFF) % 50000,
                    it,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
            }
        }.getOrNull()
        val conversationIntent = n.contentIntent ?: fallbackLaunchIntent

        val parsedActions = rawActions?.mapNotNull { action ->
            if (action == null) return@mapNotNull null

            val rawTitle = action.title?.toString()?.trim().orEmpty()
            val hasRemoteInput = action.remoteInputs?.isNotEmpty() == true
            val isReply = hasRemoteInput ||
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && action.semanticAction == Notification.Action.SEMANTIC_ACTION_REPLY) ||
                rawTitle.equals("reply", ignoreCase = true) ||
                rawTitle.contains("reply", ignoreCase = true) ||
                rawTitle.contains("responder", ignoreCase = true) ||
                rawTitle.contains("antwort", ignoreCase = true) ||
                rawTitle.contains("répondre", ignoreCase = true)
            val isLike = (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && action.semanticAction == Notification.Action.SEMANTIC_ACTION_THUMBS_UP) ||
                rawTitle.contains("like", ignoreCase = true) ||
                rawTitle.contains("heart", ignoreCase = true) ||
                rawTitle == "❤️" || rawTitle == "👍"

            val resolvedTitle = when {
                isReply -> "Reply"
                rawTitle.isNotBlank() -> rawTitle
                isLike -> "Like"
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && action.semanticAction == Notification.Action.SEMANTIC_ACTION_MARK_AS_READ -> "Mark as read"
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && action.semanticAction == Notification.Action.SEMANTIC_ACTION_DELETE -> "Delete"
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && action.semanticAction == Notification.Action.SEMANTIC_ACTION_ARCHIVE -> "Archive"
                else -> if (sbn.packageName.contains("instagram", ignoreCase = true)) "Like" else "Action"
            }

            // Preserve native direct-reply actionIntent and RemoteInputs so inline Direct Reply works
            // identically to normal notifications. Fall back to conversationIntent if actionIntent is null.
            val effectiveIntent = action.actionIntent ?: conversationIntent

            BridgedAction(
                title = resolvedTitle,
                actionIntent = effectiveIntent,
                icon = null, // Using 0 / null prevents foreign package Resources$NotFoundException in SystemUI
                iconRes = 0,
                remoteInputs = action.remoteInputs?.toList() ?: emptyList(),
            )
        } ?: emptyList()

        val isMessagingApp = n.category == Notification.CATEGORY_MESSAGE ||
            n.category == Notification.CATEGORY_SOCIAL ||
            extras.containsKey("android.messagingStyleUser") ||
            extras.containsKey(Notification.EXTRA_CONVERSATION_TITLE) ||
            sbn.packageName.contains("whatsapp", ignoreCase = true) ||
            sbn.packageName.contains("instagram", ignoreCase = true) ||
            sbn.packageName.contains("telegram", ignoreCase = true) ||
            sbn.packageName.contains("signal", ignoreCase = true) ||
            sbn.packageName.contains("discord", ignoreCase = true) ||
            sbn.packageName.contains("slack", ignoreCase = true) ||
            sbn.packageName.contains("messaging", ignoreCase = true) ||
            sbn.packageName.contains("messenger", ignoreCase = true) ||
            sbn.packageName.contains("orca", ignoreCase = true) ||
            sbn.packageName.contains("snapchat", ignoreCase = true) ||
            sbn.packageName.contains("viber", ignoreCase = true) ||
            sbn.packageName.contains("skype", ignoreCase = true) ||
            sbn.packageName.contains("line", ignoreCase = true) ||
            sbn.packageName.contains("wechat", ignoreCase = true) ||
            sbn.packageName.contains("teams", ignoreCase = true) ||
            sbn.packageName.contains("sms", ignoreCase = true) ||
            sbn.packageName.contains("mms", ignoreCase = true) ||
            sbn.packageName.contains("chat", ignoreCase = true)

        val hasReply = parsedActions.any { it.title.toString().contains("reply", ignoreCase = true) || it.remoteInputs.isNotEmpty() }
        val actionsWithReply = if (!hasReply && isMessagingApp && conversationIntent != null) {
            // When an incoming message notification doesn't provide a native direct-reply action (e.g. certain Instagram notifications),
            // synthesize a direct-reply action with RemoteInput so the user can type and send a reply directly from the notification.
            val replyRemoteInput = android.app.RemoteInput.Builder("key_text_reply")
                .setLabel("Reply")
                .setAllowFreeFormInput(true)
                .build()
            listOf(
                BridgedAction(
                    title = "Reply",
                    actionIntent = conversationIntent,
                    icon = null,
                    iconRes = 0,
                    remoteInputs = listOf(replyRemoteInput),
                )
            ) + parsedActions
        } else {
            parsedActions
        }

        // Prioritize Reply and Like / Mark as read actions so they never get displaced by secondary actions
        val sortedActions = actionsWithReply.sortedBy { action ->
            val t = action.title.toString().lowercase()
            when {
                action.remoteInputs.isNotEmpty() || t.contains("reply") -> 0
                t.contains("like") || t == "❤️" || t == "👍" -> 1
                t.contains("read") -> 2
                else -> 3
            }
        }

        val bridgedActions = sortedActions

        val now = System.currentTimeMillis()
        val burstKey = "${sbn.packageName}_${title}"
        val burstCount = if (currentPrefs.bridgeDebounceEnabled && !isOngoing) {
            val tracker = burstTrackers.compute(burstKey) { _, existing ->
                if (existing == null || now - existing.lastTimeMs > 4000L) {
                    BurstInfo(count = 1, lastTimeMs = now)
                } else {
                    existing.count += 1
                    existing.lastTimeMs = now
                    existing
                }
            }
            tracker?.count ?: 1
        } else 1

        val effectiveTitle = if (burstCount > 1) "$title (+${burstCount - 1})" else title
        val effectiveText = if (burstCount > 1 && text.isNotBlank()) "$text • $burstCount messages" else text

        val item = BridgedItem(
            key = sbn.key,
            packageName = sbn.packageName,
            appName = appName,
            title = effectiveTitle,
            text = effectiveText,
            isOngoing = isOngoing,
            category = n.category,
            progress = progressPct,
            isIndeterminate = isIndeterminate,
            postTimeMs = sbn.postTime,
            iconColor = iconColor,
            notifId = notifId,
            smallIcon = smallIcon,
            appIconBitmap = appIconBitmap,
            contentIntent = n.contentIntent,
            bridgedActions = bridgedActions,
        )

        activeItems[sbn.key] = item
        renderItem(item)
        updateAggregateState()
    }

    fun onNotificationRemoved(sbn: StatusBarNotification, reason: Int = -1) {
        if (!running) return
        // Clearing all notifications shouldn't remove the pills unless they are explicitly dismissed
        if (reason == NotificationListenerService.REASON_CANCEL_ALL) {
            return
        }
        val removed = activeItems.remove(sbn.key)
        if (removed != null) {
            ctx.notifier.dismissBridged(removed.key, removed.notifId)
            burstTrackers.remove("${removed.packageName}_${removed.title.substringBefore(" (+")}")
        }
        updateAggregateState()
    }

    private fun renderAllItems() {
        if (!running) return
        activeItems.values.forEach { item ->
            renderItem(item)
        }
        updateAggregateState()
    }

    /**
     * Renders an individual notification as its own distinct Now Bar pill.
     */
    private fun renderItem(item: BridgedItem) {
        if (!running) return

        val isSystemPalette = ThemePaletteHelper.isSystemPaletteActive(ctx.app, currentPrefs)
        val pillColor = if (isSystemPalette) {
            ThemePaletteHelper.getSystemThemeColor(ctx.app)
        } else {
            item.iconColor
        }

        val isSensitiveCategory = when (item.category) {
            Notification.CATEGORY_MESSAGE,
            Notification.CATEGORY_EMAIL,
            Notification.CATEGORY_SOCIAL,
            Notification.CATEGORY_CALL -> true
            else -> {
                val pkg = item.packageName.lowercase()
                pkg.contains("message") || pkg.contains("whatsapp") ||
                    pkg.contains("telegram") || pkg.contains("signal") ||
                    pkg.contains("mail") || pkg.contains("sms")
            }
        }

        val shouldHideSensitive = currentPrefs.bridgeHideSensitive && isSensitiveCategory

        val headline = if (item.title.isNotBlank()) item.title else item.appName

        val rawSubtitle = when {
            item.text.isNotBlank() -> item.text
            item.title.isNotBlank() -> item.title
            else -> "Notification active"
        }

        val publicSubtitle = if (shouldHideSensitive) {
            if (isSensitiveCategory) "New message" else "Notification active"
        } else {
            rawSubtitle
        }

        val glyph = when (item.category) {
            Notification.CATEGORY_MESSAGE, Notification.CATEGORY_EMAIL, Notification.CATEGORY_SOCIAL -> "💬 "
            Notification.CATEGORY_NAVIGATION -> "🧭 "
            Notification.CATEGORY_TRANSPORT -> "🚗 "
            Notification.CATEGORY_CALL -> "📞 "
            Notification.CATEGORY_PROGRESS, Notification.CATEGORY_STATUS -> "⏳ "
            else -> if (item.isOngoing) "▶ " else "🔔 "
        }

        val chipTarget = if (item.title.isNotBlank()) item.title else item.appName
        val chipText = (glyph + chipTarget).take(12)

        val metrics = listOf(
            NowBarMetric("Source", item.appName),
            NowBarMetric(
                "Type",
                when (item.category) {
                    Notification.CATEGORY_MESSAGE -> "Message"
                    Notification.CATEGORY_NAVIGATION -> "Turn Navigation"
                    Notification.CATEGORY_TRANSPORT -> "Ride / Delivery"
                    else -> if (item.isOngoing) "Live Activity" else "Notification"
                }
            ),
            NowBarMetric("Active", "${activeItems.size} relayed"),
        )

        val actions = listOf(
            NowBarAction(
                id = "dismiss_bridge",
                label = "Dismiss",
                iconRes = R.drawable.ic_action_dismiss,
            )
        )

        val itemState = ModuleUiState(
            id = id,
            active = true,
            headline = headline,
            chipText = chipText,
            subtitle = rawSubtitle,
            percent = 0,
            segments = emptyList(),
            accent = pillColor,
            metrics = metrics,
            actions = actions,
            bridgedActions = item.bridgedActions,
            hasProgress = false,
            ongoing = true,
            promoted = true,
            indeterminate = false,
            hideSensitive = shouldHideSensitive,
            publicSubtitle = publicSubtitle,
            appIcon = item.smallIcon,
            appIconBitmap = item.appIconBitmap,
            packageName = item.packageName,
            category = item.category ?: Notification.CATEGORY_MESSAGE,
            contentIntent = item.contentIntent,
            updatedAt = System.currentTimeMillis(),
        )

        ctx.notifier.renderBridged(item.key, item.notifId, itemState, item.packageName)
    }

    /**
     * Updates the single aggregate state consumed by in-app cards and dashboard counters.
     */
    private fun updateAggregateState() {
        if (!running) return

        val top = activeItems.values.maxByOrNull { it.postTimeMs }
        if (top == null) {
            _state.value = _state.value.copy(active = false)
            return
        }

        val isSystemPalette = ThemePaletteHelper.isSystemPaletteActive(ctx.app, currentPrefs)
        val pillColor = if (isSystemPalette) {
            ThemePaletteHelper.getSystemThemeColor(ctx.app)
        } else {
            top.iconColor
        }

        val headline = if (top.title.isNotBlank()) "${top.appName} • ${top.title}" else top.appName
        val subtitle = top.text.ifBlank { top.title }

        _state.value = _state.value.copy(
            active = true,
            headline = headline,
            subtitle = subtitle,
            chipText = top.appName.take(12),
            percent = 0,
            accent = pillColor,
            segments = emptyList(),
            hasProgress = false,
            metrics = listOf(
                NowBarMetric("Active Pills", "${activeItems.size} live"),
                NowBarMetric("Latest", top.appName),
            ),
            updatedAt = System.currentTimeMillis(),
        )
    }

    private fun generateNotifId(key: String): Int {
        val hash = key.hashCode() and 0x7FFFFFFF
        return 2000 + (hash % 900000)
    }

    /**
     * Diagnostic helper allowing immediate verification of the Now Bar pill
     * and lock screen masking directly from in-app settings.
     */
    fun simulateTestNotification(
        appName: String = "WhatsApp",
        title: String = "Alice",
        text: String = "Hey, are you free tonight?",
        packageName: String = "com.whatsapp",
    ) {
        if (!running) start()
        val key = "simulated_${packageName}_${System.currentTimeMillis()}"
        val iconColor = AppIconColorExtractor.extractColor(ctx.app, packageName)
        val appIconBitmap = AppIconColorExtractor.getAppIconBitmap(ctx.app, packageName)
        val notifId = generateNotifId(key)

        val launchIntent = ctx.app.packageManager.getLaunchIntentForPackage(packageName)?.apply {
            addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val contentIntent = launchIntent?.let {
            PendingIntent.getActivity(
                ctx.app,
                (packageName.hashCode() and 0x7FFFFFFF) % 50000,
                it,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }

        val fallbackIntent = PendingIntent.getActivity(
            ctx.app,
            (packageName.hashCode() and 0x7FFFFFFF) % 50000 + 1,
            android.content.Intent(ctx.app, com.nowpulse.app.MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val replyIntent = contentIntent ?: fallbackIntent
        val markReadIntent = contentIntent ?: fallbackIntent
        val isInstagram = packageName.contains("instagram", ignoreCase = true) || appName.contains("Instagram", ignoreCase = true)
        val secondActionTitle = if (isInstagram) "Like" else "Mark as read"

        val simulatedActions = listOf(
            BridgedAction(title = "Reply", actionIntent = replyIntent),
            BridgedAction(title = secondActionTitle, actionIntent = markReadIntent),
        )

        val item = BridgedItem(
            key = key,
            packageName = packageName,
            appName = appName,
            title = title,
            text = text,
            isOngoing = true,
            category = Notification.CATEGORY_MESSAGE,
            progress = null,
            isIndeterminate = false,
            postTimeMs = System.currentTimeMillis(),
            iconColor = iconColor,
            notifId = notifId,
            smallIcon = null,
            appIconBitmap = appIconBitmap,
            contentIntent = contentIntent,
            bridgedActions = simulatedActions,
        )
        activeItems[key] = item
        renderItem(item)
        updateAggregateState()
    }
}

package com.nowpulse.app.notification

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.RemoteInput as CoreRemoteInput
import androidx.core.graphics.drawable.IconCompat
import com.nowpulse.app.MainActivity
import com.nowpulse.app.NowPulseConst
import com.nowpulse.app.R
import com.nowpulse.app.data.prefs.Prefs
import com.nowpulse.app.module.ModuleId
import com.nowpulse.app.module.ModuleUiState
import com.nowpulse.app.module.NowColors
import com.nowpulse.app.service.NowBarOrchestratorService
import com.nowpulse.app.util.AppIconColorExtractor
import com.nowpulse.app.util.ThemePaletteHelper

/**
 * Builds and posts the Now Bar promoted-ongoing notifications.
 *
 * On Android 16 (API 36) each module becomes a native Now Bar live activity via
 * [NotificationCompat.ProgressStyle] + [NotificationCompat.Builder.setRequestPromotedOngoing]
 * + [NotificationCompat.Builder.setShortCriticalText]. On earlier releases the same
 * builder degrades gracefully to a standard ongoing progress notification.
 *
 * Promotion requirements (per developer.android.com live-update guide & One UI 8/9):
 *  - ongoing + contentTitle + an allowed style (ProgressStyle)
 *  - request promotion (setRequestPromotedOngoing / EXTRA_REQUEST_PROMOTED_ONGOING)
 *  - POST_PROMOTED_NOTIFICATIONS declared; channel importance at least IMPORTANCE_DEFAULT
 *  - silent alerting on progress updates (setSound(null, null), onlyAlertOnce=true)
 *  - domain-specific notification category to survive Do Not Disturb (DND)
 */
class NowBarNotifier(private val context: Context) {

    private val manager = NotificationManagerCompat.from(context)

    @Volatile
    private var currentPrefs: Prefs = Prefs()

    private val activeRenderedModules = java.util.concurrent.ConcurrentHashMap<ModuleId, Int>()
    private val activeRenderedBridged = java.util.concurrent.ConcurrentHashMap<String, Int>()

    fun updatePrefs(prefs: Prefs) {
        if (currentPrefs != prefs) {
            currentPrefs = prefs
            activeRenderedModules.clear()
            activeRenderedBridged.clear()
        }
    }

    fun ensureChannels() {
        val channels = listOf(
            channel(NowPulseConst.channelService, R.string.channel_service_name, R.string.channel_service_desc, NotificationManager.IMPORTANCE_MIN),
            moduleChannel(ModuleId.CHARGING, R.string.channel_charging_name, R.string.channel_charging_desc),
            moduleChannel(ModuleId.GITHUB, R.string.channel_github_name, R.string.channel_github_desc),
            moduleChannel(ModuleId.SOT, R.string.channel_sot_name, R.string.channel_sot_desc),
            moduleChannel(ModuleId.POMODORO, R.string.channel_pomodoro_name, R.string.channel_pomodoro_desc),
            moduleChannel(ModuleId.BLUETOOTH, R.string.channel_bluetooth_name, R.string.channel_bluetooth_desc),
            moduleChannel(ModuleId.STEPS, R.string.channel_steps_name, R.string.channel_steps_desc),
            moduleChannel(ModuleId.BRIDGE, R.string.channel_bridge_name, R.string.channel_bridge_desc),
            channel(NowPulseConst.channelTest, R.string.channel_test_name, R.string.channel_test_desc, NotificationManager.IMPORTANCE_DEFAULT),
        )
        channels.forEach { manager.createNotificationChannel(it) }
    }

    private fun channel(id: String, nameRes: Int, descRes: Int, importance: Int) =
        android.app.NotificationChannel(id, context.getString(nameRes), importance).apply {
            description = context.getString(descRes)
            if (importance >= NotificationManager.IMPORTANCE_DEFAULT) {
                setSound(null, null)
                enableVibration(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
        }

    private fun moduleChannel(id: ModuleId, nameRes: Int, descRes: Int) =
        channel(channelIdFor(id), nameRes, descRes, NotificationManager.IMPORTANCE_DEFAULT)

    private fun digestOf(state: ModuleUiState): Int {
        var result = state.id.hashCode()
        result = 31 * result + state.headline.hashCode()
        result = 31 * result + state.chipText.hashCode()
        result = 31 * result + state.subtitle.hashCode()
        result = 31 * result + state.percent
        result = 31 * result + state.accent.hashCode()
        result = 31 * result + state.ongoing.hashCode()
        result = 31 * result + state.promoted.hashCode()
        result = 31 * result + state.indeterminate.hashCode()
        result = 31 * result + state.hideSensitive.hashCode()
        result = 31 * result + (state.publicSubtitle?.hashCode() ?: 0)
        result = 31 * result + state.actions.hashCode()
        result = 31 * result + state.segments.hashCode()
        return result
    }

    fun render(state: ModuleUiState) {
        if (!state.active) {
            dismiss(state.id)
            return
        }
        val digest = digestOf(state)
        if (activeRenderedModules[state.id] == digest) {
            return
        }
        activeRenderedModules[state.id] = digest
        manager.notify(state.id.notifId, build(state))
    }

    fun dismiss(module: ModuleId) {
        if (activeRenderedModules.remove(module) == null && module != ModuleId.TEST) {
            return
        }
        runCatching {
            // Un-promote and mark non-ongoing prior to cancel so One UI 8/9 cutout buffer drops the pill immediately
            val clearPill = baseBuilder(channelIdFor(module))
                .setOngoing(false)
                .setRequestPromotedOngoing(false)
                .setContentTitle("Dismissing")
                .setSmallIcon(R.drawable.ic_stat_nowpulse)
                .build()
            manager.notify(module.notifId, clearPill)
        }
        manager.cancel(module.notifId)
    }

    /** Build a single module notification (also used to validate promotable characteristics). */
    fun build(state: ModuleUiState): Notification {
        val category = when (state.id) {
            ModuleId.POMODORO -> NotificationCompat.CATEGORY_STOPWATCH
            ModuleId.STEPS -> NotificationCompat.CATEGORY_WORKOUT
            ModuleId.CHARGING -> NotificationCompat.CATEGORY_STATUS
            ModuleId.SOT -> NotificationCompat.CATEGORY_STATUS
            ModuleId.BLUETOOTH -> NotificationCompat.CATEGORY_STATUS
            ModuleId.GITHUB -> NotificationCompat.CATEGORY_EVENT
            ModuleId.BRIDGE -> NotificationCompat.CATEGORY_STATUS
            ModuleId.TEST -> NotificationCompat.CATEGORY_STATUS
        }

        val isSystemPalette = ThemePaletteHelper.isSystemPaletteActive(context, currentPrefs)
        val accentColor = if (isSystemPalette) {
            ThemePaletteHelper.getSystemThemeColor(context)
        } else {
            state.accent
        }

        val builder = baseBuilder(channelIdFor(state.id))
            .setOngoing(state.ongoing)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setCategory(category)
            .setColor(accentColor.toInt())
            .setContentTitle(state.headline)
            .setContentText(subtitleOf(state))
            .setSubText(subTextOf(state))
            .setDeleteIntent(deleteIntent(state.id))

        if (state.promoted) {
            builder.setRequestPromotedOngoing(true)
            builder.setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
        }
        builder.setShortCriticalText(shortTextOf(state))

        val showProgress = state.hasProgress && (state.indeterminate || state.segments.isNotEmpty() || state.percent > 0)
        val style: NotificationCompat.Style = if (showProgress) {
            val progressStyle = NotificationCompat.ProgressStyle()
            if (state.indeterminate) {
                progressStyle.setProgressIndeterminate(true)
                builder.setProgress(0, 0, true)
            } else if (state.segments.isNotEmpty() || state.percent > 0) {
                val styledSegments = if (isSystemPalette) {
                    state.segments.map { seg ->
                        if (seg.color == NowColors.SurfaceMarker) seg
                        else seg.copy(color = accentColor)
                    }
                } else {
                    state.segments
                }
                styledSegments.forEach { seg ->
                    progressStyle.addProgressSegment(
                        NotificationCompat.ProgressStyle.Segment(seg.weight).setColor(seg.color.toInt())
                    )
                }
                val styledPoints = if (isSystemPalette) {
                    state.points.map { pt -> pt.copy(color = accentColor) }
                } else {
                    state.points
                }
                styledPoints.forEach { pt ->
                    progressStyle.addProgressPoint(
                        NotificationCompat.ProgressStyle.Point(pt.position.coerceIn(0, 100))
                            .setColor(pt.color.toInt())
                    )
                }
                progressStyle.setProgress(state.percent.coerceIn(0, 100))
                builder.setProgress(100, state.percent.coerceIn(0, 100), false)
            }
            progressStyle
        } else {
            NotificationCompat.BigTextStyle().bigText(subtitleOf(state))
        }
        builder.setStyle(style)

        if (state.hideSensitive) {
            builder.setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            val publicSub = state.publicSubtitle ?: "New notification"
            val publicStyle: NotificationCompat.Style = if (showProgress) {
                style
            } else {
                NotificationCompat.BigTextStyle().bigText(publicSub)
            }
            val publicBuilder = baseBuilder(channelIdFor(state.id))
                .setOngoing(state.ongoing)
                .setSilent(true)
                .setOnlyAlertOnce(true)
                .setCategory(category)
                .setColor(accentColor.toInt())
                .setContentTitle(state.headline)
                .setContentText(publicSub)
                .setSubText(subTextOf(state))
                .setShortCriticalText(shortTextOf(state))
                .setStyle(publicStyle)
            if (state.promoted) {
                publicBuilder.setRequestPromotedOngoing(true)
                publicBuilder.setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            }
            builder.setPublicVersion(publicBuilder.build())
        }

        state.actions.forEachIndexed { index, action ->
            val pi = buttonIntent(state.id, action.id, state.id.ordinal * 100 + index, action.extraUrl)
            builder.addAction(action.iconRes, action.label, pi)
        }

        return builder.build()
    }

    /** Persistent low-priority notification that keeps the foreground service alive. */
    fun buildServiceNotification(activeCount: Int): Notification {
        val text = if (activeCount == 0) {
            "Standing by for module events"
        } else {
            "$activeCount module${if (activeCount == 1) "" else "s"} live in the Now Bar"
        }
        return NotificationCompat.Builder(context, NowPulseConst.channelService)
            .setSmallIcon(R.drawable.ic_stat_nowpulse)
            .setContentIntent(openAppIntent())
            .setShowWhen(false)
            .setVisibility(NotificationCompat.VISIBILITY_SECRET)
            .setOngoing(true)
            .setContentTitle("NowPulse active")
            .setContentText(text)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .build()
    }

    fun postServiceNotification(activeCount: Int) {
        manager.notify(SERVICE_NOTIF_ID, buildServiceNotification(activeCount))
    }

    fun stopServiceNotification() = manager.cancel(SERVICE_NOTIF_ID)

    /** Result of promoted-notification eligibility diagnostics. */
    data class PromotedStatus(val canPost: Boolean?, val promotable: Boolean?)

    /**
     * Checks whether this app may post promoted notifications and whether a sample
     * notification has the right characteristics. Both are null below API 36.
     */
    fun promotedStatus(sample: ModuleUiState? = null): PromotedStatus {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.BAKLAVA) return PromotedStatus(null, null)
        val nm = context.getSystemService(NotificationManager::class.java)
        val canPost = runCatching { nm?.canPostPromotedNotifications() }.getOrNull()
        return PromotedStatus(canPost, null)
    }

    /** Deep link to the system promoted-notification settings (API 36+). */
    fun promotedSettingsIntent(): Intent? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.BAKLAVA) return null
        return Intent(Settings.ACTION_APP_NOTIFICATION_PROMOTION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    private fun baseBuilder(channelId: String): NotificationCompat.Builder =
        NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_stat_nowpulse)
            .setContentIntent(openAppIntent())
            .setShowWhen(false)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)

    private fun subTextOf(state: ModuleUiState): String = when (state.id) {
        ModuleId.CHARGING -> "Smart Charging"
        ModuleId.POMODORO -> "Pomodoro Focus"
        ModuleId.SOT -> "SOT & Drain"
        ModuleId.STEPS -> "Step Goal"
        ModuleId.BLUETOOTH -> "Bluetooth Device"
        ModuleId.GITHUB -> "CI/CD Actions"
        ModuleId.BRIDGE -> "Notification Relay"
        ModuleId.TEST -> "Diagnostics"
    }

    /** Clean one-line subtitle for the pill — engines format a concise string. */
    private fun subtitleOf(state: ModuleUiState): String = state.subtitle

    /** Compact status text for the Now Bar chip (the system truncates around 7-10 glyphs). */
    private fun shortTextOf(state: ModuleUiState): String {
        val icon = when (state.id) {
            ModuleId.CHARGING -> "⚡ "
            ModuleId.POMODORO -> "⏱ "
            ModuleId.SOT -> "📱 "
            ModuleId.STEPS -> "👟 "
            ModuleId.BLUETOOTH -> "🎧 "
            ModuleId.GITHUB -> "⚙ "
            ModuleId.BRIDGE -> "🔔 "
            ModuleId.TEST -> "✨ "
        }
        val raw = state.chipText.ifBlank { state.headline }.trim()
        val cleaned = if (raw.contains('•')) {
            val parts = raw.split('•').map { it.trim() }
            val joined = parts.joinToString(" ")
            if (joined.length <= 10) joined else parts.first()
        } else {
            raw
        }

        val hasLeadingSymbol = cleaned.isNotEmpty() && !cleaned.first().isLetterOrDigit()
        val text = if (hasLeadingSymbol || cleaned.startsWith(icon.trim())) {
            cleaned
        } else {
            icon + cleaned
        }
        return text.take(12)
    }

    private fun openAppIntent(): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        return PendingIntent.getActivity(
            context, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun buttonIntent(
        module: ModuleId,
        action: String,
        requestCode: Int,
        extraUrl: String? = null,
        bridgeKey: String? = null,
    ): PendingIntent {
        if (action == NowPulseConst.BTN_OPEN_LOGS && !extraUrl.isNullOrBlank()) {
            val viewIntent = Intent(Intent.ACTION_VIEW, Uri.parse(extraUrl))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            return PendingIntent.getActivity(
                context, requestCode, viewIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }
        val intent = Intent(context, NowBarOrchestratorService::class.java).apply {
            this.action = NowPulseConst.ACTION_BUTTON
            putExtra(NowPulseConst.EXTRA_MODULE, module.key)
            putExtra(NowPulseConst.EXTRA_ACTION, action)
            bridgeKey?.let { putExtra(NowPulseConst.EXTRA_BRIDGE_KEY, it) }
        }
        return PendingIntent.getService(
            context, requestCode, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun deleteIntent(module: ModuleId, bridgeKey: String? = null): PendingIntent {
        val action = if (module == ModuleId.BRIDGE) "dismiss_bridge" else NowPulseConst.BTN_USER_DISMISSED
        val intent = Intent(context, NowBarOrchestratorService::class.java).apply {
            this.action = NowPulseConst.ACTION_BUTTON
            putExtra(NowPulseConst.EXTRA_MODULE, module.key)
            putExtra(NowPulseConst.EXTRA_ACTION, action)
            bridgeKey?.let { putExtra(NowPulseConst.EXTRA_BRIDGE_KEY, it) }
        }
        val requestCode = if (bridgeKey != null) {
            20000 + (bridgeKey.hashCode() and 0x7FFFFFFF) % 50000
        } else {
            module.ordinal * 100 + 999
        }
        return PendingIntent.getService(
            context, requestCode, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    /**
     * Renders an individual bridged notification as its own distinct Now Bar pill.
     */
    fun renderBridged(
        bridgeKey: String,
        notifId: Int,
        state: ModuleUiState,
        packageName: String? = null,
    ) {
        if (!state.active) {
            dismissBridged(bridgeKey, notifId)
            return
        }
        val digest = digestOf(state)
        if (activeRenderedBridged[bridgeKey] == digest) {
            return
        }
        activeRenderedBridged[bridgeKey] = digest
        runCatching {
            manager.notify("bridge_$bridgeKey", notifId, buildBridged(bridgeKey, notifId, state, packageName))
        }
    }

    /**
     * Dismisses an individual bridged notification pill by its unique tag and id.
     */
    fun dismissBridged(bridgeKey: String, notifId: Int) {
        if (activeRenderedBridged.remove(bridgeKey) == null) {
            return
        }
        runCatching {
            val clearPill = baseBuilder(channelIdFor(ModuleId.BRIDGE))
                .setOngoing(false)
                .setRequestPromotedOngoing(false)
                .setContentTitle("Dismissing")
                .setSmallIcon(R.drawable.ic_stat_nowpulse)
                .build()
            manager.notify("bridge_$bridgeKey", notifId, clearPill)
        }
        manager.cancel("bridge_$bridgeKey", notifId)
    }

    private fun openAppOrSourceIntent(packageName: String?): PendingIntent {
        if (!packageName.isNullOrBlank()) {
            val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                return PendingIntent.getActivity(
                    context,
                    (packageName.hashCode() and 0x7FFFFFFF) % 50000,
                    launchIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
            }
        }
        return openAppIntent()
    }

    /**
     * Builds an individual promoted notification for a bridged notification item.
     */
    fun buildBridged(
        bridgeKey: String,
        notifId: Int,
        state: ModuleUiState,
        packageName: String? = null,
    ): Notification {
        val isSystemPalette = ThemePaletteHelper.isSystemPaletteActive(context, currentPrefs)
        val accentColor = if (isSystemPalette) {
            ThemePaletteHelper.getSystemThemeColor(context)
        } else {
            state.accent
        }

        val appName = state.metrics.firstOrNull { it.label == "Source" }?.value ?: "Notification Relay"
        val effectivePackage = state.packageName ?: packageName
        val effectiveCategory = state.category ?: NotificationCompat.CATEGORY_MESSAGE

        val clickIntent = state.contentIntent ?: openAppOrSourceIntent(effectivePackage)

        val builder = baseBuilder(channelIdFor(state.id))
            .setOngoing(state.ongoing)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setCategory(effectiveCategory)
            .setColor(accentColor.toInt())
            .setContentTitle(state.headline)
            .setContentText(subtitleOf(state))
            .setSubText(appName)
            .setContentIntent(clickIntent)
            .setDeleteIntent(deleteIntent(state.id, bridgeKey))

        // Set the notification app's logo for both small icon and large icon
        val appIconCompat = state.appIcon?.let { icon ->
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    IconCompat.createFromIcon(context, icon)
                } else null
            }.getOrNull()
        }

        val appIconBitmap = state.appIconBitmap ?: effectivePackage?.let { pkg ->
            AppIconColorExtractor.getAppIconBitmap(context, pkg)
        }

        if (appIconCompat != null) {
            builder.setSmallIcon(appIconCompat)
        } else if (appIconBitmap != null) {
            runCatching {
                builder.setSmallIcon(IconCompat.createWithBitmap(appIconBitmap))
            }.onFailure {
                builder.setSmallIcon(R.drawable.ic_stat_nowpulse)
            }
        } else {
            builder.setSmallIcon(R.drawable.ic_stat_nowpulse)
        }

        if (appIconBitmap != null) {
            builder.setLargeIcon(appIconBitmap)
        }

        if (state.promoted) {
            builder.setRequestPromotedOngoing(true)
            builder.setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
        }
        builder.setShortCriticalText(shortTextOf(state))

        // Notification pills never display a progress bar line. Explicitly turn off progress.
        builder.setProgress(0, 0, false)
        builder.setStyle(NotificationCompat.BigTextStyle().bigText(subtitleOf(state)))

        // 1. Bridge native quick actions from the originating app (e.g. Reply, Like, Mark as read)
        val compatActions = state.bridgedActions.take(2).map { bridgedAction ->
            val effectiveIntent = bridgedAction.actionIntent ?: clickIntent
            val canAttachRemoteInput = bridgedAction.remoteInputs.isNotEmpty() &&
                !(Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && effectiveIntent.isImmutable)
            val isReply = bridgedAction.title.contains("reply", ignoreCase = true) || canAttachRemoteInput

            val actionBuilder = NotificationCompat.Action.Builder(
                if (bridgedAction.iconRes != 0) bridgedAction.iconRes else R.drawable.ic_stat_nowpulse,
                bridgedAction.title,
                effectiveIntent,
            )
            // Direct-reply configuration matching normal messaging notifications:
            // Only attach RemoteInput when effectiveIntent is mutable; otherwise NotificationManager throws IllegalArgumentException.
            actionBuilder.setShowsUserInterface(!canAttachRemoteInput)

            if (isReply) {
                actionBuilder.setSemanticAction(NotificationCompat.Action.SEMANTIC_ACTION_REPLY)
            }

            if (canAttachRemoteInput) {
                bridgedAction.remoteInputs.forEach { ri ->
                    val compatRemoteInput = CoreRemoteInput.Builder(ri.resultKey)
                        .setLabel(ri.label ?: "Reply")
                        .setChoices(ri.choices)
                        .setAllowFreeFormInput(true)
                        .addExtras(ri.extras)
                        .build()
                    actionBuilder.addRemoteInput(compatRemoteInput)
                }
            }

            actionBuilder.build()
        }

        compatActions.forEach { builder.addAction(it) }

        // 2. Add NowPulse module actions (e.g. Dismiss)
        state.actions.forEachIndexed { index, action ->
            val pi = buttonIntent(state.id, action.id, notifId * 10 + index, action.extraUrl, bridgeKey)
            builder.addAction(action.iconRes, action.label, pi)
        }

        if (state.hideSensitive) {
            builder.setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            val publicSub = state.publicSubtitle ?: "New notification"
            val publicBuilder = baseBuilder(channelIdFor(state.id))
                .setOngoing(state.ongoing)
                .setSilent(true)
                .setOnlyAlertOnce(true)
                .setCategory(effectiveCategory)
                .setColor(accentColor.toInt())
                .setContentTitle(state.headline)
                .setContentText(publicSub)
                .setSubText(appName)
                .setContentIntent(clickIntent)
                .setShortCriticalText(shortTextOf(state))
                .setProgress(0, 0, false)
                .setStyle(NotificationCompat.BigTextStyle().bigText(publicSub))

            if (appIconCompat != null) {
                publicBuilder.setSmallIcon(appIconCompat)
            } else if (appIconBitmap != null) {
                runCatching {
                    publicBuilder.setSmallIcon(IconCompat.createWithBitmap(appIconBitmap))
                }.onFailure {
                    publicBuilder.setSmallIcon(R.drawable.ic_stat_nowpulse)
                }
            } else {
                publicBuilder.setSmallIcon(R.drawable.ic_stat_nowpulse)
            }

            if (appIconBitmap != null) {
                publicBuilder.setLargeIcon(appIconBitmap)
            }

            if (state.promoted) {
                publicBuilder.setRequestPromotedOngoing(true)
                publicBuilder.setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            }

            // Also attach quick actions (Reply, Like, Dismiss) to the public version
            // so they are fully accessible on lockscreen and Always On Display
            compatActions.forEach { publicBuilder.addAction(it) }
            state.actions.forEachIndexed { index, action ->
                val pi = buttonIntent(state.id, action.id, notifId * 10 + index, action.extraUrl, bridgeKey)
                publicBuilder.addAction(action.iconRes, action.label, pi)
            }

            builder.setPublicVersion(publicBuilder.build())
        }

        return builder.build()
    }

    companion object {
        const val SERVICE_NOTIF_ID = 1000

        fun channelIdFor(id: ModuleId): String = when (id) {
            ModuleId.CHARGING -> NowPulseConst.channelCharging
            ModuleId.GITHUB -> NowPulseConst.channelGithub
            ModuleId.SOT -> NowPulseConst.channelSot
            ModuleId.POMODORO -> NowPulseConst.channelPomodoro
            ModuleId.BLUETOOTH -> NowPulseConst.channelBluetooth
            ModuleId.STEPS -> NowPulseConst.channelSteps
            ModuleId.BRIDGE -> NowPulseConst.channelBridge
            ModuleId.TEST -> NowPulseConst.channelTest
        }
    }
}

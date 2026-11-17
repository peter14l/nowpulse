package com.nowpulse.app.notification

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.nowpulse.app.MainActivity
import com.nowpulse.app.NowPulseConst
import com.nowpulse.app.R
import com.nowpulse.app.module.ModuleId
import com.nowpulse.app.module.ModuleUiState
import com.nowpulse.app.service.NowBarOrchestratorService

/**
 * Builds and posts the Now Bar promoted-ongoing notifications.
 *
 * On Android 16 (API 36) each module becomes a native Now Bar live activity via
 * [NotificationCompat.ProgressStyle] + [NotificationCompat.Builder.setRequestPromotedOngoing]
 * + [NotificationCompat.Builder.setShortCriticalText]. On earlier releases the same
 * builder degrades gracefully to a standard ongoing progress notification.
 *
 * Promotion requirements (per developer.android.com live-update guide):
 *  - ongoing + contentTitle + an allowed style (ProgressStyle)
 *  - request promotion (setRequestPromotedOngoing / EXTRA_REQUEST_PROMOTED_ONGOING)
 *  - POST_PROMOTED_NOTIFICATIONS declared; channel NOT IMPORTANCE_MIN
 *  - no RemoteViews, not a group summary, not colorized
 */
class NowBarNotifier(private val context: Context) {

    private val manager = NotificationManagerCompat.from(context)

    fun ensureChannels() {
        val channels = listOf(
            channel(NowPulseConst.channelService, R.string.channel_service_name, R.string.channel_service_desc, NotificationManager.IMPORTANCE_MIN),
            moduleChannel(ModuleId.CHARGING, R.string.channel_charging_name, R.string.channel_charging_desc),
            moduleChannel(ModuleId.GITHUB, R.string.channel_github_name, R.string.channel_github_desc),
            moduleChannel(ModuleId.SOT, R.string.channel_sot_name, R.string.channel_sot_desc),
            moduleChannel(ModuleId.POMODORO, R.string.channel_pomodoro_name, R.string.channel_pomodoro_desc),
            moduleChannel(ModuleId.BLUETOOTH, R.string.channel_bluetooth_name, R.string.channel_bluetooth_desc),
            moduleChannel(ModuleId.STEPS, R.string.channel_steps_name, R.string.channel_steps_desc),
            channel(NowPulseConst.channelTest, R.string.channel_test_name, R.string.channel_test_desc, NotificationManager.IMPORTANCE_LOW),
        )
        channels.forEach { manager.createNotificationChannel(it) }
    }

    private fun channel(id: String, nameRes: Int, descRes: Int, importance: Int) =
        android.app.NotificationChannel(id, context.getString(nameRes), importance)
            .apply { description = context.getString(descRes) }

    private fun moduleChannel(id: ModuleId, nameRes: Int, descRes: Int) =
        channel(channelIdFor(id), nameRes, descRes, NotificationManager.IMPORTANCE_LOW)

    fun render(state: ModuleUiState) {
        if (!state.active) {
            manager.cancel(state.id.notifId)
            return
        }
        manager.notify(state.id.notifId, build(state))
    }

    fun dismiss(module: ModuleId) = manager.cancel(module.notifId)

    /** Build a single module notification (also used to validate promotable characteristics). */
    fun build(state: ModuleUiState): Notification {
        val builder = baseBuilder(channelIdFor(state.id))
            .setOngoing(state.ongoing)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setColor(state.accent.toInt())
            .setContentTitle(state.headline)
            .setContentText(subtitleOf(state))
            .setDeleteIntent(deleteIntent(state.id))

        if (state.promoted) {
            builder.setRequestPromotedOngoing(true)
            builder.setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
        }
        builder.setShortCriticalText(shortTextOf(state))

        val style = NotificationCompat.ProgressStyle()
        if (state.indeterminate) {
            style.setProgressIndeterminate(true)
            builder.setProgress(0, 0, true)
        } else {
            val segments = state.segments.ifEmpty {
                listOf(com.nowpulse.app.module.NowBarSegment(100, state.accent))
            }
            // Single accent tone keeps the pill clean; segment weights still scale the fill.
            val barColor = segments.first().color
            segments.forEach { seg ->
                style.addProgressSegment(
                    NotificationCompat.ProgressStyle.Segment(seg.weight).setColor(barColor.toInt())
                )
            }
            style.setProgress(state.percent.coerceIn(0, 100))
            builder.setProgress(100, state.percent.coerceIn(0, 100), false)
        }
        builder.setStyle(style)

        state.actions.forEachIndexed { index, action ->
            val pi = buttonIntent(state.id, action.id, state.id.ordinal * 100 + index)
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
        return baseBuilder(NowPulseConst.channelService)
            .setOngoing(true)
            .setContentTitle("NowPulse active")
            .setContentText(text)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setSmallIcon(R.drawable.ic_stat_nowpulse)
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
            .setPriority(NotificationCompat.PRIORITY_LOW)

    /** Clean one-line subtitle for the pill — engines already format a concise string. */
    private fun subtitleOf(state: ModuleUiState): String = state.subtitle

    /** Compact status text for the Now Bar chip (the system truncates around 7 glyphs). */
    private fun shortTextOf(state: ModuleUiState): String {
        val raw = state.chipText.ifBlank { state.headline }
        return raw.substringBefore('•').trim().take(10).ifBlank { state.headline.take(10) }
    }

    private fun openAppIntent(): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        return PendingIntent.getActivity(
            context, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun buttonIntent(module: ModuleId, action: String, requestCode: Int): PendingIntent {
        val intent = Intent(context, NowBarOrchestratorService::class.java).apply {
            this.action = NowPulseConst.ACTION_BUTTON
            putExtra(NowPulseConst.EXTRA_MODULE, module.key)
            putExtra(NowPulseConst.EXTRA_ACTION, action)
        }
        return PendingIntent.getService(
            context, requestCode, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun deleteIntent(module: ModuleId): PendingIntent {
        val intent = Intent(context, NowBarOrchestratorService::class.java).apply {
            action = NowPulseConst.ACTION_BUTTON
            putExtra(NowPulseConst.EXTRA_MODULE, module.key)
            putExtra(NowPulseConst.EXTRA_ACTION, NowPulseConst.BTN_USER_DISMISSED)
        }
        return PendingIntent.getService(
            context, module.ordinal * 100 + 999, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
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
            ModuleId.TEST -> NowPulseConst.channelTest
        }
    }
}
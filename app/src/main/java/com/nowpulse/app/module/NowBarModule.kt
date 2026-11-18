package com.nowpulse.app.module

import android.app.PendingIntent
import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.Icon
import com.nowpulse.app.data.db.NowPulseDatabase
import com.nowpulse.app.data.github.GithubClient
import com.nowpulse.app.data.prefs.ModulePreferences
import com.nowpulse.app.data.prefs.SecretsStore
import com.nowpulse.app.notification.NowBarNotifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Stable identity for each Now Bar module. */
enum class ModuleId(val key: String, val notifId: Int) {
    CHARGING("charging", 1001),
    GITHUB("github", 1002),
    SOT("sot", 1003),
    POMODORO("pomodoro", 1004),
    BLUETOOTH("bluetooth", 1005),
    STEPS("steps", 1006),
    BRIDGE("bridge", 1007),
    TEST("test", 1099);

    companion object {
        fun from(key: String?): ModuleId? = entries.firstOrNull { it.key == key }
    }
}

/** One coloured slice of the Now Bar progress track. [weight] is relative to 100. */
data class NowBarSegment(val weight: Int, val color: Long)

/** A milestone marker on the progress track. [position] is in the same 0..100 scale. */
data class NowBarPoint(val position: Int, val color: Long)

/** A lock-screen / pill action button. [iconRes] is a small white drawable. */
data class NowBarAction(
    val id: String,
    val label: String,
    val iconRes: Int,
    val primary: Boolean = false,
    val extraUrl: String? = null,
)

/** An action button extracted from an incoming bridged notification (e.g. Reply, Like, Mark as read). */
data class BridgedAction(
    val title: CharSequence,
    val actionIntent: PendingIntent?,
    val icon: android.graphics.drawable.Icon? = null,
    val iconRes: Int = 0,
    val remoteInputs: List<android.app.RemoteInput> = emptyList(),
)

/** A single key/value readout for the expanded Now Bar card. */
data class NowBarMetric(val label: String, val value: String)

/**
 * The single source of truth for a module's UI. Both the promoted notification and
 * the in-app live-preview card render directly from this immutable snapshot.
 */
data class ModuleUiState(
    val id: ModuleId,
    val active: Boolean = false,
    val headline: String = "",
    val chipText: String = "",
    val subtitle: String = "",
    val percent: Int = 0,
    val segments: List<NowBarSegment> = emptyList(),
    val points: List<NowBarPoint> = emptyList(),
    val accent: Long = 0xFF0381FE,
    val metrics: List<NowBarMetric> = emptyList(),
    val actions: List<NowBarAction> = emptyList(),
    val bridgedActions: List<BridgedAction> = emptyList(),
    val hasProgress: Boolean = (id != ModuleId.BRIDGE),
    val alert: String? = null,
    val ongoing: Boolean = true,
    val promoted: Boolean = true,
    val indeterminate: Boolean = false,
    val hideSensitive: Boolean = false,
    val publicSubtitle: String? = null,
    val appIcon: Icon? = null,
    val appIconBitmap: Bitmap? = null,
    val packageName: String? = null,
    val category: String? = null,
    val contentIntent: PendingIntent? = null,
    val updatedAt: Long = System.currentTimeMillis(),
)

/** Shared dependencies handed to every engine. */
class ModuleContext(
    val app: Context,
    val scope: CoroutineScope,
    val prefs: ModulePreferences,
    val db: NowPulseDatabase,
    val secrets: SecretsStore,
    val github: GithubClient,
    val notifier: NowBarNotifier,
)

/**
 * Contract every module implements. An engine owns a single [state] flow; it
 * updates that flow from its telemetry source. The AppContainer collects every
 * engine's state and forwards it to [NowBarNotifier] and the in-app preview, so an
 * engine never talks to the notification system directly.
 *
 * Lifecycle is managed by [com.nowpulse.app.service.NowBarOrchestratorService]:
 * start() begins telemetry work, stop() tears it down, dispatch() routes lock-screen
 * action buttons back into the engine.
 */
interface NowBarModuleEngine {
    val id: ModuleId
    val state: StateFlow<ModuleUiState>

    fun start()
    fun stop()
    fun isRunning(): Boolean
    fun dispatch(actionId: String) {}

    // Convenience for implementations that keep a private MutableStateFlow.
    fun nowPulseInitialState(id: ModuleId): MutableStateFlow<ModuleUiState> =
        MutableStateFlow(ModuleUiState(id = id))
}
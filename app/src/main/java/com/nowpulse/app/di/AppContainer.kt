package com.nowpulse.app.di

import android.content.Context
import com.nowpulse.app.NowPulseConst
import com.nowpulse.app.data.db.NowPulseDatabase
import com.nowpulse.app.data.github.GithubClient
import com.nowpulse.app.data.prefs.ModulePreferences
import com.nowpulse.app.data.prefs.Prefs
import com.nowpulse.app.data.prefs.SecretsStore
import com.nowpulse.app.module.BluetoothModuleEngine
import com.nowpulse.app.module.BridgeModuleEngine
import com.nowpulse.app.module.ChargingModuleEngine
import com.nowpulse.app.module.GithubModuleEngine
import com.nowpulse.app.module.ModuleContext
import com.nowpulse.app.module.ModuleId
import com.nowpulse.app.module.ModuleUiState
import com.nowpulse.app.module.NowBarModuleEngine
import com.nowpulse.app.module.NowBarSegment
import com.nowpulse.app.module.PomodoroModuleEngine
import com.nowpulse.app.module.SotModuleEngine
import com.nowpulse.app.module.StepsModuleEngine
import com.nowpulse.app.notification.NowBarNotifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Lightweight manual dependency-injection container. Constructed once by
 * [com.nowpulse.app.NowPulseApp] and shared by the foreground service, receivers
 * and ViewModels. Owns the application [scope], the six module [engines], and the
 * reconciliation logic that keeps engine lifecycles in sync with user settings.
 */
class AppContainer private constructor(context: Context) {

    private val appContext = context.applicationContext

    private val prefs = ModulePreferences(appContext)
    private val db = NowPulseDatabase.get(appContext)
    private val secrets = SecretsStore(appContext)
    private val github = GithubClient()
    private val notifier = NowBarNotifier(appContext)

    val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val modulePreferences: ModulePreferences get() = prefs
    val database: NowPulseDatabase get() = db
    val secretsStore: SecretsStore get() = secrets
    val nowBarNotifier: NowBarNotifier get() = notifier

    private val ctx = ModuleContext(appContext, scope, prefs, db, secrets, github, notifier)

    val engines: Map<ModuleId, NowBarModuleEngine> = linkedMapOf(
        ModuleId.CHARGING to ChargingModuleEngine(ctx),
        ModuleId.GITHUB to GithubModuleEngine(ctx),
        ModuleId.SOT to SotModuleEngine(ctx),
        ModuleId.POMODORO to PomodoroModuleEngine(ctx),
        ModuleId.BLUETOOTH to BluetoothModuleEngine(ctx),
        ModuleId.STEPS to StepsModuleEngine(ctx),
        ModuleId.BRIDGE to BridgeModuleEngine(ctx),
    )

    private val _states = MutableStateFlow<Map<ModuleId, ModuleUiState>>(emptyMap())
    val states: StateFlow<Map<ModuleId, ModuleUiState>> = _states.asStateFlow()

    // Modules the user swiped away from the Now Bar; not reposted until re-enabled.
    private val _dismissed = MutableStateFlow<Set<ModuleId>>(emptySet())
    val dismissed: StateFlow<Set<ModuleId>> = _dismissed.asStateFlow()

    @Volatile
    private var plugged: Boolean = false

    @Volatile
    private var lastPrefs: Prefs = Prefs()

    private var testJob: Job? = null

    fun initialize() {
        notifier.ensureChannels()
        engines.values.forEach { engine ->
            scope.launch {
                engine.state.collect { state ->
                    _states.update { it + (engine.id to state) }
                    if (engine.id !in _dismissed.value) {
                        if (engine.id != ModuleId.BRIDGE) {
                            notifier.render(state)
                        }
                    }
                    refreshServiceNotification()
                }
            }
        }
        scope.launch {
            prefs.data.collect { p ->
                clearDismissedOnEnable(lastPrefs, p)
                lastPrefs = p
                notifier.updatePrefs(p)
                reconcile(p)
            }
        }
    }

    private fun clearDismissedOnEnable(prev: Prefs, next: Prefs) {
        val toClear = buildList {
            if (next.chargingEnabled && !prev.chargingEnabled) add(ModuleId.CHARGING)
            if (next.githubEnabled && !prev.githubEnabled) add(ModuleId.GITHUB)
            if (next.sotEnabled && !prev.sotEnabled) add(ModuleId.SOT)
            if (next.pomodoroEnabled && !prev.pomodoroEnabled) add(ModuleId.POMODORO)
            if (next.bluetoothEnabled && !prev.bluetoothEnabled) add(ModuleId.BLUETOOTH)
            if (next.stepsEnabled && !prev.stepsEnabled) add(ModuleId.STEPS)
            if (next.bridgeEnabled && !prev.bridgeEnabled) add(ModuleId.BRIDGE)
        }
        if (toClear.isNotEmpty()) _dismissed.update { it - toClear.toSet() }
    }

    private fun reconcile(p: Prefs) {
        setRunning(ModuleId.CHARGING, p.chargingEnabled && plugged)
        setRunning(ModuleId.GITHUB, p.githubEnabled)
        setRunning(ModuleId.SOT, p.sotEnabled)
        setRunning(ModuleId.POMODORO, p.pomodoroEnabled)
        setRunning(ModuleId.BLUETOOTH, p.bluetoothEnabled)
        setRunning(ModuleId.STEPS, p.stepsEnabled)
        setRunning(ModuleId.BRIDGE, p.bridgeEnabled)
        refreshServiceNotification()
    }

    private fun setRunning(module: ModuleId, desired: Boolean) {
        val engine = engines[module] ?: return
        val allow = desired && module !in _dismissed.value
        if (allow && !engine.isRunning()) engine.start()
        else if (!allow && engine.isRunning()) engine.stop()
    }

    /** Power connection edge from [com.nowpulse.app.service.PowerConnectionReceiver]. */
    fun onPower(connected: Boolean) {
        plugged = connected
        if (connected) _dismissed.update { it - ModuleId.CHARGING }
        engines[ModuleId.CHARGING]?.let { if (!connected) it.stop() }
        reconcile(lastPrefs)
    }

    fun onScreen(on: Boolean) {
        engines[ModuleId.SOT]?.dispatch(if (on) "screen_on" else "screen_off")
    }

    fun onBluetoothChanged() {
        engines[ModuleId.BLUETOOTH]?.dispatch("refresh")
    }

    /** Route a lock-screen / pill button action to the owning engine. */
    fun dispatch(moduleKey: String?, action: String?, bridgeKey: String? = null) {
        val module = ModuleId.from(moduleKey) ?: return
        if (action == null) return
        if (action == NowPulseConst.BTN_USER_DISMISSED || action == NowPulseConst.BTN_DISMISS || action == "dismiss_bridge") {
            if (module == ModuleId.BRIDGE) {
                (engines[ModuleId.BRIDGE] as? BridgeModuleEngine)?.dismissItem(bridgeKey)
            } else {
                onUserDismissed(module)
            }
        } else {
            engines[module]?.dispatch(action)
        }
    }

    private fun onUserDismissed(module: ModuleId) {
        if (module != ModuleId.BRIDGE) {
            _dismissed.update { it + module }
        }
        engines[module]?.stop()
        notifier.dismiss(module)
        refreshServiceNotification()
    }

    fun pollGithubNow() {
        engines[ModuleId.GITHUB]?.dispatch(NowPulseConst.BTN_REFRESH)
    }

    /** Re-arm a dismissed module (e.g. when the user taps its in-app toggle on). */
    fun clearDismissed(module: ModuleId) {
        _dismissed.update { it - module }
        reconcile(lastPrefs)
    }

    fun stopAll() {
        engines.values.forEach { it.stop() }
        testJob?.cancel()
        _states.value = emptyMap()
        notifier.stopServiceNotification()
    }

    /** Fire a 15-second promoted test pill so the user can verify Now Bar rendering. */
    fun sendTestPill() {
        testJob?.cancel()
        testJob = scope.launch {
            val start = System.currentTimeMillis()
            while (true) {
                val elapsed = System.currentTimeMillis() - start
                if (elapsed >= NowPulseConst.TEST_PILL_DURATION_MS) break
                val remaining = ((NowPulseConst.TEST_PILL_DURATION_MS - elapsed) / 1000).toInt()
                val pct = ((elapsed.toFloat() / NowPulseConst.TEST_PILL_DURATION_MS) * 100f).toInt()
                val state = ModuleUiState(
                    id = ModuleId.TEST,
                    active = true,
                    headline = "Now Bar Live Demo",
                    chipText = "$remaining s",
                    subtitle = "Promoted ProgressStyle pill",
                    percent = pct,
                    accent = 0xFF0381FE,
                    segments = listOf(NowBarSegment(100, 0xFF00E5FF)),
                )
                _states.update { it + (ModuleId.TEST to state) }
                notifier.render(state)
                refreshServiceNotification()
                delay(1_000)
            }
            _states.update { it - ModuleId.TEST }
            notifier.dismiss(ModuleId.TEST)
            refreshServiceNotification()
        }
    }

    fun activeCount(): Int {
        val standardCount = _states.value.filterKeys { it != ModuleId.BRIDGE }.values.count { it.active }
        val bridgeCount = (engines[ModuleId.BRIDGE] as? BridgeModuleEngine)?.activeCount() ?: 0
        return standardCount + bridgeCount
    }

    @Volatile
    private var lastActiveCount = -1

    private fun refreshServiceNotification() {
        val count = activeCount()
        if (count != lastActiveCount) {
            lastActiveCount = count
            notifier.postServiceNotification(count)
        }
    }

    companion object {
        @Volatile
        private var INSTANCE: AppContainer? = null

        fun get(context: Context): AppContainer =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: AppContainer(context).also { it.initialize(); INSTANCE = it }
            }
    }
}
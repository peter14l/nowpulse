package com.nowpulse.app.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "nowpulse_prefs")

/** Immutable snapshot of every user-configurable setting. */
data class Prefs(
    // Charging
    val chargingEnabled: Boolean = false,
    val chargingTargetLimit: Int = 85,
    val chargingTempLimit: Int = 41,
    val chargingAlertChime: Boolean = true,
    val chargingAutoStart: Boolean = true,
    val chargingUnitAuto: Boolean = true,
    // GitHub
    val githubEnabled: Boolean = false,
    val githubPollActiveSec: Int = 15,
    val githubPollIdleSec: Int = 60,
    // SOT
    val sotEnabled: Boolean = false,
    val sotBudgetMinutes: Int = 240,
    // Pomodoro
    val pomodoroEnabled: Boolean = false,
    val pomodoroFocusMin: Int = 25,
    val pomodoroShortMin: Int = 5,
    val pomodoroLongMin: Int = 15,
    val pomodoroSessionsPerSet: Int = 4,
    val pomodoroTaskLabel: String = "Deep Work",
    // Bluetooth
    val bluetoothEnabled: Boolean = false,
    val bluetoothAlertRssi: Int = -85,
    // Steps
    val stepsEnabled: Boolean = false,
    val stepsGoal: Int = 10000,
    // Notification Bridge
    val bridgeEnabled: Boolean = false,
    val bridgeHideSensitive: Boolean = true,
    val bridgeWhitelistedPackages: String = "",
    // Misc
    val coloredThemePalette: Boolean = false,
    val forceDarkPills: Boolean = true,
    val verboseLogging: Boolean = false,
)

class ModulePreferences(private val context: Context) {

    private object K {
        val CHARGING_ENABLED = booleanPreferencesKey("charging_enabled")
        val CHARGING_TARGET = intPreferencesKey("charging_target")
        val CHARGING_TEMP = intPreferencesKey("charging_temp")
        val CHARGING_CHIME = booleanPreferencesKey("charging_chime")
        val CHARGING_AUTOSTART = booleanPreferencesKey("charging_autostart")
        val CHARGING_UNIT_AUTO = booleanPreferencesKey("charging_unit_auto")

        val GITHUB_ENABLED = booleanPreferencesKey("github_enabled")
        val GITHUB_ACTIVE = intPreferencesKey("github_poll_active")
        val GITHUB_IDLE = intPreferencesKey("github_poll_idle")

        val SOT_ENABLED = booleanPreferencesKey("sot_enabled")
        val SOT_BUDGET = intPreferencesKey("sot_budget")

        val POMODORO_ENABLED = booleanPreferencesKey("pomodoro_enabled")
        val POMO_FOCUS = intPreferencesKey("pomodoro_focus")
        val POMO_SHORT = intPreferencesKey("pomodoro_short")
        val POMO_LONG = intPreferencesKey("pomodoro_long")
        val POMO_SESSIONS = intPreferencesKey("pomodoro_sessions")
        val POMO_TASK = stringPreferencesKey("pomodoro_task")

        val BT_ENABLED = booleanPreferencesKey("bt_enabled")
        val BT_RSSI = intPreferencesKey("bt_alert_rssi")

        val STEPS_ENABLED = booleanPreferencesKey("steps_enabled")
        val STEPS_GOAL = intPreferencesKey("steps_goal")

        val BRIDGE_ENABLED = booleanPreferencesKey("bridge_enabled")
        val BRIDGE_HIDE_SENSITIVE = booleanPreferencesKey("bridge_hide_sensitive")
        val BRIDGE_PACKAGES = stringPreferencesKey("bridge_packages")

        val COLORED_THEME_PALETTE = booleanPreferencesKey("colored_theme_palette")
        val FORCE_DARK_PILLS = booleanPreferencesKey("force_dark_pills")
        val VERBOSE = booleanPreferencesKey("verbose_logging")
    }

    val data: Flow<Prefs> = context.dataStore.data.map { p ->
        val def = Prefs()
        Prefs(
            chargingEnabled = p[K.CHARGING_ENABLED] ?: def.chargingEnabled,
            chargingTargetLimit = p[K.CHARGING_TARGET] ?: def.chargingTargetLimit,
            chargingTempLimit = p[K.CHARGING_TEMP] ?: def.chargingTempLimit,
            chargingAlertChime = p[K.CHARGING_CHIME] ?: def.chargingAlertChime,
            chargingAutoStart = p[K.CHARGING_AUTOSTART] ?: def.chargingAutoStart,
            chargingUnitAuto = p[K.CHARGING_UNIT_AUTO] ?: def.chargingUnitAuto,
            githubEnabled = p[K.GITHUB_ENABLED] ?: def.githubEnabled,
            githubPollActiveSec = p[K.GITHUB_ACTIVE] ?: def.githubPollActiveSec,
            githubPollIdleSec = p[K.GITHUB_IDLE] ?: def.githubPollIdleSec,
            sotEnabled = p[K.SOT_ENABLED] ?: def.sotEnabled,
            sotBudgetMinutes = p[K.SOT_BUDGET] ?: def.sotBudgetMinutes,
            pomodoroEnabled = p[K.POMODORO_ENABLED] ?: def.pomodoroEnabled,
            pomodoroFocusMin = p[K.POMO_FOCUS] ?: def.pomodoroFocusMin,
            pomodoroShortMin = p[K.POMO_SHORT] ?: def.pomodoroShortMin,
            pomodoroLongMin = p[K.POMO_LONG] ?: def.pomodoroLongMin,
            pomodoroSessionsPerSet = p[K.POMO_SESSIONS] ?: def.pomodoroSessionsPerSet,
            pomodoroTaskLabel = p[K.POMO_TASK] ?: def.pomodoroTaskLabel,
            bluetoothEnabled = p[K.BT_ENABLED] ?: def.bluetoothEnabled,
            bluetoothAlertRssi = p[K.BT_RSSI] ?: def.bluetoothAlertRssi,
            stepsEnabled = p[K.STEPS_ENABLED] ?: def.stepsEnabled,
            stepsGoal = p[K.STEPS_GOAL] ?: def.stepsGoal,
            bridgeEnabled = p[K.BRIDGE_ENABLED] ?: def.bridgeEnabled,
            bridgeHideSensitive = p[K.BRIDGE_HIDE_SENSITIVE] ?: def.bridgeHideSensitive,
            bridgeWhitelistedPackages = p[K.BRIDGE_PACKAGES] ?: def.bridgeWhitelistedPackages,
            coloredThemePalette = p[K.COLORED_THEME_PALETTE] ?: def.coloredThemePalette,
            forceDarkPills = p[K.FORCE_DARK_PILLS] ?: def.forceDarkPills,
            verboseLogging = p[K.VERBOSE] ?: def.verboseLogging,
        )
    }

    suspend fun setChargingEnabled(v: Boolean) = editBool(K.CHARGING_ENABLED, v)
    suspend fun setChargingTargetLimit(v: Int) = editInt(K.CHARGING_TARGET, v.coerceIn(50, 100))
    suspend fun setChargingTempLimit(v: Int) = editInt(K.CHARGING_TEMP, v.coerceIn(35, 55))
    suspend fun setChargingAlertChime(v: Boolean) = editBool(K.CHARGING_CHIME, v)
    suspend fun setChargingAutoStart(v: Boolean) = editBool(K.CHARGING_AUTOSTART, v)
    suspend fun setChargingUnitAuto(v: Boolean) = editBool(K.CHARGING_UNIT_AUTO, v)

    suspend fun setGithubEnabled(v: Boolean) = editBool(K.GITHUB_ENABLED, v)
    suspend fun setGithubPollActive(v: Int) = editInt(K.GITHUB_ACTIVE, v.coerceIn(10, 120))
    suspend fun setGithubPollIdle(v: Int) = editInt(K.GITHUB_IDLE, v.coerceIn(30, 600))

    suspend fun setSotEnabled(v: Boolean) = editBool(K.SOT_ENABLED, v)
    suspend fun setSotBudget(v: Int) = editInt(K.SOT_BUDGET, v.coerceIn(30, 960))

    suspend fun setPomodoroEnabled(v: Boolean) = editBool(K.POMODORO_ENABLED, v)
    suspend fun setPomodoroFocus(v: Int) = editInt(K.POMO_FOCUS, v.coerceIn(1, 120))
    suspend fun setPomodoroShort(v: Int) = editInt(K.POMO_SHORT, v.coerceIn(1, 30))
    suspend fun setPomodoroLong(v: Int) = editInt(K.POMO_LONG, v.coerceIn(1, 60))
    suspend fun setPomodoroSessions(v: Int) = editInt(K.POMO_SESSIONS, v.coerceIn(1, 12))
    suspend fun setPomodoroTask(v: String) {
        context.dataStore.edit { it[K.POMO_TASK] = v.take(80) }
    }

    suspend fun setBluetoothEnabled(v: Boolean) = editBool(K.BT_ENABLED, v)
    suspend fun setBluetoothAlertRssi(v: Int) = editInt(K.BT_RSSI, v.coerceIn(-100, -40))

    suspend fun setStepsEnabled(v: Boolean) = editBool(K.STEPS_ENABLED, v)
    suspend fun setStepsGoal(v: Int) = editInt(K.STEPS_GOAL, v.coerceIn(1000, 100000))

    suspend fun setBridgeEnabled(v: Boolean) = editBool(K.BRIDGE_ENABLED, v)
    suspend fun setBridgeHideSensitive(v: Boolean) = editBool(K.BRIDGE_HIDE_SENSITIVE, v)
    suspend fun setBridgeWhitelistedPackages(v: String) {
        context.dataStore.edit { it[K.BRIDGE_PACKAGES] = v.take(500) }
    }

    suspend fun setColoredThemePalette(v: Boolean) = editBool(K.COLORED_THEME_PALETTE, v)
    suspend fun setForceDarkPills(v: Boolean) = editBool(K.FORCE_DARK_PILLS, v)
    suspend fun setVerboseLogging(v: Boolean) = editBool(K.VERBOSE, v)

    private suspend fun editBool(key: Preferences.Key<Boolean>, v: Boolean) {
        context.dataStore.edit { it[key] = v }
    }

    private suspend fun editInt(key: Preferences.Key<Int>, v: Int) {
        context.dataStore.edit { it[key] = v }
    }
}
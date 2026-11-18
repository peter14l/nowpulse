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
    val sotContinuousAlertMinutes: Int = 0, // 0 = disabled, 45 = 45m, 60 = 60m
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
    val bridgeDebounceEnabled: Boolean = true,
    // Misc
    val coloredThemePalette: Boolean = false,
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
        val SOT_CONTINUOUS_ALERT = intPreferencesKey("sot_continuous_alert")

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
        val BRIDGE_DEBOUNCE = booleanPreferencesKey("bridge_debounce")

        val COLORED_THEME_PALETTE = booleanPreferencesKey("colored_theme_palette")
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
            sotContinuousAlertMinutes = p[K.SOT_CONTINUOUS_ALERT] ?: def.sotContinuousAlertMinutes,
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
            bridgeDebounceEnabled = p[K.BRIDGE_DEBOUNCE] ?: def.bridgeDebounceEnabled,
            coloredThemePalette = p[K.COLORED_THEME_PALETTE] ?: def.coloredThemePalette,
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
    suspend fun setSotContinuousAlert(v: Int) = editInt(K.SOT_CONTINUOUS_ALERT, v.coerceIn(0, 180))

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
    suspend fun setBridgeDebounceEnabled(v: Boolean) = editBool(K.BRIDGE_DEBOUNCE, v)
    suspend fun setBridgeWhitelistedPackages(v: String) {
        context.dataStore.edit { it[K.BRIDGE_PACKAGES] = v.take(500) }
    }

    suspend fun setColoredThemePalette(v: Boolean) = editBool(K.COLORED_THEME_PALETTE, v)
    suspend fun setVerboseLogging(v: Boolean) = editBool(K.VERBOSE, v)

    suspend fun importJson(jsonStr: String): Boolean = runCatching {
        val imported = prefsFromJson(jsonStr)
        context.dataStore.edit { p ->
            p[K.CHARGING_ENABLED] = imported.chargingEnabled
            p[K.CHARGING_TARGET] = imported.chargingTargetLimit
            p[K.CHARGING_TEMP] = imported.chargingTempLimit
            p[K.CHARGING_CHIME] = imported.chargingAlertChime
            p[K.CHARGING_AUTOSTART] = imported.chargingAutoStart
            p[K.CHARGING_UNIT_AUTO] = imported.chargingUnitAuto
            p[K.GITHUB_ENABLED] = imported.githubEnabled
            p[K.GITHUB_ACTIVE] = imported.githubPollActiveSec
            p[K.GITHUB_IDLE] = imported.githubPollIdleSec
            p[K.SOT_ENABLED] = imported.sotEnabled
            p[K.SOT_BUDGET] = imported.sotBudgetMinutes
            p[K.SOT_CONTINUOUS_ALERT] = imported.sotContinuousAlertMinutes
            p[K.POMODORO_ENABLED] = imported.pomodoroEnabled
            p[K.POMO_FOCUS] = imported.pomodoroFocusMin
            p[K.POMO_SHORT] = imported.pomodoroShortMin
            p[K.POMO_LONG] = imported.pomodoroLongMin
            p[K.POMO_SESSIONS] = imported.pomodoroSessionsPerSet
            p[K.POMO_TASK] = imported.pomodoroTaskLabel
            p[K.BT_ENABLED] = imported.bluetoothEnabled
            p[K.BT_RSSI] = imported.bluetoothAlertRssi
            p[K.STEPS_ENABLED] = imported.stepsEnabled
            p[K.STEPS_GOAL] = imported.stepsGoal
            p[K.BRIDGE_ENABLED] = imported.bridgeEnabled
            p[K.BRIDGE_HIDE_SENSITIVE] = imported.bridgeHideSensitive
            p[K.BRIDGE_PACKAGES] = imported.bridgeWhitelistedPackages
            p[K.BRIDGE_DEBOUNCE] = imported.bridgeDebounceEnabled
            p[K.COLORED_THEME_PALETTE] = imported.coloredThemePalette
            p[K.VERBOSE] = imported.verboseLogging
        }
        true
    }.getOrDefault(false)

    private suspend fun editBool(key: Preferences.Key<Boolean>, v: Boolean) {
        context.dataStore.edit { it[key] = v }
    }

    private suspend fun editInt(key: Preferences.Key<Int>, v: Int) {
        context.dataStore.edit { it[key] = v }
    }
}

fun Prefs.toJson(): String {
    val obj = org.json.JSONObject()
    obj.put("chargingEnabled", chargingEnabled)
    obj.put("chargingTargetLimit", chargingTargetLimit)
    obj.put("chargingTempLimit", chargingTempLimit)
    obj.put("chargingAlertChime", chargingAlertChime)
    obj.put("chargingAutoStart", chargingAutoStart)
    obj.put("chargingUnitAuto", chargingUnitAuto)
    obj.put("githubEnabled", githubEnabled)
    obj.put("githubPollActiveSec", githubPollActiveSec)
    obj.put("githubPollIdleSec", githubPollIdleSec)
    obj.put("sotEnabled", sotEnabled)
    obj.put("sotBudgetMinutes", sotBudgetMinutes)
    obj.put("sotContinuousAlertMinutes", sotContinuousAlertMinutes)
    obj.put("pomodoroEnabled", pomodoroEnabled)
    obj.put("pomodoroFocusMin", pomodoroFocusMin)
    obj.put("pomodoroShortMin", pomodoroShortMin)
    obj.put("pomodoroLongMin", pomodoroLongMin)
    obj.put("pomodoroSessionsPerSet", pomodoroSessionsPerSet)
    obj.put("pomodoroTaskLabel", pomodoroTaskLabel)
    obj.put("bluetoothEnabled", bluetoothEnabled)
    obj.put("bluetoothAlertRssi", bluetoothAlertRssi)
    obj.put("stepsEnabled", stepsEnabled)
    obj.put("stepsGoal", stepsGoal)
    obj.put("bridgeEnabled", bridgeEnabled)
    obj.put("bridgeHideSensitive", bridgeHideSensitive)
    obj.put("bridgeWhitelistedPackages", bridgeWhitelistedPackages)
    obj.put("bridgeDebounceEnabled", bridgeDebounceEnabled)
    obj.put("coloredThemePalette", coloredThemePalette)
    obj.put("verboseLogging", verboseLogging)
    return obj.toString(2)
}

fun prefsFromJson(jsonStr: String): Prefs {
    val obj = org.json.JSONObject(jsonStr)
    val def = Prefs()
    return Prefs(
        chargingEnabled = obj.optBoolean("chargingEnabled", def.chargingEnabled),
        chargingTargetLimit = obj.optInt("chargingTargetLimit", def.chargingTargetLimit),
        chargingTempLimit = obj.optInt("chargingTempLimit", def.chargingTempLimit),
        chargingAlertChime = obj.optBoolean("chargingAlertChime", def.chargingAlertChime),
        chargingAutoStart = obj.optBoolean("chargingAutoStart", def.chargingAutoStart),
        chargingUnitAuto = obj.optBoolean("chargingUnitAuto", def.chargingUnitAuto),
        githubEnabled = obj.optBoolean("githubEnabled", def.githubEnabled),
        githubPollActiveSec = obj.optInt("githubPollActiveSec", def.githubPollActiveSec),
        githubPollIdleSec = obj.optInt("githubPollIdleSec", def.githubPollIdleSec),
        sotEnabled = obj.optBoolean("sotEnabled", def.sotEnabled),
        sotBudgetMinutes = obj.optInt("sotBudgetMinutes", def.sotBudgetMinutes),
        sotContinuousAlertMinutes = obj.optInt("sotContinuousAlertMinutes", def.sotContinuousAlertMinutes),
        pomodoroEnabled = obj.optBoolean("pomodoroEnabled", def.pomodoroEnabled),
        pomodoroFocusMin = obj.optInt("pomodoroFocusMin", def.pomodoroFocusMin),
        pomodoroShortMin = obj.optInt("pomodoroShortMin", def.pomodoroShortMin),
        pomodoroLongMin = obj.optInt("pomodoroLongMin", def.pomodoroLongMin),
        pomodoroSessionsPerSet = obj.optInt("pomodoroSessionsPerSet", def.pomodoroSessionsPerSet),
        pomodoroTaskLabel = obj.optString("pomodoroTaskLabel", def.pomodoroTaskLabel),
        bluetoothEnabled = obj.optBoolean("bluetoothEnabled", def.bluetoothEnabled),
        bluetoothAlertRssi = obj.optInt("bluetoothAlertRssi", def.bluetoothAlertRssi),
        stepsEnabled = obj.optBoolean("stepsEnabled", def.stepsEnabled),
        stepsGoal = obj.optInt("stepsGoal", def.stepsGoal),
        bridgeEnabled = obj.optBoolean("bridgeEnabled", def.bridgeEnabled),
        bridgeHideSensitive = obj.optBoolean("bridgeHideSensitive", def.bridgeHideSensitive),
        bridgeWhitelistedPackages = obj.optString("bridgeWhitelistedPackages", def.bridgeWhitelistedPackages),
        bridgeDebounceEnabled = obj.optBoolean("bridgeDebounceEnabled", def.bridgeDebounceEnabled),
        coloredThemePalette = obj.optBoolean("coloredThemePalette", def.coloredThemePalette),
        verboseLogging = obj.optBoolean("verboseLogging", def.verboseLogging),
    )
}
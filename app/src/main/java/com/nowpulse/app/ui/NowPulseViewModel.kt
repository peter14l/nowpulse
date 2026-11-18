package com.nowpulse.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nowpulse.app.NowPulseApp
import com.nowpulse.app.di.AppContainer
import com.nowpulse.app.module.ModuleId
import com.nowpulse.app.service.NowBarController
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Single app-wide ViewModel. Thin wrapper over [AppContainer] that exposes the
 * reactive module states, persisted prefs and history flows, and routes UI actions
 * into the orchestrator.
 */
class NowPulseViewModel(app: Application) : AndroidViewModel(app) {

    val container: AppContainer = (app as NowPulseApp).container

    val states = container.states
    val dismissed = container.dismissed

    val prefs = container.modulePreferences.data.stateIn(
        viewModelScope, SharingStarted.Eagerly, com.nowpulse.app.data.prefs.Prefs()
    )

    val chargeHistory = container.database.chargeDao().observeRecent()
    val chargeCount = container.database.chargeDao().observeCount()
    val sotHistory = container.database.sotDao().observeHistory()
    val pomodoroHistory = container.database.pomodoroDao().observeRecent()
    val completedFocus = container.database.pomodoroDao().observeCompletedFocus()
    val stepHistory = container.database.stepDao().observeHistory()
    val repos = container.database.githubDao().observeAll()

    fun saveGithubToken(token: String) = run { container.secretsStore.githubToken = token }

    fun addRepo(fullName: String, label: String) = run {
        val parts = fullName.trim().split("/")
        if (parts.size == 2 && parts[0].isNotBlank() && parts[1].isNotBlank()) {
            container.database.githubDao().upsert(
                com.nowpulse.app.data.db.GithubRepoEntity(
                    fullName = "${parts[0]}/${parts[1]}",
                    owner = parts[0],
                    repo = parts[1],
                    label = label.ifBlank { parts[1] },
                    position = 0,
                )
            )
        }
    }

    fun removeRepo(fullName: String) = run { container.database.githubDao().delete(fullName) }

    /** Run a suspend config write on the container. */
    fun run(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }

    fun startService() = NowBarController.start(getApplication())

    fun setModuleEnabled(module: ModuleId, enabled: Boolean) {
        viewModelScope.launch {
            val p = container.modulePreferences
            when (module) {
                ModuleId.CHARGING -> p.setChargingEnabled(enabled)
                ModuleId.GITHUB -> p.setGithubEnabled(enabled)
                ModuleId.SOT -> p.setSotEnabled(enabled)
                ModuleId.POMODORO -> p.setPomodoroEnabled(enabled)
                ModuleId.BLUETOOTH -> p.setBluetoothEnabled(enabled)
                ModuleId.STEPS -> p.setStepsEnabled(enabled)
                ModuleId.BRIDGE -> p.setBridgeEnabled(enabled)
                ModuleId.TEST -> Unit
            }
            if (enabled) container.clearDismissed(module)
            NowBarController.start(getApplication())
        }
    }

    fun isEnabled(prefs: com.nowpulse.app.data.prefs.Prefs, module: ModuleId): Boolean = when (module) {
        ModuleId.CHARGING -> prefs.chargingEnabled
        ModuleId.GITHUB -> prefs.githubEnabled
        ModuleId.SOT -> prefs.sotEnabled
        ModuleId.POMODORO -> prefs.pomodoroEnabled
        ModuleId.BLUETOOTH -> prefs.bluetoothEnabled
        ModuleId.STEPS -> prefs.stepsEnabled
        ModuleId.BRIDGE -> prefs.bridgeEnabled
        ModuleId.TEST -> false
    }

    fun sendTestPill() = container.sendTestPill()

    fun pomodoro(action: String) {
        viewModelScope.launch { container.engines[ModuleId.POMODORO]?.dispatch(action) }
    }

    fun refreshGithub() = container.pollGithubNow()

    fun simulateBridgePill(
        appName: String = "WhatsApp",
        title: String = "Alice",
        text: String = "Hey, are you free tonight?",
        packageName: String = "com.whatsapp",
    ) {
        (container.engines[ModuleId.BRIDGE] as? com.nowpulse.app.module.BridgeModuleEngine)?.simulateTestNotification(
            appName = appName,
            title = title,
            text = text,
            packageName = packageName,
        )
    }

    fun setForceDarkPills(enabled: Boolean) {
        viewModelScope.launch {
            container.modulePreferences.setForceDarkPills(enabled)
        }
    }

    fun simulateInstagramPill() {
        (container.engines[ModuleId.BRIDGE] as? com.nowpulse.app.module.BridgeModuleEngine)?.simulateTestNotification(
            appName = "Instagram",
            title = "alice",
            text = "Sent a reel",
            packageName = "com.instagram.android",
        )
    }

    fun simulateSpotifyPill() {
        (container.engines[ModuleId.BRIDGE] as? com.nowpulse.app.module.BridgeModuleEngine)?.simulateTestNotification(
            appName = "Spotify",
            title = "Starboy • The Weeknd",
            text = "Playing on Living Room Speaker",
            packageName = "com.spotify.music",
        )
    }
}
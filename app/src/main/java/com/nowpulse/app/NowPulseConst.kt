package com.nowpulse.app

/** Central action / extra identifiers shared by the service, receivers, notifier and UI. */
object NowPulseConst {
    const val ACTION_START = "com.nowpulse.app.action.START"
    const val ACTION_STOP = "com.nowpulse.app.action.STOP"
    const val ACTION_STOP_ALL = "com.nowpulse.app.action.STOP_ALL"
    const val ACTION_TOGGLE_MODULE = "com.nowpulse.app.action.TOGGLE_MODULE"
    const val ACTION_BUTTON = "com.nowpulse.app.action.BUTTON"
    const val ACTION_POWER_CONNECTED = "com.nowpulse.app.action.POWER_CONNECTED"
    const val ACTION_POWER_DISCONNECTED = "com.nowpulse.app.action.POWER_DISCONNECTED"
    const val ACTION_SCREEN_ON = "com.nowpulse.app.action.SCREEN_ON"
    const val ACTION_SCREEN_OFF = "com.nowpulse.app.action.SCREEN_OFF"
    const val ACTION_BT_STATE = "com.nowpulse.app.action.BT_STATE"
    const val ACTION_SYNC = "com.nowpulse.app.action.SYNC"
    const val ACTION_TEST_PILL = "com.nowpulse.app.action.TEST_PILL"
    const val ACTION_POLL_GITHUB = "com.nowpulse.app.action.POLL_GITHUB"

    const val EXTRA_MODULE = "nowpulse.extra.MODULE"
    const val EXTRA_ACTION = "nowpulse.extra.BUTTON"
    const val EXTRA_ENABLED = "nowpulse.extra.ENABLED"
    const val EXTRA_BRIDGE_KEY = "nowpulse.extra.BRIDGE_KEY"

    // Engine button ids
    const val BTN_PAUSE = "pause"
    const val BTN_RESUME = "resume"
    const val BTN_SKIP = "skip"
    const val BTN_RESET = "reset"
    const val BTN_DISMISS = "dismiss"
    const val BTN_MUTE = "mute"
    const val BTN_OPEN_LOGS = "open_logs"
    const val BTN_REFRESH = "refresh"
    const val BTN_USER_DISMISSED = "user_dismissed"

    const val TEST_PILL_DURATION_MS = 15_000L

    // Notification channel ids
    const val channelService = "nowpulse_service"
    const val channelCharging = "nowpulse_charging"
    const val channelGithub = "nowpulse_github"
    const val channelSot = "nowpulse_sot"
    const val channelPomodoro = "nowpulse_pomodoro"
    const val channelBluetooth = "nowpulse_bluetooth"
    const val channelSteps = "nowpulse_steps"
    const val channelBridge = "nowpulse_bridge"
    const val channelTest = "nowpulse_test"
}
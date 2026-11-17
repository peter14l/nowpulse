# One UI 8 / Android 16 Setup Guide

This guide explains how to enable NowPulse live notifications so modules can appear in the Samsung Now Bar, lock screen pill, and status bar chip on supported devices.

## Requirements

- Android 16 (API 36) device for promoted Now Bar presentation
- One UI 8 with live notifications support (where available)
- NowPulse installed (debug or release build)

On devices below API 36, NowPulse falls back to regular ongoing progress notifications; Now Bar promotion is not available.

## Step-by-Step Setup

### 1. Enable Developer Options

1. Open **Settings**.
2. Go to **About phone** (or **About phone > Software information**, depending on device layout).
3. Tap **Build number** 7 times.
4. Enter your device PIN/password if prompted.
5. Confirm Developer Options are enabled.

### 2. Enable Live Notifications for All Apps

1. Open **Settings > Developer options**.
2. Locate **Live notifications for all apps** (label may vary slightly, e.g. third-party live notifications toggle on One UI 8).
3. Turn the toggle **ON**.

This allows sideloaded builds to participate in the Now Bar/live notification experience.

### 3. Grant App Permissions

Launch NowPulse and grant permissions when prompted, based on modules you use:

| Permission | Used by | Notes |
| --- | --- | --- |
| Notifications / Promoted notifications (`POST_PROMOTED_NOTIFICATIONS` on API 36) | All modules | Required for notification delivery and promotion on Android 16 |
| Activity recognition | Step Goal & Walking Pace Pacer | Needed for `TYPE_STEP_COUNTER`-based tracking |
| Nearby devices / Bluetooth | Bluetooth Device Battery & Range Tracker | Needed to read connected device state/metadata |

You can review permissions later in **Settings > Apps > NowPulse > Permissions**.

### 4. Disable Battery Optimization (Recommended)

To keep the orchestrator foreground service responsive for telemetry, polling, and timely updates:

1. Open **Settings > Apps > NowPulse > Battery**.
2. Set battery usage to **Unrestricted** or **Not optimized** (wording varies by device).

### 5. Verify Module Configuration

Open NowPulse and configure modules in the Setup screen:

- **Charging:** target charge limit (default 85%), temperature alert threshold (default > 41°C).
- **GitHub:** add owner/repo watchlist and PAT (stored encrypted via Android Keystore / EncryptedSharedPreferences).
- **SOT/Drain:** set daily budget/thresholds.
- **Pomodoro:** confirm phase durations and QS tile availability.
- **Bluetooth/Steps:** ensure device and activity permissions are granted.

## Troubleshooting

### NowPulse Is Missing from the "Now Bar apps" List

The Now Bar apps list lives at **Settings > Lock screen and AOD > Now bar > Live notifications > See all**. A sideloaded third-party app only appears there when all of the following are true:

1. **Developer toggle is ON:** `Developer options > Live notifications for all apps` (One UI 8 beta 3+). Without this, Samsung only lists first-party/whitelisted apps and NowPulse will never appear.
2. **NowPulse has actually posted a live notification.** The list is populated from apps that are currently (or recently) presenting a promoted ongoing notification. Open NowPulse and tap **Setup > "Send 15s Test Now Bar Pill"** (or enable a module such as Charging) so the system registers the app, then re-open the list.
3. **Notifications + lock screen are allowed:** `Settings > Notifications > NowPulse` — *Allow notifications*, *Lock screen*, and *Live notifications* must all be on. Also enable *Show content when unlocked* if the pill only shows the app name.
4. **Promoted permission is granted:** on API 36 the app declares `POST_PROMOTED_NOTIFICATIONS` (normal permission, auto-granted). Verify with the **Promoted Live Notifications** row in the Setup screen — it deep-links to `Settings > Apps > NowPulse > Promoted notifications`.

If the toggle is on, a test pill has been sent, and NowPulse still is not listed, the device/One UI build likely does not expose third-party Live Updates yet.

### Pills Do Not Appear in Now Bar

Check the following:

- **Developer toggle:** `Developer options > Live notifications for all apps` is ON.
- **Live notification posted:** tap **Send 15s Test Now Bar Pill** in Setup; the list only shows apps that have presented a promoted notification.
- **Promoted notifications permission:** Notification and promoted notification permissions are granted (especially on API 36).
- **Notification channel importance:** NowPulse notification channels are enabled and not set to silent/minimized in system notification settings.
- **Battery optimization:** NowPulse is not aggressively restricted/background-limited.
- **Module enabled:** The specific module is enabled and actively producing state (e.g. charger connected, GitHub watchlist configured, timer running).
- **Device support:** Device/One UI build supports Now Bar live notifications for sideloaded apps.

### GitHub Module Not Updating

- Confirm PAT is valid and has access to the configured repositories.
- Verify owner/repo entries in the watchlist.
- Check network connectivity; polling runs every 15s (active) / 60s (idle).
- Use the open-logs action/error state in app logs to diagnose API failures.

### Step or Bluetooth Data Missing

- Re-check Activity recognition and Nearby devices/Bluetooth permissions.
- Confirm sensors/devices are available and connected.
- Ensure battery optimization is not blocking background updates.

### Pre-Android-16 Behavior

If running below API 36, promoted Now Bar presentation is unavailable by design. NowPulse should still show regular ongoing progress notifications as a fallback.

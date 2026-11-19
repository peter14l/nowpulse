# NowPulse — Modular Samsung Now Bar Utility Hub

**Live utility dashboards for Android 16 Now Bar, built with native Kotlin and Jetpack Compose.**

[![Kotlin](https://img.shields.io/badge/Kotlin-2.0.21-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org/)
[![Android API 36](https://img.shields.io/badge/Android-API%2036%20(Android%2016)-3DDC84?logo=android&logoColor=white)](https://developer.android.com/about/versions/16)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white)](https://developer.android.com/jetpack/compose)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)
[![Build](https://img.shields.io/badge/Build-GitHub%20Actions-2088FF?logo=githubactions&logoColor=white)](.github/workflows/build.yml)
[![Ko-Fi](https://img.shields.io/badge/Ko--Fi-Support-FF5E5B?logo=kofi&logoColor=white)](https://ko-fi.com/peter20)
[![UPI](https://img.shields.io/badge/UPI-Donate-008080?logo=googlepay&logoColor=white)](upi://pay?pa=9831060419@fam&pn=NowPulse&cu=INR)

## Overview

NowPulse is a modular utility hub that surfaces real-time information through Android 16 promoted ongoing notifications, rendered natively in the Samsung Now Bar, lock screen pill, and status bar chip. It targets the gap introduced with Android 16 / One UI 8 where sideloaded utility apps need properly configured live notifications to appear in the Now Bar experience.

The app is built with native Kotlin, Jetpack Compose (Material 3), Clean MVVM, Room, and DataStore. It runs a single battery-efficient foreground service that hosts independent module engines, each responsible for collecting telemetry and publishing `NotificationCompat.ProgressStyle` notifications configured with `setRequestPromotedOngoing(true)` and `setShortCriticalText(...)`.

Targets Android 16 (API 36), `minSdk 31`, package `com.nowpulse.app` (debug build suffix `.debug`). Release builds support ABI splits (arm64-v8a, armeabi-v7a, x86_64, universal) and environment-driven signing.

## Architecture

```mermaid
flowchart TB
    subgraph UI[Compose UI]
        Home[Home Screen]
        Setup[Setup Screen]
        Logs[Logs Screen]
    end

    subgraph VM[ViewModels]
        HomeVM[Home ViewModel]
        SetupVM[Setup ViewModel]
        LogsVM[Logs ViewModel]
    end

    subgraph DI[AppContainer - Manual DI]
        direction TB
        Room[(Room DB)]
        DS[(DataStore)]
        ESP[(EncryptedSharedPreferences)]
        GH[GitHub REST Client]
    end

    subgraph Service[NowBarOrchestratorService - Foreground]
        direction TB
        E1[Charging Module Engine]
        E2[GitHub Actions Module Engine]
        E3[SOT/Drain Module Engine]
        E4[Pomodoro Module Engine]
        E5[Bluetooth Module Engine]
        E6[Steps Module Engine]
    end

    subgraph Inputs[Inputs]
        BR[Broadcast Receivers\nPower / Screen / Bluetooth]
        QS[Pomodoro QS Tile]
    end

    Notifier[NowBarNotifier\nNotificationCompat.ProgressStyle\nsetRequestPromotedOngoing\nsetShortCriticalText]
    Android[Android 16 Now Bar\nLock Screen Pill\nStatus Bar Chip]

    Home --> HomeVM
    Setup --> SetupVM
    Logs --> LogsVM
    VM --> DI
    VM --> Service
    DI --> Service
    BR --> Service
    QS --> Service
    E1 --> Notifier
    E2 --> Notifier
    E3 --> Notifier
    E4 --> Notifier
    E5 --> Notifier
    E6 --> Notifier
    Notifier --> Android
```

## The 7 Now Bar Modules

### 1. Smart Charging & Thermal Dashboard

Monitors charging and thermal state using `BatteryManager` telemetry to provide live power and safety context on the Now Bar.

- **On Now Bar:** segmented progress for fast charge (0-80%, blue) and trickle charge (80-100%, amber), target charge limit milestone (default 85%), temperature alert when above 41°C.
- **Status chip:** `25W • 74%` (power and level).
- **Configuration:** target charge limit, temperature alert threshold.
- **Behavior:** auto-starts when power is connected; computes power as `W = V * A` with µA/mA auto-detection.

### 2. GitHub Actions CI/CD Build Watcher

Tracks the latest workflow run for configured repositories and surfaces CI progress without opening GitHub.

- **On Now Bar:** segmented job-step progress for the latest run, with clear success/failure state.
- **Status chip:** `CI: 3/5`, `Build ✓`, or `Build ✗`.
- **Configuration:** encrypted PAT stored via Android Keystore / EncryptedSharedPreferences, owner/repo watchlist.
- **Behavior:** polls `GET /repos/{owner}/{repo}/actions/runs?per_page=1` every 15s (active) / 60s (idle), includes open-logs action.

### 3. Screen-On Time & Battery Drain Pacer

Correlates screen-on sessions with battery drain to pace daily device usage.

- **On Now Bar:** screen-on time versus daily budget with drain rate context; progress transitions green -> amber -> red.
- **Status chip:** `SOT 2h15m` or `-11%/h`.
- **Configuration:** daily SOT/drain budget and thresholds.
- **Behavior:** driven by `ACTION_SCREEN_ON` / `ACTION_SCREEN_OFF` broadcasts, computes drain %/hr and pacing.

### 4. Custom Pomodoro & Deep Work Timer

Provides focus sessions with phase-aware progress and lock-screen controls.

- **On Now Bar:** multi-segment timeline across 25/5/15 phases (focus/short break/long break).
- **Status chip:** live countdown (e.g. `24:18`).
- **Configuration:** phase durations and cycle behavior.
- **Behavior:** pause/skip actions available from the lock screen and a Quick Settings tile.

### 5. Bluetooth Device Battery & Range Tracker

Tracks connected Bluetooth devices for battery level and proximity hints.

- **On Now Bar:** device connection state, battery metadata, and RSSI-based proximity indication.
- **Status chip:** `Buds 82%` (device and battery).
- **Configuration:** tracked devices and display preferences.
- **Behavior:** listens to ACL connected/disconnected broadcasts and reads device battery/RSSI metadata.

### 6. Step Goal & Walking Pace Pacer

Monitors daily activity progress and walking cadence.

- **On Now Bar:** daily step progress toward target with milestones every 2,500 steps.
- **Status chip:** `6.4k steps`.
- **Configuration:** daily target (default 10,000).
- **Behavior:** uses `TYPE_STEP_COUNTER`, reports cadence (steps/min) and distance (km).

### 7. Notification Relay & Multi-Pill Bridge

Mirrors incoming notifications and ongoing activities (e.g., messaging, media, navigation, delivery updates) directly into the Samsung Now Bar and lock screen.

- **Per-Notification Multi-Pill Rendering:** Every incoming notification from any application is presented as its own distinct Now Bar pill with its own lifecycle, rather than collapsing multiple notifications under a single pill.
- **Dynamic App Icon Color Extraction:** The pill accent and progress tracks automatically extract the brand color from the originating application's icon (e.g. WhatsApp green, Spotify green, Telegram blue) using HSV quantization.
- **System Theme Palette Synchronization:** When Samsung One UI Wallpaper Color Palette or Android dynamic theming is active (or forced via in-app settings), all pills seamlessly adopt the system's dynamic accent color.
- **Lock Screen Content Privacy:** Mask sensitive message bodies and chat texts on lock screen pills when privacy protection is enabled.
- **Status chip:** App-specific icon + headline (e.g. `💬 Alice`, `▶ Starboy`, `🧭 Turn Right`).
- **Configuration:** whitelist filtering, sensitive body masking, system color palette synchronization.

## One UI 8 Setup Guide

1. **Enable Developer Options:** Open `Settings > About phone`, tap `Build number` 7 times until Developer Options are enabled.
2. **Enable live notifications for sideloaded apps:** Go to `Settings > Developer options`, find **"Live notifications for all apps"** (or the third-party live notifications toggle on One UI 8), and turn it ON so sideloaded builds can render in the Now Bar.
3. **Grant runtime permissions:** When prompted, allow Notification / Promoted notifications, Activity recognition (steps), and Nearby devices / Bluetooth permissions as needed by the modules you enable.
4. **Disable battery optimization (recommended):** Set NowPulse to unrestricted/not optimized in battery settings to keep the orchestrator foreground service responsive for telemetry and polling.
5. **Android 16 behavior note:** The app requests and uses `POST_PROMOTED_NOTIFICATIONS` on API 36+. On pre-Android-16 devices, it degrades gracefully to a regular ongoing progress notification (no Now Bar promotion).

For detailed troubleshooting, see [docs/SETUP_ONEUI8.md](docs/SETUP_ONEUI8.md).

## Build Instructions

### Prerequisites

- JDK 17
- Android SDK with **platform 36** and **build-tools 36.0.0**
- `local.properties` with `sdk.dir` pointing to your Android SDK

### Build

```bash
# Debug APKs (all ABI splits)
./gradlew assembleDebug

# On Windows
gradlew.bat assembleDebug
```

Debug APKs are written to `app/build/outputs/apk/debug/`.

### Test

```bash
./gradlew testDebugUnitTest
```

### Release

```bash
./gradlew assembleRelease
```

Release APKs are written to `app/build/outputs/apk/release/` with ABI split outputs:
- `app-arm64-v8a-release.apk`
- `app-armeabi-v7a-release.apk`
- `app-x86_64-release.apk`
- `app-universal-release.apk`

Release signing reads environment variables: `KEYSTORE_BASE64` (base64 of a `.jks`, decoded to a temp file), `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`. If absent, the build falls back to debug signing.

## GitHub Actions & Automated Releases

| Workflow | Trigger | Purpose |
| --- | --- | --- |
| [Build & Release](.github/workflows/build.yml) | push to `main`, pull requests to `main`, manual dispatch | Builds split-ABI release APKs, generates `SHA256SUMS.txt`, uploads build artifacts, and automatically creates/updates GitHub Releases |
| [Tests](.github/workflows/test.yml) | push to `main`, pull requests to `main`, manual dispatch | Runs `testDebugUnitTest` (JVM unit tests), uploads test reports |
| [Tagged Release](.github/workflows/release.yml) | push tags `v*`, manual dispatch | Builds signed split-ABI release APKs, generates `SHA256SUMS.txt`, publishes a dedicated GitHub Release with attached APK artifacts |

The release pipelines build release APKs, compute SHA256 checksums, and publish the four split/universal APKs plus `SHA256SUMS.txt` as GitHub Release assets via [softprops/action-gh-release@v2](https://github.com/softprops/action-gh-release).

### Required GitHub Secrets (Optional)

| Secret | Description |
| --- | --- |
| `KEYSTORE_BASE64` | Base64-encoded release keystore (`.jks`) |
| `KEYSTORE_PASSWORD` | Keystore password |
| `KEY_ALIAS` | Key alias |
| `KEY_PASSWORD` | Key password |

*Note: If signing secrets are omitted, the build gracefully falls back to debug signing so APK assets are always produced and published.*

## Project Structure

```text
app/src/main/java/com/nowpulse/app/
  data/          # Room entities/DAOs, DataStore, EncryptedSharedPreferences, GitHub REST client
  notification/  # NowBarNotifier, NotificationCompat.ProgressStyle promoted notification builders
  module/        # NowBarModuleEngine implementations (charging, github, sot, pomodoro, bluetooth, steps, bridge)
  service/       # NowBarOrchestratorService (foreground) and notification listener service
  ui/            # Jetpack Compose screens (Home/Setup/Logs), ViewModels, theme
  di/            # AppContainer manual dependency injection
  util/          # AppIconColorExtractor, ThemePaletteHelper, ChargeMath, SotMath, StepMath, PomodoroLogic, Fmt
```

Additional docs: [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md), [docs/SETUP_ONEUI8.md](docs/SETUP_ONEUI8.md).

## Support & Donations

NowPulse is 100% free, open source, and privacy-first (no trackers, no ads, local-only processing). If NowPulse improves your daily Samsung Now Bar or One UI 8/9 experience and you'd like to back its development:

- **Ko-Fi:** [https://ko-fi.com/peter20](https://ko-fi.com/peter20)
- **UPI (India):** `9831060419@fam` ([Direct Pay Link](upi://pay?pa=9831060419@fam&pn=NowPulse&cu=INR))

Every coffee and contribution helps keep maintenance and feature updates going!

## License

[MIT](LICENSE)

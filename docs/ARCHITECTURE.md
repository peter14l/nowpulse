# NowPulse Architecture

This document describes the non-code architecture contract for NowPulse. The Android/Kotlin implementation lives under `app/src/main/java/com/nowpulse/app/`.

## Goals

- Present six independent utility modules as Android 16 promoted ongoing notifications in the Samsung Now Bar, lock screen pill, and status bar chip.
- Keep runtime efficient with a single foreground orchestrator service and modular engines sharing lifecycle.
- Preserve behavior on pre-Android-16 devices via graceful degradation to regular ongoing progress notifications.

## High-Level Design

```mermaid
flowchart LR
    subgraph Presentation
        UI[Compose UI\nHome / Setup / Logs]
        VM[ViewModels]
    end

    subgraph DI[AppContainer]
        Room[(Room)]
        DS[(DataStore)]
        ESP[(EncryptedSharedPreferences)]
        Net[GitHub REST Client]
    end

    subgraph Runtime
        Orch[NowBarOrchestratorService\nForeground Service]
        Contract[NowBarModuleEngine\nstart/stop + state Flow]
        Engines[6 Module Engines]
        Notifier[NowBarNotifier]
    end

    subgraph Platform
        PN[Promoted Notification\nAPI 36+]
        ON[Ongoing Notification\nFallback]
    end

    UI --> VM --> DI
    DI --> Orch
    Orch --> Engines
    Engines -->|ModuleUiState| Notifier
    Notifier --> PN
    Notifier --> ON
```

## Module Engine Interface Contract

Each feature module implements a common engine contract (`NowBarModuleEngine`) with:

- `start()` — begin collecting inputs, schedule polling/timers as needed, and emit state updates.
- `stop()` — release listeners, cancel jobs, and stop background work for the module.
- `state: StateFlow<ModuleUiState>` — current renderable state consumed by the orchestrator/notifier.

`ModuleUiState` represents the module's notification-facing model: enabled state, title/summary, progress/segments, chip short text, actions, and any urgency/alert flags. Engines are isolated by responsibility and share service lifecycle rather than owning separate foreground services.

## Orchestrator Foreground Service

`NowBarOrchestratorService` is the single foreground service that:

1. Hosts and manages lifecycle for all six module engines.
2. Aggregates engine state and dispatches updates to `NowBarNotifier`.
3. Receives inputs from broadcast receivers (power, screen, Bluetooth) and the Pomodoro Quick Settings tile.
4. Applies battery-efficient behavior (shared scheduling, adaptive polling intervals such as GitHub 15s active / 60s idle, and stopping inactive modules).

This design avoids multiple foreground services competing for resources while keeping module logic modular and testable.

## Promoted Ongoing Notification Mapping

`NowBarNotifier` builds notifications using `NotificationCompat.ProgressStyle` and configures promotion/collapse text for Android 16 Now Bar surfaces:

- **NotificationCompat.ProgressStyle** — renders segmented or continuous progress appropriate to each module (charging segments, CI steps, SOT pacing, Pomodoro phases, milestones).
- **`setRequestPromotedOngoing(true)`** — requests promotion so the notification can appear as a live Now Bar item when eligible.
- **`setShortCriticalText(...)`** — provides compact chip text for lock screen/status bar surfaces (e.g. `25W • 74%`, `CI: 3/5`, `24:18`, `Buds 82%`, `6.4k steps`).

Channel importance, permission state, and OEM/system eligibility gates determine final visibility.

## Data Model

| Store | Purpose | Examples |
| --- | --- | --- |
| Room | Persistent domain/history data | `ChargeSession`, `SotSession`, `PomodoroLog`, `GithubRepo`, `StepDaily` |
| DataStore | User preferences and module settings | toggles, thresholds, target charge limit, daily budgets/goals, polling preferences |
| EncryptedSharedPreferences | Sensitive secrets | GitHub PAT (encrypted via Android Keystore-backed storage) |

The GitHub REST client consumes the stored PAT to query workflow runs (e.g. `GET /repos/{owner}/{repo}/actions/runs?per_page=1`) for watched repositories.

## Module Inputs

| Module | Primary Inputs |
| --- | --- |
| Smart Charging & Thermal Dashboard | `BatteryManager` telemetry, power connection broadcasts |
| GitHub Actions CI/CD Build Watcher | GitHub REST API polling, configured watchlist, encrypted PAT |
| Screen-On Time & Battery Drain Pacer | `ACTION_SCREEN_ON` / `ACTION_SCREEN_OFF`, battery stats |
| Custom Pomodoro & Deep Work Timer | Timer state machine, QS tile actions, lock-screen actions |
| Bluetooth Device Battery & Range Tracker | ACL connected/disconnected broadcasts, battery/RSSI metadata |
| Step Goal & Walking Pace Pacer | `TYPE_STEP_COUNTER`, step/distance/cadence calculations |

## Degradation Strategy (< API 36)

- Guard promoted-notification APIs and permission requests (`POST_PROMOTED_NOTIFICATIONS`) by SDK level.
- On devices below API 36, publish regular ongoing progress notifications with equivalent content/actions where supported.
- Keep module engines, data stores, and UI behavior functional independent of Now Bar promotion.
- Treat missing OEM/live-notification enablement as a presentation constraint; core telemetry and logging continue to operate.

## Testing and Build Notes

- Unit tests: `./gradlew testDebugUnitTest`
- CI build: `./gradlew assembleRelease` (`.github/workflows/build.yml`)
- CI tests: `./gradlew testDebugUnitTest` (`.github/workflows/test.yml`)
- Release build: `./gradlew assembleRelease` with ABI splits (arm64-v8a, armeabi-v7a, x86_64, universal)
- Release signing is driven by `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`; absent values fall back to debug signing (implemented in `app/build.gradle.kts`).

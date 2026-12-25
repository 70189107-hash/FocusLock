# Architecture

FocusLock is a single-module app in Kotlin with Jetpack Compose. There is no server and no database:
state lives in preferences and one JSON file.

```mermaid
flowchart LR
    UI["Screens<br>(Compose)"] -->|start, pause, resume| FMS["FocusModeService<br>the countdown"]
    FMS -->|TimerStateManager| UI
    FMS -->|focus_mode flag| P[("Preferences")]
    UI -->|limits, whitelist, websites| P
    P --> BS["BlockerService<br>accessibility"]
    BS --> UG["UninstallGuard"]
    BS -->|sends the user home| A["Android"]
    UG -->|closes settings pages| A
    R["Routine alarms"] --> RSM["RoutineSessionManager"] --> BS
```

## Where things are

Everything is under `app/src/main/java/com/ashannauman/focuslock/`.

| Package | What it does |
|---|---|
| `accessibility` | The two long-running services, and usage tracking for limits |
| `guard` | The uninstall lock and the device admin receiver |
| `timer` | Timer screen and `TimerStateManager`, the one source of truth for the countdown |
| `services/routines`, `routine` | Working out when routines run, and storing them |
| `receivers` | Boot, routine alarms and the daily summary |
| `ui/kit` | Shared building blocks: the liquid orb, slider, dial, charts and motion |
| `ui`, `screens`, `intro` | The screens themselves |
| `util`, `data` | Limits, whitelist, permissions, notifications and data classes |

## The countdown

`FocusModeService` is a foreground service. It stores the *moment the session ends* and never counts
down by itself:

- An exact alarm ends the session on time, even with the phone asleep.
- The system clock in the notification counts the seconds.
- The on-screen timer updates every second only while the app is visible, every minute when another app
  is in front, and not at all with the screen off.

`focus_mode` in the preferences is true only while a focus stretch is running, so it is false during
pauses and breaks. Everything else relies on that flag.

## Blocking

`BlockerService` is an accessibility service. For each app that comes to the front:

1. `UninstallGuard` looks first, in case it is a page that could remove FocusLock.
2. In a supported browser, the address bar is matched against the website rules by `domainOf()`.
3. In focus mode, any app that isn't on the whitelist is sent to the background.
4. Otherwise `UsageTracker` checks routine limits, then daily limits.

Reading usage from Android is slow, so `UsageTracker` works out the earliest moment a limit could be
reached and doesn't ask again before that. The service hears about changes to the contents of a screen
only while there is something to block.

## The uninstall lock

`UninstallGuard` has two layers:

- **Device admin.** Android itself refuses to uninstall an active admin app. FocusLock requests no
  admin policies.
- **Page watching.** During focus, if a settings, installer or store page mentions FocusLock by name,
  the guard goes back and then home. A light check every few seconds catches pages that were already
  open, and stops with the screen off.

It must never lock someone in. `isFocusOn()` therefore trusts the flag only together with a stored end
time that is still ahead, and no further away than the session was long. A leftover flag or a changed
clock can't keep the lock on.

## Routines

`RoutineTimeCalculator` and `RoutineEvaluator` are plain Kotlin with no Android dependencies, which is
why most unit tests are there. `RoutineAlarmScheduler` sets an alarm for each start and end. A check
every five minutes with the screen on catches anything the alarms missed.

## Stored data

| Where | What |
|---|---|
| `prefs` | Settings and the state of the current session |
| `app_limits`, `website_limits`, `website_blocklist`, `whitelist` | The rules, one entry per app or domain |
| `focus_sessions.json` | Session history |

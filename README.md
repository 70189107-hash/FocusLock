<div align="center">
  <img src="docs/images/icon.png" width="128" alt="FocusLock icon">

  <h1>FocusLock</h1>

  <p><strong>A focus timer for Android that can't be uninstalled while you're focusing.</strong></p>

  <p>
    <a href="https://github.com/70189107-hash/FocusLock/actions/workflows/android.yml"><img alt="Build" src="https://github.com/70189107-hash/FocusLock/actions/workflows/android.yml/badge.svg"></a>
    <a href="LICENSE"><img alt="License: MIT" src="https://img.shields.io/badge/license-MIT-0B4752"></a>
    <img alt="Android 16 or newer" src="https://img.shields.io/badge/Android-16%2B-0B4752">
    <img alt="Kotlin and Jetpack Compose" src="https://img.shields.io/badge/Kotlin-Jetpack%20Compose-D9702F">
  </p>

  <p>
    <a href="https://github.com/70189107-hash/FocusLock/releases/latest"><strong>Download</strong></a> ·
    <a href="docs/USER_GUIDE.md">User guide</a> ·
    <a href="PRIVACY.md">Privacy</a> ·
    <a href="CONTRIBUTING.md">Contributing</a>
  </p>
</div>

<p align="center">
  <img src="docs/images/home.png" width="24%" alt="Home screen with the slider that starts a session">
  <img src="docs/images/session.png" width="24%" alt="A focus session counting down">
  <img src="docs/images/focus.png" width="24%" alt="Choosing the length of a session">
  <img src="docs/images/dark.png" width="24%" alt="Settings in dark mode">
</p>

Slide to start, and FocusLock closes distracting apps until the time is up. Most blockers can be
beaten in five seconds by uninstalling them. FocusLock blocks that too, for as long as the session
runs.

No ads, no account, no tracking. The app doesn't even ask Android for internet access.

## Features

| | |
|---|---|
| **Focus sessions** | Pick any length up to 7 days, or slide on Home to repeat your last one. |
| **Uninstall lock** | While a focus countdown runs, FocusLock can't be uninstalled, force-stopped or switched off from the phone's settings. |
| **Pomodoro** | Rounds of focus with short and long breaks, all adjustable. |
| **Strict mode** | No pausing, no cancelling and no taking apps off your whitelist until the time is up. |
| **Daily app limits** | A warning as you get close, then the app closes for the rest of the day. |
| **Website blocking** | Block a site completely or give it a daily limit, in Chrome, Firefox, Brave and Opera. |
| **Routines** | Tighter app limits that switch on by themselves at the times and days you choose. |
| **Statistics** | Screen time per app, and a history of your sessions. |
| **Light and dark** | Follows the phone, or choose one yourself. |

FocusLock is available in English, Chinese, French, German, Portuguese, Russian and Spanish.

## Install

FocusLock needs **Android 16 or newer**.

1. On your phone, download the `.apk` file from the
   [latest release](https://github.com/70189107-hash/FocusLock/releases/latest).
2. Open it. If Android asks, allow your browser to install apps.
3. Open FocusLock and follow the setup, which explains each permission as it asks for it.

If the accessibility switch is greyed out, see
[Android says the setting is restricted](docs/USER_GUIDE.md#android-says-the-setting-is-restricted).

## Privacy

Everything stays on your phone. FocusLock needs strong permissions to do its job, so
[PRIVACY.md](PRIVACY.md) lists each one and what it is used for.

## Build it yourself

You need JDK 21 and the Android SDK.

```bash
git clone https://github.com/70189107-hash/FocusLock.git
```

```bash
cd FocusLock && ./gradlew :app:assembleDebug
```

The app appears in `app/build/outputs/apk/debug/`. [docs/BUILDING.md](docs/BUILDING.md) covers tests
and signed releases, and [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) explains how the code fits
together.

## Contributing

Bug reports, ideas, translations and code are welcome. Start with [CONTRIBUTING.md](CONTRIBUTING.md).
For security problems, please follow [SECURITY.md](SECURITY.md) instead of opening an issue.

## Developer

Made by **Ashan Ahmed Nauman** ([@70189107-hash](https://github.com/70189107-hash)).

## License

FocusLock is open source under the [MIT License](LICENSE). It contains code from
[Reef](https://github.com/PranavPurwar/Reef); see [NOTICE.md](NOTICE.md).

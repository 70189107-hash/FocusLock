# Changelog

Notable changes to FocusLock. Versions follow [Semantic Versioning](https://semver.org).

## 1.2.0 - 2026-12-27

### Changed

- The whitelist rule for strict sessions is reversed: apps can be removed after a warning, but none can
  be added, or added back, until the session ends.
- The home screen, keyboard and phone app stay on the whitelist during a strict session.

### Fixed

- Opening FocusLock during a strict session could add apps to the whitelist that offer a home screen.

## 1.1.0 - 2026-12-26

### Added

- Focus sessions can last up to 7 days. The dial can be set in minutes, hours or days.
- FocusLock asks for confirmation before a strict session of a day or longer.

### Changed

- During a strict session, apps can be added to the whitelist after a warning, but not removed.
- Countdowns show hours and days instead of only minutes.
- Focus time that runs past midnight is counted on each day it covers.

### Fixed

- Closing the app right after Android restarted it could end a running session.
- Portuguese durations were missing their units.

## 1.0.0 - 2026-12-25

First public release.

### Added

- Uninstall lock: FocusLock can't be uninstalled, force-stopped or switched off from the phone's
  settings while a focus countdown is running.
- Slide on Home to repeat your last session.
- New design with a liquid timer, animated throughout, in light and dark.
- Daily limits of any length for apps and websites.

### Changed

- Much less background work: the timer no longer wakes the phone every second, and screen contents
  are watched only while something needs blocking.

### Fixed

- The app no longer crashes when the phone restarts, before it is first unlocked.
- App usage on Home now matches Stats.
- Websites added with `www.` or as a full link are now blocked.

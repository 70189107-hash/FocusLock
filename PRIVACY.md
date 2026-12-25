# Privacy

FocusLock collects nothing and sends nothing. It has no internet permission, so Android itself stops
it from contacting any server. There are no accounts, ads or analytics.

## What is stored, and where

Your settings, limits, blocked websites, routines and session history are saved in FocusLock's
private storage on your phone. Uninstalling the app removes them, unless you choose to keep the
app's data when Android offers that.

If you use Android's own backup, it may include this data in the backup of your Google account, as
it does for other apps. You can turn that off in your phone's backup settings.

## Permissions

| Permission | Why FocusLock needs it |
|---|---|
| **Accessibility service** | To see which app is on screen and close it when it's blocked, to read the address bar of supported browsers for website rules, and to spot the settings pages that would remove FocusLock during a session. |
| **Usage access** | To measure time spent in each app, for limits and statistics. |
| **Notifications** | To show the running timer, warnings and reminders. |
| **Ignore battery optimisation** | So Android doesn't stop a session part-way through. |
| **Do Not Disturb access** (optional) | To silence the phone during focus, if you switch that on. FocusLock reminds you about it when it opens. |
| **Device admin** (optional) | Android refuses to uninstall an app that has this. FocusLock asks for no other admin powers: it can't lock, wipe or change your phone. |
| **See installed apps** | To list your apps when you pick which to limit or allow. |
| **Exact alarms, start at boot, foreground service, vibration** | To end sessions and start routines on time, pick them up after a restart, and alert you. |

An accessibility service can technically see a lot of what is on screen. FocusLock uses it only for
the purposes above and doesn't record what it reads. It listens to the contents of the screen only
while a session, limit or website rule needs it. The code is in
[`BlockerService.kt`](app/src/main/java/com/ashannauman/focuslock/accessibility/BlockerService.kt)
if you want to check.

## Changes

Any change to this page is recorded in the project's history. Questions are welcome as an
[issue](https://github.com/70189107-hash/FocusLock/issues).

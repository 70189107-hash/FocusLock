# User guide

- [Set up](#set-up)
- [Start a focus session](#start-a-focus-session)
- [The uninstall lock](#the-uninstall-lock)
- [Choose which apps stay available](#choose-which-apps-stay-available)
- [Limit apps](#limit-apps)
- [Block websites](#block-websites)
- [Routines](#routines)
- [Statistics](#statistics)
- [Settings](#settings)
- [Fix a problem](#fix-a-problem)

## Set up

The first time you open FocusLock, it walks you through the permissions it needs. The most important
is **accessibility**, a special Android permission that lets an app see what is on screen. Without it,
FocusLock can count down but can't close anything. [PRIVACY.md](../PRIVACY.md) explains every
permission.

After setup, FocusLock may also ask to become a **device admin app**. Say yes: this is what makes
Android itself refuse to uninstall it. You can turn it off again whenever no session is running.

## Start a focus session

**The quick way.** On Home, slide the padlock to the right. This starts a session as long as your last
one (30 minutes the first time).

**With options.** Open the **Focus** tab:

- **Timer** is one stretch of focus, up to **7 days**. Turn the dial or tap a preset. Switch the dial
  between **Minutes**, **Hours** and **Days** to set long times quickly.
- **Pomodoro** splits the time into rounds: focus, short break, focus, and so on, with a long break at
  the end. The usual pattern is 25 minutes of focus and 5 of rest.
- **Flexible or strict.** In flexible mode you can pause, restart or cancel. In strict mode you can't
  do any of those while a focus stretch is running. The Home slider always starts a flexible session.
  FocusLock asks once more before a strict session of a day or longer, because you can't stop it.

During focus, opening a blocked app sends you back to your home screen. When the time is up,
everything works normally again.

## The uninstall lock

While a focus countdown is running, FocusLock closes any settings, app-info or uninstall page that
could remove it or switch it off. With device admin turned on, Android refuses to uninstall it as well.

The lock is **off** when:

- no session is running, or the session has ended
- a flexible session is paused or cancelled
- a Pomodoro break is running

If you know you'll be tempted to pause, use strict mode.

The lock follows the countdown, so it can't get stuck. Even if something goes wrong, it lifts when the
time is up.

### What the lock can't stop

The lock is made to beat an impulse, not a determined expert. It can't prevent:

- removing the app from a computer with developer tools, if device admin is off
- starting the phone in safe mode, where Android switches off installed apps
- a factory reset
- settings pages on some phone brands that FocusLock doesn't recognise yet. Please
  [report](https://github.com/70189107-hash/FocusLock/issues/new/choose) any you find.

## Choose which apps stay available

Tap **Whitelist apps** on Home and switch on the apps you want during focus. Phone calls, messages,
your keyboard and the apps that came with your phone are allowed at first. You can switch those off
too, if you want them blocked.

**In strict mode** you can't add any app until the session ends. You can still remove one, but
FocusLock asks if you're sure, because you can't put it back until then. Your home screen, keyboard and
phone app can't be removed during a strict session, so choose the rest of your list before you start.

This list only affects focus sessions. Limits and routines still apply to apps on it.

## Limit apps

Open **Stats**, tap an app and set how long you want to allow each day. FocusLock warns you when 85%
of the time is used, and closes the app once it runs out. The count starts again at midnight.

Can't see an app there? Either you haven't used it today, or it's on your whitelist. Many apps that came
with your phone, sometimes YouTube or Chrome, start on the whitelist, so switch them off there first.

## Block websites

On Home, open **Website Blocklist** and add an address such as `facebook.com`. Then choose:

- **Always Block**, which works all the time, not only during focus
- **Daily Limit**, which blocks the site once its time for the day is used up

This works in Chrome, Firefox, Brave and Opera. Other browsers aren't covered, so consider blocking
them during focus.

Addresses are matched exactly. If a site opens at a different one on your phone, such as
`m.youtube.com` instead of `youtube.com`, add that one as well.

## Routines

A routine switches on stricter app limits by itself. For example: no more than 10 minutes of games on
weekdays from 09:00 to 17:00. Open **Routines** on Home, tap to create one, and choose:

- **When:** every day, on certain days, or only when you switch it on yourself. A routine can run past
  midnight.
- **What:** a limit for a single app, or a group of apps. A group can share one limit or give each app
  its own.

## Statistics

**Stats** shows your screen time by day and by app. Apps on your whitelist aren't counted, so you see
only the ones that could distract you.

Your focus sessions have their own history, with the time you focused and the apps that were blocked.
Open it with the chart button at the top of the **Focus** tab. **Focused today** on Home counts only
time spent in focus sessions.

## Settings

- **Appearance:** light, dark, or the same as your phone
- **Do Not Disturb:** silences notifications during focus
- **Pomodoro:** lengths, sounds, vibration, and whether the next part starts by itself
- **Notifications:** reminders, break alerts, limit warnings and a daily summary at 9 PM

## Fix a problem

### Android says the setting is restricted

Android protects accessibility for apps installed from outside an app store. To allow it:

1. Try to switch on FocusLock under **Settings → Accessibility** once, and close the message.
2. Open **Settings → Apps → FocusLock**.
3. Tap the three dots in the top corner and choose **Allow restricted settings**.
4. Go back to accessibility and switch it on.

The names differ a little between phones.

### Apps aren't being blocked

- Check that accessibility is on. Some phones switch it off after an update.
- Check that the app isn't on your whitelist.
- Allow FocusLock to ignore battery optimisation. Some brands also have their own setting, often
  called *auto-start* or *background activity*.

### I can't uninstall FocusLock

Wait for the session to end. Then turn off device admin first: search your phone's settings for
**device admin**, switch FocusLock off, and uninstall it as usual.

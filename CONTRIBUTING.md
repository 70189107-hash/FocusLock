# Contributing

Thank you for helping. All contributions are released under the [MIT License](LICENSE).

## Report a bug or suggest an idea

[Open an issue](https://github.com/70189107-hash/FocusLock/issues/new/choose) and pick a form. For
blocking problems, your phone's make and Android version matter most, because manufacturers change
how settings pages and background apps behave.

## Improve a translation

Texts live in `app/src/main/res/values-<language>/strings.xml`. Copy any missing line from
`app/src/main/res/values/strings.xml` and translate the text between the tags. Leave the `name` and
placeholders such as `%1$s` as they are.

## Change the code

1. For anything large, open an issue first so we can agree on the approach.
2. Fork the repository and create a branch.
3. Read [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) and set up the project with
   [docs/BUILDING.md](docs/BUILDING.md).
4. Keep the change to one topic, and add a test for logic that can run without a phone.
5. Run the checks:

   ```bash
   ./gradlew :app:testDebugUnitTest :app:assembleDebug
   ```

6. Open a pull request that says what changed and how you tested it. Include screenshots for visual
   changes, in light and dark.

### Please keep to these

- **No internet permission.** It is the promise the app is built on.
- **Go easy on the battery.** Prefer an alarm or an event to checking repeatedly, and do nothing
  while the screen is off.
- **Never trap the user.** The uninstall lock must always end when the countdown does, including
  after a crash or restart.
- Follow the [official Kotlin style](https://kotlinlang.org/docs/coding-conventions.html), and put
  text the user sees in `strings.xml`.

Be kind and assume good intentions. Harassment or insults aren't tolerated, and such comments will
be removed.

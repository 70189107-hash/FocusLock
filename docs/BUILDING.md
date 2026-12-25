# Building

## What you need

- **JDK 21**
- **Android SDK** with platform 37. Android Studio installs it for you. The Android Gradle plugin also
  downloads it by itself once you have accepted the SDK licences.

Open the folder in Android Studio, or use the commands below. On Windows, use `gradlew.bat`.

## Build and test

A version for testing on your own phone:

```bash
./gradlew :app:assembleDebug
```

The unit tests:

```bash
./gradlew :app:testDebugUnitTest
```

Install on a phone connected with USB debugging:

```bash
./gradlew :app:installDebug
```

Blocking, the uninstall lock and notifications depend on Android itself, so unit tests can't cover
them. Before a release, try these on a phone or emulator:

1. Start a session, open an app that isn't allowed, and check that it closes.
2. During the session, open FocusLock's app-info page and check that it closes too.
3. Let a session end with the screen off, and check that the notification arrives on time.
4. Restart the phone during a session.

## Make a release

Android only accepts an update signed with the same key as the installed version. **If the key is lost,
nobody can update; if it leaks, others can publish fake updates.** Keep it outside this folder with a
backup. `.gitignore` already excludes `*.jks` files.

1. Raise `versionCode` and `versionName` in `app/build.gradle.kts`, and add the changes to
   `CHANGELOG.md`.

2. Build:

   ```bash
   ./gradlew :app:testDebugUnitTest :app:assembleRelease
   ```

3. Align and sign. `zipalign` and `apksigner` are in the SDK's `build-tools` folder:

   ```bash
   zipalign -P 16 4 app/build/outputs/apk/release/app-release-unsigned.apk aligned.apk
   ```

   ```bash
   apksigner sign --ks /path/to/your-key.jks --out FocusLock-1.0.0.apk aligned.apk
   ```

4. Check the signature and compare the certificate with the previous release:

   ```bash
   apksigner verify --print-certs FocusLock-1.0.0.apk
   ```

5. Create a GitHub release with a tag such as `v1.0.0` and attach the signed file.

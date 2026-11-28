# QSObook for Android

The Android app packages the same Go notebook, SQLite schema and mobile web interface as the Docker distribution. Android uses the CGo SQLite driver to work with the app sandbox. Linux and Docker retain their pure-Go driver. You can register contacts and stations, work with roundtables, search history, manage the trash and use backups or ADIF without a server. Maps and RadioID retain their existing opt-in behavior. Network-dependent lookups run while the app process is available.

The notebook runs inside the Android process and listens on a temporary loopback port. A per-process session credential restricts access to the app's WebView. The database and pre-restore copies live in app-private storage excluded from Android system backups. Copy a full backup to a location you control before uninstalling. Android uses the device's time zone when the process starts. Use **Preferences → Data** to transfer a full SQLite backup between Android and Docker, or use ADIF to exchange contacts.

## Build

Install JDK 17 or 21, the Go version used by the repository CI, and the Android SDK from Android Studio or the SDK command-line tools. Set `ANDROID_HOME` and put `go` on `PATH`. The native build runs on Linux x86-64 or macOS with the Android NDK host tools.

```sh
sdkmanager 'platforms;android-36' 'build-tools;36.0.0' 'platform-tools' 'ndk;28.2.13676358'
cd android
./gradlew :app:assembleDebug :app:lintDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

The test APK supports Android 8.0 and later on ARM64 and x86-64. It uses the package `io.github.erickfaria.qsobook.debug` so it can coexist with the release app. Each install uses a separate notebook. Run a device smoke check before a release.

1. Launch in airplane mode. Start a session, confirm a test QSO and check the history. Force-stop and reopen the app, then confirm that the contact survived.
2. Export an ADIF file and a full backup using the Android file picker. Preview the ADIF, then restore a known test backup and download the resulting pre-restore copy. Check that Docker can open the full backup and that Android can restore a backup produced by Docker.
3. Verify theme and language preferences after a cold launch. Check optional maps and RadioID with network access and verify the notebook remains usable in airplane mode.

To run the automated WebView smoke test on a dedicated emulator, turn on airplane mode and run `./gradlew :app:connectedDebugAndroidTest`. The smoke test creates a fictitious QSO and verifies that search finds it, a full SQLite backup downloads and the privacy page opens. The Android workflow also runs this test on an emulator.

## Prepare a Google Play build

Follow the [first-release guide](play/README.md) for Play Console, signing, the store text and graphics.

The release build targets Android 16 (API 36). Confirm the Play application ID before the first upload. Set the Android version code, version name and source revision for each release.

```sh
./gradlew :app:bundleRelease \
  -PqsobookVersionCode=1 -PqsobookVersionName=0.1.0 \
  -PqsobookRevision="$(git rev-parse --short HEAD)"
```

Gradle writes `app/build/outputs/bundle/release/app-release.aab`. Sign the bundle using the Play upload key and your Android Studio signing configuration or JDK `jarsigner`. Keep the key and its credentials outside the repository. Upload the signed AAB to the internal testing track and check the device compatibility and data safety declarations in Play Console. Publish the corresponding AGPL-3.0 source with the release.

An optional supporter purchase through Google Play Billing is planned. The Android build currently provides the complete notebook for free.

- [Target API requirements](https://support.google.com/googleplay/android-developer/answer/11926878)
- [Android App Bundle signing](https://developer.android.com/studio/publish/app-signing)
- [16 KB page sizes](https://developer.android.com/guide/practices/page-sizes)

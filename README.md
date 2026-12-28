# Play Store Diagnostic Simulator

A Kotlin + Jetpack Compose Android diagnostic app with a modern dark interface for inspecting `com.android.vending` visibility and compatibility on custom ROMs.

## Features
- Checks visibility of `com.android.vending` via `<queries>`.
- Displays enabled state, `versionName`, `versionCode`, and app label when visible.
- Verifies `market://details` intent resolution and reports the handling package.
- Inspects the signing certificate SHA-256 fingerprint (with optional reference comparison and one-tap copy).
- Shows Android/device information and shares a plain-text diagnostic report with timestamp.
- Handles Android 15 edge-to-edge system bar insets properly.
- Provides clearly labelled local demo scenarios (UI preview only).

## Limitations
This app does not impersonate Google Play Store, modify Android package state, forge signatures, bypass Play Integrity, or spoof licensing. Package visibility and certificate inspection do not prove Play Integrity or Google services functionality.

## Build locally
Open this folder in Android Studio with JDK 17 and Android SDK Platform 35, sync Gradle, then select **Build > Build APK(s)**. Output: `app/build/outputs/apk/debug/app-debug.apk`.

## GitHub Actions
The workflow at `.github/workflows/android.yml` builds a debug APK on pushes and pull requests to `main` as well as manual runs. Download it from **Actions > workflow run > Artifacts**.

Pairs well with [Dummy-PlayStore](https://github.com/EvilLord99/Dummy-PlayStore) for verifying stub package presence, version code, and `market://` intent handling.

## License
MIT — see [LICENSE](LICENSE).

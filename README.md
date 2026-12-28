# Play Store Diagnostic Simulator

A Kotlin + Jetpack Compose diagnostic app with a modern dark interface.

## Features
- Checks visibility of `com.android.vending`.
- Displays enabled state, version and app label when visible.
- Shows Android/device information.
- Runs basic package diagnostics.
- Provides clearly labelled local demo scenarios (they only change the UI).
- Shares a plain-text diagnostic report.

## Limitations
This app does not impersonate Google Play Store, modify Android package state, forge signatures, bypass Play Integrity, or spoof licensing. Package visibility is not proof of authenticity or Google service functionality.

## Build locally
Open this folder in Android Studio, use JDK 17, install Android SDK platform 35, sync Gradle, then choose Build > Build APK(s). Output: `app/build/outputs/apk/debug/app-debug.apk`.

## Publish on GitHub
Create a repository named `PlayStoreDiagnosticSimulator`, then run:
```bash
git init
git add .
git commit -m "Initial diagnostic simulator"
git branch -M main
git remote add origin https://github.com/YOUR_USERNAME/PlayStoreDiagnosticSimulator.git
git push -u origin main
```
The GitHub Actions workflow builds a debug APK on pushes to `main` and manual runs. Download it from Actions > workflow run > Artifacts.

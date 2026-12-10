# SafeHer Android Development Guide

## Requirements

- JDK 21 (Temurin recommended)
- Android Studio with Android SDK 36 (minimum supported OS: Android 7.0 / API 24)
- Local `app/google-services.json` generated from your own Firebase Console Android app (`applicationId` matching `app/build.gradle.kts`)

## Setup Steps

1. Place `app/google-services.json` locally (never commit real Firebase configuration files).
2. Register your local debug keystore SHA-1 / SHA-256 fingerprint in Firebase Console to test Google Sign-In.
3. Never create or commit a `local.properties` file inside CI or cloud containers.

## Useful Commands

```bash
# Build Debug APK
./gradlew :app:assembleDebug

# Run shared KMP & Android unit tests
./gradlew :shared:jvmTest :app:testDebugUnitTest
```

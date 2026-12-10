# SafeHer — Native Android Application (Kotlin & Jetpack Compose)

## Overview

The Android app lives in `:app` (with shared Kotlin Multiplatform domain logic in `:shared`) and targets **Android 7.0 (API 24)** through **Android 16 (API 36)** using **Kotlin**, **Jetpack Compose (Material 3)**, **MVVM**, **Room**, **WorkManager**, **Jetpack Credential Manager**, and **Firebase**.

## Prerequisites

- **JDK 21** (Temurin recommended)
- **Android Studio** with Android SDK 36 & Build-Tools 36.x
- A Firebase Android config placed locally at `app/google-services.json` (template: `app/google-services.json.example`, excluded from Git)

## Firebase & Authentication Setup

1. Place your local `google-services.json` at `app/google-services.json` (never commit real credentials).
2. Ensure your Firebase project has Google Sign-In and Email/Password enabled, with your build SHA-1 / SHA-256 fingerprints registered in Firebase Console.
3. Confirm `app/src/main/res/values/firebase_applet_config.xml` points to your configured `<FIRESTORE_DATABASE_ID>`.

## Build & Test Commands

Run from the repository root:

```bash
# Compile Debug APK
./gradlew :app:assembleDebug

# Run shared KMP + Android unit tests
./gradlew :shared:jvmTest :app:testDebugUnitTest
```

> **Note:** Never commit `local.properties`, real `google-services.json`, `.env`, or release keystores.

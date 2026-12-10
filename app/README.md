# SafeHer — Native Android Application (Kotlin & Jetpack Compose)

## 1. Overview

The Android app lives in `:app` (with shared Kotlin Multiplatform domain logic in `:shared`) and targets **Android 7.0 (API 24)** through **Android 16 (API 36)** using **Kotlin**, **Jetpack Compose (Material 3)**, **MVVM**, **Room v3**, **WorkManager**, **Jetpack Credential Manager**, and **Firebase**.

---

## 2. Authentication

SafeHer Android supports:
- **Continue with Google** via modern Jetpack **Credential Manager** (`GetSignInWithGoogleOption` + `GoogleIdTokenCredential` -> `FirebaseAuth`). No deprecated `GoogleSignInClient` APIs are used.
- **Email / Password** sign-in, registration, verification, and password reset.
- **Clean Logout** via `CredentialManager.clearCredentialState(ClearCredentialStateRequest())` inside `NonCancellable` followed by `Firebase.auth.signOut()`.

Full details: [`../docs/authentication/AUTHENTICATION.md`](../docs/authentication/AUTHENTICATION.md).

---

## 3. Prerequisites

- **JDK 21** (Temurin recommended)
- **Android Studio** (Ladybug or newer) with Android SDK 36 & Build-Tools 36.x
- `app/google-services.json` downloaded from Firebase Console (copy from `app/google-services.json.example` only for local offline compile checks)

---

## 4. Firebase & Google Sign-In Setup

1. Place your real `google-services.json` at `app/google-services.json` (excluded from Git via `.gitignore`).
2. Ensure `app/google-services.json` includes a Web OAuth client (`"client_type": 3`) so Gradle auto-generates `R.string.default_web_client_id`.
3. Register your Debug and Release **SHA-1 / SHA-256** fingerprints in **Firebase Console -> Project Settings -> Android App**:
   ```bash
   keytool -list -v -keystore debug.keystore -alias androiddebugkey -storepass android -keypass android
   ```
4. Enable **Google** and **Email/Password** in **Firebase Console -> Authentication -> Sign-in method**.
5. Confirm Cloud Firestore uses the shared named database:
   `ai-studio-android-safeher-fa01a0d7-fde8-4d80-bfee-972a3cc38b99`.

---

## 5. Build, Run & Test Commands

Run from the **repository root**:

```bash
# Compile Debug APK
./gradlew :app:assembleDebug

# Run all shared KMP + Android unit tests
./gradlew :shared:jvmTest :app:testDebugUnitTest

# Install Debug APK on connected device / emulator
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Or open the repository root directly in **Android Studio**, allow Gradle to sync `:shared` and `:app`, and click **Run**.

> **Note:** Never create or commit a `local.properties` file inside CI or cloud build containers, and never commit real `google-services.json` or release keystores.

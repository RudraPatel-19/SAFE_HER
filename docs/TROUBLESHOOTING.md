# Troubleshooting Guide

Common setup, build, Firebase, and testing issues encountered with SafeHer and their verified fixes.

---

## 1. Gradle Sync Fails: Unsupported Java / JDK Version
**Symptom**: `Android Gradle plugin requires Java 17 to run` or `Unsupported class file major version`.
**Fix**:
- Install **JDK 17** or **JDK 21** (Temurin recommended).
- In Android Studio: **Settings → Build, Execution, Deployment → Build Tools → Gradle → Gradle JDK** → select JDK 17 or 21.
- In terminal: `export JAVA_HOME=$(/usr/libexec/java_home -v 21)` (macOS) or point `JAVA_HOME` to your JDK 21 install on Linux/Windows.

## 2. Build Fails: Missing Android SDK Platform 36
**Symptom**: `Failed to find target with hash string 'android-36.1'` or `compileSdk 36 not found`.
**Fix**:
- Open **Android Studio → SDK Manager → SDK Platforms** and install **Android 16 (API 36)** (enable **Show Package Details** to include minor revision `36.1`).
- Also install matching **Android SDK Build-Tools** under **SDK Tools**.

## 3. Build Fails: `debug.keystore` Not Found
**Symptom**: `Keystore file '.../debug.keystore' not found for signing config 'debugConfig'`.
**Fix**:
Generate a local debug keystore matching `app/build.gradle.kts` (`storepass/keypass: android`, alias `androiddebugkey`):
```bash
keytool -genkeypair \
  -keystore debug.keystore \
  -storepass android \
  -alias androiddebugkey \
  -keypass android \
  -keyalg RSA \
  -keysize 2048 \
  -validity 10000 \
  -dname "CN=Android Debug,O=Android,C=US"
```
Or simply run `./scripts/build-debug.sh`, which creates `debug.keystore` automatically.

## 4. Windows Terminal: `gradlew.bat` Not Found
**Symptom**: Running `gradlew.bat` on Windows PowerShell/CMD fails because only POSIX `gradlew` is included.
**Fix**:
- Build directly via **Android Studio**'s Gradle tool window, **or**
- Run `./gradlew` inside **WSL2 / Git Bash**, **or**
- Install Gradle 9.3.1 locally and run `gradle :app:assembleDebug`.

## 5. Firebase Auth or Firestore Returns `PERMISSION_DENIED`
**Symptom**: Cloud reads/writes fail with `Missing or insufficient permissions`.
**Checks**:
1. Confirm the signed-in user has completed **email verification** (required by `EmailPasswordAuthHelper` and enforced before full sync).
2. Confirm `firestore.rules` has been deployed to your Firebase project (`firebase deploy --only firestore:rules`).
3. Confirm the Firestore database ID in `SafeHerCloudRepository.kt` matches your project's database (`ai-studio-android-safeher-fa01a0d7-fde8-4d80-bfee-972a3cc38b99` or `(default)`).

## 6. Firebase AI Assistant Fails or Falls Back to Offline Guidance
**Symptom**: AI Safety Assistant shows offline fallback responses or App Check errors in Logcat.
**Fix**:
1. Confirm Firebase **AI Logic** is enabled in Firebase Console.
2. In debug builds on emulators, copy the App Check Debug Secret printed by Logcat and register it in **Firebase Console → App Check → Apps → Manage debug tokens** (or set `FIREBASE_APPCHECK_DEBUG_TOKEN` in your local `.env`).
3. Note that `firestore.rules` enforces a **30 requests/day** quota and **5-second cooldown** per user on `/users/{uid}/usage/ai_quota`.

## 7. `ExampleRobolectricTest` Fails Offline
**Symptom**: `Could not download android-all-instrumented-16-...jar` when running `./gradlew :app:testDebugUnitTest` without internet access.
**Fix**:
Run the four pure-JVM unit test suites explicitly (they require zero network downloads):
```bash
./gradlew :app:testDebugUnitTest \
  --tests "com.example.ExampleUnitTest" \
  --tests "com.example.SecurityHardeningTest" \
  --tests "com.example.PerformanceAndResilienceTest" \
  --tests "com.example.SafeHerQaSuiteTest"
```

## 8. Location / Audio / Bluetooth Features Don't Trigger on Emulator
**Fix**:
- Grant runtime permissions from **Profile → Permissions & Battery Optimization** or Android **App Info → Permissions**.
- For GPS on an emulator, inject coordinates via **Extended Controls (`...`) → Location → Set Location**.
- Bluetooth LE and Wi-Fi Direct hardware radios are not available on standard emulators; test peer-to-peer mesh broadcast on two physical Android devices.

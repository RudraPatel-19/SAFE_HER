# SafeHer — Testing Guide

## 1. Shared KMP Module Tests (`:shared`)

```bash
./gradlew :shared:jvmTest
```

## 2. Android Pure-JVM Unit Test Suites (`:app`)

```bash
./gradlew :app:testDebugUnitTest \
  --tests "com.example.ExampleUnitTest" \
  --tests "com.example.AuthRepositoryTest" \
  --tests "com.example.EmailPasswordAuthTest" \
  --tests "com.example.SecurityHardeningTest" \
  --tests "com.example.PerformanceAndResilienceTest" \
  --tests "com.example.SafeHerQaSuiteTest" \
  --tests "com.example.DuressPinAndBleRelayTest" \
  --tests "com.example.OfflineMapAndSyncTest"
```

*(Note: `ExampleRobolectricTest` requires network access to Maven Central on first run to fetch Robolectric SDK 36 JARs.)*

## 3. Firebase Firestore Security Rules Emulator Tests

```bash
firebase emulators:exec --only firestore "node --test scripts/testing/firestore.test.js"
```

## 4. Debug APK Verification (`aapt2` & `apksigner`)

```bash
./gradlew :app:assembleDebug
sha256sum app/build/outputs/apk/debug/app-debug.apk
apksigner verify --verbose app/build/outputs/apk/debug/app-debug.apk
```

## 5. iOS Unit Tests (macOS Only)

```bash
cd ios
xcodegen generate
xcodebuild test \
  -project SafeHer.xcodeproj \
  -scheme SafeHer \
  -destination 'platform=iOS Simulator,name=iPhone 16' \
  CODE_SIGNING_ALLOWED=NO
```

## 6. Physical-Device QA Checklist (Never Dial Real 112 / 911 During Demos)

1. Enable **Email/Password** in Firebase Console and install `app-debug.apk` on two test Android devices.
2. Register a new account, verify `users/{uid}` is created in Firestore without `PERMISSION_DENIED`, force-close and reopen to verify login persistence.
3. Download two offline map regions, test Pause → Resume → Cancel → Delete, select the second map as Active, restart the app, enable Airplane Mode, and verify local tiles render.
4. In Airplane Mode, trigger SOS and submit a Community Safety Report, kill and reopen the app, reconnect internet, and verify WorkManager syncs **exactly one** Firestore document per item (zero duplicates).
5. Verify GPS permission dialogs, Normal PIN cancellation, Duress PIN stealth escalation, SMS/dialer intents, and 2-device BLE (`0xFE9A`) relay while capturing `adb logcat -s SafeHer* AndroidRuntime:E WM-WorkerWrapper:D`.

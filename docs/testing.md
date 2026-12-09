# SafeHer Testing & Troubleshooting Guide

This document provides real verification commands for **Android**, **iOS**, and **Firebase Firestore Security Rules**.

---

## 1. Android Testing

> Run commands from `android/` after local GitHub reorganization, or from the repository root inside Google AI Studio.

### Pure JVM Unit Tests (7 Suites — Verified Passing)
```bash
./gradlew :app:testDebugUnitTest \
  --tests "com.example.ExampleUnitTest" \
  --tests "com.example.AuthRepositoryTest" \
  --tests "com.example.EmailPasswordAuthTest" \
  --tests "com.example.SecurityHardeningTest" \
  --tests "com.example.PerformanceAndResilienceTest" \
  --tests "com.example.SafeHerQaSuiteTest" \
  --tests "com.example.DuressPinAndBleRelayTest"
```

### Full Unit Test Task & Debug APK Build
```bash
./gradlew test
./gradlew :app:assembleDebug
```

### Connected Device / Emulator Instrumentation Tests (Local Machine Only)
Requires a running Android Emulator or USB-connected Android device (`adb devices`):
```bash
./gradlew :app:connectedDebugAndroidTest
```

### APK Binary Verification
```bash
APK="app/build/outputs/apk/debug/app-debug.apk"
ls -lh "$APK"
sha256sum "$APK"
aapt2 dump badging "$APK" | head -n 10
apksigner verify --print-certs "$APK"
```

---

## 2. iOS Testing (macOS + Xcode Required)

> **Current Status:** iOS unit tests (`BleFrameCodecTests`, `FirestoreSchemaTests`, `OfflineQueueAndSecurityTests`) are written under `ios/SafeHerTests/` and require macOS + Xcode 15.4+ (or GitHub Actions `macos-15`) to execute.

```bash
cd ios
xcodegen generate

# Compile check (generic simulator)
xcodebuild \
  -project SafeHer.xcodeproj \
  -scheme SafeHer \
  -destination 'generic/platform=iOS Simulator' \
  CODE_SIGNING_ALLOWED=NO \
  build

# Execute XCTest suites on an installed iPhone Simulator
xcodebuild test \
  -project SafeHer.xcodeproj \
  -scheme SafeHer \
  -destination 'platform=iOS Simulator,name=iPhone 16' \
  CODE_SIGNING_ALLOWED=NO
```

---

## 3. Firebase Firestore Security Rules Testing

Validates zero-trust rules in `firestore.rules` (email verification gating, owner write-only `emergency_events`, terminal incident immutability, visibility filters, and PIN exclusion):

```bash
# Start Firestore Emulator (port 8085 per firebase.json) and execute rules tests
FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test scripts/firestore.test.js
```

---

## 4. Structured Error-Correction Checklist

When any build or test fails, resolve the root cause rather than bypassing checks:

1. **Read Full Compiler/Gradle/Xcode Logs:** Run Gradle with `--stacktrace` or inspect `.xcresult` logs in Xcode.
2. **Verify Toolchain Versions:** Confirm JDK 21 for Android (`java -version`) and Xcode 15.4+ / Swift 5.9+ for iOS (`xcodebuild -version`).
3. **Check Firebase Configuration:**
   - Android: ensure `app/google-services.json` exists locally and matches `com.aistudio.safeher.vxqrmk`.
   - iOS: ensure `ios/SafeHer/Resources/GoogleService-Info.plist` exists with real values (no `REPLACE_WITH_` placeholders) and `SafeHerFirestoreDatabaseID` equals `ai-studio-android-safeher-fa01a0d7-fde8-4d80-bfee-972a3cc38b99`.
4. **Check Firestore Permission Errors:** Never weaken `firestore.rules`. Confirm the test account's email is verified (`email_verified == true`), ID token was refreshed after verification, and queries include required filters (`visibility == "COMMUNITY"` / `"PUBLIC"`).
5. **Re-Run Affected Tests:** Re-execute the failing suite after fixing the root cause and confirm exit code `0`.

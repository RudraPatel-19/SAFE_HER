# SafeHer — Setup, Build & Run Guide

## 1. Exact Toolchain & Versions

| Component | Version |
|---|---|
| JDK | OpenJDK `21` (Temurin) |
| Gradle | `9.3.1` |
| Android Gradle Plugin (AGP) | `9.1.1` |
| Kotlin | `2.4.21` (KSP `2.3.14`) |
| Android SDK | `compileSdk = 36` (`minorApiLevel = 1`), `targetSdk = 36`, `minSdk = 24` |
| Compose BOM | `2024.09.00` |
| Room / WorkManager / DataStore | `2.7.0` (v3) / `2.10.0` / `1.1.7` |
| Firebase Android BOM | `35.1.0` (`auth`, `firestore`, `ai`, `appcheck`) |
| iOS Deployment Target & Toolchain | `iOS 17.0+`, Swift `5.9`, Xcode `15.4+`, XcodeGen, `firebase-ios-sdk` `11.10.0` |

---

## 2. Prerequisites

- **Android (Linux / macOS / Windows):** Git, OpenJDK 21, Android Studio with Android SDK 36 + Build-Tools 36.x, ADB.
- **iOS (macOS Only):** macOS 14+, Xcode 15.4+, Homebrew + `brew install xcodegen`. *(Xcode cannot run natively on Linux.)*
- **Firebase CLI (optional, for rules emulator/deploy):** Node.js 20+ and `npm install -g firebase-tools`.

---

## 3. Android Setup & Build

1. Place your real Firebase Android config at `app/google-services.json` (template: `app/google-services.json.example`; never commit real credentials).
2. Ensure the Gradle wrapper is executable and build the Debug APK:
   ```bash
   chmod +x ./gradlew
   ./gradlew :shared:jvmTest :app:assembleDebug
   ```
   Or use the helper script: `bash scripts/build/build-debug.sh`.
3. **Debug APK output:** `app/build/outputs/apk/debug/app-debug.apk`
4. **Install on a USB Android phone:**
   ```bash
   adb install -r app/build/outputs/apk/debug/app-debug.apk
   adb shell pm list packages | grep com.aistudio.safeher.vxqrmk
   ```
5. **Signed Release Build (requires your own upload keystore outside Git):**
   ```bash
   export KEYSTORE_PATH=/path/to/my-upload-key.jks
   export STORE_PASSWORD=...
   export KEY_PASSWORD=...
   bash scripts/build/build-release.sh apk   # or: bash scripts/build/build-release.sh aab
   ```

---

## 4. iOS Setup & Build (macOS Only)

1. Copy your real Firebase iOS config to `ios/SafeHer/Resources/GoogleService-Info.plist` (template: `ios/GoogleService-Info.plist.example`).
2. Generate the Xcode project and open it:
   ```bash
   cd ios
   xcodegen generate
   open SafeHer.xcodeproj
   ```
3. *(Optional KMP XCFramework export on macOS)* Build the shared Kotlin framework for iOS:
   ```bash
   ./gradlew :shared:assembleSafeHerSharedXCFramework
   ```
4. Build and run XCTest from CLI (iOS Simulator, no code signing needed):
   ```bash
   cd ios
   xcodebuild test \
     -project SafeHer.xcodeproj \
     -scheme SafeHer \
     -destination 'platform=iOS Simulator,name=iPhone 16' \
     CODE_SIGNING_ALLOWED=NO
   ```

---

## 5. GitHub CI & Direct APK Downloads

- **CI Debug APK Artifact:** GitHub Actions → **Android CI Build & Unit Tests** → download `SafeHer-Android-Debug-APK`.
- **GitHub Release Tag:** Push `git tag v1.0.0 && git push origin v1.0.0` (or trigger **Android Debug APK GitHub Release** manually) to attach `SafeHer-Android-v1.0.0-debug.apk`.
- **Optional Standalone Monorepo Layout:** On a local GitHub clone (not inside AI Studio), run `bash scripts/deployment/reorganize-for-github.sh` to nest the Android Gradle root inside `android/`, Firebase config inside `firebase/`, and project metadata inside `config/project/`.

---

## 6. Common Troubleshooting

- **`OPERATION_NOT_ALLOWED` on Email/Password signup:** Enable **Authentication → Sign-in method → Email/Password** in Firebase Console.
- **`storeFile '.../my-upload-key.jks' doesn't exist` on `:app:assembleRelease`:** Provide `KEYSTORE_PATH`, `STORE_PASSWORD`, and `KEY_PASSWORD` environment variables; use `:app:assembleDebug` for QA builds.
- **`ExampleRobolectricTest` HTTP failure in offline sandboxes:** Robolectric `4.16.1` (`sdk = 36`) downloads `android-all-*.jar` from Maven Central on first run; execute it on a networked workstation or CI runner.

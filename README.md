# SafeHer — Women Safety Mobile Application

## 1. Description

**SafeHer** is a personal safety mobile application designed to help users make safer travel decisions, trigger rapid emergency assistance, manage trusted emergency contacts, and access location-based safety resources.

The project maintains **two independent native mobile applications** inside one GitHub repository, connected to a single shared **Firebase** backend:

- **Android:** Native **Kotlin** + **Jetpack Compose** (`com.aistudio.safeher.vxqrmk`, `minSdk 24`, `targetSdk 36`).
- **iOS:** Native **Swift 5.9+** + **SwiftUI** (`iOS 17.0+`, XcodeGen + Swift Package Manager).
- **Shared Backend:** **Firebase Authentication** (Email/Password), **Cloud Firestore** (named database `ai-studio-android-safeher-fa01a0d7-fde8-4d80-bfee-972a3cc38b99`), and **Firebase App Check**.

No React Native, Flutter, WebView, or Kotlin Multiplatform bridge is used.

---

## 2. Motivation & Problem Statement

Women traveling daily often face low-light corridors, unfamiliar routes, delayed emergency communication, and areas with unreliable mobile data. SafeHer addresses these challenges with an offline-resilient, privacy-conscious mobile architecture combining rapid SOS capture, local 4-digit Normal & Duress PIN protection, native maps/location, community safety reporting, and opt-in Bluetooth Low Energy (`0xFE9A`) emergency packet relaying.

---

## 3. Features

- **User Registration, Login & Optional Email Verification:** Firebase Email/Password authentication (`createUserWithEmailAndPassword`, `signInWithEmailAndPassword`, `sendPasswordResetEmail`), automatic Firestore `users/{uid}` profile creation during sign-up, clear validation & error messages (including `ERROR_EMAIL_ALREADY_IN_USE`), session persistence, and optional verification from Profile without locking out newly registered users.
- **Emergency SOS:** 3-second cancelable countdown, live GPS capture, Cloud Firestore logging (`users/{uid}/incidents` + owner write-only `emergency_events`), and offline queueing with WorkManager background sync on reconnect.
- **4-Digit Normal & Duress PIN Protection:** Device-local PBKDF2-HMAC-SHA256 (120,000 iterations) in Android Keystore / iOS Keychain. Normal PIN resolves emergencies; Duress PIN displays a calm neutral screen while silently keeping emergency logging active. PINs and hashes are never uploaded to Firebase.
- **Emergency Contacts / Trusted Guardians:** Prioritized personal contacts stored privately under `users/{uid}/guardians`.
- **Offline Maps Download & Local Map Viewer (Android):** Dedicated `OfflineMapsScreen` with city/district search (live OpenStreetMap Nominatim when online + curated offline Indian cities/districts catalog), radius/coverage selection, real `StatFs` storage readout, estimated download size, real HTTPS raster tile downloads (CARTO Voyager + OpenStreetMap fallback via OkHttp saved locally to app storage), Pause/Resume/Cancel/Delete, active map switching, and a fully offline Compose tile viewer with live GPS marker.
- **Safe Route Navigation & Nearby Safe Places:**
  - Android: Route comparison, safety score indicators, journey check-in timers, offline map access, and national helplines.
  - iOS: Native Apple **MapKit** (`MKLocalSearch` + `MKDirections`) routes with real ETA/distance, journey check-in logs, and nearby Police Station / Hospital / Pharmacy lookup.
- **Community Safety Reports & Public Volunteers:** Visibility-filtered reports (`visibility == "COMMUNITY"`) with anonymous submission, offline Room queueing + WorkManager auto-sync, and public volunteers (`visibility == "PUBLIC"`).
- **Offline Emergency Queue & BLE Relay (`0xFE9A`):** 18-byte authenticated BLE Service Data frames (truncated HMAC-SHA256, 6-byte incident token, timestamp, TTL, max 5 hops, zero sender PII) backed by Room v3 + WorkManager sync (`SafeHerOfflineSyncWorker`).

*Note: Feature maturity differs between Android and iOS. SafeHer does not automatically call 911/112 or dispatch emergency services.*

---

## 4. Technology Stack

| Component | Android | iOS |
|---|---|---|
| Language | Kotlin `2.4.21` | Swift `5.9` |
| UI Framework | Jetpack Compose (BOM `2024.09.00`), Material 3 | SwiftUI (`iOS 17.0+`) |
| Architecture | MVVM (`ViewModel`, `StateFlow`) | MVVM (`@MainActor ObservableObject`, Swift Concurrency) |
| Build Tool / IDE | Gradle `9.3.1`, AGP `9.1.1`, JDK `21`, Android Studio | Xcode `15.4+`, XcodeGen (`ios/project.yml`), SwiftPM |
| Local Storage & Secrets | Room `2.7.0` (v3, KSP `2.3.14`), DataStore `1.1.7`, WorkManager `2.10.0`, Android Keystore | `.completeFileProtection` JSON Queue, iOS Keychain |
| Firebase SDK | Firebase BOM `35.1.0` (`auth`, `firestore`, `ai`, `appcheck`) | `firebase-ios-sdk` `11.10.0` (`FirebaseAuth`, `FirebaseFirestore`, `FirebaseAppCheck`) |
| Maps & Location | Google Play Services Location `21.3.0`, OkHttp CARTO/OSM Local Tile Cache | CoreLocation + MapKit |
| Bluetooth | Android BLE (`0xFE9A`) | CoreBluetooth (`0xFE9A`, foreground-first) |
| CI / CD | GitHub Actions (`ubuntu-latest`) | GitHub Actions (`macos-15`) |

---

## 5. Repository Structure

> **AI Studio vs GitHub Layout Note:** Inside Google AI Studio's Android container, `app/`, `gradle/`, `gradlew`, `build.gradle.kts`, `settings.gradle.kts`, `firebase.json`, and `firestore.rules` remain at the root so AI Studio's Android build works out of the box. On your local GitHub clone, run `bash scripts/reorganize-for-github.sh` to move them cleanly into `android/` and `firebase/`; `.github/workflows/android-build.yml` and `android-release.yml` automatically detect both layouts.

```text
SafeHer/
├── app/ (or android/ after local script)   # Native Android project (Kotlin + Jetpack Compose)
├── ios/                                    # Native iOS project (Swift + SwiftUI + XcodeGen + XCTests)
│   ├── project.yml
│   ├── GoogleService-Info.plist.example
│   ├── SafeHer/
│   ├── SafeHerTests/
│   └── README.md
├── firebase/                               # Shared Firebase indexes & backend docs (+ rules/config after local script)
│   ├── firestore.indexes.json
│   └── README.md
├── apk/
│   └── README.md                           # Verified Debug APK metadata & download instructions (no binaries in Git)
├── docs/
│   ├── ARCHITECTURE.md
│   ├── INSTALLATION.md
│   ├── android-build.md                    # Exact Android versions & Linux Mint setup
│   ├── ios-build.md                        # Exact iOS / Xcode / TestFlight guide
│   ├── development-tools.md                # Google AI Studio, Antigravity, Codex, Claude Code
│   ├── download-and-run.md                 # Direct APK download, ADB install & QA checklist
│   ├── testing.md                          # Android, iOS & Firestore Emulator test commands
│   ├── data-model.md
│   ├── ble-protocol.md
│   ├── ios-development-audit.md
│   └── ios-feature-status.md
├── scripts/
│   ├── reorganize-for-github.sh
│   └── firestore.test.js
├── .github/workflows/
│   ├── android-build.yml                   # Unit tests + Debug APK artifact (SafeHer-Android-Debug-APK)
│   ├── android-release.yml                 # Tag-triggered GitHub Release APK publishing
│   └── ios-build.yml                       # macos-15 XcodeGen + xcodebuild test
├── .gitignore
└── README.md
```

---

## 6. Prerequisites

- **Android (Linux Mint / Ubuntu / macOS / Windows):** Git, **OpenJDK 21**, Android Studio, Android SDK Platform `36`, Build-Tools `36.x`, ADB. Full Linux Mint steps in [`docs/android-build.md`](docs/android-build.md).
- **iOS (macOS Required):** macOS `14+`, **Xcode `15.4+`**, **XcodeGen** (`brew install xcodegen`), Apple Developer account for physical device signing / TestFlight. *(Xcode cannot run natively on Linux.)*

---

## 7. Android Installation

1. Clone the repository:
   ```bash
   git clone <repository-url>
   cd SafeHer
   ```
2. Place your Firebase `google-services.json` inside `app/` (or `android/app/` if reorganized). Do not commit it (`app/google-services.json.example` shows the structure).
3. Open the Android Gradle folder in **Android Studio**, sync Gradle, and run on an emulator or USB Android device (API 24+).

Full dependency versions and Linux Mint setup: [`docs/android-build.md`](docs/android-build.md).

---

## 8. iOS Installation

1. On **macOS**, copy your Firebase iOS plist into `ios/SafeHer/Resources/GoogleService-Info.plist` (template: `ios/GoogleService-Info.plist.example`; never commit real plists).
2. Generate and open `ios/SafeHer.xcodeproj`:
   ```bash
   cd ios
   xcodegen generate
   open SafeHer.xcodeproj
   ```
3. Configure your Bundle Identifier and signing team in Xcode, let SwiftPM resolve `firebase-ios-sdk` `11.10.0`, and run on an iOS 17+ Simulator or physical iPhone.

Full setup and TestFlight instructions: [`docs/ios-build.md`](docs/ios-build.md).

---

## 9. Firebase Configuration

Both Android and iOS connect to the **same existing Firebase project** and named Cloud Firestore database:

- **Named Firestore Database ID:** `ai-studio-android-safeher-fa01a0d7-fde8-4d80-bfee-972a3cc38b99`
- **Required Firebase Console Step:** Automated provisioning enables Google Sign-In only. You **must** manually enable **Authentication → Sign-in method → Email/Password** in Firebase Console before testing live Email/Password account creation on a device.
- Deploy existing security rules and indexes without weakening rules:
  ```bash
  firebase deploy --only firestore:rules,firestore:indexes
  ```
- Keep real `google-services.json`, `GoogleService-Info.plist`, keystores, and `.env` files out of Git (enforced by `.gitignore`).

---

## 10. Building the Android APK

```bash
# cd android first if using the reorganized GitHub layout
chmod +x ./gradlew
./gradlew :app:assembleDebug
```

- **Generated Debug APK:** `app/build/outputs/apk/debug/app-debug.apk` (or `android/app/build/outputs/apk/debug/app-debug.apk`).
- **Debug vs Release:** Debug APKs use a debug keystore for testing only. Production release APKs require private signing credentials injected via environment variables (`KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_PASSWORD`)—never commit keystores or passwords.

---

## 11. Direct Android APK Download

- **Method A — GitHub Actions Artifact:** Open **Actions → Android CI Build & Unit Tests** → latest green run → download **`SafeHer-Android-Debug-APK`** and unzip `app-debug.apk`. *(Requires GitHub login; expires after 30 days.)*
- **Method B — GitHub Releases:** Push a version tag (`git tag v1.0.0 && git push origin v1.0.0`) or run **Actions → Android Debug APK GitHub Release** to build, verify, and attach `SafeHer-Android-v1.0.0-debug.apk` to the repository's **Releases** page.

Step-by-step sideloading, Play Protect guidance, and ADB install commands (`adb install -r app-debug.apk`): [`docs/download-and-run.md`](docs/download-and-run.md) and [`apk/README.md`](apk/README.md).

---

## 12. Testing Android

```bash
# Run all 8 verified Android JVM unit test suites (65 tests)
./gradlew :app:testDebugUnitTest \
  --tests "com.example.ExampleUnitTest" \
  --tests "com.example.AuthRepositoryTest" \
  --tests "com.example.EmailPasswordAuthTest" \
  --tests "com.example.SecurityHardeningTest" \
  --tests "com.example.PerformanceAndResilienceTest" \
  --tests "com.example.SafeHerQaSuiteTest" \
  --tests "com.example.DuressPinAndBleRelayTest" \
  --tests "com.example.OfflineMapAndSyncTest"

# Verify installed package on a USB device via ADB
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell pm list packages | grep com.aistudio.safeher.vxqrmk
```

---

## 13. Building & Testing iOS (macOS Only)

```bash
cd ios
xcodegen generate

# Build for iOS Simulator (no code signing required)
xcodebuild -project SafeHer.xcodeproj -scheme SafeHer \
  -destination 'generic/platform=iOS Simulator' \
  CODE_SIGNING_ALLOWED=NO build

# Run XCTest unit tests
xcodebuild test -project SafeHer.xcodeproj -scheme SafeHer \
  -destination 'platform=iOS Simulator,name=iPhone 16' \
  CODE_SIGNING_ALLOWED=NO
```

---

## 14. AI Development Tools

SafeHer includes dedicated setup and multi-agent workflow rules for **Google AI Studio**, **Google Antigravity** (`antigravity.google`), **OpenAI Codex CLI** (`@openai/codex`), and **Claude Code** (`claude.ai/install.sh`) in [`docs/development-tools.md`](docs/development-tools.md).

---

## 15. Screenshots

Place verified platform screenshots under `docs/screenshots/android/` and `docs/screenshots/ios/` (or `screenshots/`). No fabricated screenshots are embedded before real device captures are added.

---

## 16. Project Status

| Component | Status | Verification Notes |
|---|---|---|
| Android App & Debug APK (`com.aistudio.safeher.vxqrmk`) | **Built and unit-tested** | `:app:assembleDebug` (`31,010,487` bytes, v2 signed) & 8 JVM unit test suites (**65/65 passed**) verified on OpenJDK 21 / Gradle 9.3.1. Live device QA pending. |
| iOS App (`ios/`, Swift + SwiftUI) | **Implemented but not compiled/tested** | Authored on Linux; requires macOS + Xcode 15.4+ or GitHub Actions `macos-15` to compile and run XCTest. |
| Shared Firebase Rules & Schema | **Deployed & Emulator-tested** | Named Firestore DB aligned across Android, iOS, and `firebase.json`; **9/9** rules tests passed in `scripts/firestore.test.js` and `firestore.rules` deployed. |
| GitHub Actions (`android-build.yml`, `android-release.yml`, `ios-build.yml`) | **Configured (not yet run on GitHub)** | Paths verified; live CI pass status requires pushing to GitHub. |
| Physical BLE Relay (`0xFE9A`) & Offline Tile Downloads | **Unit-tested; hardware/network QA pending** | Requires physical Android phones with internet/GPS/Bluetooth enabled. |

---

## 17. Testing Reference

See [`docs/testing.md`](docs/testing.md) for full Android, iOS, APK inspection (`aapt2` / `apksigner`), and Firebase Firestore Emulator rules testing procedures.

---

## 18. Contributors

Maintained as the **SafeHer** project. Add team members and GitHub profile links here, and open pull requests on separate feature branches keeping Android and iOS codebases independent.

---

## 19. License

See [`docs/LICENSE`](docs/LICENSE) for licensing terms (or add/update a root `LICENSE` file before public distribution).

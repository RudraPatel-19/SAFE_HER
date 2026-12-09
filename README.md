# SafeHer

## 1. Project Introduction

**SafeHer** is a mobile personal safety application for **Android** and **iOS** built around offline-resilient SOS workflows, 4-digit Normal & Duress PIN protection, live location tracking, offline map tiles, community safety reporting, and opt-in Bluetooth Low Energy (`0xFE9A`) emergency relaying. Both platforms share a single **Firebase** backend and a staged **Kotlin Multiplatform (`:shared`)** domain module.

---

## 2. Main Features

- **Authentication & User Profile:** Firebase Email/Password registration and login, automatic Firestore `users/{uid}` profile creation, session persistence, and email verification from Profile.
- **Emergency SOS & 4-Digit Dual PIN:** 3-second cancelable SOS countdown, real live GPS capture (zero hardcoded fallback coordinates), honest 7-state delivery tracking, and device-local PBKDF2-HMAC-SHA256 Normal/Duress PINs (never uploaded to Firebase).
- **Trusted Emergency Contacts & Real-Time Location Sharing:** Private owner-only guardian management (up to 5 contacts) plus real Firestore `location_shares/{uid}` time-bounded live GPS streaming to authorized recipient emails.
- **Live Interactive Street Map, Crime Heatmap & Safe Routes:** Full-bleed interactive map using real device GPS, CARTO Voyager / OSM / offline raster tiles (Android) and Apple MapKit (iOS), live area search (Nominatim + Android `Geocoder` / `MKLocalSearch`), real nearby police/hospitals/pharmacies/fire/transit (Overpass API / `MKLocalSearch`), real walking route calculation (OSRM / `MKDirections`), and a toggleable **Crime & Safety Density Heatmap** driven exclusively by real geo-tagged Firestore `community_reports` and active `emergency_events` (0 fabricated hotspots).
- **Offline Storage & Deduplicated Background Sync:** Android Room v3 + WorkManager (`SafeHerOfflineSyncWorker`) and iOS encrypted JSON queue with deterministic document IDs, plus local offline map tile downloads with Pause/Resume/Cancel/Delete.
- **Community Safety Reports, Assistance Requests & BLE Relay (`0xFE9A`):** Geo-tagged community incident reports (with author resolve/withdraw), real volunteer assistance requests (`assistance_requests`), and 18-byte authenticated, zero-PII BLE emergency relay frames (max 5 hops).

---

## 3. Supported Platforms

| Platform | Implementation | Minimum OS |
|---|---|---|
| **Android** | Native Kotlin + Jetpack Compose (`:app` + `:shared`) | Android 7.0 (API 24) · Target API 36 |
| **iOS** | Native Swift + SwiftUI (`ios/`) + KMP `:shared` XCFramework ready on macOS | iOS 17.0 |

---

## 4. Technology Stack

| Layer | Android | iOS | Shared |
|---|---|---|---|
| Language / UI | Kotlin `2.4.21`, Jetpack Compose (BOM `2024.09.00`), Material 3 | Swift `5.9`, SwiftUI | Kotlin Multiplatform (`:shared`) |
| Architecture | MVVM (`ViewModel`, `StateFlow`) | MVVM (`ObservableObject`, Swift Concurrency) | Pure Kotlin domain rules & validation |
| Local Storage | Room `2.7.0` (v3), DataStore `1.1.7`, WorkManager `2.10.0`, Keystore | Encrypted JSON Queue, iOS Keychain | — |
| Backend | Firebase BOM `35.1.0` (`auth`, `firestore`, `ai`, `appcheck`) | `firebase-ios-sdk` `11.10.0` | Shared Firestore DB & `firestore.rules` |
| Maps / GIS / BLE | Fused Location `21.3.0`, OkHttp (CARTO/OSM Tiles, Nominatim, Overpass, OSRM), Android BLE | CoreLocation, MapKit (`MKLocalSearch`, `MKDirections`), CoreBluetooth | Web Mercator math & `0xFE9A` protocol |

---

## 5. Repository Structure

```text
SafeHer/
├── app/                     # Android application (:app — Kotlin + Jetpack Compose)
├── ios/                     # iOS application (Swift + SwiftUI + XcodeGen + XCTests)
├── shared/                  # Kotlin Multiplatform shared module (:shared — commonMain, jvmMain, iosMain, commonTest)
├── firebase/                # Shared Firestore composite indexes & backend notes
├── docs/
│   ├── architecture/        # Overview, data model, BLE 0xFE9A, OFFLINE_ARCHITECTURE.md, SOS_WORKFLOW.md
│   ├── setup/               # Toolchain, build, run & troubleshooting guide
│   ├── testing/             # Testing guide & consolidated QA / production-readiness status
│   └── security/            # SECURITY.md & PRIVACY.md
├── scripts/                 # Build helpers, Firestore rules test suite & optional monorepo script
├── .github/workflows/       # Android CI, Android Release & iOS CI workflows
├── gradle/wrapper/          # Gradle 9.3.1 wrapper
├── build.gradle.kts         # Root Gradle configuration
├── settings.gradle.kts      # Includes :shared and :app
├── gradle.properties
├── firebase.json            # Root Firebase CLI & emulator configuration
├── firestore.rules          # Deployed zero-trust Firestore security rules
├── .env.example             # Environment variable template (no secrets)
├── .gitignore
├── LICENSE
└── README.md
```

---

## 6. Prerequisites

- **Android:** Git, OpenJDK 21 (Temurin), Android Studio with Android SDK 36 & Build-Tools 36.x, ADB.
- **iOS (macOS only):** macOS 14+, Xcode 15.4+, XcodeGen (`brew install xcodegen`).
- **Firebase Rules Testing (optional):** Node.js 20+ and `firebase-tools`.

---

## 7. Installation Instructions

```bash
git clone <repository-url>
cd SafeHer
```

1. Place your Firebase Android config at `app/google-services.json` (template: `app/google-services.json.example`).
2. Place your Firebase iOS config at `ios/SafeHer/Resources/GoogleService-Info.plist` (template: `ios/GoogleService-Info.plist.example`).
3. Never commit real Firebase configs, `.env`, or signing keystores (`.gitignore` excludes them).

---

## 8. How to Run Android

```bash
chmod +x ./gradlew
./gradlew :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Or open the repository root in **Android Studio**, wait for Gradle sync (`:shared` + `:app`), and run on an Android device (API 24+).

---

## 9. How to Run iOS

On **macOS**:

```bash
cd ios
xcodegen generate
open SafeHer.xcodeproj
```

Select your Apple Developer signing team in Xcode, let SwiftPM resolve `firebase-ios-sdk` `11.10.0`, and run on an iOS 17+ Simulator or physical iPhone.

---

## 10. Firebase Setup

Both platforms connect to the shared named Firestore database:
`ai-studio-android-safeher-fa01a0d7-fde8-4d80-bfee-972a3cc38b99`

1. In **Firebase Console → Authentication → Sign-in method**, enable **Email/Password** manually before testing live sign-up/login.
2. Deploy security rules and indexes:
   ```bash
   firebase deploy --only firestore:rules,firestore:indexes
   ```

See [`docs/security/SECURITY.md`](docs/security/SECURITY.md), [`docs/security/PRIVACY.md`](docs/security/PRIVACY.md), [`docs/architecture/OFFLINE_ARCHITECTURE.md`](docs/architecture/OFFLINE_ARCHITECTURE.md), and [`docs/architecture/SOS_WORKFLOW.md`](docs/architecture/SOS_WORKFLOW.md) for full details.

---

## 11. Testing Instructions

```bash
# 1. Shared KMP unit tests
./gradlew :shared:jvmTest

# 2. Android pure-JVM unit tests (10 suites)
./gradlew :app:testDebugUnitTest \
  --tests "com.example.ExampleUnitTest" \
  --tests "com.example.AuthRepositoryTest" \
  --tests "com.example.EmailPasswordAuthTest" \
  --tests "com.example.SecurityHardeningTest" \
  --tests "com.example.PerformanceAndResilienceTest" \
  --tests "com.example.SafeHerQaSuiteTest" \
  --tests "com.example.SafeHerSecurityAuditTest" \
  --tests "com.example.DuressPinAndBleRelayTest" \
  --tests "com.example.OfflineMapAndSyncTest" \
  --tests "com.example.RealMapAndHeatmapTest"

# 3. Firebase Firestore security rules emulator tests
firebase emulators:exec --only firestore "node --test scripts/firestore.test.js"

# 4. iOS unit tests (macOS only)
cd ios && xcodegen generate && xcodebuild test -project SafeHer.xcodeproj -scheme SafeHer \
  -destination 'platform=iOS Simulator,name=iPhone 16' CODE_SIGNING_ALLOWED=NO
```

See [`docs/testing/qa-and-status.md`](docs/testing/qa-and-status.md) for current automated vs. physical-device status.

---

## 12. Build, APK Download & Production Release Instructions

### Download Automated Debug APK from GitHub Actions

1. Push code to the `main` branch.
2. Open the GitHub repository.
3. Navigate to **Actions**.
4. Open the latest successful **Android Build & Debug APK** workflow.
5. Scroll to **Artifacts**.
6. Download **`SafeHer-Android-Debug-APK`**.
7. Extract the downloaded ZIP (`app-debug.apk`).
8. Install the APK on an Android device (or via `adb install -r app-debug.apk`).

### Download Signed Production Release APK / AAB from GitHub Releases

1. Open the GitHub repository → **Releases**.
2. Select the desired version tag (e.g., `v1.0.1`).
3. Download **`SafeHer-v<version>-release.apk`** for Android device installation or **`SafeHer-v<version>-release.aab`** for Google Play Console upload.
4. Verify the published SHA-256 checksum before installing.

### Production Signing Key Setup & Required GitHub Secrets

Generate one permanent upload keystore locally (keep it private and backed up securely — **never commit it to Git**):

```bash
keytool -genkeypair -v \
  -keystore safeher-upload-key.jks \
  -alias upload \
  -keyalg RSA -keysize 2048 -validity 10000

# Base64-encode for GitHub Secret ANDROID_KEYSTORE_BASE64
base64 -w 0 safeher-upload-key.jks
```

Configure these **GitHub Repository Secrets** (**Settings → Secrets and variables → Actions**):

| Secret | Required For | Purpose |
|---|---|---|
| `ANDROID_KEYSTORE_BASE64` | Production Release | Base64-encoded permanent `.jks` upload keystore |
| `ANDROID_KEYSTORE_PASSWORD` | Production Release | Keystore password (`STORE_PASSWORD`) |
| `ANDROID_KEY_ALIAS` | Production Release | Must be `upload` (matches `app/build.gradle.kts`) |
| `ANDROID_KEY_PASSWORD` | Production Release | Key password (`KEY_PASSWORD`) |
| `GOOGLE_SERVICES_JSON_B64` | Production Release (optional for Debug CI) | Base64-encoded real `app/google-services.json` |

### Release Versioning & Publishing

- Baseline version lives in `gradle.properties` (`safeher.versionCode=1`, `safeher.versionName=1.0.0`) and is read by `app/build.gradle.kts`.
- Increment `safeher.versionCode` strictly for every published release and follow semantic versioning for `safeher.versionName`.
- To run a signed release: open **Actions → Android Signed Production Release → Run workflow**, supply `version_name` (e.g., `1.0.1`), strictly higher `version_code` (e.g., `2`), release notes, and check `publish_release` only when ready to publish.

### Local Build Commands

```bash
# Android Debug APK -> app/build/outputs/apk/debug/app-debug.apk
bash scripts/build-debug.sh

# Android Signed Release APK / AAB (requires external keystore env vars)
KEYSTORE_PATH=/path/to/upload.jks STORE_PASSWORD=... KEY_PASSWORD=... bash scripts/build-release.sh apk
KEYSTORE_PATH=/path/to/upload.jks STORE_PASSWORD=... KEY_PASSWORD=... bash scripts/build-release.sh aab

# Shared KMP iOS XCFramework (macOS only)
./gradlew :shared:assembleSafeHerSharedXCFramework
```

Detailed setup, CI download links, and troubleshooting: [`docs/setup/build-and-run.md`](docs/setup/build-and-run.md).

---

## 13. Current Release Status & Store Preparation Docs

- **Store Publication Status:** **`NOT READY`** (requires manual Firebase Console Email/Password enablement, physical Android & iOS field QA, macOS/Xcode build & archive, and permanent release signing credentials).
- **Internal Android Debug Beta Status:** **`READY WITH LIMITATIONS`** (automated `:shared:jvmTest`, 9 Android JVM test suites, Firestore Emulator rules tests, and Android Debug/Release compilation + LintVital pass).

| Document | Purpose |
|---|---|
| [`docs/testing/RELEASE_READINESS.md`](docs/testing/RELEASE_READINESS.md) | Complete end-to-end testing & production readiness report |
| [`docs/release/RELEASE_AUDIT.md`](docs/release/RELEASE_AUDIT.md) | Android, iOS & Firebase release audit (`PASS` / `NEEDS FIX` / `BLOCKED` / `NOT VERIFIED`) |
| [`docs/release/ANDROID_RELEASE_GUIDE.md`](docs/release/ANDROID_RELEASE_GUIDE.md) | Permanent upload keystore, signed AAB build & Google Play Console checklist |
| [`docs/release/IOS_RELEASE_GUIDE.md`](docs/release/IOS_RELEASE_GUIDE.md) | macOS XcodeGen, signing, TestFlight & App Store Connect checklist |
| [`docs/release/STORE_PRIVACY_DISCLOSURES.md`](docs/release/STORE_PRIVACY_DISCLOSURES.md) | Google Play Data Safety, Apple App Privacy, Privacy Policy & Terms drafts |
| [`docs/release/BETA_TESTING_GUIDE.md`](docs/release/BETA_TESTING_GUIDE.md) | Internal beta distribution & 10-point physical device QA checklist |
| [`docs/release/MONITORING_AND_ROLLBACK.md`](docs/release/MONITORING_AND_ROLLBACK.md) | Crash telemetry status, staged rollout thresholds & rollback plan |
| [`docs/release/KNOWN_LIMITATIONS.md`](docs/release/KNOWN_LIMITATIONS.md) | Verified technical, SOS delivery, and platform parity limitations |


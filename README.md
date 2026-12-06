# SafeHer — Offline-First Women's Safety Android Application

**SafeHer** is a native Android personal safety application built with **Kotlin**, **Jetpack Compose (Material 3)**, **Room**, and **Firebase** (Authentication, Cloud Firestore, App Check, and Firebase AI Logic). It is designed around an **offline-first architecture** so core emergency tools—SOS dispatch intents, GPS safety navigation, local AES-256-GCM evidence encryption, and peer-to-peer mesh packet queueing—remain usable when mobile data drops.

---

## Problem Statement & Objectives

Personal safety apps often fail precisely when users need them most: inside low-signal basements, during late-night commutes, or when an attacker tries to cancel an alert or tamper with recorded evidence.

SafeHer addresses these failure modes with five concrete engineering goals:
1. **Zero-signal resilience**: Queue SOS incidents locally in Room, broadcast compact BLE / Wi-Fi Direct mesh packets, and auto-sync to Firestore once connectivity returns.
2. **Immediate emergency reach**: One-tap and shake/voice SOS triggers, direct `112` emergency dialer intent, and pre-filled guardian SMS dispatch.
3. **Tamper-evident local evidence**: Encrypt recorded audio and locked photo/video files locally with AES-256-GCM and record SHA-256 checksums.
4. **Safer route decision support**: Score and compare routes using time-of-day, lighting, nearby police/hospital safe zones, and journey check-in timers.
5. **Zero-trust security defaults**: Mandatory email verification, salted PBKDF2-HMAC-SHA256 6-digit Safety PIN, per-account brute-force backoff, App Check, and owner-scoped Firestore security rules.

---

## Feature Status Matrix

This matrix reflects the **actual verified state** of the codebase (no unimplemented claims):

| Feature Area | Status | Implementation Summary |
|---|---|---|
| Email/Password Auth + Verification Gate | **Implemented** | Firebase Auth (`EmailPasswordAuthHelper`), mandatory email verification check, brute-force backoff (`AuthBruteForceProtector`) |
| 6-Digit Safety PIN & Vault Lock | **Implemented** | Salted PBKDF2-HMAC-SHA256 hashing (`CredentialHasher`), Android Keystore field encryption (`KeystoreFieldEncryptor`), biometric toggle preference |
| SOS Command Center | **Implemented** | Hold/tap SOS trigger, countdown, shake detection, voice distress keyword cue, silent mode, `112` dialer intent, guardian SMS intent |
| Offline SOS Queue & Mesh Protocol | **Implemented** | Room store-and-forward queue (`SafeHerDatabase`), compact BLE/Wi-Fi Direct packet framing (`OfflineSosMeshProtocol`, `OfflineMeshController`) |
| Safe Route Navigator & Journey Timer | **Implemented** | FusedLocationProvider GPS, custom offline-first Compose vector map canvas, India/Gandhinagar safe-zone directory, route comparison & check-in timer |
| AES-256-GCM Evidence Vault | **Implemented** | Local encrypted audio recording + Photo Picker image/video locking (`EvidenceVaultCrypto`, `MediaUploadValidator`), SHA-256 digest & export share |
| 24x7 AI Safety Assistant | **Implemented** | Firebase AI Logic (`Firebase.ai` Gemini) guarded by App Check + `DependencyCircuitBreaker`, with offline safety-guide fallback & TTS readout |
| Trusted Guardians (up to 5) | **Implemented** | Local + Firestore synced emergency contacts with priority order, one-tap call/SMS, and live-location sharing toggle |
| Community Alerts & Volunteers | **Implemented** | Authenticated Firestore reads/writes for `/community_reports` and `/volunteers` with input sanitization |
| Multilingual & Accessible UI | **Implemented** | English, Hindi (`हिन्दी`), and Gujarati (`ગુજરાતી`), Light/Dark/High-Contrast Material 3 themes, Poppins & Inter fonts |
| Background Foreground SOS Daemon | **Partially Implemented** | Hardware monitors run while app is active; persistent background foreground service is not yet added |
| Cloud Encrypted Media Blob Storage | **Planned** | Evidence files stay encrypted locally on-device; only metadata + SHA-256 checksums sync to Firestore (Firebase Storage not integrated) |
| Remote Push Notifications (FCM) | **Planned** | Alerts use local UI banners & Firestore snapshot listeners; Firebase Cloud Messaging is not integrated |
| Live Interactive Google Maps Tiles | **Planned** | Uses an offline-first Compose vector map canvas + GPS + cached directory instead of Google Maps SDK |

For a deeper breakdown, see [docs/FEATURES.md](docs/FEATURES.md).

---

## Architecture Overview

SafeHer uses an **MVVM + Offline-First Repository** architecture with single-responsibility modules under `app/src/main/java/com/example/`:

```mermaid
flowchart TB
    UI["Jetpack Compose Material 3 UI\n(ui/screens, ui/components, ui/theme)"]
    VM["SafeHerViewModel\n(StateFlow + OptimisticStateOverlay)"]
    AUTH["EmailPasswordAuthHelper\n(Firebase Auth)"]
    CORE["Core Security & Hardware Services\n(PBKDF2, AES-256-GCM, AppCheck, Mesh,\nCircuitBreaker, Validators, Sensors, TTS)"]
    LOCAL["Local Offline Layer\n(Room DB, DataStore Prefs,\nIndiaSafetyDirectory)"]
    CLOUD["Cloud Repository\n(SafeHerCloudRepository +\nFirestoreErrorHandler)"]
    FB["Firebase Backend\n(Auth, Named Firestore DB,\nApp Check, Firebase AI Logic)"]

    UI --> VM
    VM --> AUTH
    VM --> CORE
    VM --> LOCAL
    VM --> CLOUD
    AUTH --> FB
    CORE --> FB
    CLOUD --> FB
```

See [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) for the full folder tree, package map, and data-flow rules.

---

## Screenshots

Place real Android Emulator or device screenshots in `screenshots/` and link them via [docs/SCREENSHOTS.md](docs/SCREENSHOTS.md). No fabricated screenshots are committed to this repository.

---

## Requirements & Toolchain

| Requirement | Verified Project Version / Value |
|---|---|
| **IDE** | Android Studio Ladybug / Meerkat (or newer) |
| **JDK** | **JDK 17 or JDK 21** (required to run Gradle 9.3.1 / AGP 9.1.1; bytecode target is Java 11) |
| **Gradle Wrapper** | `9.3.1` (`gradle/wrapper/gradle-wrapper.properties`) |
| **Android Gradle Plugin** | `9.1.1` |
| **Kotlin** | `2.4.21` (with KSP `2.3.14` and Compose compiler plugin) |
| **Android SDK** | `compileSdk = 36` (`minorApiLevel = 1`), `targetSdk = 36`, `minSdk = 24` (Android 7.0+) |
| **Application ID** | `com.aistudio.safeher.vxqrmk` (namespace: `com.example`) |
| **Firebase Services** | Firebase Auth (Email/Password), Cloud Firestore (named DB), App Check, Firebase AI Logic |

---

## Quick Start & Installation

### 1. Clone the Repository
```bash
git clone https://github.com/<your-org>/SafeHer.git
cd SafeHer
```

### 2. Configure Firebase
1. Copy `app/google-services.json.example` to `app/google-services.json` (or replace with the file downloaded from your Firebase Console for package `com.aistudio.safeher.vxqrmk`).
2. Enable **Email/Password** sign-in in Firebase Authentication.
3. Provision Cloud Firestore and deploy `firestore.rules`.
4. Enable **Firebase AI Logic** and **Firebase App Check** (Debug provider for emulators, Play Integrity/reCAPTCHA for production).

Full step-by-step instructions are in [docs/FIREBASE_SETUP.md](docs/FIREBASE_SETUP.md).

### 3. Generate a Local Debug Keystore (if missing)
`app/build.gradle.kts` signs debug builds with `${rootDir}/debug.keystore` (`storepass/keypass: android`, alias `androiddebugkey`):
```bash
keytool -genkeypair -keystore debug.keystore -storepass android \
  -alias androiddebugkey -keypass android -keyalg RSA -keysize 2048 \
  -validity 10000 -dname "CN=Android Debug,O=Android,C=US"
```

### 4. Open in Android Studio or Build from Terminal
- **Android Studio**: Open the root directory → let Gradle sync → select an API 24–36 emulator or device → click **Run**.
- **Terminal (Linux / macOS)**:
  ```bash
  chmod +x ./gradlew
  ./gradlew :app:assembleDebug
  ```
  > **Windows note**: This repository ships the POSIX `./gradlew` wrapper script without `gradlew.bat`. On Windows, either run Gradle from Android Studio's integrated terminal/UI, use WSL2, or install Gradle 9.3.1 and run `gradle` directly.

---

## Terminal Commands

| Task | Command |
|---|---|
| Build Debug APK | `./gradlew :app:assembleDebug` (or `./scripts/build-debug.sh`) |
| Install Debug APK on connected device | `./gradlew :app:installDebug` |
| Run JVM unit test suites | `./gradlew :app:testDebugUnitTest --tests "com.example.ExampleUnitTest" --tests "com.example.SecurityHardeningTest" --tests "com.example.PerformanceAndResilienceTest" --tests "com.example.SafeHerQaSuiteTest"` |
| Clean build outputs | `./gradlew clean` (or `./scripts/clean-project.sh`) |
| Build signed Release APK | `KEYSTORE_PATH=... STORE_PASSWORD=... KEY_PASSWORD=... ./scripts/build-release.sh apk` |
| Build signed Release AAB | `KEYSTORE_PATH=... STORE_PASSWORD=... KEY_PASSWORD=... ./scripts/build-release.sh aab` |

Debug APK output path: `app/build/outputs/apk/debug/app-debug.apk`.
See [docs/BUILD_GUIDE.md](docs/BUILD_GUIDE.md) for signing environment variables and release hardening steps.

---

## Documentation Index

- [docs/INSTALLATION.md](docs/INSTALLATION.md) — Local environment setup, SDK & keystore preparation
- [docs/FIREBASE_SETUP.md](docs/FIREBASE_SETUP.md) — Firebase Auth, named Firestore DB, rules deployment, App Check & API key restriction audit
- [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) — Module layout, state management, offline sync & security boundaries
- [docs/DEVELOPMENT.md](docs/DEVELOPMENT.md) — Coding standards, Compose conventions, adding screens & running tests
- [docs/BUILD_GUIDE.md](docs/BUILD_GUIDE.md) — Debug APK, signed Release APK/AAB, and CI pipeline details
- [docs/FEATURES.md](docs/FEATURES.md) — Detailed inventory of implemented, partial, and planned capabilities
- [docs/TROUBLESHOOTING.md](docs/TROUBLESHOOTING.md) — Fixes for SDK 36, JDK mismatch, keystore, App Check, and Robolectric issues
- [docs/SCREENSHOTS.md](docs/SCREENSHOTS.md) — Screenshot capture guide and placeholder index
- [SECURITY.md](SECURITY.md) — Security architecture, credential policy, and vulnerability disclosure
- [CONTRIBUTING.md](CONTRIBUTING.md) — Contribution workflow and PR verification checklist
- [CHANGELOG.md](CHANGELOG.md) — Release history

---

## License

Licensed under the [MIT License](LICENSE).

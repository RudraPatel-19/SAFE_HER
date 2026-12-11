# SafeHer

**SafeHer** is a native **Android** (primary platform) and **iOS** women's personal safety application built with **Kotlin / Jetpack Compose**, **SwiftUI**, a **Kotlin Multiplatform (`shared/`)** domain module, and **Firebase**.

---

## Project Overview

SafeHer delivers real-time emergency response, proactive safety navigation, and encrypted incident evidence protection:

- **Emergency SOS & Dual PINs:** Cancelable SOS flow with GPS coordinate capture, guardian push dispatch, and device-local Normal & Duress PINs (never persisted to Firestore).
- **Safe Route Navigation (Default Safe Areas):** Interactive Google Maps (Android) / MapKit (iOS) view centered on the user's current location showing nearby safety zones (green/yellow-orange/red/grey insufficient-data overlays), emergency services (police, hospitals, fire stations, verified safe places), community safety reports, and safest-vs-shortest route comparison.
- **Encrypted Evidence Vault (Local + Cloud):** Device-local AES-256-GCM encrypted vault (Android Keystore-backed) with optional encrypted cloud synchronization for audio recordings, photos, and emergency location breadcrumbs.
- **Offline Resilience:** Local Room/offline emergency queue and peer-to-peer Bluetooth Low Energy emergency relay (`0xFE9A`) when cellular connectivity is unavailable.
- **Cross-Platform Authentication:** Native Google Sign-In (Jetpack Credential Manager on Android), Sign in with Apple (iOS), and Email/Password authentication backed by Firebase Auth and App Check.
- **Multilingual Support:** English, Hindi, and Gujarati.

---

## Technology Stack

| Layer | Technology |
| --- | --- |
| **Android (Primary)** | Kotlin, Jetpack Compose (Material 3), Navigation Compose, ViewModel / StateFlow, Room, DataStore, Google Maps SDK, Play Services Location, Credential Manager |
| **iOS** | Swift 5.9+, SwiftUI, MapKit, CoreLocation, CoreBluetooth, XcodeGen (`ios/project.yml`), Swift Package Manager |
| **Shared Logic** | Kotlin Multiplatform (`shared/` JVM + iOS targets) for schema contracts, emergency lifecycle, and design tokens |
| **Backend & Cloud** | Firebase Authentication, Cloud Firestore (named database), Firebase App Check, Cloud Storage, Cloud Functions v2 (TypeScript / Node 20), Firebase AI Logic |
| **CI/CD** | GitHub Actions (`android-build.yml`, `android-release.yml`, `ios-build.yml`, `ios-release.yml`, `security-scan.yml`) |

---

## Folder Structure

```text
SAFE_HER/
├── app/                     # Native Android app (Kotlin + Jetpack Compose)
│   ├── src/main/java/       # UI screens, ViewModels, repositories, crypto & mesh engines
│   ├── src/main/res/        # Resources, strings, drawables, firebase_applet_config.xml
│   ├── src/test/java/       # JVM & Robolectric unit tests
│   └── google-services.json.example
├── shared/                  # Kotlin Multiplatform shared schema, rules & JVM tests
├── ios/                     # Native iOS app (SwiftUI + XcodeGen + XCTest)
│   ├── project.yml          # XcodeGen project specification
│   ├── SafeHer/             # SwiftUI views, repositories, Core/Firebase & Resources/Info.plist
│   ├── SafeHerTests/        # XCTest unit test suite
│   └── GoogleService-Info.plist.example
├── firebase/                # Cloud Functions v2, Storage rules & Firestore indexes
├── firestore.rules          # Zero-trust Firestore security rules (emulator-tested)
├── firebase.json            # Firebase CLI config (named Firestore DB, emulator ports)
├── gradle/libs.versions.toml # Centralized Gradle Version Catalog
├── docs/
│   ├── public/              # Public setup, privacy & security contact guides
│   ├── internal/            # Operator runbooks (placeholders only)
│   └── download/            # Static device-detecting download portal
├── scripts/                 # Testing, verification & release helper scripts
└── .github/workflows/       # GitHub Actions CI/CD & security hygiene workflows
```

---

## Android Installation, Build & Run

### Prerequisites

- **JDK 21** (Temurin / OpenJDK 21)
- **Android SDK:** `platforms;android-36.1`, `build-tools;36.0.0`, `platform-tools`
- **Android Studio** (Meerkat or newer) or CLI Gradle wrapper (`./gradlew`)

### Local Setup

1. Clone the repository and copy environment templates:
   - Copy `app/google-services.json.example` to `app/google-services.json` and replace placeholder values with your Firebase Android configuration (do **not** commit real `app/google-services.json`).
   - Copy `.env.example` to `.env` if supplying local third-party keys such as `MAPS_API_KEY`.
2. Ensure `app/src/main/res/values/firebase_applet_config.xml` specifies your `<FIRESTORE_DATABASE_ID>` matching `firebase.json`.

### Build & Test Commands

```bash
# Run shared KMP JVM tests, Android unit/Robolectric tests, and build the Debug APK
./gradlew :shared:jvmTest :app:testDebugUnitTest :app:assembleDebug --stacktrace

# Build Android Release APK and AAB (requires signing env vars or release keystore)
./gradlew :app:assembleRelease :app:bundleRelease --stacktrace
```

Debug APK output: `app/build/outputs/apk/debug/app-debug.apk`.

---

## Firebase Configuration

SafeHer uses a **single Firebase project** and a **named Cloud Firestore database** (`<FIRESTORE_DATABASE_ID>`) shared across Android, iOS, Shared KMP, and Cloud Functions. The client never falls back to `(default)`.

| Component | Configuration File / Override |
| --- | --- |
| **Firebase CLI & Rules** | `firebase.json` (`firestore[0].database`) and `firestore.rules` |
| **Android** | `app/google-services.json` (gitignored) + `app/src/main/res/values/firebase_applet_config.xml` (`firestore_database_id`) |
| **Shared KMP Contract** | `shared/src/commonMain/kotlin/com/safeher/shared/firebase/FirebaseSchemaContract.kt` (`FIRESTORE_DATABASE_ID`) |
| **iOS** | `ios/SafeHer/Resources/GoogleService-Info.plist` (gitignored) + `SafeHerFirestoreDatabaseID` in `ios/SafeHer/Resources/Info.plist` |
| **Cloud Functions** | `firebase/functions/src/fcmDispatcher.ts` (overridable via `SAFEHER_FIRESTORE_DATABASE_ID` env var) |

> **Security note:** Never commit real `app/google-services.json`, `ios/SafeHer/Resources/GoogleService-Info.plist`, keystores, `.p12` certificates, `.mobileprovision` files, or `.env` files to Git. Keep raw internal project and database IDs out of public Markdown docs.

---

## iOS Build Instructions

### Prerequisites (macOS)

- **macOS 15+** with **Xcode 16.x**
- **XcodeGen** (`brew install xcodegen`)
- Optional: copy `ios/GoogleService-Info.plist.example` to `ios/SafeHer/Resources/GoogleService-Info.plist` with your Firebase iOS app credentials.

### Generate Project, Build & Test

```bash
cd ios
xcodegen generate

# Unsigned iOS Simulator build + unit tests
xcodebuild test \
  -project SafeHer.xcodeproj \
  -scheme SafeHer \
  -destination 'platform=iOS Simulator,name=iPhone 16' \
  CODE_SIGNING_ALLOWED=NO \
  CODE_SIGNING_REQUIRED=NO \
  CODE_SIGN_IDENTITY=""
```

---

## GitHub Actions Workflows

All CI/CD workflows live in `.github/workflows/`:

| Workflow | File | Purpose |
| --- | --- | --- |
| **Android Build & Debug APK** | `.github/workflows/android-build.yml` | Installs JDK 21 + Android SDK `36.1` / Build-Tools `36.0.0`, caches Gradle & Robolectric, runs `:shared:jvmTest` and `:app:testDebugUnitTest`, builds & verifies `app-debug.apk`, and uploads both the APK and unit test reports as artifacts. |
| **Android Signed Release** | `.github/workflows/android-release.yml` | Manual (`workflow_dispatch`) or tag-triggered (`v*`) release build producing signed Release APK + AAB with `apksigner` / `jarsigner` / `aapt2` verification and SHA-256 checksums. |
| **iOS CI Build & Unit Tests** | `.github/workflows/ios-build.yml` | macOS runner (`macos-15`, Xcode 16.x) running `xcodegen generate`, SPM resolution, unsigned Simulator build, and `SafeHerTests` XCTest suite. |
| **iOS Release Archive & IPA** | `.github/workflows/ios-release.yml` | macOS runner performing signed App Store / Ad-Hoc `.xcarchive` + `.ipa` export when signing secrets are configured, or clearly labeled unsigned validation archive when signing secrets are absent. |
| **Security & Confidentiality Hygiene** | `.github/workflows/security-scan.yml` | Runs secret & tracked-credential checks, public doc leak guards, GitHub Actions expression/permission lint, Gradle/Node dependency hygiene checks, and `scripts/testing/download-portal.test.js`. |

---

## Required GitHub Secrets

Configure these under **Repository Settings → Secrets and variables → Actions**:

| Secret | Used By | Required? | Purpose |
| --- | --- | --- | --- |
| `ANDROID_GOOGLE_SERVICES_JSON_B64` | `android-build.yml`, `android-release.yml` | Optional for CI debug (falls back to `.example`); **Required** for production release | Base64-encoded `app/google-services.json` |
| `ANDROID_KEYSTORE_BASE64` | `android-release.yml` | **Required** for signed Android release | Base64-encoded JKS/PKCS12 release upload keystore |
| `ANDROID_KEYSTORE_PASSWORD` | `android-release.yml` | **Required** for signed Android release | Release keystore password |
| `ANDROID_KEY_ALIAS` | `android-release.yml` | **Required** for signed Android release | Release signing key alias |
| `ANDROID_KEY_PASSWORD` | `android-release.yml` | **Required** for signed Android release | Release signing key password |
| `IOS_GOOGLE_SERVICE_INFO_PLIST_B64` | `ios-build.yml`, `ios-release.yml` | Optional for CI simulator; **Required** for production iOS release | Base64-encoded `GoogleService-Info.plist` |
| `IOS_SIGNING_CERTIFICATE_P12_B64` | `ios-release.yml` | **Required** for signed `.ipa` export | Base64-encoded Apple Distribution `.p12` certificate |
| `IOS_SIGNING_CERTIFICATE_PASSWORD` | `ios-release.yml` | **Required** for signed `.ipa` export | Password for the `.p12` certificate |
| `IOS_PROVISIONING_PROFILE_B64` | `ios-release.yml` | **Required** for signed `.ipa` export | Base64-encoded `.mobileprovision` profile for `com.safeher.ios.app` |
| `IOS_DEVELOPMENT_TEAM` | `ios-release.yml` | **Required** for signed `.ipa` export | Apple Developer 10-character Team ID |

---

## Additional Documentation

- Public setup guide: [`docs/public/installation.md`](docs/public/installation.md)
- Android development guide: [`docs/public/android-development.md`](docs/public/android-development.md)
- iOS development guide: [`docs/public/ios-development.md`](docs/public/ios-development.md)
- Privacy overview: [`docs/public/privacy-overview.md`](docs/public/privacy-overview.md)
- Security & vulnerability reporting: [`.github/SECURITY.md`](.github/SECURITY.md)

## License

Licensed under the terms in [`LICENSE`](LICENSE).

# SafeHer

**SafeHer** is a native **Android** (primary platform) and **iOS** women's personal safety application built with **Kotlin / Jetpack Compose**, **SwiftUI**, a **Kotlin Multiplatform (`shared/`)** domain module, **Firebase Authentication**, and **Supabase PostgreSQL + Storage + Realtime**.

---

## Project Overview

SafeHer delivers real-time emergency response, proactive safety navigation, and encrypted incident evidence protection:

- **Emergency SOS & Dual PINs:** Cancelable SOS flow with GPS coordinate capture, guardian dispatch via `emergency_events` / `emergency_recipients`, Realtime status updates, and device-local Normal & Duress PINs (never uploaded to the cloud).
- **Safe Route Navigation (Default Safe Areas):** Interactive Google Maps (Android) / MapKit (iOS) view centered on the user's current location showing nearby safety zones, verified `safe_places`, community `danger_reports`, saved routes, live `journeys` / `journey_locations`, and safest-vs-shortest route comparison.
- **Encrypted Evidence Vault (Local + Supabase Storage):** Device-local AES-256-GCM encrypted vault (Android Keystore-backed) with optional encrypted upload into private Supabase Storage buckets (`profile-photos`, `incident-images`, `incident-videos`, `voice-recordings`, `sos-evidence`) tracked via `media_metadata` and `incident_media`.
- **Offline Resilience:** Local Room database (`pending_sync_operations`, offline SOS packets, offline reports) + Bluetooth Low Energy emergency relay (`0xFE9A`) that queues actions offline and flushes to Supabase when connectivity returns.
- **Cross-Platform Authentication:** Native Google Sign-In (Jetpack Credential Manager on Android), Sign in with Apple (iOS), and Email/Password authentication backed by **Firebase Auth** (sole identity provider) integrated with **Supabase Third-Party Auth**.
- **Multilingual Support:** English, Hindi, and Gujarati.

---

## Technology Stack

| Layer | Technology |
| --- | --- |
| **Android (Primary)** | Kotlin, Jetpack Compose (Material 3), Navigation Compose, ViewModel / StateFlow, Room, DataStore, WorkManager, Google Maps SDK, Play Services Location, Credential Manager |
| **iOS** | Swift 5.9+, SwiftUI, MapKit, CoreLocation, CoreBluetooth, XcodeGen (`ios/project.yml`), Swift Package Manager (`supabase-swift`) |
| **Shared Logic** | Kotlin Multiplatform (`shared/` JVM + iOS targets) for schema contracts, emergency lifecycle, and design tokens |
| **Authentication** | Firebase Authentication (Email/Password, Google Sign-In, Password Reset) + Firebase Auth Blocking Function (`supabase_role_claim.js`) + Firebase App Check |
| **Database, Storage & Realtime** | Supabase PostgreSQL (17 relational tables + RLS), Supabase Storage (5 private buckets with owner-UID RLS), Supabase Realtime (`postgresChangeFlow`), Firebase AI Logic |
| **CI/CD** | GitHub Actions (`android-build.yml`, `android-release.yml`, `ios-build.yml`, `ios-release.yml`, `security-scan.yml`) |

---

## Folder Structure

```text
SAFE_HER/
├── app/                     # Native Android app (Kotlin + Jetpack Compose)
│   ├── src/main/java/       # UI screens, ViewModels, Room entities, Supabase repositories, crypto & mesh engines
│   ├── src/main/res/        # Resources, strings, drawables, firebase_applet_config.xml
│   ├── src/test/java/       # JVM & Robolectric unit tests
│   └── google-services.json.example
├── shared/                  # Kotlin Multiplatform shared schema, rules & JVM tests
├── ios/                     # Native iOS app (SwiftUI + XcodeGen + XCTest)
│   ├── project.yml          # XcodeGen project specification
│   ├── SafeHer/             # SwiftUI views, repositories, Core/Firebase & Resources/Info.plist
│   ├── SafeHerTests/        # XCTest unit test suite
│   └── GoogleService-Info.plist.example
├── supabase/                # Production Supabase SQL migrations, RLS policies & seed scripts
│   ├── migrations/          # Schema, private Storage buckets, and Realtime publication migrations
│   ├── policies/            # Standalone RLS audit & verification script
│   ├── seed/                # Curated verified safe places seed data
│   └── README.md            # Supabase setup & verification runbook
├── firebase/                # Firebase Cloud Functions (including Supabase custom role claim blocking function)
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

1. Clone the repository and configure credentials outside source control:
   - Copy `app/google-services.json.example` to `app/google-services.json` and populate your Firebase Android configuration (do **not** commit real `app/google-services.json`).
   - Copy `.env.example` to `.env` (or configure the **Secrets panel in AI Studio**) with:
     - `SUPABASE_URL` (`https://<project-ref>.supabase.co`)
     - `SUPABASE_PUBLISHABLE_KEY` (client publishable key only — **never** place `SUPABASE_SECRET_KEY` or `service_role` in mobile source files or `.env` for client builds)
     - `MAPS_API_KEY`
2. Ensure Firebase Auth + Supabase SQL migrations are applied (see below).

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

SafeHer uses **Firebase Authentication** as the sole identity provider across Android, iOS, and Supabase PostgreSQL. Cloud Firestore and Firebase Cloud Storage are not used.

| Component | Configuration File / Purpose |
| --- | --- |
| **Firebase Blocking Function** | `firebase/functions/supabase_role_claim.js` injects `{ "role": "authenticated" }` into Firebase ID tokens so Supabase RLS accepts verified Firebase JWTs |
| **Android Auth Config** | `app/google-services.json` (gitignored) + Google Sign-In via Jetpack Credential Manager |
| **Supabase Client Bridge** | `app/src/main/java/com/example/data/supabase/SafeHerSupabaseClient.kt` attaches fresh Firebase ID tokens to every PostgREST, Storage, and Realtime call |
| **iOS Auth Config** | `ios/SafeHer/Resources/GoogleService-Info.plist` (gitignored) + `SafeHerSupabaseURL` / `SafeHerSupabasePublishableKey` in `Info.plist` |

> **Security note:** Never commit real `app/google-services.json`, `ios/SafeHer/Resources/GoogleService-Info.plist`, keystores, `.p12` certificates, `.mobileprovision` files, Supabase secret keys, or `.env` files to Git. Keep raw internal project IDs out of public Markdown docs.

---

## Supabase PostgreSQL, Storage & Realtime Setup

All database schema, Row Level Security (RLS), private storage buckets, and Realtime publications live in `supabase/`:

1. **Configure Firebase Third-Party Auth in Supabase Dashboard:**
   - Open **Authentication -> Third-Party Auth -> Add Integration -> Firebase Auth** and enter your Firebase Project ID.
   - Deploy `firebase/functions/supabase_role_claim.js` so Firebase ID tokens carry `{ "role": "authenticated" }`.
2. **Apply SQL Migrations (SQL Editor or Supabase CLI):**
   - **Supabase CLI:**
     ```bash
     supabase link --project-ref <project-ref>
     supabase db push
     ```
   - **Supabase SQL Editor (in order):**
     1. `supabase/migrations/20261211000001_safeher_firebase_auth_schema_and_rls.sql`
     2. `supabase/migrations/20261211000002_complete_safeher_tables_and_storage.sql`
     3. `supabase/migrations/20261211000003_realtime_publication_and_health.sql`
     4. Optional curated safe places: `supabase/seed/safe_places_seed.sql`
     5. RLS verification pass: `supabase/policies/rls_policies.sql`
3. **Verify in Supabase Dashboard & Android App:**
   - **Table Editor:** Confirm all 17 core relational tables (`user_profiles`, `user_settings`, `guardians`, `emergency_events`, `emergency_recipients`, `incident_reports`, `incident_media`, `safe_places`, `danger_reports`, `journeys`, `journey_locations`, `saved_routes`, `notifications`, `device_tokens`, `media_metadata`, `user_consents`, `audit_logs`) exist with RLS enabled.
   - **Storage:** Confirm the 5 private buckets (`profile-photos`, `incident-images`, `incident-videos`, `voice-recordings`, `sos-evidence`) exist with `public = false` and `{firebase_uid}/{record_id}/{unique_filename}` policies.
   - **Multi-Account RLS Verification:** Sign in with two separate Firebase test accounts in SafeHer, verify Account A creates profile/guardian/SOS/evidence rows visible under Account A's `user_id`, and confirm Account B cannot read or mutate Account A's private rows or private Storage objects.
   - **In-App Health Check:** Open **Profile -> Offline Sync Diagnostics -> Verify Cloud Connection** inside SafeHer to confirm live Firebase JWT + Supabase PostgREST + Realtime status.

See [`supabase/README.md`](supabase/README.md) for detailed bucket limits and schema notes.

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
| `SUPABASE_URL` | `android-build.yml`, `android-release.yml` | Optional for offline CI tests; **Required** for cloud release | Supabase project URL (`https://<project-ref>.supabase.co`) |
| `SUPABASE_PUBLISHABLE_KEY` | `android-build.yml`, `android-release.yml` | Optional for offline CI tests; **Required** for cloud release | Supabase client publishable key (never use secret/service-role key) |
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

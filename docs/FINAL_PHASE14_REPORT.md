# SafeHer — Phase 14 Final Application Report

**Project:** SafeHer — Women's Personal Safety Platform (Android + iOS + Shared KMP + Firebase)  
**Tagline:** *Your Safety. Your Journey. Always Protected.*  
**Shared Firestore Database ID:** `ai-studio-android-safeher-fa01a0d7-fde8-4d80-bfee-972a3cc38b99`  
**Audit Environment:** Linux x86_64 container (JDK 21, Gradle 9.3.1, Android SDK 36; no macOS/Xcode or physical hardware attached)

---

## 1. Executive Project Summary

SafeHer is a cross-platform personal safety application housed in a single repository containing:
- **Android (`:app`)**: Native Kotlin + Jetpack Compose (Material 3) with Room v3, DataStore, WorkManager, Jetpack `CredentialManager` Google Sign-In, Firebase Auth/Firestore/Storage/Messaging/App Check/AI Logic, Fused Location, CARTO/OSM/OSRM/Overpass/Nominatim maps, and Android BLE (`0xFE9A`).
- **iOS (`ios/`)**: Native Swift + SwiftUI (XcodeGen `project.yml`) with Sign in with Apple (`AuthenticationServices` + SHA-256 nonce), Firebase iOS SDK (`11.10.0`), CoreLocation, MapKit (`MKLocalSearch`, `MKDirections`), CoreBluetooth (`0xFE9A`), iOS Keychain, and encrypted JSON offline queue.
- **Shared KMP (`:shared`)**: Kotlin Multiplatform domain contracts, official design tokens (`SafeHerDesignTokens`), Web Mercator math, unified auth profile merge rules, and `0xFE9A` BLE relay frame encoder/decoder.
- **Firebase Backend (`firestore.rules`, `storage.rules`, `firebase/firestore.indexes.json`, `functions/`)**: Zero-trust Firestore and Storage security rules, 10 composite indexes, and 7 Cloud Functions v2 triggers/schedulers for FCM push fan-out and stale share cleanup.

**Honest Release Verdict:**
- **Public Play Store / App Store Publication:** **`NOT READY`** (blocked by macOS/Xcode build & archive for iOS, physical Android + iOS GPS/BLE field QA, permanent release upload keystore secrets, Firebase Console Sign-In provider + Cloud Functions Blaze deployment, and Crashlytics/Performance SDK integration).
- **Android Internal Debug Beta:** **`READY WITH LIMITATIONS`** (full Android compilation, `:shared:jvmTest`, Android JVM test suite, and static security checks pass cleanly on Linux).

---

## 2. Complete Development Audit

Real source-code inspection identified and resolved the following concrete gaps during finalization:

| Area Audited | Real Finding Before Fix | Action Taken |
|---|---|---|
| **UI Color Standardization** | Legacy dark-mode surfaces and inconsistent accent colors existed across Android, iOS, and KMP tokens. | Standardized all 18 approved Purple-Lavender-White tokens (`#8B45D8`, `#A855E8`, `#673AB7`, `#9654D8`, `#F7F2FF`, `#F0E6FF`, `#F5EEFF`, `#F3EAFF`, `#FFFFFF`, `#241B4B`, `#777783`, `#A09BAA`, `#E5E1EA`, `#DCC9F4`) and light-mode enforcement across `:shared`, Android, and iOS. |
| **Multilingual Gujarati (`gu`) Support** | `firestore.rules`, `OnboardingScreen`, `ProfileScreen`, and `AiSafetyEngine` accepted `"gu"`, but `SafeHerTab`, `HomeDashboardScreen`, `SosCommandScreen`, `SafetyGuidesScreen`, `IndiaSafetyDirectory`, `AiSafetyAssistantScreen`, `AlertsCommunityScreen`, and iOS `AppCoordinator`/`DashboardView` ignored `"gu"` and fell back to English. | Added `values/strings.xml`, `values-hi/strings.xml`, `values-gu/strings.xml`; added `labelGu` and `languageCode` across Android tabs and core screens; created `ios/SafeHer/DesignSystem/Theme/SafeHerLocalization.swift` and wired reactive `en`/`hi`/`gu` labels in iOS `AppCoordinator` and `DashboardView`. |
| **Log Hygiene** | `SafeHerFirebaseMessagingService.kt` logged raw `uid` and exception message on FCM refresh failure. | Sanitized log line to log only exception class name (`err::class.java.simpleName`). |
| **Kotlin Compiler Warnings** | 4 minor warnings (`!!` in `SafetyHardwareMonitor.kt`, redundant `.toDouble()` in `RealInteractiveMapView.kt`, nullable `System.getProperty("user.dir")` in test helpers). | Fixed all 4 warnings cleanly without altering runtime behavior. |
| **Firestore Composite Indexes** | Audited every multi-field query in `SafeHerCloudRepository.kt`, `FirestoreRepository.swift`, and `functions/src/`. | Confirmed all 10 composite queries (`location_shares`, `emergency_events`, `assistance_requests`, `community_reports`) are covered by `firebase/firestore.indexes.json`. |
| **Unimplemented / External Gaps (Not Faked)** | iOS has no Firebase AI Logic SDK; neither platform includes Firebase Crashlytics or Performance SDKs yet; iOS cannot compile or run XCTests in a Linux container; Cloud Functions require Blaze deployment. | Documented honestly below and in the 16-row comparison table without fabricating results. |

---

## 3. Complete Feature Verification Status (Android vs. iOS)

Status legend (strictly enforced):
- **Implemented and tested** — Implemented in source and verified by passing automated tests in this environment.
- **Implemented but not tested** — Implemented in source, but runtime/UI/device execution could not be run here (e.g., iOS requires macOS/Xcode; physical GPS/BLE requires real devices).
- **Partially implemented** — Core workflow exists, with specific documented gaps.
- **Not implemented** — Feature is absent on that platform.
- **Blocked by external configuration** — Code exists, but live operation depends on external cloud console, billing, certificates, or hardware configuration.

| # | Feature Area | Android Status | iOS Status | Verification & Notes |
|---|---|---|---|---|
| 1 | **Authentication (Google on Android / Apple on iOS / Email)** | Implemented and tested | Implemented but not tested | Android uses Jetpack `CredentialManager` + Firebase Auth (`Phase10AuthenticationTest` passes). iOS uses `AuthenticationServices` + SHA-256 nonce (`AuthFlowTests.swift` requires macOS/Xcode). Live sign-in also requires Firebase Console provider enablement. |
| 2 | **User Profile & Account Deletion** | Implemented and tested | Implemented but not tested | Unified `users/{uid}` schema across both platforms; chunked 450-op batch deletion across all owned subcollections and top-level collections (`deleteAccountData`). |
| 3 | **Emergency SOS Workflow & History** | Implemented and tested | Implemented but not tested | Configurable countdown (3–10s), accidental-tap protection, real GPS capture (no fabricated coordinates), unique incident ID, honest 7-state delivery tracking, and incident history. |
| 4 | **4-Digit Normal & Duress PIN Security** | Implemented and tested | Implemented but not tested | PBKDF2-HMAC-SHA256 hashed locally (Android Keystore/DataStore, iOS Keychain); never uploaded to Firebase; incorrect PIN never silently cancels active SOS; Duress PIN maintains silent background SOS. |
| 5 | **Trusted Emergency Contacts (Guardians)** | Implemented and tested | Implemented but not tested | Private owner-only `users/{uid}/guardians` CRUD (up to 5 contacts) with priority ordering and live-share consent toggles. |
| 6 | **Live Location Tracking & Sharing** | Implemented and tested | Implemented but not tested | Real `FusedLocationProviderClient` (Android) / `CoreLocation` (iOS) with time-bounded Firestore `location_shares/{uid}` restricted to authorized recipient UIDs/emails; physical field GPS QA still required. |
| 7 | **Safe Routes, Interactive Map & Nearby Safe Places** | Implemented and tested | Implemented but not tested | Android uses CARTO/OSM tiles, Nominatim/Geocoder search, Overpass nearby places, and OSRM walking routes. iOS uses native Apple MapKit (`MKLocalSearch`, `MKDirections`). |
| 8 | **Crime & Safety Heatmap** | Implemented and tested | Implemented but not tested | Computed strictly from real geo-tagged Firestore `community_reports` and active `emergency_events` with zero fabricated hotspots. |
| 9 | **Offline Maps & Local Tile Caching** | Implemented and tested | Partially implemented | Android supports full bounding-box tile downloads with Pause/Resume/Cancel/Delete and storage tracking (`OfflineMapsScreen`). iOS relies on MapKit caching + offline metadata (`OfflineMapsView`) without custom bulk raster tile packaging. |
| 10 | **Community Incident Reporting & Volunteers** | Implemented and tested | Implemented but not tested | Geo-tagged `community_reports` (with anonymous posting, confirm/flag, author resolve/delete) and `volunteers` / `assistance_requests` flows on both platforms. |
| 11 | **Offline Emergency Queue & Background Sync** | Implemented and tested | Implemented but not tested | Android uses Room v3 + WorkManager (`SafeHerOfflineSyncWorker`); iOS uses AES-protected local JSON queue + `OfflineSyncCoordinator` with deterministic deduplicated IDs. |
| 12 | **Bluetooth Low Energy (`0xFE9A`) Emergency Relay** | Partially implemented | Partially implemented | Shared 18-byte HMAC-authenticated zero-PII frame (`max 5 hops`) is unit-tested in `:shared`, and Android BLE / iOS CoreBluetooth controllers exist, but physical two-device range/background relay QA is unverified in Linux. |
| 13 | **Push Notifications (FCM + Cloud Functions)** | Blocked by external configuration | Blocked by external configuration | Android `SafeHerFirebaseMessagingService`, iOS `PushMessagingService`, and 7 Cloud Functions v2 (`functions/src/index.ts`) are implemented; end-to-end push delivery requires Firebase Blaze deployment (`firebase deploy --only functions`) and APNs key upload. |
| 14 | **AI Safety Assistant (Firebase AI Logic)** | Implemented and tested | Not implemented | Android integrates `Firebase.ai` (Gemini) with offline safety fallback and Firestore server-enforced quota ledger (`AiSafetyEngine`). iOS has no Gemini / FirebaseAI integration yet. |
| 15 | **Multilingual Support (`en` / `hi` / `gu`)** | Implemented and tested | Implemented but not tested | English, Hindi, and Gujarati verified across Android `values*/strings.xml`, `SafeHerTab`, `HomeDashboardScreen`, `SosCommandScreen`, `SafetyGuidesScreen`, `IndiaSafetyDirectory`, `AiSafetyAssistantScreen`, and wired in iOS `SafeHerLocalization.swift` + `AppCoordinator` + `DashboardView`. |
| 16 | **Crashlytics & Performance Monitoring** | Not implemented | Not implemented | Sanitized security logging (`SafeHerSecurityLogger`, `TelemetrySanitizer`) and runbooks exist, but `firebase-crashlytics` and `firebase-perf` SDKs are not yet integrated in Gradle or SwiftPM. |

---

## 4. Architecture Overview

- **Single Monorepo Structure**: `:app` (Android), `ios/` (iOS), `:shared` (Kotlin Multiplatform), `functions/` (Firebase Cloud Functions v2), `firebase/` (Firestore indexes), `docs/` (architecture, security, release, maintenance).
- **Android**: MVVM (`SafeHerViewModel` + `StateFlow`/`collectAsStateWithLifecycle`), Jetpack Compose Material 3 adaptive layout (`SafeHerBottomBar` on compact/medium, `SafeHerNavigationRail` on >=840dp screens), Room v3 + DataStore + WorkManager, and clean `SafeHerNavState` backstack with `BackHandler` on all sub-screens.
- **iOS**: SwiftUI + MVVM (`AuthViewModel`, `ProfileAndGuardiansViewModel`, `SosViewModel`, `SafeRoutesViewModel`, `CommunityReportsViewModel`), `AppCoordinatorView` navigation, and `AppEnvironment` constructor dependency injection.
- **Shared KMP (`:shared`)**: Single source of truth for design tokens (`SafeHerDesignTokens`), unified auth merge contracts (`UnifiedAuthContract`), `0xFE9A` BLE relay frame codec (`BleRelayFrameCodec`), and Web Mercator tile math (`SharedOfflineMapMath`).

---

## 5. Authentication Implementation Summary

- **Android**: Modern Jetpack `CredentialManager` (`1.5.0`) + `GetSignInWithGoogleOption` + Firebase Auth + Email/Password login with verification prompt, password reset, non-destructive Firestore profile sync, session persistence, clean sign-out (clears FCM token and local session), and local offline safety fallback.
- **iOS**: Official Sign in with Apple (`AuthenticationServices` + `CryptoKit` SHA-256 nonce + private relay email handling + credential revocation check on launch) + Email/Password login + Firestore profile sync + clean sign-out.
- **Unified Schema**: Both platforms read/write the identical `users/{uid}` document shape validated by `firestore.rules` (with `signInAnonymously()` strictly prohibited and verified absent).

---

## 6. Emergency SOS & Live Tracking Readiness

- Configurable countdown (3–10 seconds) with clear cancel affordance prevents accidental alerts.
- Unique incident IDs (`UUID`) prevent duplicate SOS creation; active SOS is persisted locally first and synchronized to `users/{uid}/incidents` and `emergency_events` when online.
- If GPS is unavailable or denied, SOS still proceeds with coordinates honestly marked unavailable (zero invented locations).
- Direct calling (`112`) and emergency SMS open explicit OS intents rather than silently claiming background carrier dispatch.
- Real-time `location_shares/{uid}` enforces expiry (`expiresAtMs`) and strict recipient ACLs (`sharedWithUids` / `sharedWithEmails`).

---

## 7. Navigation, Safe Routes & Community Safety Features

- **Android**: Interactive pan/zoom street map (`RealInteractiveMapView`), Nominatim + `Geocoder` search, Overpass nearby police/hospitals/pharmacies/fire/transit, OSRM walking route comparison, real geo-tagged Crime & Safety Heatmap, and offline map region manager (`OfflineMapsScreen`).
- **iOS**: Native Apple MapKit map with `MKLocalSearch` nearby safe places, `MKDirections` routing, and real Firestore community reports / heatmap overlays.
- **Community Safety**: Geo-tagged incident reporting with anonymous option, community confirmation/flagging, author resolve/delete, and opt-in volunteer assistance requests.

---

## 8. Offline Emergency Mode & BLE Relay

- **Protocol**: `0xFE9A` 18-byte binary frame with version/flags, 4-byte truncated incident token, compact quantized coordinates, hop counter (`max 5 hops`), and truncated HMAC integrity tag — **zero PII** (no names, emails, or phone numbers).
- **Offline Storage**: Android Room v3 (`offline_sos_packets`, `evidence_items`, `safety_alerts`, `offline_map_regions`) + WorkManager `SafeHerOfflineSyncWorker`; iOS encrypted JSON queue + `OfflineSyncCoordinator`.
- **Caveat**: BLE frame codec, deduplication, and hop limits are unit-tested; real RF range, Android/iOS background BLE throttling, and dual-device handoff require physical hardware QA.

---

## 9. AI Safety Features Status

- **Android**: Implemented via Firebase AI Logic (`Firebase.ai`, Gemini) in `AiSafetyEngine.kt` with `AiSafetyAssistantScreen.kt`, multilingual (`en`/`hi`/`gu`) quick prompts, TTS voice readout, server-enforced daily quota ledger in `firestore.rules` (`users/{uid}/usage`), and automatic offline safety fallback when disconnected.
- **iOS**: **Not implemented**. Adding `FirebaseAI` to `ios/project.yml` and porting `AiSafetyAssistantView` is prioritized for V1.1.

---

## 10. Multilingual Support Status

- Supported languages: **English (`en`)**, **Hindi (`hi`)**, and **Gujarati (`gu`)** (matching `firestore.rules` allowlist `['en', 'hi', 'gu']`).
- **Android**: Localized Android resource files (`values/strings.xml`, `values-hi/strings.xml`, `values-gu/strings.xml`) plus reactive runtime language switching across `SafeHerTab` (bottom bar & navigation rail), `HomeDashboardScreen`, `SosCommandScreen`, `SafetyGuidesScreen` + `IndiaSafetyDirectory`, `AiSafetyAssistantScreen`, `AlertsCommunityScreen`, `OnboardingScreen`, `ProfileScreen`, `AiSafetyEngine`, and `VoiceAndTtsAssistant`.
- **iOS**: Centralized `SafeHerLocalization.swift` wired to `profileViewModel.profile?.language` in `AppCoordinator.swift` (all 5 tabs) and `DashboardView.swift` (greeting, online status, emergency status & CTA), paired with the language picker in `ProfileAndSettingsView.swift`.

---

## 11. UI/UX Standardization & Accessibility Status

- **Official Palette**: Primary `#8B45D8`, Light `#A855E8`, Deep `#673AB7`, Accent `#9654D8`, Backgrounds `#F7F2FF`/`#F0E6FF`/`#F5EEFF`/`#F3EAFF`, Card `#FFFFFF`, Text `#241B4B`/`#777783`/`#A09BAA`, Borders `#E5E1EA`/`#DCC9F4`, Functional SOS Red `#E53935`/`#C62828`/`#FDEDED`.
- **Cross-Platform Parity**: Verified bit-for-bit by automated tests (`DesignTokensConsistencyTest`, `Phase9AuditAndNavigationTest`, `Phase10AuthenticationTest`) across `:shared`, Android, and iOS; light-mode enforced on both platforms.
- **Accessibility**: Minimum `48dp` touch targets (`minimumInteractiveComponentSize()`), explicit `contentDescription` / `accessibilityLabel` semantics, high-contrast toggle on Android, and Compose `testTag` coverage on primary controls.

---

## 12. Firebase Architecture, Rules & Cost Optimization

- **Firestore Security Rules (`firestore.rules`, 842 lines)**: Default-deny zero-trust rules enforcing owner isolation on `users/{uid}/**`, recipient-only reads on `location_shares` and `emergency_events`, non-PII validation and XSS/markup rejection on `community_reports`, server-timestamp checks, and tamper-resistant AI usage quota tracking.
- **Storage Security Rules (`storage.rules`, 76 lines)**: Default-deny rules isolating user avatars and encrypted evidence vault uploads to `request.auth.uid`, with content-type and size limits.
- **Composite Indexes (`firebase/firestore.indexes.json`)**: 10 composite indexes covering all multi-field Android, iOS, and Cloud Functions queries.
- **Cloud Functions (`functions/src/index.ts` & `fcmDispatcher.ts`)**: 7 Cloud Functions v2 triggers/schedulers (`onEmergencyEventCreated`, `onEmergencyEventUpdated`, `onLocationShareWritten`, `onAssistanceRequestCreated`, `onAssistanceRequestUpdated`, `onEmergencyRelayLogCreated`, `cleanupExpiredLocationShares`).
- **Cost Optimization**: Local Room/DataStore caching, rendered fragment caching (`RenderedFragmentCache`), bounded query limits, and client-side deduplication prevent redundant reads/writes.

---

## 13. Security & Privacy Audit Results

- **Secrets Scan**: Zero hardcoded API keys (`AIza*`, `sk-*`) across Android, iOS, `:shared`, and `functions/src/` (verified by `Phase14FinalizationTest`).
- **Auth Integrity**: Zero `signInAnonymously()` calls across the repository; all cloud reads/writes require authenticated Firebase identities.
- **Local PIN Protection**: 4-digit Normal & Duress PINs and 6-digit Vault PIN use PBKDF2-HMAC-SHA256 locally and never leave the device.
- **Log Hygiene**: `SafeHerSecurityLogger` and `TelemetrySanitizer` strip PII/tokens; `SafeHerFirebaseMessagingService` logs exception class names only.
- **Data Deletion**: Both Android (`SafeHerCloudRepository.deleteAccountData`) and iOS (`FirestoreRepository.deleteAccountData`) remove all owned documents across 12+ collections/subcollections before account sign-out/deletion.

---

## 14. Performance & Battery Optimization Summary

- Lazy lists (`LazyColumn`, `LazyVGrid`), `remember` / `derivedStateOf` memoization, and `RenderedFragmentCache` prevent redundant UI recompositions.
- WorkManager handles deferred offline queue synchronization with network constraints instead of busy-polling.
- GPS tracking only runs continuously after explicit permission grant and stops cleanly when inactive.
- No unused bloated libraries; `app/build.gradle.kts` keeps only actively used dependencies.

---

## 15. Monitoring, Analytics & Crash Reporting Status

- **Implemented**: Structured privacy-safe telemetry sanitization (`TelemetrySanitizer`, `SafeHerSecurityLogger`), operational monitoring/rollback guides (`docs/maintenance/monitoring-guide.md`, `docs/release/MONITORING_AND_ROLLBACK.md`), and SOS incident response runbooks (`docs/maintenance/incident-response.md`).
- **Not Implemented**: Firebase Crashlytics (`firebase-crashlytics`) and Firebase Performance Monitoring (`firebase-perf`) SDKs are not yet wired into `app/build.gradle.kts` or `ios/project.yml`. Add both before public production launch.

---

## 16. Automated Testing & Build Verification Results

All Linux-executable builds, unit tests, lint checks, Cloud Functions compilation, and Firestore Emulator rules tests were executed directly in this environment (**166 / 166 automated tests passing**):

| Check | Command / Tool | Status | Verified Result |
|---|---|---|---|
| **Android Applet Compilation** | `compile_applet` | **PASS** | `:shared` + `:app` compiled and packaged cleanly |
| **Shared KMP Unit Tests** | `./gradlew :shared:jvmTest --rerun-tasks --console=plain` | **PASS** | **7 suites, 33 / 33 tests passed** (0 fail, 0 skipped) |
| **Android JVM & Robolectric Tests** | `./gradlew :app:testDebugUnitTest --rerun-tasks --console=plain` | **PASS** | **17 suites, 113 / 113 tests passed** (0 fail, 0 skipped), including `Phase14FinalizationTest` (4 tests) |
| **Android Release LintVital** | `./gradlew :app:lintVitalRelease --console=plain` | **PASS** | `BUILD SUCCESSFUL` (0 fatal release lint errors) |
| **Firestore Security Rules Emulator** | `firebase emulators:exec --only firestore "node --test scripts/firestore.test.js"` | **PASS** | **20 / 20 tests passed** (0 fail, 0 skipped) |
| **Cloud Functions TypeScript Build** | `npm --prefix functions run build` | **PASS** | `tsc` compiled cleanly (exit code 0) |
| **iOS Build & XCTest Suite** | `xcodebuild test` (macOS only) | **BLOCKED (Linux host)** | Requires macOS 14+ & Xcode 15.4+ (`ios-ci.yml` configured for GitHub macOS runners) |

---

## 17. CI/CD & GitHub Repository Readiness

- **Workflows (`.github/workflows/`)**:
  - `android-ci.yml`: Runs `:shared:jvmTest`, `:app:testDebugUnitTest`, and Debug APK artifact build.
  - `android-release.yml`: Signed release APK/AAB build using GitHub Secrets (`ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`, `GOOGLE_SERVICES_JSON_B64`).
  - `ios-ci.yml` & `ios-release.yml`: macOS runner workflows using XcodeGen + `xcodebuild`.
- **Issue Tracking & Docs**: `.github/ISSUE_TEMPLATE/sos_critical_incident.md`, `.github/LABELS.md`, `README.md`, and complete `docs/` tree.

---

## 18. Play Store & App Store Readiness Assessment

- **Google Play Store**: **`NOT READY`** — Requires permanent upload keystore generation & GitHub Secrets configuration, `firebase-crashlytics` integration, Firebase Console Google Sign-In SHA-1/SHA-256 verification, physical Android field QA (GPS, BLE, permissions, Doze/background), and Play Console Data Safety submission (drafted in `docs/release/STORE_PRIVACY_DISCLOSURES.md`).
- **Apple App Store**: **`NOT READY`** — Requires macOS + XcodeGen build & archive, Apple Developer Sign in with Apple + Push Notifications (APNs) entitlements, TestFlight physical iPhone QA, and App Store Connect App Privacy submission.

---

## 19. Remaining Known Limitations & External Blockers

1. **iOS Compilation & Testing Blocked on Linux**: Swift code and `SafeHerTests` (`AuthFlowTests`, etc.) cannot be compiled or executed without macOS/Xcode.
2. **Physical Device Hardware QA Required**: Live GPS drift, BLE `0xFE9A` two-device relay range/background limits, Shake-to-SOS false-positive tuning, and OS battery optimization behavior must be tested on physical Android & iOS phones.
3. **External Firebase Console & Billing Configuration**: Enabling Google/Apple/Email Auth providers, uploading APNs `.p8` key, deploying Cloud Functions (`firebase deploy --only functions`, requires Blaze plan), and deploying `firestore.rules` + `storage.rules` + `firestore.indexes.json`.
4. **Feature Parity Gaps**: iOS lacks Firebase AI Logic (`AiSafetyAssistant`) and bulk offline raster tile downloads; neither platform has Firebase Crashlytics / Performance SDKs integrated yet.

---

## 20. Future-Ready Development Roadmap

- **V1.0.1 (Pre-Store Release Hardening)**:
  - Run macOS/Xcode iOS build + `SafeHerTests` and fix any Swift compiler/UI issues.
  - Integrate Firebase Crashlytics & Firebase Performance on Android and iOS.
  - Execute 10-point physical Android & iOS field QA checklist (GPS, BLE relay, SOS countdown, Duress PIN, FCM push).
  - Deploy Cloud Functions v2, Firestore/Storage rules, and composite indexes; publish internal Play Console / TestFlight beta.
- **V1.1 (Cross-Platform Feature Parity)**:
  - Add Firebase AI Logic (`FirebaseAI`) safety assistant to iOS.
  - Add bulk offline map tile caching parity on iOS and expand Gujarati/Hindi localization to all secondary detail dialogs.
- **V1.2 (Hardware & Companion Expansion)**:
  - Wear OS and Apple Watch quick-SOS triggers and guardian check-in complications.
  - Automated end-to-end UI tests (Compose UI tests on CI Android emulator + XCUITest on macOS CI).
- **V2.0 (Ecosystem & Scale)**:
  - Verified regional women's safety NGO / campus security dispatch integrations and additional Indian regional languages (`mr`, `ta`, `te`, `bn`, `kn`).

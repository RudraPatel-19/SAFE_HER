# SafeHer iOS Development Audit

**Audit Date:** 2026-12-08  
**Target Platform:** Native iOS (Swift, SwiftUI, MVVM, Swift Concurrency, iOS 17.0+)  
**Backend Target:** Existing shared Firebase project + named Cloud Firestore database  
**Named Firestore Database ID:** `ai-studio-android-safeher-fa01a0d7-fde8-4d80-bfee-972a3cc38b99`

---

## 1. Repository Layout Reality Check

- The Android application currently lives at the repository root (`app/`, `build.gradle.kts`, `settings.gradle.kts`, `gradle/`), with Firebase rules and blueprint files at root (`firestore.rules`, `firebase.json`, `firebase-blueprint.json`).
- Per **Rule 1 (Protect the Android application)**, zero Android source files, Gradle scripts, manifests, or Firebase rules were modified, moved, or deleted during iOS development.
- All native iOS application code, tests, XcodeGen specification, and plist templates reside exclusively under `ios/`.

---

## 2. Pre-Audit State of Existing `ios/` Scaffold

Before this implementation pass, `ios/` contained only 5 starter files:
1. `ios/README.md` — High-level overview of BLE + Keychain scaffolding.
2. `ios/SafeHer/SafeHerApp.swift` — Minimal placeholder SwiftUI screen showing static status text.
3. `ios/SafeHer/CoreBluetoothRelayService.swift` — Wire-compatible 18-byte `0xFE9A` packet codec and minimal `CBCentralManager`/`CBPeripheralManager` stub.
4. `ios/SafeHer/KeychainPinStore.swift` — PBKDF2-HMAC-SHA256 + Keychain 4-digit Normal/Duress PIN store (with a force-unwrap on `ptr.baseAddress!` and in-memory-only lockout state).
5. `ios/SafeHerTests/BleFrameCodecTests.swift` — Single unit test file for the BLE frame codec.

### Critical Gaps Identified in Initial Scaffold
- **No Firebase Integration:** No `FirebaseApp.configure()`, no explicit named Firestore database binding (`ai-studio-android-safeher-fa01a0d7-fde8-4d80-bfee-972a3cc38b99`), no `GoogleService-Info.plist.example`, and no App Check / configuration validation.
- **No Xcode Project / SPM Configuration:** No `project.yml` (XcodeGen) or `Package.swift`, no `Info.plist` with iOS privacy usage descriptions (`NSLocationWhenInUseUsageDescription`, `NSBluetoothAlwaysUsageDescription`, etc.).
- **No Authentication Layer:** No Email/Password sign-up, sign-in, email verification flow, password reset, auth session persistence, or ID token refresh after verification.
- **No Firestore Data Layer:** None of the 10 Android Firestore collections were modeled or wired to Firestore repositories.
- **No Offline Queue or Sync:** No local protected queue for offline SOS incidents, `emergency_events`, or retry/deduplication on reconnect.
- **No Native iOS Services:** Missing `CLLocationManager` wrapper, `MapKit` search/routing service, `UNUserNotificationCenter` notification service, and `NWPathMonitor` connectivity monitor.
- **No User Flows or UI:** Missing Splash, Onboarding, Authentication, Email Verification, 5-tab navigation shell, Dashboard, Profile, Emergency Contacts, SOS + Normal/Duress PIN verification sheet, Safe Routes, Safe Places, Community Reports, Offline Emergency & BLE Relay console, and Settings.

---

## 3. Android-to-iOS Firestore Schema & Security Rules Alignment

Verified directly against `/app/src/main/java/com/example/data/cloud/FirestoreModels.kt`, `/app/src/main/java/com/example/data/cloud/SafeHerCloudRepository.kt`, `/firebase-blueprint.json`, and `/firestore.rules`:

| # | Collection Path | Required Fields & Rules Constraints | iOS Implementation Notes |
|---|---|---|---|
| 1 | `users/{uid}` | `userId`, `fullName`, `email`, `createdAt`, `updatedAt`; optional profile/safety toggles (`language` in `en\|hi\|gu`, `trustedDevicesCount` 0..20, no HTML/markup). | Full read/write via `FirestoreRepository` for authenticated owner only. |
| 2 | `users/{uid}/guardians/{guardianId}` | `name`, `phone`, `relation`, `priority` (1..10), `verified`, `liveShareEnabled`, `inviteStatus` (`INVITED\|VERIFIED\|PENDING`), `createdAt`, `updatedAt`. | `liveShareEnabled` is a user preference only—does NOT grant guardian cross-user Firestore reads. UI clearly distinguishes saved contact vs verified SafeHer account. |
| 3 | `users/{uid}/incidents/{incidentId}` | `triggerType`, `status` (`ACTIVE\|RESOLVED\|CANCELLED`), `silentMode`, `latitude`, `longitude`, `locationLabel`, `deliveryStatus` (`QUEUED_OFFLINE\|RELAYED_MESH\|SYNCED_CLOUD\|DELIVERED`), `meshHops` (0..50), `createdAt`, `updatedAt`. Terminal-locked once `RESOLVED`/`CANCELLED`. | Owner CRUD (except delete) with terminal-status guard and server timestamps. |
| 4 | `users/{uid}/journeys/{journeyId}` | `originLabel`, `destinationLabel`, `routeType` (`SAFEST_LIT\|BALANCED\|MAIN_ROAD\|SHORTEST\|FASTEST`), `etaMinutes` (1..600), `checkInMinutes` (1..120), `status`, `sharedWithGuardians`, `autoSosEnabled`, `missedCheckIns` (0..50), `createdAt`, `updatedAt`. | **Excluded locally computed field:** `safetyScore` (`@Exclude` on Android) is **never** written to Firestore by iOS. |
| 5 | `users/{uid}/evidence/{evidenceId}` | `mediaType` (`AUDIO\|PHOTO\|VIDEO`), `title`, `encrypted`, `checksum`, `latitude`, `longitude`, `locationLabel`, `localFileName` (`^[a-zA-Z0-9._\-]+$`), `createdAt`, `updatedAt`. | Modeled and typed cleanly; filename validated against regex before write. |
| 6 | `users/{uid}/usage/{yyyy-MM-dd}` | `dayKey`, `aiRequestsCount` (1..30), `lastRequestAt`, `updatedAt`. Delete forbidden by rules. | Typed model preserved for cross-platform compatibility; iOS does not fake AI calls. |
| 7 | `community_reports/{reportId}` | `authorUid`, `visibility` (`COMMUNITY`), `anonymous`, `reporterLabel`, `category`, `severity`, `locationLabel`, `mapX` (0..1), `mapY` (0..1), `description` (3..600 chars), `hasEvidencePhoto`, `status` (creates as `OPEN`), `createdAt`, `updatedAt`. | Queries strictly filter `whereField("visibility", isEqualTo: "COMMUNITY")` to satisfy `firestore.rules`. Requires verified email for writes. |
| 8 | `volunteers/{volunteerId}` | `userId`, `visibility` (`PUBLIC`), `displayName`, `areaLabel`, `available`, `radiusKm` (1..25), `skills`, `verificationStatus` (creates as `SELF_REGISTERED`), `createdAt`, `updatedAt`. | Queries strictly filter `whereField("visibility", isEqualTo: "PUBLIC")`. |
| 9 | `emergency_events/{incidentId}` | `incidentId`, `userId`, `createdAt`, `updatedAt`, `emergencyType` (`NORMAL\|DURESS`), `status` (`ACTIVE\|RESOLVED\|CANCELLED`), `location` (exact 4-key map: `latitude`, `longitude`, `label`, `available`), `locationAccuracy` (-1..50000), `relayStatus` (`NONE\|QUEUED_OFFLINE\|ADVERTISING_BLE\|RELAYED\|SYNCED`). | **Strict Rule 4 Compliance:** iOS treats `emergency_events` as **owner write-only** (ZERO client-side reads). Never writes PINs or PIN hashes. |
| 10 | `emergency_relay_logs/{relayLogId}` | `incidentId`, `relayUserId`, `relayDeviceReference`, `receivedAt`, optional `forwardedAt`, `relayStatus` (`DETECTED\|ACCEPTED\|FORWARDED\|SYNCED_CLOUD`), `hopCount` (0..10). | Used by BLE relay forwarding when online and opted in. |

---

## 4. Security & Privacy Audit Findings

1. **Keychain PIN Store Hardening:**
   - Replaced the unsafe force-unwrap (`ptr.baseAddress!`) in `KeychainPinStore.swift` with safe optional binding.
   - Persisted lockout timestamp and failure count in Keychain so closing/reopening the app cannot reset brute-force throttling.
   - Added Keychain-backed discreet active session state (`normal` vs `duress` + `incidentId`) so Duress Mode persists safely without exposing plaintext PINs in `UserDefaults`, logs, or Firestore.
2. **Email Verification Enforcement:**
   - `firestore.rules` requires `request.auth.token.email_verified == true` for all `email`/`password` provider writes.
   - iOS `AuthRepository` explicitly provides `sendEmailVerification()`, `reloadAndRefreshVerificationStatus()` (calling both `user.reload()` and `user.getIDTokenResult(forcingRefresh: true)` so Firestore security rules immediately observe the updated `email_verified` claim), and gates cloud writes cleanly with actionable UI feedback when unverified.
3. **Anti-Enumeration & Input Validation:**
   - Login errors map to generic user-facing messages (`"Invalid email or password."`) without leaking account existence.
   - `InputValidator` mirrors Android `SecurityInputValidator` (rejecting HTML/script tags, `javascript:` URIs, unsafe characters, and enforcing password complexity).
4. **BLE Privacy & iOS Platform Limits:**
   - No personal names, phone numbers, coordinates, or PINs are ever included in the 18-byte `0xFE9A` payload.
   - iOS `CoreBluetooth` strictly restricts `CBAdvertisementDataServiceDataKey` in background peripheral mode and throttles background scanning. The UI and docs explicitly disclose that BLE relay on iOS is **foreground-first** and opt-in.
5. **No Secrets in Git:**
   - Real `GoogleService-Info.plist` is excluded from Git (`.gitignore` already ignores it or must be verified; template lives at `ios/GoogleService-Info.plist.example`). No hardcoded Firebase API keys exist in Swift code.

---

## 5. Build Environment Limitations (Transparent Disclosure)

- This workspace runs on **Linux (`4.19.0-gvisor`)** with **no macOS, no Xcode, no `swiftc`, and no iOS Simulator**.
- Therefore:
  - Swift code, `project.yml`, `Info.plist`, and XCTest suites are authored carefully and statically audited on Linux.
  - **No Swift compilation, SPM resolution, or XCTest execution could be run in this container.**
  - All iOS features must be compiled, tested (`xcodebuild test`), and verified on macOS with Xcode 15.4+ / 16+ and real iPhones (especially CoreBluetooth & CoreLocation).

---

## 6. Phased Implementation Plan

- **Phase 1 (Foundation & Firebase):** `project.yml`, `Info.plist`, `GoogleService-Info.plist.example`, `SafeHerFirebaseConfig`, `SafeHerTheme`, `InputValidator`, `KeychainPinStore`, `NetworkMonitorService`, `OfflineEmergencyStore`.
- **Phase 2 (Auth & Onboarding):** `AuthRepository`, `AuthViewModel`, `SplashView`, `OnboardingView`, `AuthView`, `EmailVerificationView`.
- **Phase 3 (Data & Profile):** `FirestoreModels`, `FirestoreRepository`, `ProfileAndGuardiansViewModel`, `DashboardView`, `ProfileView`, `EmergencyContactsView`, `SettingsView`.
- **Phase 4 (SOS, Duress PIN & Offline Sync):** `LocationService`, `NotificationService`, `OfflineSyncCoordinator`, `SosViewModel`, `SosView`, `PinEntrySheet`.
- **Phase 5 (MapKit Routes, Safe Places & Community):** `MapRoutingService`, `SafeRoutesViewModel`, `SafeRoutesView`, `SafePlacesView`, `CommunityReportsViewModel`, `CommunityReportsView`.
- **Phase 6 (BLE Relay, Tests & Documentation):** `CoreBluetoothRelayService`, `OfflineAndBluetoothViewModel`, `OfflineEmergencyView`, expanded `SafeHerTests`, updated `ios/README.md` and repository README.

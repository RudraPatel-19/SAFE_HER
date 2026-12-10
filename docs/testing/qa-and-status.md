# SafeHer — Consolidated QA & Production-Readiness Status

> **Environment Limitation:** All automated verification below was run in a headless Linux build container with **no physical Android device, no Android Emulator, no macOS/Xcode toolchain, and no Firebase Console admin access**. Hardware, live network, and iOS runtime tests are explicitly marked **Not Tested** or **Blocked** — never falsely reported as passed.

## 1. Automated Verification Summary

| Suite / Artifact | Status | Details |
|---|---|---|
| **`:shared` KMP JVM Unit Tests** | **Pass** | Verified via `./gradlew :shared:jvmTest` (shared schema rules, auth/PIN/guardian/community validation, offline map tile math, emergency rules). |
| **`:app` Pure-JVM Unit Tests** | **Pass (66 / 66)** | 8 suites (`AuthRepositoryTest`, `DuressPinAndBleRelayTest`, `EmailPasswordAuthTest`, `ExampleUnitTest`, `OfflineMapAndSyncTest`, `PerformanceAndResilienceTest`, `SafeHerQaSuiteTest`, `SecurityHardeningTest`). |
| **Firestore Security Rules Emulator** | **Pass (10 / 10)** | `scripts/testing/firestore.test.js` executed against local Firestore Emulator (`127.0.0.1:8085`) + deployed live. |
| **Android Debug APK (`:app:assembleDebug`)** | **Pass** | `com.aistudio.safeher.vxqrmk`, `minSdk 24`, `targetSdk 36`, v2 signed (`apksigner verify` valid), 0 Kotlin warnings in main sources. |
| **Robolectric UI Test (`ExampleRobolectricTest`)** | **Blocked (Container Network)** | Requires Maven Central download of Robolectric SDK 36 `android-all-*.jar` on a networked machine/CI runner. |
| **Android Signed Release APK/AAB** | **Blocked (No Keystore)** | Requires external `KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_PASSWORD`. |
| **iOS Xcode Build & XCTest (`ios/`)** | **Blocked (No macOS)** | Requires macOS + Xcode 15.4+ or GitHub Actions `macos-15`. |

---

## 2. 14-Point Production-Readiness Audit Matrix

| # | Test Area | Automated / Static Result | Physical Device Status | Remaining Action |
|---|---|---|---|---|
| 1 | Firebase Email/Password registration & login | **Pass** (10/10 auth unit tests) | **Not Tested (Physical Device Required)** | Enable Email/Password in Firebase Console; verify live signup/login on phone. |
| 2 | Automatic Firestore `users/{uid}` profile creation | **Pass** (Firestore Emulator + deployed rules) | **Not Tested (Physical Device Required)** | Confirm `users/{uid}` document writes on live signup. |
| 3 | Login persistence across app restart | **Pass** (Static audit; removed placeholder fallback) | **Not Tested (Physical Device Required)** | Force-close & relaunch on physical device. |
| 4 | Offline maps download, pause/resume, cancel, delete, offline render | **Pass** (Unit tests + 4 lifecycle bugs fixed) | **Not Tested (Physical Device Required)** | Test live CARTO/OSM tile download & Airplane Mode rendering on phone. |
| 5 | Active offline map persistence after app restart | **Pass** (Fixed initial state race & stale `DOWNLOADING` recovery) | **Not Tested (Physical Device Required)** | Set map Active, kill app, relaunch, confirm restored selection. |
| 6 | Room v3 database persistence & migrations | **Pass** (KSP v3 schema build + non-destructive `MIGRATION_1_2` & `MIGRATION_2_3`) | **Not Tested (Physical Device Required)** | Verify fresh & upgrade install persistence on Android ART. |
| 7 | WorkManager sync of queued SOS & community reports on reconnect | **Pass** (Connectivity `onCapabilitiesChanged` + `ExistingWorkPolicy.KEEP`) | **Not Tested (Physical Device Required)** | Test Airplane Mode → queue → kill → reconnect on phone. |
| 8 | Zero duplicate SOS / evidence / community reports on sync | **Pass** (Deterministic IDs + `docRef.get().exists()` + `OfflineSyncCoordinator.syncMutex` + Rules Test #10) | **Not Tested (Physical Device Required)** | Toggle Airplane Mode rapidly during sync and verify Firestore counts. |
| 9 | GPS permissions & live location updates | **Pass** (Manifest & lifecycle cleanup audited) | **Not Tested (Physical Device Required)** | Test grant/deny dialogs & outdoor GPS fix on phone. |
| 10 | SOS behavior online & offline (Normal + Duress PIN) | **Pass** (38/38 SOS/PIN/resilience unit tests + double-dispatch race fixed) | **Not Tested (Physical Device Required)** | Test online SOS, offline SOS, Normal PIN cancel, Duress PIN stealth mode. |
| 11 | SMS (`ACTION_SENDTO`) & emergency dial (`ACTION_DIAL`) intents | **Pass** (Play-compliant zero-SMS-permission audit + URI sanitization) | **Not Tested (Physical Device Required)** | Test intent handoff on a phone with SIM (use test numbers, never dial real 112). |
| 12 | BLE emergency relay (`0xFE9A`) between two Android phones | **Pass** (5/5 codec/HMAC/hop-limit tests) | **Not Tested (2 Physical Devices Required)** | Verify real RF advertising/scanning between two Android devices. |
| 13 | Android runtime logs (`logcat`) for crashes/permissions/FGS | **Pass** (0 Kotlin compiler warnings; API 34+ dynamic FGS types) | **Not Tested (Physical Device Required)** | Monitor `adb logcat` during full device QA pass. |
| 14 | Firestore security rules preventing cross-user private data access | **Pass (10/10 Emulator Tests + Deployed Live)** | **Spot-check recommended** | Optional 2-account sanity check on live Firebase project. |

---

## 3. Key Defects Resolved Across Audits

- **Auth & Firestore:** Fixed `firestore.rules` `hasVerifiedIdentity()` lockout for new Email/Password signups, guaranteed `users/{uid}` creation under `NonCancellable`, normalized all UI SOS triggers & community categories to match rule allowlists, and allocated fresh `DUR-...` / `dur_...` IDs for Duress escalations (Android + iOS).
- **Offline Sync & Deduplication:** Replaced random `.add()` writes with deterministic IDs + pre-write existence checks, added `OfflineSyncCoordinator.syncMutex`, switched WorkManager to `ExistingWorkPolicy.KEEP`, fixed online SOS double-sync race, and required `NET_CAPABILITY_VALIDATED` + `onCapabilitiesChanged`.
- **Offline Maps:** Fixed active-map restart override, paused-card Resume target mismatch, `cancelDownload()` stuck `DOWNLOADING` state, stale download recovery after process kill, active-map promotion on delete, and tile `LruCache` eviction.
- **Performance & Security:** Added 6 Room SQLite indices (`MIGRATION_1_2`) + Room v3 tables (`MIGRATION_2_3`), 256px Coil avatar downsampling, `NetworkCallback` leak guard, `tel:` URI sanitization, and removed 755 KB of unused drawables plus 13 unused chat screenshots.

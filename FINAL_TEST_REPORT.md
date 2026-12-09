# SafeHer — Final Android App Test & Quality Assurance Report

**Application:** SafeHer — Women Safety Mobile Application  
**Package / Application ID:** `com.aistudio.safeher.vxqrmk`  
**Version:** `1.0` (`versionCode = 1`)  
**SDK Targets:** `minSdk = 24`, `targetSdk = 36`, `compileSdk = 36` (`minorApiLevel = 1`)  
**Toolchain:** Gradle `9.3.1` · AGP `9.1.1` · Kotlin `2.4.21` · OpenJDK Temurin `21.0.13.1` · Build-Tools `36.0.0` · Firebase BOM `35.1.0` · Room `2.7.0` (v3) · WorkManager `2.10.0` · OkHttp `4.12.0`  
**Environment Constraint:** Cloud Linux build container — **no Android Emulator or physical Android device is attached**. All Kotlin compilation, KSP/Room v3 codegen, pure-JVM unit tests, Firestore Security Rules Emulator tests, rule deployment, and APK signing/badging checks were executed directly. All live network, Firebase Auth Console round-trips, GPS, BLE, and hardware UI flows remain **Not Tested — Physical Device Required**.

---

## 1. Executive QA Status Summary

| Module | Automated / Static Status | Device / Runtime Status | Overall Status | Notes |
|---|---|---|---|---|
| **Authentication (Email/Password + Profile Creation)** | **Pass** (10/10 unit tests in `AuthRepositoryTest` + `EmailPasswordAuthTest`, 11/11 in `SecurityHardeningTest`) | **Not Tested** (requires physical device + Firebase Console Email/Password enabled) | **Partial — Unit & Rules Pass / Live Auth Pending** | Repaired all 5 root causes blocking Email/Password signup & Firestore profile writes. **Prerequisite:** Enable Email/Password provider in Firebase Console (AI Studio provisioning enables Google Sign-In only). |
| **Firebase Firestore Rules** | **Pass** (**9/9** Firestore Emulator rules tests passed; deployed via `DeployRules`) | **Not Tested** (live device CRUD) | **Pass (Emulator + Deployed) / Live Device Pending** | Newly registered Email/Password users (`email_verified == false`) can now create/read/update their own `users/{uid}` profile and subcollections while strict owner isolation, schema validation, and terminal state locking remain enforced. |
| **Offline Maps & Local Viewer** | **Pass** (**5/5** unit tests in `OfflineMapAndSyncTest` + clean Compose/Room v3 build) | **Not Tested** (live CARTO/OSM HTTPS download & GPS marker require device) | **Partial — Unit & Build Pass / Device Pending** | Real OkHttp PNG tile downloader (`filesDir/offline_maps/<regionId>/<z>/<x>/<y>.png`), Nominatim + offline Indian cities catalog search, Pause/Resume/Cancel/Delete, active map switching, `StatFs` storage readout, and local tile viewer. |
| **Offline Mode & WorkManager Sync** | **Pass** (Room v3 `MIGRATION_2_3`, `SafeHerOfflineSyncWorker`, `OfflineSosMeshProtocol`, BLE relay tests passed) | **Not Tested** (airplane-mode reconnect & background sync require device) | **Partial — Unit & Build Pass / Device Pending** | Added `OfflineCommunityReportEntity` & `OfflineMapRegionEntity`, non-destructive Room migration 2→3, and `SafeHerOfflineSyncWorker` with `NetworkType.CONNECTED` + exponential backoff. |
| **SOS & Duress PIN** | **Pass** (unit + regression + Firestore rules tests passed) | **Not Tested** (physical hardware required) | **Partial — Unit & Rules Pass / Device Pending** | Trigger normalization, honest 4-stage delivery confirmation, atomic double-tap guard, PBKDF2-HMAC-SHA256 Normal/Duress PIN, and BLE `0xFE9A` relay codec verified on JVM. |
| **Emergency Contacts & Community Reports** | **Pass** (unit tests + Firestore rules passed) | **Not Tested** (physical device required) | **Partial — Unit & Rules Pass / Device Pending** | Owner-only guardian CRUD, category normalization, and offline queueing for community reports with WorkManager sync. |
| **UI / UX & Navigation** | **Pass** (clean Compose compilation, Material 3 `#B57EDC`/`#DCC6F5`/`#8E5BBE`/`#FFFFFF`/`#E53935` palette, `BackHandler` & `testTag`s) | **Fail (Robolectric offline env)** / **Not Tested (device)** | **Fail (Robolectric Env) / Device Pending** | Wired `OfflineMapsScreen` into Home, Safe Route Navigator, Offline Emergency Mode, and Profile; added Clear Cached Data & optional Email Verification in Profile. `ExampleRobolectricTest` fails in container due to blocked Maven Central HTTP download for Robolectric SDK 36. |
| **Android Build & APK** | **Debug APK: Pass** (`aapt2` + `apksigner` v2 verified) · **Release Signing: Blocked (no upload keystore)** | **Ready for ADB sideload** | **Pass (Debug) / Blocked (Release Keystore)** | `app-debug.apk` built cleanly (`31,010,487` bytes, SHA-256 verified, valid v2 signature). |

---

## 2. Critical & Functional Repairs Implemented in This Pass

### 2.1 Firebase Authentication & Firestore Profile Creation Repair (5 Root Causes Fixed)
1. **`firestore.rules` (`hasVerifiedIdentity()`):** Previously required `request.auth.token.email_verified == true`, causing immediate `PERMISSION_DENIED` on every Firestore read/write for newly created Email/Password accounts. Updated to `return isSignedIn();` while preserving all owner-only path locks, field allowlists, schema checks, and terminal state immutability. Deployed live via `fax.DeployRules`.
2. **`SafeHerCloudRepository.kt` (`requireUserId()` & `ensureUserProfile()`):** Removed client-side `!user.isEmailVerified` lockout exception and hardened `ensureUserProfile()` with `executeGuarded`, input validation, and placeholder name/phone backfill.
3. **`AuthRepository.kt` & `AuthAndPinScreens.kt`:** Added `onCreateProfile` callback inside `register()` executed under `NonCancellable` so `users/{uid}` is persisted to Firestore during registration before entering Home. Added `onAuthInFlightChange(Boolean)` so `MainActivity` waits for profile save to finish.
4. **`MainActivity.kt`:** Removed the hard `EmailVerificationRequiredScreen` lockout that trapped new Email/Password accounts immediately after signup. Moved email verification to an optional, non-blocking action inside `ProfileScreen`.
5. **`SecurityInputValidator.kt` & `EmailPasswordAuthHelper.kt`:** Updated password validation to a practical standard (minimum 8 characters with at least one letter and one digit, still blocking known breached passwords) and added explicit `ClassifiedAuthErrorKind.EMAIL_ALREADY_IN_USE` (`"This email is already registered. Please sign in or use Forgot Password."`).

### 2.2 Real Offline Maps Download & Local Map Viewer
- **`OfflineMapTileMath.kt`:** Pure-Kotlin Web Mercator (EPSG:3857) tile math, radius bounding boxes, download planner with `MAX_TILES_PER_REGION = 420` auto-zoom scaling, size estimation, path-safe region ID slugging, and a 15-region offline-searchable Indian cities/districts catalog (`OfflineMapCatalog`).
- **`OfflineMapManager.kt`:** Real HTTPS tile downloader using `OkHttpClient` (CARTO Voyager primary + OpenStreetMap fallback, proper `User-Agent`, PNG header verification, atomic `.tmp` → `.png` storage under `filesDir/offline_maps/<regionId>/<z>/<x>/<y>.png`), Pause/Resume (skipping existing valid tiles), Cancel, Delete, Active Map switching, real `StatFs` available-storage query, and live Nominatim search with offline fallback.
- **`OfflineMapsScreen.kt`:** Interactive Compose local tile viewer (`OfflineTileMapCanvas`) with pan/zoom, off-main-thread `LruCache<String, ImageBitmap>` decoding, coverage bounding box preview, live GPS dot (or honest GPS-disabled banner), search bar, radius chips (3/6/10 km), storage & download estimate card, live progress bar + Pause/Resume/Cancel, and Downloaded Maps list.
- **Navigation Wiring:** Accessible from `HomeDashboardScreen`, `SafeRouteNavigatorScreen`, `OfflineEmergencyScreen`, and `ProfileScreen` (plus functional `Clear Cached Data` in Profile).

### 2.3 Room v3 Migration & WorkManager Background Sync
- **`OfflineEntities.kt`, `SafeHerDao.kt`, `SafeHerDatabase.kt`:** Added `OfflineMapRegionEntity` and `OfflineCommunityReportEntity` with non-destructive `MIGRATION_2_3` (`version = 3`).
- **`SafeHerOfflineSyncWorker.kt` & `SafeHerViewModel.kt`:** Added `CoroutineWorker` with `NetworkType.CONNECTED` and exponential backoff to sync unsynced `OfflineSosPacketEntity`, `LocalEvidenceEntity`, and `OfflineCommunityReportEntity` records when connectivity returns.

---

## 3. Executed Automated Test Results (Exact Logs & Counts)

### 3.1 Pure-JVM Unit Tests — **65 / 65 PASSED**
Command executed:
```bash
./gradlew :app:testDebugUnitTest --rerun-tasks \
  --tests "com.example.ExampleUnitTest" \
  --tests "com.example.AuthRepositoryTest" \
  --tests "com.example.EmailPasswordAuthTest" \
  --tests "com.example.SecurityHardeningTest" \
  --tests "com.example.PerformanceAndResilienceTest" \
  --tests "com.example.SafeHerQaSuiteTest" \
  --tests "com.example.DuressPinAndBleRelayTest" \
  --tests "com.example.OfflineMapAndSyncTest"
```

Results from `app/build/test-results/testDebugUnitTest/TEST-*.xml`:

| Test Suite | Tests | Passed | Failed | Skipped |
|---|---:|---:|---:|---:|
| `com.example.AuthRepositoryTest` | 5 | 5 | 0 | 0 |
| `com.example.DuressPinAndBleRelayTest` | 5 | 5 | 0 | 0 |
| `com.example.EmailPasswordAuthTest` | 5 | 5 | 0 | 0 |
| `com.example.ExampleUnitTest` | 1 | 1 | 0 | 0 |
| `com.example.OfflineMapAndSyncTest` | 5 | 5 | 0 | 0 |
| `com.example.PerformanceAndResilienceTest` | 10 | 10 | 0 | 0 |
| `com.example.SafeHerQaSuiteTest` | 23 | 23 | 0 | 0 |
| `com.example.SecurityHardeningTest` | 11 | 11 | 0 | 0 |
| **Total Pure-JVM Unit Tests** | **65** | **65** | **0** | **0** |

### 3.2 Firebase Firestore Security Rules Emulator Tests — **9 / 9 PASSED**
Command executed against local Firestore Emulator (`127.0.0.1:8085`):
```bash
FIRESTORE_EMULATOR_HOST=127.0.0.1:8085 NODE_PATH=/usr/local/lib/node_modules:$(npm root -g) node --test scripts/firestore.test.js
```
- **Result:** `9 / 9 passed`, `0 failed`
- Includes new regression test verifying that a newly registered Email/Password user (`email_verified: false`) can create and read their own `users/{uid}` profile while cross-user reads/writes remain strictly denied.
- **Deployment:** `firestore.rules` deployed via `fax.DeployRules` (succeeded).

### 3.3 Robolectric Test Suite — **NOT EXECUTED / BLOCKED BY CONTAINER NETWORK**
- `com.example.ExampleRobolectricTest` requires Robolectric `4.16.1` (`@Config(sdk = [36])`) to download `android-all-*.jar` from Maven Central at runtime, which is blocked in this sandboxed container. Run on a developer workstation or GitHub Actions runner with Maven Central access.

---

## 4. Android Build & Debug APK Verification

- **Build Tool:** `compile_applet` (`:app:assembleDebug`) — **BUILD SUCCEEDED**
- **APK File Path:** `app/build/outputs/apk/debug/app-debug.apk`
- **Exact Size:** `31,010,487` bytes (~29.6 MB)
- **SHA-256:** `6611145bc8badbad8dc176caae3fe155ba7bcd4a587153f6c581585661246f26`
- **`aapt2 dump badging` Verification:**
  - `package: name='com.aistudio.safeher.vxqrmk' versionCode='1' versionName='1.0'`
  - `compileSdkVersion='36'`, `targetSdkVersion:'36'`
  - `application-label:'SafeHer'`
  - Verified declared permissions include `INTERNET`, `ACCESS_NETWORK_STATE`, `ACCESS_COARSE_LOCATION`, `ACCESS_FINE_LOCATION`, `BLUETOOTH_SCAN`/`ADVERTISE`/`CONNECT`, `NEARBY_WIFI_DEVICES`, `RECORD_AUDIO`, `CAMERA`, `POST_NOTIFICATIONS`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_LOCATION`, `FOREGROUND_SERVICE_CONNECTED_DEVICE`, `WAKE_LOCK`, `RECEIVE_BOOT_COMPLETED`.
- **`apksigner verify --verbose` Verification:**
  - Status: **Verifies**
  - APK Signature Scheme v2: `true`
  - Number of signers: `1`
- **Release APK Note:** `:app:assembleRelease` cannot sign in this container because `/app/applet/my-upload-key.jks` (`KEYSTORE_PATH`) is intentionally absent.

---

## 5. Not Tested — Required Physical Device & Firebase Console Checks

These items could **not** be verified inside the headless Linux container and **must** be tested on physical Android hardware before release:

1. **Firebase Console Email/Password Sign-In Provider (BLOCKER IF DISABLED):** Open Firebase Console → **Authentication → Sign-in method → Email/Password** and confirm it is **Enabled**. Without this toggle, Firebase returns `OPERATION_NOT_ALLOWED` on live registration regardless of client fixes.
2. **Live Registration, Login, Reset & Session Persistence:** Create a new Email/Password account on a phone, confirm Firestore `users/{uid}` is created immediately without `PERMISSION_DENIED`, restart the app to verify session persistence, test wrong password / duplicate email error banners, and test Logout.
3. **Live Offline Map Download & Airplane-Mode Rendering:** Open `Offline Maps`, search a city, start a download over Wi-Fi/4G, test Pause/Resume/Cancel, enable Airplane Mode, reopen the saved region, verify cached PNG tiles render cleanly offline, and verify live GPS blue dot / GPS-disabled warning.
4. **Offline Mode & WorkManager Background Sync:** Enable Airplane Mode, trigger SOS and submit a Community Safety Report, kill/reopen the app, re-enable internet, and confirm `SafeHerOfflineSyncWorker` syncs queued records to Firestore.
5. **Hardware Safety Flows:** Test live GPS foreground service, audio/photo evidence capture, SMS/112 intent dispatch, and 2-device BLE (`0xFE9A`) emergency relay.

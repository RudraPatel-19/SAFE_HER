# SafeHer — Final Release Notes (v1.0 QA Pre-Release Candidate)

**Release Stage:** Pre-Release QA Candidate — **NOT APPROVED FOR PUBLIC PRODUCTION RELEASE** (pending physical-device acceptance testing, Robolectric networked run, iOS Xcode verification on macOS, and release keystore signing).

---

## Verified Android Debug Artifact
- **File:** `app/build/outputs/apk/debug/app-debug.apk`
- **Package ID:** `com.aistudio.safeher.vxqrmk`
- **Version:** `1.0` (`versionCode = 1`) · `minSdk = 24` · `targetSdk = 36`
- **Exact Size:** `31,432,963` bytes (~30.0 MB)
- **SHA-256:** `320b53b108dbf316154dae372d87e392975df9029d5dee5d0f99837f671f5799`
- **Signature:** Verified APK Signature Scheme v2 (`CN=Android Debug, O=Android, C=US`)

---

## Security, Reliability & Performance Fixes Included in This Build

### Android (`app/src/main`)
1. **Firestore SOS Schema Compliance:** Normalized all UI SOS triggers (`HOME_BUTTON`, `COUNTDOWN_SOS`, `LONG_PRESS`, `IMMEDIATE_OVERRIDE`) and delivery statuses to match `firestore.rules` allowlists, resolving `PERMISSION_DENIED` failures on cloud SOS writes.
2. **Duress PIN Cloud Escalation Fix:** Dedicated fresh `DUR-...` incident IDs are now allocated when escalating to Duress mode so `emergency_events` performs a valid `CREATE` without violating `firestore.rules` `emergencyType` immutability.
3. **Honest 4-Stage SOS Delivery Tracking:** Removed premature `SYNCED_CLOUD` claims before Firestore confirmation, verified Room unsynced packet status on app restart, and separated UI indicators into *Saved Locally*, *Relayed via BLE/Mesh*, *Synced to SafeHer Cloud*, and *Emergency Contact Receipt (Manual SMS / Call 112)*.
4. **Concurrency & Network Hardening:** Added `AtomicBoolean` guards for duplicate SOS activation and `ConnectivityManager.NetworkCallback` registration; required `NET_CAPABILITY_VALIDATED` to avoid false online detection on captive portals; sanitized `tel:` URIs in `launchEmergencyDial()`.
5. **Performance Optimizations:** Added 6 SQLite indices across all 4 Room tables (`version = 2`) with non-destructive `MIGRATION_1_2` so existing offline SOS packets and evidence metadata are preserved; downsampled Profile & Guardian Coil `AsyncImage` avatars to 256px.

### iOS (`ios/SafeHer`) — *Verified Statically (Xcode Build Pending on macOS)*
1. **Firestore `emergency_events` Rule Parity:** Removed immutable `"emergencyType"` from `EmergencyEventWritePayload.toFirestoreUpdateData()` and updated `SosViewModel.escalateToDuressSilently()` to create a dedicated `dur_<uuid>` incident & `emergency_events` document with `emergencyType: .duress`.
2. **Offline Queue Collision Fix:** Updated `OfflineQueuedEmergencyItem` ID generation to include `emergencyType` and `status` so offline duress escalation and offline resolution never overwrite each other.

---

## Executed Automated Verification Summary
- **Android Pure-JVM Unit Tests:** `60 / 60 PASS` (`AuthRepositoryTest`, `DuressPinAndBleRelayTest`, `EmailPasswordAuthTest`, `ExampleUnitTest`, `PerformanceAndResilienceTest`, `SafeHerQaSuiteTest`, `SecurityHardeningTest`)
- **Live Firestore Security Rules Emulator (`127.0.0.1:8085`):** `8 / 8 PASS` (`scripts/firestore.test.js`)
- **Android Lint (`:app:lintDebug` + `:app:lint`):** `PASS` (0 errors)
- **Android Release Compile / LintVital / Dex:** `PASS` (`:app:packageRelease` failed solely due to missing upload keystore)
- **Robolectric (`ExampleRobolectricTest`):** `FAIL` (offline container cannot download Robolectric SDK 36 JARs from Maven Central)

---

## Mandatory Steps Before Production Release
1. Execute all 6 physical-device test scenarios in `FINAL_ACCEPTANCE_REPORT.md` on 2 Android phones (including real Airplane Mode & 2-device BLE relay).
2. Run `./gradlew :app:testDebugUnitTest --tests "com.example.ExampleRobolectricTest"` on a workstation/CI runner with Maven Central access.
3. Open `ios/SafeHer.xcodeproj` in Xcode on macOS, run `xcodebuild test`, and verify on 2 physical iPhones.
4. Provide production upload keystore credentials (`KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_PASSWORD`) and build signed Release APK/AAB via `./gradlew :app:assembleRelease` / `:app:bundleRelease`.

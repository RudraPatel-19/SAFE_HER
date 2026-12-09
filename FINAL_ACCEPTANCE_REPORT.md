# SafeHer — Final Acceptance Report & Project Validation (Android & iOS)

## Final Release Verdict: **NOT READY FOR RELEASE (BLOCKED)**

**Why SafeHer is NOT yet ready for production release:**  
Although all automated pure-JVM unit tests (**60 / 60 PASS**), live Firestore Security Rules Emulator tests (**8 / 8 PASS**), Android Lint (`:app:lintDebug`, **0 errors**), Debug APK compilation/verification, and Release Kotlin compilation + `:app:lintVitalRelease` **PASSED**, **4 mandatory release-gate blockers could not be executed in this Linux cloud container**:

1. **BLOCKED — Zero Physical-Device Android Execution:** No Android Emulator or physical Android device is attached; fresh install, live GPS, Airplane Mode transitions, 2-device BLE/Wi-Fi Direct RF relay, Foreground Service battery behavior, and live Firebase Auth network flows are **NOT TESTED**.
2. **FAIL (Environment) — Robolectric UI/Android Test Suite:** `ExampleRobolectricTest` failed (`IOException` in `MavenArtifactFetcher` attempting to download SDK 36 JARs over HTTP from Maven Central in a sandboxed container).
3. **BLOCKED — Release APK/AAB Signing:** `:app:assembleRelease` failed strictly at `:app:packageRelease` because `/app/applet/my-upload-key.jks` (`KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_PASSWORD`) is not provisioned in this container.
4. **BLOCKED — iOS Xcode Build, XCTest & Physical iPhone Testing:** No macOS host or Xcode toolchain exists on Linux; all iOS Swift code and fixes (`FirestoreModels.swift`, `SosViewModel.swift`) were audited statically only and have **NOT** been compiled or executed on iOS.

---

## 1. Evidence-Based Acceptance Matrix (Sections 1 – 5)

| Acceptance Area | Automated / Static Validation | Physical Device / Live Validation | Overall Verdict |
|---|---|---|---|
| **1. Complete User Journey** (Install → Register → Login → Profile → Guardians → Navigation → SOS → Logout) | **PASS** (Auth, Guardian CRUD, Route, SOS, and Navigation `BackHandler` logic verified via unit tests & static audit) | **NOT TESTED** (No Android device/emulator or iPhone) | **NOT TESTED (Device Required)** |
| **2. Emergency Workflow Validation** (PIN verify → Activation → Event creation → Location → Guardian dispatch → Status → Cancellation → History) | **PASS** (10 confirmed bugs fixed across Android & iOS, including `triggerType` & `emergencyType` Firestore rule parity, atomic anti-duplicate guard, honest 4-stage status, and restart state verification) | **NOT TESTED** (No live GPS, audio capture, SMS/112 intent, or live Firestore console verification) | **NOT TESTED (Device Required)** |
| **3. Offline Validation** (Airplane mode, cached data, offline SOS queue, reconnect sync, deduplication, honest delivery status, BLE/Wi-Fi Direct) | **PASS** (`SafeHerQaSuiteTest` 23/23, `DuressPinAndBleRelayTest` 5/5, `PerformanceAndResilienceTest` 10/10; `NET_CAPABILITY_VALIDATED` captive-portal fix; iOS queue ID collision fix) | **BLOCKED** (Real Airplane Mode & 2-device BLE/Wi-Fi Direct RF tests require 2 physical phones) | **BLOCKED (2 Physical Devices Required)** |
| **4. Firebase Production Validation** (Project config, Auth, Firestore rules, User isolation, Storage, Notifications) | **PASS (Emulator Rules)** — `firestore.rules` verified **8 / 8 PASS** live against local Firestore Emulator (`127.0.0.1:8085`). Confirmed Firebase Storage is unused (evidence encrypted locally with AES-256-GCM). | **NOT TESTED (Live Production Firebase)** — Live App Check, Auth email verification delivery, and production Firestore reads/writes require physical device. | **PARTIAL — Emulator PASS / Live NOT TESTED** |
| **5. Android Compatibility** (Android 7–16 / API 24–36, permissions, FGS, battery, notifications, restart, install/update) | **PASS (Manifest / Lint / Room v1→v2 Migration)** — `minSdk 24`, `targetSdk 36`, API 34+ FGS types guarded dynamically, `POST_NOTIFICATIONS` checked on API 33+, non-destructive Room `MIGRATION_1_2` verified. | **NOT TESTED** (Multi-version physical hardware matrix & app upgrade install test not executed) | **NOT TESTED (Hardware Matrix Required)** |
| **6. Android & iOS Build Artifacts** | Android Debug APK: **PASS** (`31,432,963` bytes, SHA-256 `320b53b108dbf316154dae372d87e392975df9029d5dee5d0f99837f671f5799`, `apksigner` v2 valid) · Android Lint: **PASS** (0 errors) · Release Compile/LintVital/Dex: **PASS** | Android Release Sign: **FAIL (No Keystore)** · iOS Xcode Build: **BLOCKED (No macOS)** | **BLOCKED FOR RELEASE** |

---

## 2. Updated Android APK Verification Details

- **Path:** `app/build/outputs/apk/debug/app-debug.apk`
- **Exact Size:** `31,432,963` bytes (~30.0 MB)
- **SHA-256:** `320b53b108dbf316154dae372d87e392975df9029d5dee5d0f99837f671f5799`
- **Package ID:** `com.aistudio.safeher.vxqrmk` (`versionCode = 1`, `versionName = "1.0"`, `minSdk = 24`, `targetSdk = 36`)
- **Signature Verification (`apksigner verify`):** **Verifies** (APK Signature Scheme v2, `CN=Android Debug, O=Android, C=US`, cert SHA-256 `fa5c476da1362e1480bd49b4f7ef8a96aefea10cde220b3315e2dec5b01aa51b`).

---

## 3. Controlled Demonstration Test Scenarios (Never Dial Real 112 / 911)

Use **two dedicated test accounts** (`qa.alice@example.com` and `qa.bob@example.com`) and dummy test guardian numbers (e.g., `+910000000001` or your second QA phone). **Do not press Send on real emergency numbers (`112`, `911`, `100`).**

### Scenario 1 — Fresh Install, Auth & Profile Setup
1. Install Debug APK: `adb install -r app/build/outputs/apk/debug/app-debug.apk`.
2. Register `qa.alice@example.com` with a strong password → verify verification email arrives and unverified cloud writes are gated.
3. Verify email → sign in → edit Profile name & pick a profile avatar photo → verify downsampled avatar renders without lag and persists after app restart.
4. Configure 4-digit **Normal PIN** (e.g., `2580`) and **Duress PIN** (e.g., `9417`) → confirm identical PINs are rejected.

### Scenario 2 — Emergency Contacts & Cross-User Isolation
1. Add 2 Trusted Guardians (`qa.bob` test phone + secondary test phone) → attempt adding the same phone formatted differently (`+91 98765 43210` vs `9876543210`) → verify duplicate rejection.
2. Attempt adding a 6th guardian → verify max-5 limit is enforced.
3. Sign out and sign in as `qa.bob@example.com` → verify zero visibility into Alice's profile, guardians, or incidents.

### Scenario 3 — Normal SOS, Honest Delivery Status & Normal PIN Cancellation
1. Enable **Test Mode / Controlled Demo** with GPS granted.
2. Tap SOS → let 3-second countdown finish → verify:
   - Status starts `QUEUED_OFFLINE`, then updates to `SYNCED_CLOUD` *only* after Firestore confirms the write.
   - Delivery checklist shows: Saved Locally (check), Cloud Backup (check), BLE Mesh (check only if peer detected), Emergency Contact Receipt (`Manual — tap SOS SMS or Call 112`, **never** auto-checked).
   - Firestore console shows 1 document in `users/{aliceUid}/incidents` with `triggerType: "BUTTON"` and 1 document in `emergency_events` with `emergencyType: "NORMAL"`.
3. Tap **Cancel SOS** → enter Normal PIN (`2580`) → verify active banner clears, foreground service stops, and Firestore status transitions to `RESOLVED` (and subsequent edits are rejected by terminal locking).

### Scenario 4 — Coercion / Duress PIN Escalation
1. Trigger SOS → tap **Cancel SOS** → enter **Duress PIN** (`9417`).
2. Verify UI immediately switches to neutral/discreet Standby appearance with **no alarm sound or vibration**.
3. Check Firestore console → verify a **new dedicated document** (`DUR-...` on Android / `dur_...` on iOS) is created in `emergency_events` with `emergencyType: "DURESS"`, `status: "ACTIVE"`, and **zero PIN fields** stored anywhere in Firestore.

### Scenario 5 — Airplane Mode Offline Queue, Restart Persistence & Reconnect Sync
1. Enable **Airplane Mode** (Wi-Fi OFF, Mobile Data OFF).
2. Trigger SOS → verify UI shows `QUEUED_OFFLINE` (NOT `SYNCED_CLOUD`).
3. Force-close SafeHer and relaunch while still in Airplane Mode → verify active session restores and **still displays `QUEUED_OFFLINE`**.
4. Disable Airplane Mode → wait for `NetworkCallback` / `NetworkMonitorService` reconnect → verify status promotes to `SYNCED_CLOUD` and exactly **1** Firestore incident is created (zero duplicates).

### Scenario 6 — 2-Device BLE Relay Verification (Android + iOS)
1. Place **Device A** in Airplane Mode with Bluetooth ON; place **Device B** online with SafeHer signed in and **BLE Relay Opt-In = ON**.
2. Trigger SOS on Device A → confirm Device B detects the `0xFE9A` BLE packet, increments hop count (≤ 5), and logs an entry in `emergency_relay_logs` with Device B's `relayUserId` and zero sender PII.

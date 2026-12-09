# SafeHer — Offline Reliability Test Report (Android & iOS)

**Audit Scope:** Offline storage, Room & JSON persistence, captive-portal/airplane-mode detection, store-and-forward sync on reconnect, duplicate prevention, restart delivery-state accuracy, and honest transport reporting.  
**Critical Disclaimer:** Because no physical Android phones or iPhones are connected in this build environment, **Bluetooth Low Energy (BLE) and Wi-Fi Direct RF peer-to-peer emergency relay have NOT been independently verified over real radios**. Unit tests verify packet encoding, deduplication, TTL, max-hop clamping, and queue logic only.

---

## 1. Offline Reliability Evaluation (C.1 – C.7)

| # | Offline Requirement | Automated / Static Status | Physical Device Status | Evidence & Fixes Applied |
|---|---|---|---|---|
| **C.1** | Behavior Without Internet | **PASS (Unit / Static)** | **NOT TESTED (Airplane Mode)** | `SafetyHardwareMonitor.checkCurrentlyOnline()` now requires **both** `NET_CAPABILITY_INTERNET` **and** `NET_CAPABILITY_VALIDATED` so dead Wi-Fi / captive portals are accurately treated as offline instead of hanging cloud writes. Local navigation, safety guides, helplines, PIN verification, and SOS queueing operate without network access. |
| **C.2** | Locally Cached Information | **PASS (Unit / Static)** | **NOT TESTED** | Room v2 (`safeher_offline.db`) caches offline SOS packets, encrypted evidence metadata, last-known GPS breadcrumbs (40 recent), and safety alerts (80 recent) with SQLite indices. Static Indian helpline/route directory (`IndiaSafetyDirectory`) and safety guides load offline. |
| **C.3** | Offline Incident Report Storage | **PASS (Unit / Static)** | **NOT TESTED** | `OfflineSosPacketEntity` persists sender label, normalized `triggerType`, coordinates, battery, hop count, `syncedToCloud = false`, and `deliveryStatus = "QUEUED_OFFLINE"` immediately on SOS activation before any network call is attempted. |
| **C.4** | Sync After Reconnection | **PASS (Unit / Static)** | **NOT TESTED** | Android `ConnectivityManager.NetworkCallback.onAvailable` triggers `syncOfflineQueue()` when returning from offline; iOS `NetworkMonitorService.$isConnected` triggers `OfflineSyncCoordinator.syncPendingItems(session:)`. |
| **C.5** | Duplicate Incident Prevention | **PASS (Unit / Fixed)** | **NOT TESTED** | **Android:** `OfflineSosMeshProtocol` enforces bounded replay cache (`MAX_SEEN_PACKETS = 256`), 6-hour TTL, max-hop bounding (`DEFAULT_MAX_HOPS = 5`), `selectPacketsForCloudSync` deduplication, and `AtomicBoolean` (`sosActivationInFlight`) guard in `SafeHerViewModel.triggerSos()`. **iOS:** Fixed queue ID collision in `SosViewModel.enqueueOfflineEmergency()` by incorporating `incidentId`, `kind`, `emergencyType`, and `status` into the item ID. |
| **C.6** | Honest Delivery Status Separation | **PASS (Unit / Fixed)** | **NOT TESTED** | **Fixed (3 places):** (1) `triggerSos()` and `triggerDuressSos()` initialize as `QUEUED_OFFLINE` (or `RELAYED_MESH` when hops > 0) and promote to `SYNCED_CLOUD` **only** inside Firestore `onSuccess`. (2) `bootstrapSession()` checks Room `getUnsyncedSosPackets()` before restoring `SYNCED_CLOUD` after app restart. (3) `SosCommandScreen` explicitly separates 4 stages: Saved Locally, Relayed via BLE/Mesh, Synced to SafeHer Cloud, and Emergency Contact Receipt (`Manual — tap SOS SMS or Call 112`). |
| **C.7** | Honest Offline Radio Transport Claims | **PASS (Code Audit)** | **BLOCKED (2 Physical Devices Required)** | Neither Android nor iOS claims automatic police dispatch or verified emergency-contact SMS receipt. BLE/Wi-Fi Direct relay is implemented in code (`OfflineMeshController.kt`, `BleEmergencyPacketCodec.kt`, `CoreBluetoothRelayService.swift`) and unit-tested (`DuressPinAndBleRelayTest`: 5/5 PASSED), but **RF range, OS background throttling, and 2-device relay delivery remain unverified until tested on two physical phones**. |

---

## 2. Executed Offline Unit Tests

| Test Suite | Test Cases Executed | Result | Key Assertions Verified |
|---|---:|---|---|
| `SafeHerQaSuiteTest` | 23 | **23 / 23 PASS** | Unique packet IDs across 200-packet batch; relay deduplication, max-hop cutoff, TTL expiration; cloud sync queue filters synced/expired/duplicate packets; coordinate `NaN`/`(0,0)` fallback; Firestore `triggerType` & `deliveryStatus` normalization. |
| `DuressPinAndBleRelayTest` | 5 | **5 / 5 PASS** | 4-digit Normal vs Duress PIN verification & lockout; BLE emergency packet binary encode/decode, HMAC/checksum verification, hop-count increment, and duress flag bit handling. |
| `PerformanceAndResilienceTest` | 10 | **10 / 10 PASS** | High-volume offline queue ordering, concurrent updates, and optimistic state rollback on network error. |

---

## 3. Required Physical-Device Offline Test Protocol (Pending)

1. Enable **Airplane Mode** on Android phone → trigger SOS → verify UI shows `QUEUED_OFFLINE` (NOT `SYNCED_CLOUD`), force-close app, relaunch → verify status still shows `QUEUED_OFFLINE`.
2. Disable **Airplane Mode** → confirm automatic sync transitions status to `SYNCED_CLOUD` and exactly **1** document appears in Firestore `users/{uid}/incidents` and `emergency_events` (zero duplicates).
3. Repeat with **2 physical devices** (Device A in Airplane Mode + Bluetooth ON; Device B online with BLE Relay opt-in ON) to verify real RF BLE advertising, scanning, and cloud relay audit log creation.
4. Repeat items 1–3 on **2 physical iPhones** after compiling in Xcode on macOS.

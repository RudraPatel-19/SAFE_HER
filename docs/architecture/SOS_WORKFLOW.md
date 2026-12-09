# SafeHer Emergency SOS Workflow & Delivery Lifecycle

This document defines how Normal SOS, Discreet Duress PIN SOS, app restarts, hardware unavailability, and the 7-state emergency delivery lifecycle operate across Android, iOS, and KMP `:shared`.

---

## 1. Fast Activation & Duplicate Prevention

- **Immediate Local-First Activation:** When SOS is triggered (button after 3s countdown, shake, voice distress, or journey escalation), SafeHer does **not** wait for PIN entry, GPS lock, or internet connectivity:
  1. Guards against concurrent duplicate triggers via `AtomicBoolean` (`sosActivationInFlight` for Normal SOS; `duressActivationInFlight` for Duress SOS).
  2. Persists an encrypted `PersistedEmergencySession` locally and writes an `OfflineSosPacketEntity` to Room immediately.
  3. Starts best-effort BLE (`0xFE9A`) emergency advertising (when Bluetooth & permissions are available) and promotes `EmergencyBackgroundService` (when permitted by Android OS).
  4. Attempts immediate Cloud Firestore sync if online and authenticated; otherwise schedules `SafeHerOfflineSyncWorker` via WorkManager.

---

## 2. 4-Digit Normal vs. Duress PIN Behavior

PIN verification protects **deactivation**, never activation:
- **Normal PIN Matched (`NormalPinMatched`):** Deactivates the active SOS, stops background monitoring/BLE, encrypts any active audio evidence, clears `PersistedEmergencySession`, and closes the incident in Firestore (`RESOLVED`).
- **Duress PIN Matched (`DuressPinMatched`):** Transitions to discreet/silent UI mode while silently creating a dedicated `DURESS` emergency event (`DUR-...`), logging to Room, advertising a duress-flagged BLE beacon, and syncing to Firestore when online.
- **Incorrect PIN (`Incorrect` / `LockedOut`):** **Never** silently cancels an active SOS and **never** triggers false Duress SOS on typing errors. After 5 consecutive wrong attempts, verification enforces a 15-minute lockout while keeping the active emergency uninterrupted.

---

## 3. Explicit 7-State Emergency Delivery Lifecycle

Defined in KMP `:shared` (`EmergencyDeliveryState`) and mirrored on iOS (`FirestoreModels.swift`):

| Lifecycle State | Meaning | Maps to Firestore `deliveryStatus` |
|---|---|---|
| `CREATED` | Emergency event initialized on device | `QUEUED_OFFLINE` |
| `STORED_LOCALLY` | Durably persisted to local Room/Keychain queue | `QUEUED_OFFLINE` / `RELAYED_MESH` |
| `PENDING_SYNC` | Offline or awaiting cloud connectivity/session | `QUEUED_OFFLINE` / `RELAYED_MESH` |
| `SUBMITTED_TO_BACKEND` | Accepted by SafeHer Cloud Firestore (**not** SMS/112 receipt) | `SYNCED_CLOUD` |
| `DELIVERY_CONFIRMED` | User-initiated emergency SMS or 112 dialer handoff opened/confirmed | `DELIVERED` |
| `DELIVERY_FAILED` | Cloud sync or native SMS/dialer handoff failed; retained locally for retry | `QUEUED_OFFLINE` / `RELAYED_MESH` |
| `CANCELLED` | Terminal state after verified deactivation | `SYNCED_CLOUD` |

**Critical Distinction:** SafeHer explicitly separates `SUBMITTED_TO_BACKEND` (Firestore document accepted) from `DELIVERY_CONFIRMED` (native SMS/112 handoff). SafeHer does **not** automatically dispatch police/ambulance or send silent background carrier SMS.

---

## 4. Resilience Under Adverse Conditions

- **App Restart During Emergency:** On startup, `SafeHerViewModel.bootstrapSession()` restores `PersistedEmergencySession`, binds `incidentId` to `packetId` (matching `users/{uid}/incidents/{packetId}`) and `eventId` to `persisted.incidentId` (matching `emergency_events/{eventId}`), resumes the monitor loop, and properly closes both Firestore documents upon verified cancellation.
- **Location Permission Denied / GPS Unavailable:** Rejects `(0.0, 0.0)` and out-of-range coordinates (`EmergencyWorkflowRules.isValidCoordinate`), falls back to last valid Room breadcrumb if present, or flags `locationAvailable = false` (`"Location unavailable"`) without blocking SOS activation.
- **Bluetooth Unavailable / Denied:** Skips BLE advertising gracefully, surfaces status, and keeps the SOS queued for cloud sync and manual SMS/112 handoff.
- **Newly Registered Users (Unverified Email):** Both Android and iOS allow authenticated users to write emergency incidents and emergency events without blocking on email verification, matching `firestore.rules`.

# SafeHer BLE Emergency Relay & Offline-First Synchronization Architecture

This document defines the wire protocol, security guarantees, platform constraints, Room database migration contract, and deterministic offline conflict-resolution rules shared across Android, iOS, and Firebase.

---

## 1. Secure BLE Emergency Relay Protocol (UUID `0xFE9A`)

SafeHer devices support opt-in, peer-to-peer Bluetooth Low Energy (BLE) emergency beacon relaying when internet connectivity is unavailable.

### 1.1 Service UUID & Wire Format
- **16-bit BLE Service UUID**: `0000FE9A-0000-1000-8000-00805F9B34FB`
- **Frame Length**: Exactly **18 bytes** in Service Data (fits legacy 31-byte BLE 4.x advertisement packets).
- **Zero Sender PII**: No user name, phone number, email address, account UID, or plaintext PIN is ever transmitted over BLE.

| Byte Offset | Size | Field | Description |
| --- | --- | --- | --- |
| `0..1` | 2 B | Magic | ASCII `"SH"` (`0x53`, `0x48`) |
| `2` | 1 B | Header | Bits `7..4`: protocol version (`0x1`); Bit `3`: duress flag (`1` = duress); Bits `2..0`: `hopCount` (`0..5`) |
| `3..8` | 6 B | `incidentToken` | First 6 bytes of `SHA-256(incidentId)` (12 uppercase hex chars) |
| `9..12` | 4 B | `createdAtEpochSec` | Big-endian unsigned 32-bit UTC epoch seconds |
| `13` | 1 B | `ttlUnits` | TTL in 5-minute increments (`1..255` = `5..1275` min; default `12` = 60 min) |
| `14..17` | 4 B | Auth Tag | Truncated `HMAC-SHA256` over bytes `0..13` |

### 1.2 Replay, Hop, and Encryption Controls
- **Replay Suppression**: `BleRelayEngine` maintains a bounded (`256`-entry) TTL-pruned cache of seen `incidentToken` values. Originating devices pre-mark their own token to prevent echo loops.
- **Clock Skew & Expiration**: Frames with `createdAtEpochSec > now + 600s` or `now > createdAtEpochSec + ttlMinutes * 60` are dropped.
- **Hop Limit**: Maximum **5 hops** (`MAX_HOPS = 5`). Relaying increments `hopCount` and re-signs the 18-byte frame. Frames at hop 5 are not re-broadcast.
- **Store-and-Forward Payload Encryption**: Optional store-and-forward metadata envelopes use `AES/GCM/NoPadding` (256-bit key, random 12-byte IV, 128-bit authentication tag).
- **Battery Efficiency**:
  - Standby opt-in relay scanning uses `ScanSettings.SCAN_MODE_BALANCED` (Android).
  - Active SOS or Field Test mode elevates scanning to `ScanSettings.SCAN_MODE_LOW_LATENCY` and restores balanced mode once SOS ends.

### 1.3 Platform Limitations (Honest Operational Boundaries)
- **Not a Replacement for Emergency Services**: BLE relay requires another opted-in SafeHer user within radio range (~5–45m outdoors, less indoors) and does **not** contact police/112/911 directly.
- **Android**:
  - Requires runtime `BLUETOOTH_SCAN`, `BLUETOOTH_ADVERTISE`, and `BLUETOOTH_CONNECT` on Android 12+ (or `ACCESS_FINE_LOCATION` on Android 11 and below).
  - Active background SOS relay runs inside `EmergencyBackgroundService` (`foregroundServiceType="location|connectedDevice"`). Android Doze and OEM aggressive battery savers can throttle non-foreground standby scans.
- **iOS**:
  - CoreBluetooth restricts background peripheral advertising: iOS strips `CBAdvertisementDataLocalNameKey` and moves service UUIDs into the proprietary Apple overflow area when the app is backgrounded or screen-locked. Background scanning only wakes for explicitly listed Service UUIDs (`0xFE9A`) and at significantly reduced duty cycles.
  - Because `CoreBluetooth` cannot advertise raw 18-byte Service Data in background peripheral mode identically to Android, iOS-to-Android background discovery requires foreground or paired/GATT fallback where supported.
- **Threat Model Note**: The shared protocol HMAC protects against random BLE noise and casual spoofing, but is not per-user asymmetric PKI; relay logs (`emergency_relay_logs`) are strictly authenticated to the relaying user's Firebase UID and never overwrite the victim's `emergency_events` record.

---

## 2. Offline-First Storage & Synchronization (`Room v4` & iOS `OfflineSyncCoordinator`)

### 2.1 Android Room Schema (Version 4)
Non-destructive migrations: `MIGRATION_1_2` -> `MIGRATION_2_3` -> `MIGRATION_3_4`.
- `offline_sos_packets`: Local store-and-forward SOS queue (`syncedToCloud`, `deliveryStatus`, `hopCount`, `relayedPeers`).
- `offline_community_reports`: Offline report queue with `localMediaUri`, `mediaIsVideo`, `retryCount`, `lastAttemptAtMs`, `syncedToCloud`, `syncError`.
- `cached_guardians`: Read-only offline snapshot of verified/trusted contacts (`priority`, `cachedAtMs`).
- `cached_community_reports`: Read-only offline snapshot of recent community safety reports (`createdAtMs`, `category`).
- `local_evidence_items`, `location_breadcrumbs`, `safety_alerts`, `offline_map_regions`: Preserved across upgrades.
- **Sign-Out / Account Deletion Wipe**: `SafeHerDao.clearAllTablesInTransaction()` atomically wipes all operational and cached tables (while keeping downloaded OSM map tiles).

### 2.2 Honest 6-Stage Offline SOS Delivery Progression (`OfflineSosDeliveryStage`)
SafeHer never displays "SOS delivered" when an incident is only persisted locally:
1. `CREATED_LOCALLY` — saved on device (`hasReachedRemoteContacts = false`)
2. `WAITING_FOR_NETWORK` — queued in Room/local store awaiting internet (`hasReachedRemoteContacts = false`)
3. `SUBMITTED_TO_BACKEND` — written to Firestore `emergency_events/{incidentId}` (`hasReachedRemoteContacts = false`)
4. `NOTIFICATION_ACCEPTED_BY_PROVIDER` — Cloud Function recorded FCM acceptance (`hasReachedRemoteContacts = true`)
5. `RECIPIENT_ACKNOWLEDGED` — authorized contact wrote `emergency_events/{incidentId}/acknowledgments/{uid}` (`hasReachedRemoteContacts = true`)
6. `RESOLVED` — incident closed by owner (`hasReachedRemoteContacts = true`)

### 2.3 Deterministic Conflict-Resolution Matrix (`OfflineSyncConflictPolicy`)

| Entity | Condition | Outcome |
| --- | --- | --- |
| Emergency (`emergency_events` / `incidents`) | Server status is `RESOLVED` or `CANCELLED` | `KEEP_SERVER_AUTHORITATIVE` (never silently reopen terminal emergency) |
| Emergency Lifecycle | `EmergencyLifecycleStatus.isValidTransition(server, local) == false` | `KEEP_SERVER_AUTHORITATIVE` |
| Assistance Request | Server status is `DECLINED`, `RESOLVED`, or `CANCELLED` | `KEEP_SERVER_AUTHORITATIVE` |
| User Profile / Settings | `serverUpdatedAtMs > localMutationCreatedAtMs` | `KEEP_SERVER_AUTHORITATIVE` |
| Community Report | Deterministic `reportId` already exists on server | `KEEP_SERVER_AUTHORITATIVE` (if `RESOLVED`) or `DISCARD_STALE_LOCAL` (deduplicate) |
| Live Location Share | `!serverActive` or `serverExpiresAtMs <= nowMs` | `KEEP_SERVER_AUTHORITATIVE` |
| Retry Backoff | Attempt `n` (`0..6`) | `min(15 * 2^n, 900)` seconds (`15s` up to `15m` cap) |

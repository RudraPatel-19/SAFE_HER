# SafeHer Offline-First Architecture

SafeHer is designed so core emergency creation, local logging, and offline map viewing continue to operate with zero internet connectivity, synchronizing to Cloud Firestore once connectivity and a valid authenticated session return.

> **Platform Honesty:** Neither Android (`WorkManager`, Doze, OEM battery savers) nor iOS (`BGTaskScheduler`, background suspension) guarantees immediate or uninterrupted background execution. Offline sync is **best-effort** and resumes automatically whenever the OS grants execution windows or the app returns to foreground.

---

## 1. Local Persistence Layer

- **Android (`Room` v3 — `SafeHerDatabase`):**
  - `offline_sos_packets`: Store-and-forward queue for Normal and Duress SOS records (`packetId` primary key, `syncedToCloud` flag).
  - `local_evidence`: Metadata and SHA-256 checksums for AES-256-GCM encrypted evidence files.
  - `offline_community_reports`: Queued incident reports with per-item sync error tracking.
  - `location_breadcrumbs`: Local GPS cache for fallback coordinates when live GPS is temporarily unavailable.
  - `offline_map_regions`: Downloaded raster tile region state (supports Pause / Resume / Cancel / Delete).
  - `safety_alerts`: Local audit trail of emergency and security notifications.
- **Android Active Session Persistence:** Active Normal/Duress emergencies are serialized (`PersistedEmergencySession`) and stored encrypted via Android Keystore in `SecurityPrefsStore` so active emergencies survive process death and app restarts.
- **iOS (`OfflineEmergencyStore` + `KeychainPinStore`):** Persists queued emergency records and active emergency session snapshots locally in app-private storage / iOS Keychain.

---

## 2. Deduplication & Conflict Resolution

- **Deterministic Document IDs:**
  - Offline SOS packets use `packetId` (`SH-...`) as the Firestore document ID under `users/{uid}/incidents/{packetId}`.
  - Emergency events use `eventId` (`INC-...` or `DUR-...`) under `emergency_events/{eventId}`.
  - Community reports use `reportId` (`OFFREP-...`) under `community_reports/{reportId}`.
  - Evidence metadata uses `evidenceId` under `users/{uid}/evidence/{evidenceId}`.
- **Idempotent Writes:** Re-syncing the same local item targets the identical Firestore document ID instead of generating duplicates. Items are marked `syncedToCloud = true` **only** after Firestore confirms write success.
- **Process-Wide Concurrency Lock:** `OfflineSyncCoordinator.syncMutex` serializes foreground reconnect sync (`SafeHerViewModel.syncPendingOfflineData`) and background `SafeHerOfflineSyncWorker` so both cannot race on the same unsynced Room rows.
- **Terminal-State Immutability:** `firestore.rules` locks `incidents` once `RESOLVED` or `CANCELLED`, preventing stale offline retries from overwriting closed incidents.

---

## 3. Background Sync & Retry Strategy

- **Scheduling (`OfflineSyncScheduler`):** Uses `ExistingWorkPolicy.KEEP` with `NetworkType.CONNECTED` and exponential backoff starting at 30 seconds.
- **Transient vs. Permanent Error Separation:**
  - **Transient errors** (network drops, timeouts): retried up to `runAttemptCount < 4` before failing cleanly while keeping local rows intact for the next foreground or reconnect trigger.
  - **Permanent auth/permission errors** (`UNAUTHENTICATED`, `PERMISSION_DENIED`, expired/revoked Firebase token): detected via pre-flight `getIdToken(false)` and `OfflineSyncCoordinator.isPermanentAuthOrPermissionFailure()`, immediately returning `Result.failure()` to avoid futile retry loops until the user signs in again.
- **Sign-Out & Deletion Cleanup:** `OfflineSyncScheduler.cancelAll(context)` cancels pending WorkManager jobs during account deletion.

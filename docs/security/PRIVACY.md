# SafeHer User Privacy & Data Governance

SafeHer minimizes sensitive data collection and keeps high-risk credentials strictly on-device.

---

## 1. Sensitive Data Inventory & Protection

| Data Category | Storage Location | Protection Applied |
|---|---|---|
| 4-Digit Normal & Duress PINs | Device only (Android Keystore DataStore / iOS Keychain) | Salted PBKDF2-HMAC-SHA256 + hardware-backed encryption; **never** synced to cloud |
| User Profile & Medical Notes | Cloud Firestore `users/{uid}` | Owner-only access (`request.auth.uid == userId`), HTTPS/TLS in transit |
| Emergency Contacts (Guardians) | Cloud Firestore `users/{uid}/guardians` | Owner-only access; phone numbers validated & never exposed publicly |
| Live Location & SOS History | Local Room DB + Cloud Firestore `users/{uid}/incidents`, `emergency_events` | Owner-only access; active emergency snapshot encrypted via Android Keystore |
| Audio / Photo Evidence | Local `filesDir/evidence_vault/` + cloud metadata (`users/{uid}/evidence`) | AES-256-GCM encrypted files on device; only checksum/metadata synced |
| Home & Work Saved Places | Device DataStore (Keystore AES-GCM encrypted) | Clearing fields stores empty strings (no fallback demo addresses) |
| Community Safety Reports | Cloud Firestore `community_reports` | Non-PII only; anonymous posting option; visibility-filtered (`COMMUNITY`) |
| BLE Emergency Beacons (`0xFE9A`) | Ephemeral RF broadcast (18 bytes) | Zero PII (only 6-byte SHA-256 incident token + hop count + timestamp + MAC) |

---

## 2. Permissions & Least-Privilege Usage

- **Location (`ACCESS_FINE_LOCATION` / `ACCESS_COARSE_LOCATION` / CoreLocation):** Requested at runtime only for live safety tracking, safe route guidance, and attaching coordinates to SOS alerts. If denied, SOS still activates locally and records `"Location unavailable"` rather than blocking.
- **Bluetooth (`BLUETOOTH_SCAN` with `neverForLocation`, `BLUETOOTH_ADVERTISE`, `BLUETOOTH_CONNECT` / CoreBluetooth):** Requested only when opting into SafeHer BLE emergency relay.
- **Audio & Camera (`RECORD_AUDIO`, `CAMERA`):** Optional, consent-based (`autoAudioRecordConsent`), used strictly for encrypted Evidence Vault capture.
- **Storage:** Zero broad external-storage permissions; uses Android Photo Picker (`PickVisualMedia`) and app-private storage.
- **Notifications (`POST_NOTIFICATIONS`):** Used for active SOS status, check-in reminders, and foreground service transparency.

---

## 3. Complete Account & Data Deletion

Users can permanently delete their account and associated data from **Profile → Delete Account & All Data** (behind an explicit confirmation dialog).

On deletion, SafeHer performs the following cleanup sequence:
1. Stops any active SOS monitor loop, `EmergencyBackgroundService`, BLE beacon/scanner, and pending `WorkManager` offline sync jobs (`OfflineSyncScheduler.cancelAll`).
2. Deletes all user-owned Cloud Firestore records in chunked batches:
   - `users/{uid}/guardians`, `users/{uid}/incidents`, `users/{uid}/journeys`, `users/{uid}/evidence`
   - Top-level `emergency_events` (`userId == uid`), `emergency_relay_logs` (`relayUserId == uid`), and `community_reports` (`authorUid == uid`)
   - `volunteers/{uid}` and root `users/{uid}`
   - *(Note: `users/{uid}/usage/{day}` is server-locked from client deletion to prevent AI rate-limit abuse; it contains only numeric request counts and timestamps, no PII.)*
3. Wipes local Room tables, encrypted DataStore preferences, in-memory caches, encrypted evidence files (`filesDir/evidence_vault/`), and downloaded offline map tiles (`filesDir/offline_maps/`).
4. Attempts Firebase Authentication account deletion (`currentUser.delete()`) and signs out. *(If Firebase requires recent authentication for account deletion, all cloud/local user data is still wiped and the user is signed out; deleting the Auth record itself requires signing in freshly.)*

# SafeHer Data Model

SafeHer shares a single Cloud Firestore database across Android and iOS clients, enforced by zero-trust rules in `firestore.rules`.

- **Named Cloud Firestore Database ID:** `<FIRESTORE_DATABASE_ID>` (configured via `firebase_applet_config.xml` / `Info.plist`)
- **Access Model:** Owner-private collections require an authenticated Firebase Auth user (`request.auth != null`) matching `request.auth.uid`. Newly registered Email/Password users can create and access their own `users/{uid}` profile immediately; optional email verification is exposed in Profile.
- **Zero Cloud PIN Storage:** Normal and Duress 4-digit PINs are **never** uploaded to Firestore (`firestore.rules` explicitly rejects PIN fields). They exist only locally as salted PBKDF2-HMAC-SHA256 hashes (120,000 iterations) in Android Keystore AES-GCM or iOS Keychain.

---

## Cloud Firestore Collections

### 1. `/users/{userId}`
Owner-private profile (`request.auth.uid == userId`).
- **Required:** `userId`, `fullName`, `email`, `createdAt`, `updatedAt`
- **Optional:** `phone`, `dob`, `address`, `bloodGroup`, `medicalNotes`, `photoUri`, `language` (`en` | `hi` | `gu`), `twoFactorEnabled`, `volunteerMode`, `shakeSosEnabled`, `silentSosDefault`, `autoAudioRecord`, `trustedDevicesCount`

Subcollections under `/users/{userId}`:
- `guardians/{guardianId}` — Trusted contacts (`name`, `phone`, `relation`, `priority` 1..10, `verified`, `liveShareEnabled`, `inviteStatus` in `INVITED` | `VERIFIED` | `PENDING`, `createdAt`, `updatedAt`).
- `incidents/{incidentId}` — Deterministic-ID SOS history (`triggerType` in `BUTTON` | `SHAKE` | `VOICE` | `SILENT` | `AUTO_CHECKIN` | `DURESS_PIN`, `status` in `ACTIVE` | `RESOLVED` | `CANCELLED`, `silentMode`, `latitude`, `longitude`, `locationLabel`, `deliveryStatus`, `meshHops`, optional `aiSummary`, `audioEvidenceId`, `notes`). Terminal-locked once `RESOLVED` or `CANCELLED`.
- `journeys/{journeyId}` — Safe journey logs (`originLabel`, `destinationLabel`, `routeType`, `etaMinutes`, `checkInMinutes`, `status`, `sharedWithGuardians`, `autoSosEnabled`, `missedCheckIns`). Terminal-locked once `COMPLETED`.
- `evidence/{evidenceId}` — Deterministic-ID encrypted local evidence metadata (`mediaType` in `AUDIO` | `PHOTO` | `VIDEO`, `title`, `encrypted`, `checksum`, `latitude`, `longitude`, `locationLabel`, `localFileName`, optional `incidentId`, `durationSec`). Raw binary audio/photos remain encrypted on device; Firebase Storage is not used.
- `usage/{YYYY-MM-DD}` — Server-enforced AI quota ledger (max 30 requests/day, 5-second cooldown, deletion forbidden).

### 2. `/emergency_events/{incidentId}`
Owner-private Normal and Duress SOS sync documents.
- **Fields:** `incidentId`, `userId`, `createdAt`, `updatedAt`, `emergencyType` (`NORMAL` | `DURESS`), `status` (`ACTIVE` | `RESOLVED` | `CANCELLED`), `location` (`latitude`, `longitude`, `label`, `available`), `locationAccuracy`, `relayStatus` (`NONE` | `QUEUED_OFFLINE` | `ADVERTISING_BLE` | `RELAYED` | `SYNCED`).
- Escalating to Duress allocates a dedicated `DUR-...` (Android) / `dur_...` (iOS) document so `emergencyType` remains immutable.

### 3. `/emergency_relay_logs/{relayLogId}`
Authenticated BLE relay participation audit logs (zero sender PII).
- **Fields:** `incidentId`, `relayUserId`, `relayDeviceReference`, `receivedAt`, optional `forwardedAt`, `relayStatus` (`DETECTED` | `ACCEPTED` | `FORWARDED` | `SYNCED_CLOUD`), `hopCount` (`0..10`).

### 4. `/community_reports/{reportId}`
Community hazard reports. Deterministic `reportId` existence checks (`resource == null`) are allowed for idempotent offline sync; existing document reads require `visibility == 'COMMUNITY'` or `authorUid == request.auth.uid`.
- **Fields:** `authorUid`, `visibility` (`COMMUNITY`), `anonymous`, `reporterLabel`, `category` (`HARASSMENT` | `UNSAFE_LOCATION` | `POOR_LIGHTING` | `SUSPICIOUS_ACTIVITY` | `SAFE_HAVEN`), `severity` (`LOW` | `MEDIUM` | `HIGH`), `locationLabel`, `mapX`, `mapY`, `description`, `hasEvidencePhoto`, `status` (`OPEN` | `REVIEWED` | `RESOLVED`), `createdAt`, `updatedAt`.

### 5. `/volunteers/{volunteerId}`
Self-managed public helper profiles (`visibility == 'PUBLIC'`, `verificationStatus` starts at `SELF_REGISTERED`).

---

## Local On-Device Storage (Android Room v3)

`SafeHerDatabase` (`version = 3`, non-destructive `MIGRATION_1_2` and `MIGRATION_2_3`):
- `offline_sos_packets` — Indexed offline Normal/Duress SOS queue (`syncedToCloud`, `createdAtMs`).
- `local_evidence_items` — Encrypted local evidence records awaiting metadata sync.
- `offline_community_reports` — Queued offline community safety reports synced idempotently by `SafeHerOfflineSyncWorker`.
- `offline_map_regions` — Downloaded map region metadata, status (`DOWNLOADING`, `PAUSED`, `READY`, `CANCELLED`, `FAILED`), active flag, and local tile folder path (`filesDir/offline_maps/<regionId>/<z>/<x>/<y>.png`).
- `location_breadcrumbs` — Recent GPS breadcrumbs captured during active journeys or SOS.
- `safety_alerts` — Local alert feed and notification history.
- `SecurityPrefsStore` — Android Keystore AES-GCM encrypted preferences and persisted active emergency session.

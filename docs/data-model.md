# SafeHer Data Model

SafeHer shares a single Cloud Firestore database across Android and iOS clients, enforced by zero-trust rules in `firestore.rules`.

## Authentication Requirement

All owner-private collections require:
- An authenticated Firebase Auth user (`request.auth != null`)
- A verified email token (`request.auth.token.email_verified == true`)

PINs (Normal PIN and Duress PIN) are **never** stored in Firestore. They exist only locally as salted PBKDF2-HMAC-SHA256 hashes protected by Android Keystore AES-GCM (Android) or Keychain Services (iOS).

---

## Firestore Collections

### 1. `/users/{userId}`
Owner-private profile document (`request.auth.uid == userId`).
- Required fields: `userId`, `fullName`, `email`, `createdAt`, `updatedAt`
- Optional fields: `phone`, `dob`, `address`, `bloodGroup`, `medicalNotes`, `photoUri`, `language` (`en` | `hi` | `gu`), `twoFactorEnabled`, `volunteerMode`, `shakeSosEnabled`, `silentSosDefault`, `autoAudioRecord`, `trustedDevicesCount`

Subcollections under `/users/{userId}`:
- `guardians/{guardianId}` — Trusted contacts (`name`, `phone`, `relation`, `priority` 1..10, `verified`, `liveShareEnabled`, `inviteStatus` in `INVITED` | `VERIFIED` | `PENDING`, `createdAt`, `updatedAt`)
- `incidents/{incidentId}` — SOS history (`triggerType`, `status` in `ACTIVE` | `RESOLVED` | `CANCELLED`, `silentMode`, `latitude`, `longitude`, `locationLabel`, `deliveryStatus`, `meshHops`, optional `aiSummary`, `audioEvidenceId`, `notes`). Terminal state locked once `RESOLVED` or `CANCELLED`.
- `journeys/{journeyId}` — Safe journey logs (`originLabel`, `destinationLabel`, `routeType`, `etaMinutes`, `checkInMinutes`, `status`, `sharedWithGuardians`, `autoSosEnabled`, `missedCheckIns`). Terminal state locked once `COMPLETED`.
- `evidence/{evidenceId}` — Encrypted evidence vault metadata (`mediaType` in `AUDIO` | `PHOTO` | `VIDEO`, `title`, `encrypted`, `checksum`, `latitude`, `longitude`, `locationLabel`, `localFileName`, optional `incidentId`, `durationSec`).
- `usage/{YYYY-MM-DD}` — Server-enforced AI quota ledger (max 30 requests/day, minimum 5-second cooldown, deletion forbidden).

### 2. `/emergency_events/{incidentId}`
Owner-private Normal and Duress SOS synchronization documents.
- Strict allow-list: `incidentId`, `userId`, `createdAt`, `updatedAt`, `emergencyType` (`NORMAL` | `DURESS`), `status` (`ACTIVE` | `RESOLVED` | `CANCELLED`), `location` (`latitude`, `longitude`, `label`, `available`), `locationAccuracy`, `relayStatus` (`NONE` | `QUEUED_OFFLINE` | `ADVERTISING_BLE` | `RELAYED` | `SYNCED`).
- Rejects any shadow or PIN fields. Terminal-locked once `RESOLVED` or `CANCELLED`.

### 3. `/emergency_relay_logs/{relayLogId}`
Authenticated BLE relay participation audit logs (zero sender PII).
- Fields: `incidentId`, `relayUserId`, `relayDeviceReference`, `receivedAt`, optional `forwardedAt`, `relayStatus` (`DETECTED` | `ACCEPTED` | `FORWARDED` | `SYNCED_CLOUD`), `hopCount` (`0..10`).

### 4. `/community_reports/{reportId}`
Community hazard reports. Reads require filtered queries (`visibility == 'COMMUNITY'` or `authorUid == request.auth.uid`).
- Fields: `authorUid`, `visibility` (`COMMUNITY`), `anonymous`, `reporterLabel`, `category` (`HARASSMENT` | `UNSAFE_LOCATION` | `POOR_LIGHTING` | `SUSPICIOUS_ACTIVITY` | `SAFE_HAVEN`), `severity` (`LOW` | `MEDIUM` | `HIGH`), `locationLabel`, `mapX`, `mapY`, `description`, `hasEvidencePhoto`, `status` (`OPEN` | `REVIEWED` | `RESOLVED`), `createdAt`, `updatedAt`.

### 5. `/volunteers/{volunteerId}`
Self-managed community helper profiles (`visibility == 'PUBLIC'`, `verificationStatus` starts at `SELF_REGISTERED`).

---

## Local On-Device Storage (Android Room)

- `offline_sos_packets` — Queued Normal/Duress SOS payloads awaiting network sync or BLE relay.
- `location_breadcrumbs` — Timestamped GPS breadcrumbs captured during active journeys or SOS.
- `safety_alerts` — Local alert feed and notification history.
- Encrypted `SecurityPrefsStore` — Android Keystore AES-GCM encrypted local preferences and persisted active emergency session (`PersistedEmergencySession`).

# SafeHer — Post-Launch Health & SOS Reliability Monitoring Guide

## 1. Current Monitoring Status (Honest Baseline)

| Area | Current Implementation | Remaining Integration Work |
|---|---|---|
| **Local Security & Diagnostic Logging** | `SafeHerSecurityLogger` (Android) + `TelemetrySanitizer` in `:shared` (deterministically scrubs emails, phone numbers, JWT/Bearer tokens, GPS coordinates, and PIN digits) | Wire remote crash sink when Crashlytics is enabled |
| **Firebase Crashlytics** | **Not yet enabled** in Gradle / SwiftPM | Add `com.google.firebase:firebase-crashlytics` (Android) & `FirebaseCrashlytics` (iOS) prior to external beta |
| **Firebase Performance Monitoring** | **Not yet enabled** | Add `firebase-perf` (Android) & `FirebasePerformance` (iOS) with custom startup/SOS traces |
| **SOS 6-Stage Lifecycle Tracking** | Defined in `SosLifecycleStage` (`:shared`) and persisted across `emergency_events` (`lifecycleStatus`) & `users/{uid}/notifications` (`status`) | Add Cloud Function metrics dashboard for notification provider delivery latency |

---

## 2. Priority Signals to Monitor Post-Launch

### P0 — Emergency SOS Reliability (Highest Priority)
Track counts and failure ratios across all 6 lifecycle stages (`SosLifecycleStage`):
1. `SOS_INITIATED` (activation attempts vs. user cancellations)
2. `SOS_EVENT_RECORDED` (local Room/JSON persistence & Firestore `emergency_events` write latency)
3. `EMERGENCY_NOTIFICATION_REQUESTED` (Cloud Function trigger rate)
4. `NOTIFICATION_DELIVERY_STATUS_UPDATED` (strictly separating `CREATED` -> `SENT_TO_PROVIDER` -> `DELIVERED` / `FAILED`)
5. `LOCATION_SHARING_STATUS_UPDATED` (GPS fix availability vs. permission-denied rate)
6. `EMERGENCY_EVENT_COMPLETED_OR_CANCELLED` (Normal PIN resolution vs. Duress escalation vs. duplicate-SOS suppressions)

### P1 — Authentication, Firebase & Connectivity
- App cold-start crashes and startup failures
- Google Sign-In failure codes (`NO_GOOGLE_ACCOUNT`, `NETWORK_UNAVAILABLE`, `MISCONFIGURED`, `DUPLICATE_ACCOUNT`)
- Sign in with Apple failures (`missingNonce`, `revoked`, `accountExistsWithDifferentCredential`)
- Firestore `PERMISSION_DENIED` spikes (never weaken rules — inspect client payload schema or token refresh)
- Offline sync queue backlog size & retry failure rate (`SafeHerOfflineSyncWorker` / `OfflineSyncCoordinator`)

### P2 — Device Permissions, Background Services & Performance
- Location permission denial / degraded-accuracy rate
- Android `EmergencyBackgroundService` foreground service start failures (Android 14/15/16 FGS restrictions)
- Cold startup time, frame drops, battery drain during active Safe Journey tracking

---

## 3. Mandatory Privacy Rules for All Logs & Telemetry

**NEVER** send or log any of the following in Crashlytics, Analytics, Logcat, or Xcode Console:
- Passwords, Firebase ID tokens, OAuth tokens, or raw Apple nonces
- 4-digit Normal or Duress PINs (plaintext or hashed)
- Precise latitude/longitude coordinates or home/work addresses
- Emergency contact names, phone numbers, or email addresses

All diagnostic summaries must pass through `TelemetrySanitizer.scrub(...)` before logging.

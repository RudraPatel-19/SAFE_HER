# SafeHer Security Architecture & Controls

This document summarizes the verified security controls, trust boundaries, and known limitations in SafeHer (Android, iOS, KMP `:shared`, and Firebase). SafeHer does **not** claim formal security certification.

---

## 1. Authentication & Session Security

- **Firebase Authentication:** Email/Password registration and sign-in on Android (`AuthRepository`, `EmailPasswordAuthHelper`) and iOS (`AuthRepository.swift`), with Android Google Sign-In via Jetpack Credential Manager. Anonymous auth is disabled.
- **Anti-Enumeration & Brute-Force Throttling:** Login and password-reset responses return generic messages (`AuthBruteForceProtector`: 5 failed attempts trigger a 15-minute cooldown; progressive backoff per account/device).
- **Expired Session Handling:** `SafeHerOfflineSyncWorker` validates the Firebase ID token (`getIdToken(false)`) prior to background writes and halts immediately (`Result.failure()`) on `UNAUTHENTICATED` or `PERMISSION_DENIED` rather than looping retries.
- **Manual Firebase Console Step Required:** Email/Password sign-in must be enabled in **Firebase Console → Authentication → Sign-in method** before live sign-up/login works on real devices.

---

## 2. Cloud Firestore Security (`firestore.rules`)

- **Named Database:** `ai-studio-android-safeher-fa01a0d7-fde8-4d80-bfee-972a3cc38b99`.
- **Default Deny:** Root catch-all denies all reads and writes (`allow read, write: if false`).
- **Owner Isolation:** `users/{uid}`, `guardians`, `incidents`, `journeys`, `evidence`, `emergency_events`, and `emergency_relay_logs` enforce strict `request.auth.uid` ownership.
- **Field & Schema Validation:** Strict allowlists (`hasOnly`), type/range checks (lat `-90..90`, lng `-180..180`), markup/script rejection (`hasNoMarkup`), timestamp anti-spoofing (`<= request.time`), and terminal-state locking once incidents are `RESOLVED`/`CANCELLED` or journeys are `COMPLETED`.
- **AI Rate Limiting:** Per-user `users/{uid}/usage/{YYYY-MM-DD}` enforces max 30 AI requests/day and a 5-second burst interval; deletion of usage ledgers is blocked.
- **Automated Verification:** 11/11 rules unit tests pass against the local Firebase Firestore Emulator (`scripts/firestore.test.js`), covering unauthenticated denial, cross-user read/write/delete denial, terminal locking, and owner account deletion.

---

## 3. Local Storage, Secrets & Transport

- **Device-Only PIN Storage:** 4-digit Normal and Duress PINs are hashed with salted PBKDF2-HMAC-SHA256 (`120,000` iterations, constant-time verification) and encrypted via Android Keystore (`AES-256-GCM`) / iOS Keychain. Plaintext PINs and hashes are **never** uploaded to Firestore.
- **Evidence Vault:** Audio/photo evidence is encrypted on-device with Android Keystore AES-256-GCM (`EvidenceVaultCrypto`), canonical path-traversal confinement, and non-executable `FileProvider` sharing (`application/octet-stream`).
- **Transport & Manifest Hardening:** `android:allowBackup="false"`, `android:usesCleartextTraffic="false"`, HTTPS-only `network_security_config.xml`, non-exported background service (`EmergencyBackgroundService`), and `neverForLocation` flags on Android 12+/13+ BLE/Wi-Fi scan permissions.
- **Logging Hygiene:** Auth helpers, sync workers, and `FirestoreErrorHandler` redact secrets, mask email addresses, and redact raw Firebase UIDs (`users/[redacted]/...`) from logcat output.
- **Secrets Management:** No hardcoded API keys or upload keystores in source code. Release signing secrets are injected exclusively via GitHub Actions Secrets (`ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`).

---

## 4. Bluetooth Low Energy (`0xFE9A`) Security & Honest Limitations

- **Frame Design:** Compact 18-byte `0xFE9A` frames carry zero sender PII (no name, phone, email, or GPS coordinates)—only a 6-byte SHA-256 incident token, flags, hop count (`0..5`), epoch timestamp, TTL, and 4-byte HMAC-SHA256 tag verified in constant time.
- **Replay & Abuse Controls (Android & iOS):** Both platforms enforce TTL expiry, 10-minute maximum future clock-skew rejection, max 5 hops, explicit peer opt-in (`bleRelayOptIn`), and bounded 256-entry TTL-pruned replay caches (iOS UI frame buffer capped at 50).
- **Known Residual Risk (Static Protocol Key):** The BLE frame HMAC uses a static app-embedded protocol domain key (`SHA-256("SafeHer.BLE.EmergencyRelay.Auth.v1")`). This prevents accidental noise and casual spoofing, **not** a reverse-engineered adversary forging frames. Per-incident asymmetric signatures or rotating backend-issued keys would be required to defeat targeted RF forgery.
- **No Guaranteed Relay Delivery:** BLE range, OS background throttling (especially iOS stripping `CBAdvertisementDataServiceDataKey` in background), and nearby SafeHer peer density are outside app control.

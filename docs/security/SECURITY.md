# SafeHer Security Architecture & Controls

This document summarizes SafeHer's security architecture, trust boundaries, and known limitations across Android, iOS, KMP `:shared`, and Firebase. SafeHer does **not** claim formal security certification. For public privacy summaries see [`docs/public/privacy-overview.md`](../public/privacy-overview.md); for vulnerability reporting see [`docs/public/security-contact.md`](../public/security-contact.md); for operational hardening notes see [`docs/internal/security-audit.md`](../internal/security-audit.md).

---

## 1. Authentication & Session Security

- **Firebase Authentication:** Email/Password registration and sign-in alongside platform native providers (Google Sign-In via Jetpack Credential Manager on Android; Sign in with Apple via `AuthenticationServices` on iOS). Anonymous authentication is disabled.
- **Anti-Enumeration & Brute-Force Throttling:** Login and password-reset flows return non-enumerating errors and apply progressive brute-force cooldowns.
- **Expired Session Handling:** Background sync validates the active session token before cloud writes and stops cleanly on `UNAUTHENTICATED` or `PERMISSION_DENIED` responses.
- **Console Configuration Required:** Production sign-in providers must be enabled in **Firebase Console → Authentication → Sign-in method**.

---

## 2. Cloud Firestore Security (`firestore.rules`)

- **Default Deny:** Root catch-all denies all reads and writes (`allow read, write: if false`).
- **Owner Isolation:** `users/{uid}` and private subcollections (`guardians`, `incidents`, `journeys`, `evidence`, `emergency_events`, `emergency_relay_logs`, `feedback`) enforce strict `request.auth.uid` ownership.
- **Field & Schema Validation:** Strict allowlists (`hasOnly`), coordinate range checks, markup rejection, server-timestamp bounds, and terminal-state locking once incidents are `RESOLVED`/`CANCELLED` or journeys are `COMPLETED`.
- **AI Rate Limiting:** Per-user usage subcollections enforce daily request limits and burst cooldowns; deletion of usage ledgers is blocked.

---

## 3. Local Storage, Secrets & Transport

- **Device-Only PIN Storage:** 4-digit Normal and Duress PINs are hashed locally using salted PBKDF2-HMAC-SHA256 (`120,000` iterations, constant-time comparison) protected by Android Keystore / iOS Keychain. Plaintext PINs and hashes are **never** uploaded to Firestore.
- **Evidence Vault:** Encrypted on-device storage with canonical path confinement and non-executable sharing semantics.
- **Transport & Build Hardening:** `android:allowBackup="false"`, `android:usesCleartextTraffic="false"`, HTTPS-only `network_security_config.xml`, non-exported background services, R8 release minification/resource shrinking, and `neverForLocation` flags on nearby-scan permissions.
- **Logging Hygiene:** Client logs and crash/error handlers redact email addresses, tokens, and user identifiers.
- **Secrets Management:** Release signing certificates and Firebase config secrets are injected via CI/CD Secrets and excluded from Git.

---

## 4. Bluetooth Low Energy (`0xFE9A`) Security & Honest Limitations

- **Frame Design:** Compact 18-byte frames carry zero sender PII (no name, phone, email, or GPS coordinates)—only an incident token, flags, bounded hop count, timestamp, TTL, and truncated HMAC-SHA256 tag.
- **Replay & Abuse Controls:** Clients enforce TTL expiry, clock-skew bounds, hop limits, explicit peer opt-in, and bounded replay caches.
- **Known Residual Limitation:** Because peer-to-peer offline relays operate without server connectivity, offline RF frames rely on protocol-level authentication rather than live server verification, and physical relay delivery depends on OS background scheduling and nearby device density.

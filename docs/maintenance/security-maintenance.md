# SafeHer — Ongoing Privacy & Security Maintenance Guide

## 1. Recurring Security Review Schedule

| Cadence | Check | Action |
|---|---|---|
| **Every PR (Automated)** | Static hygiene check (`signInAnonymously`, deprecated `GoogleSignInClient`, hardcoded `.apps.googleusercontent.com`), full KMP/Android unit tests | Block merge on failure |
| **Every Rules Change** | `firebase emulators:exec --only firestore "node --test scripts/testing/firestore.test.js"` | Require 100% pass before `firebase deploy --only firestore:rules` |
| **Monthly** | Dependency vulnerability check (Gradle / SwiftPM / Firebase BOM / OkHttp / Coil / Credentials) | Patch Critical/High CVEs within 7 days |
| **Quarterly** | Full review of `firestore.rules`, `firebase/storage/storage.rules`, Android/iOS permissions, App Check attestation, Privacy Policy accuracy, and account deletion flow | Log findings & fixes in security changelog |
| **Every Major OS Release** | Android & iOS permission behavior, FGS restrictions, Keystore/Keychain migration, Sign in with Apple & Credential Manager SDK updates | Verify on physical test devices before updating supported OS list |

---

## 2. Non-Negotiable Security Invariants

1. **Owner Data Isolation:** No user may read or modify another user's `users/{uid}`, `guardians`, `incidents`, `journeys`, `evidence`, `notifications`, `fcm_tokens`, or `feedback` documents.
2. **Location Privacy:** `location_shares/{uid}` requires explicit owner opt-in, finite `expiresAtMs`, verified email or explicit UID allow-list, and immediate owner revocation.
3. **Zero Credential Persistence:** Passwords, Firebase ID tokens, raw Apple nonces, and 4-digit PINs (plaintext or hashed) must never be written to Firestore, Storage, or diagnostic logs.
4. **Least-Privilege Permissions:** Never add `READ_EXTERNAL_STORAGE`, `READ_MEDIA_IMAGES`, `READ_MEDIA_VIDEO`, or background location unless explicitly justified and declared in both store consoles.
5. **Security Change Log:** Every modification to `firestore.rules`, `firebase/storage/storage.rules`, auth providers, or encryption must be documented in PR descriptions and release notes.

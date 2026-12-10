# Internal Security Audit Checklist

> **Visibility Warning:** If the SafeHer GitHub repository is public, tracked files in `docs/internal/` remain publicly visible. Never commit real credentials, project IDs, API keys, or private incident artifacts here.

## Audit Scope

- **Android (`app/`):** Manifest permissions, Keystore encryption, Credential Manager Google Sign-In, R8 minification (`isMinifyEnabled = true`), lock-screen notification privacy (`VISIBILITY_PRIVATE`), and redacted security telemetry.
- **iOS (`ios/`):** Keychain PIN protection, `SafeHer.entitlements` (Debug) vs `SafeHerRelease.entitlements` (Release `aps-environment`), `PrivacyInfo.xcprivacy`, strict ATS HTTPS transport, and payload validation.
- **Firebase (`firestore.rules`, `firebase/storage/storage.rules`, `firebase/functions/`):** Default-deny rules, owner isolation, strict schema allowlists, SVG XSS blocking on Storage uploads, server-side authorization checks in Cloud Functions, and redacted Cloud Logging.
- **CI/CD (`.github/`):** Least-privilege workflow tokens, Dependabot weekly updates, secret-pattern hygiene checks, and ephemeral signing cleanup.

## Verification Commands

```bash
./gradlew :shared:jvmTest :app:testDebugUnitTest
node --test scripts/testing/download-portal.test.js
firebase emulators:exec --only firestore "node --test scripts/testing/firestore.test.js"
```

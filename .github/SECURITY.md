# Security Policy

## Reporting a Vulnerability

Because SafeHer handles emergency location data, trusted contacts, and encrypted evidence files, please report suspected security issues responsibly:

1. **Do not** open a public GitHub issue for security vulnerabilities.
2. Contact the maintainers privately via GitHub Security Advisories (**Security → Advisories → Report a vulnerability**) or email `security@safeher.app`.
3. Include affected files, reproduction steps, and impact assessment.

## Implemented Security Architecture

| Layer | Implementation | Source Location |
|---|---|---|
| **Authentication** | Firebase Auth (Email/Password) via `AuthRepository` with mandatory email verification gate | `data/repository/AuthRepository.kt`, `auth/EmailPasswordAuthHelper.kt` |
| **Brute-Force Protection** | Exponential backoff & temporary lockout on repeated auth/PIN failures | `core/AuthBruteForceProtector.kt` |
| **Safety PIN Storage** | Salted PBKDF2-HMAC-SHA256 hashing with constant-time verification | `core/CredentialHasher.kt` |
| **Evidence Vault Encryption** | Local AES-256-GCM encryption + SHA-256 tamper-detection checksum | `core/EvidenceVaultCrypto.kt` |
| **Field-Level Local Encryption** | Android Keystore AES-GCM wrapper for sensitive local fields | `core/KeystoreFieldEncryptor.kt` |
| **Input & Media Validation** | Strict regex/length validation, HTML/script stripping, magic-byte photo/video inspection, safe deep-link URI validation | `core/SecurityInputValidator.kt`, `core/MediaUploadValidator.kt`, `core/DeepLinkValidator.kt` |
| **Cloud Database Access Control** | Zero-trust `firestore.rules` with owner-only `/users/{uid}` subcollections & server-enforced AI quota (30/day, 5s cooldown) | `firestore.rules` |
| **AI Backend Protection** | Firebase App Check (`PlayIntegrity` / `reCAPTCHA` / Debug provider) + client circuit breaker | `core/AppCheckHelper.kt`, `core/DependencyCircuitBreaker.kt` |
| **Security Telemetry** | Sanitized local audit logger (redacts PII/tokens) | `core/SafeHerSecurityLogger.kt` |

## Secret & Credential Handling Audit

- **Never commit**: `.env`, `*.jks`, `*.keystore`, `debug.keystore`, `my-upload-key.jks`, `*firebase-adminsdk*.json`, or `service-account*.json`. All of these are listed in `.gitignore`.
- **Release Signing**: Release builds read `KEYSTORE_PATH`, `STORE_PASSWORD`, and `KEY_PASSWORD` strictly from environment variables (`app/build.gradle.kts`). No release signing secrets exist in source control.
- **Note on `app/google-services.json`**:
  - Firebase Android configuration files (`google-services.json`) contain client-side project identifiers and a browser/Android API key that are embedded into every compiled APK by design. They are **not** server-side admin credentials, and security is enforced by `firestore.rules` and Firebase App Check rather than key secrecy.
  - However, you **must** restrict the Firebase Android API key in Google Cloud Console (**APIs & Services → Credentials**) to your exact Android package name (`com.aistudio.safeher.vxqrmk`) and release/debug SHA-1 certificate fingerprints.
  - Open-source forks should replace `app/google-services.json` using `app/google-services.json.example` and optionally uncomment `app/google-services.json` in `.gitignore`.
- **Note on `debug.keystore.base64`**:
  - Used exclusively for deterministic debug signing in the AI Studio preview environment. **Never** use the debug keystore for Google Play or production distribution.

## Known Security & Operational Limitations

- Client-side brute-force protection (`AuthBruteForceProtector`) defends against on-device guessing; server-side account throttling relies on Firebase Authentication's built-in rate limits.
- Evidence Vault files are stored encrypted on-device only; Firebase Storage encrypted blob upload is not yet integrated.
- Release builds currently have `isMinifyEnabled = false` in `app/build.gradle.kts`; enable R8 minification/obfuscation (`isMinifyEnabled = true`) and verify `proguard-rules.pro` before publishing to Google Play.

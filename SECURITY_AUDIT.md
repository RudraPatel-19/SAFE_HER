# SafeHer — Security Audit Report (Android & iOS)

**Audit Scope:** SafeHer Android (`app/src/main`, `com.aistudio.safeher.vxqrmk`) + SafeHer iOS (`ios/SafeHer/`) + Shared Firebase Security Rules (`firestore.rules`)  
**Environment:** Cloud Linux container (Android JVM unit tests + Live Firestore Security Rules Emulator executed; Android device runtime & iOS Xcode build/runtime are **NOT TESTED / BLOCKED** due to no physical device, no Android Emulator, and no macOS/Xcode).

---

## 1. Security Control Assessment (A.1 – A.10)

| # | Audit Area | Android Status | iOS Status (Static) | Evidence & Findings |
|---|---|---|---|---|
| **A.1** | Firebase Authentication | **PASS (Unit / Static)** · Device **NOT TESTED** | **PASS (Static)** · Xcode **BLOCKED** | Email/password (`AuthRepository.kt`, `EmailPasswordAuthHelper.kt`) + Google Sign-In via Jetpack `CredentialManager`. No anonymous auth (`signInAnonymously()` absent). Verification email & generic auth errors enforced (`ValidationResult.GENERIC_AUTH_ERROR`). |
| **A.2** | Firestore Security Rules | **PASS (8/8 Emulator Tests)** | **PASS (Shared Rules)** | `firestore.rules` enforces default-deny, `hasVerifiedIdentity()`, strict field allowlists (`hasAll`/`hasOnly`), immutable `createdAt`/`userId`/`emergencyType`, and terminal state locking (`RESOLVED` / `CANCELLED` immutable). Verified live against `127.0.0.1:8085`. |
| **A.3** | Cross-User Data Isolation | **PASS (Emulator Verified)** | **PASS (Shared Rules)** | `users/{uid}`, `guardians`, `incidents`, `journeys`, `evidence`, `emergency_events` strictly scope reads/writes to `request.auth.uid`. `community_reports` and `volunteers` require filtered visibility queries (`visibility == 'COMMUNITY'` / `'PUBLIC'`). Cross-user PII read and relay spoofing denied in `scripts/firestore.test.js`. |
| **A.4** | SOS & Duress PIN Storage | **PASS (Unit / Static)** | **PASS (Static)** | **Android:** 4-digit Normal & Duress PINs hashed with PBKDF2-HMAC-SHA256 (120,000 iterations, 16-byte random salt, constant-time compare in `DualPinManager.kt` / `CredentialHasher.kt`), wrapped with Android Keystore AES-GCM (`KeystoreFieldEncryptor`) in `SecurityPrefsStore.kt`, with 5-attempt brute-force lockout (`AuthBruteForceProtector`). **iOS:** `KeychainPinStore.swift` uses PBKDF2-HMAC-SHA256 (120,000 iterations, constant-time XOR compare) stored in iOS Keychain (`kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly`). PINs/hashes are **never** uploaded to Firestore (`firestore.rules` rejects PIN fields). |
| **A.5** | Hardcoded Secrets & Keys | **PASS (Static Scan)** | **PASS (Static Scan)** | Zero hardcoded private keys, passwords, or service-account tokens found in `app/src/main` or `ios/SafeHer`. Release keystore path/passwords read strictly from environment variables (`KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_PASSWORD`). `FirestoreErrorHandler.kt` masks email addresses and redacts secret patterns before logging. |
| **A.6** | Location Permissions & Privacy | **PASS (Static / Manifest)** · Device **NOT TESTED** | **PASS (Static)** · Device **BLOCKED** | `AndroidManifest.xml` declares `ACCESS_FINE_LOCATION` and `ACCESS_COARSE_LOCATION` with runtime permission checks in `SafetyHardwareMonitor.kt` and `EmergencyBackgroundService.kt`. `BLUETOOTH_SCAN` and `NEARBY_WIFI_DEVICES` set `neverForLocation`. `android:allowBackup="false"` prevents cloud/ADB backup of local encrypted evidence and PIN hashes. |
| **A.7** | User Input Validation | **PASS (Unit / Static)** | **PASS (Static)** | `SecurityInputValidator.kt` (Android) and `InputValidator.swift` (iOS) block HTML/script markup (`<script>`, `<img onerror=...>`), enforce phone E.164 normalization, clamp numeric coordinates/battery/hops, and enforce file-path confinement (`EvidenceVaultCrypto.resolveConfinedFile`) + magic-byte checks (`MediaUploadValidator`). **Fixed** emergency dialer URI sanitization in `SafetyHardwareMonitor.launchEmergencyDial()`. |
| **A.8** | Session & Auth Failure Handling | **PASS (Unit / Static)** | **PASS (Static)** | Uniform generic error responses prevent account enumeration. Progressive delay + 5-failure account lockout enforced in `AuthBruteForceProtector` (Android) and `KeychainPinStore` (iOS). |
| **A.9** | Firebase Storage Access Rules | **N/A — Not Used** | **N/A — Not Used** | Static scan confirmed zero `FirebaseStorage` / `storage.reference` usage in Android or iOS. Evidence audio/photos stay encrypted locally on device (`AES-256-GCM` via Android Keystore); only SHA-256 checksums and non-binary metadata sync to Firestore `users/{uid}/evidence`. |
| **A.10** | API & Transport Security | **PASS (Static)** | **PASS (Static)** | Zero cleartext `http://` URLs in `app/src/main` or `ios/SafeHer`. Android enforces `android:usesCleartextTraffic="false"` and `@xml/network_security_config` (`cleartextTrafficPermitted="false"`, system trust anchors only). |

---

## 2. Vulnerabilities & Security-Rule Defects Found and Fixed

| ID | Severity | Platform | File | Finding | Resolution | Status |
|---|---|---|---|---|---|---|
| **SEC-01** | **Critical** | Android | `OfflineSosMeshProtocol.kt`, `SafeHerCloudRepository.kt`, `SafeHerViewModel.kt` | UI screens passed `triggerType` values (`HOME_BUTTON`, `COUNTDOWN_SOS`, `LONG_PRESS`, `IMMEDIATE_OVERRIDE`) outside the `firestore.rules` allowlist, causing silent `PERMISSION_DENIED` on cloud SOS writes. | Added `SafeHerDomainRules.normalizeIncidentTriggerTypeForFirestore()` & `normalizeIncidentDeliveryStatusForFirestore()` enforced in repository and ViewModel + 2 regression unit tests. | **Fixed** |
| **SEC-02** | **Critical** | Android | `SafeHerViewModel.kt:648` | Escalating an active Normal SOS via Duress PIN reused `existing.incidentId` to write `emergencyType="DURESS"` into `emergency_events/{id}`, violating `firestore.rules:475` (`incoming().emergencyType == existing().emergencyType` immutability) and failing silently with `PERMISSION_DENIED`. | Always allocate a fresh duress event ID (`DUR-<epoch>-<suffix>`) so Firestore performs a clean, valid `CREATE` for the duress event without mutating the normal event's type. | **Fixed** |
| **SEC-03** | **Critical** | iOS | `ios/SafeHer/Models/FirestoreModels.swift:594`, `ios/SafeHer/ViewModels/SosViewModel.swift:292` | `toFirestoreUpdateData()` included immutable `"emergencyType"`, violating `firestore.rules:477` (`affectedKeys().hasOnly(['status', 'location', 'locationAccuracy', 'relayStatus', 'updatedAt'])`), and `escalateToDuressSilently()` attempted an in-place update from `NORMAL` to `DURESS` (guaranteed `PERMISSION_DENIED`). | Removed `"emergencyType"` from `toFirestoreUpdateData()` and updated `escalateToDuressSilently()` to create a dedicated `dur_<uuid>` incident & `emergency_events` document with `emergencyType: .duress`. | **Fixed** |
| **SEC-04** | **Medium** | Android | `SafetyHardwareMonitor.kt:301` | `launchEmergencyDial(number)` passed unvalidated strings directly into `"tel:$number"` URI and logged the raw phone number on failure. | Restricted `number` to `[0-9+*#]` (max 24 chars), reject blank inputs, and removed raw phone number from `Log.w`. | **Fixed** |

---

## 3. Executed Security Test Results

- **`SecurityHardeningTest`** (JVM Unit): **11 / 11 PASSED** (PBKDF2 PIN hashing & legacy migration, constant-time verify, brute-force lockout, HTML/XSS rejection, path traversal confinement, AES-256-GCM tamper detection, secret redaction).
- **`AuthRepositoryTest` & `EmailPasswordAuthTest`** (JVM Unit): **10 / 10 PASSED** (email/password validation, generic errors, registration/login flows).
- **`SafeHerQaSuiteTest`** (JVM Unit): **23 / 23 PASSED** (including `sos_allUiTriggerTypesMapStrictlyToFirestoreRulesAllowlist` & `sos_deliveryStatusNormalizationMatchesFirestoreRulesAndDefaultsSafely`).
- **`scripts/firestore.test.js`** (Live Firestore Emulator `127.0.0.1:8085`): **8 / 8 PASSED** (unauthenticated deny, cross-user PII deny, guardian CRUD isolation, incident terminal locking, emergency event schema & PIN rejection, community report filtered visibility & privilege escalation deny, relay log spoof deny).

---

## 4. Remaining Known Security / Verification Gaps

1. **Live Production Firebase App Check & Auth Verification (NOT TESTED):** App Check enforcement, live email verification token flow, and Google Sign-In Credential Manager token exchange require a physical Android/iOS device connected to the live Firebase project.
2. **Release Signing Keystore (BLOCKED):** Release APK/AAB signing requires provisioning a private upload keystore (`KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_PASSWORD`) outside source control.
3. **iOS Static-Only Audit (BLOCKED):** iOS Swift fixes (`FirestoreModels.swift`, `SosViewModel.swift`) were verified statically against `firestore.rules` because macOS/Xcode is unavailable in this Linux container; run `xcodebuild test` on macOS before shipping iOS.

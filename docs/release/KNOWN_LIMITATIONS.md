# SafeHer — Known Limitations & Scope Boundaries

This document records verified technical limitations in the current codebase so testers, reviewers, and users have an accurate picture of what SafeHer does and does not do today.

---

## 1. Emergency Alert Delivery Limitations

- **No Automatic Server-Side SMS / Push Gateway:** SafeHer records SOS incidents in Cloud Firestore (`emergency_events` / `incidents`), provides a one-tap **SOS 112** system dialer (`ACTION_DIAL`), and supports user-initiated SMS / share sheets. It does **not** run a Twilio/FCM server backend that automatically sends SMS/push messages to guardians or confirms guardian receipt. Accordingly, the app never displays fake "Contacts Notified / Confirmed" statuses.
- **Not a Replacement for 112 / 911:** SafeHer cannot directly dispatch police, ambulance, or fire services.
- **Local Offline Safety Mode:** When used without a Firebase account (offline mode), SOS records, guardians, and vault entries remain strictly on-device. Cloud sync does not run until the user signs in with a real Firebase Email/Password account.

---

## 2. Authentication & Backend Limitations

- **Manual Firebase Console Setup Required:** Email/Password sign-in must be enabled manually in Firebase Console (*Authentication → Sign-in method → Email/Password*) before live account creation or sign-in works.
- **Email/Password Only (No Google / Apple Sign-In Yet):** Currently only Email/Password authentication is wired across Android and iOS. Note that Apple App Store Guideline 4.8 only requires Sign in with Apple if third-party social login is added; with Email/Password alone, Sign in with Apple is not mandatory.
- **No Remote Crashlytics Telemetry Yet:** Only local sanitized logging (`SafeHerSecurityLogger`) is present; Firebase Crashlytics is not yet integrated.

---

## 3. Platform Feature Parity Differences (Android vs. iOS)

| Feature | Android (`:app`) | iOS (`ios/`) |
|---|---|---|
| Offline Raster Map Tile Downloader (Pause/Resume/Cancel/Offline Canvas) | Implemented (Room v3 + OkHttp + CARTO/OSM tile cache) | **Not implemented** — uses Apple MapKit online routing/places |
| Local Encrypted Evidence Vault (Audio/Media AES-256-GCM) | Implemented | Partial / incident metadata only |
| Background Foreground Service for Active SOS | Implemented (`EmergencyBackgroundService`) | Foreground-only (`NSLocationWhenInUseUsageDescription`, foreground CoreBluetooth) |
| KMP `:shared` Integration | Direct Gradle module dependency | Ready for macOS XCFramework build (`assembleSafeHerSharedXCFramework`); not yet linked inside Linux container |

---

## 4. Bluetooth Low Energy (`0xFE9A`) Relay Limitations

- Requires Bluetooth enabled and explicit user opt-in + runtime permissions on both sender and relay devices.
- Short radio range (~10–50m depending on environment and obstacles) and foreground execution constraints on iOS.
- Relays anonymized 18-byte frames only (max 5 hops, timestamped + HMAC-tagged); requires a nearby SafeHer user with connectivity to forward an alert log.
- Has **not** yet been field-tested between two physical devices.

---

## 5. Verification & Environment Limitations (As of 2026-12-09)

- **Physical Devices Not Tested:** No physical Android or iOS handset was connected to this build environment.
- **macOS / Xcode Not Executed:** iOS Swift sources and `Info.plist` were audited and XML-validated statically, but `xcodegen`, SwiftPM resolution, `xcodebuild test`, and `.ipa` archiving have not run on macOS.
- **Robolectric Offline Limit:** `ExampleRobolectricTest` could not download Android SDK 36 Robolectric JARs in the offline test runner; all 9 pure-JVM Android test suites (73 tests), `:shared:jvmTest` (10 tests), and Firebase Firestore Emulator rules tests (11 tests) passed.
- **Release Signing Keystore:** External permanent upload keystore (`my-upload-key.jks`) is intentionally absent from Git; Android Release Kotlin, LintVital, and AAB packaging passed, stopping only at `:app:signReleaseBundle`.

# SafeHer — Pre-Release Store & Configuration Audit

**Audit Date:** 2026-12-09  
**Scope:** Android (`:app`), iOS (`ios/`), Shared KMP (`:shared`), Firebase Backend, CI/CD

Status legend:
- `PASS` — Verified directly in source/build/tests.
- `NEEDS FIX` — Code or configuration change recommended before public launch.
- `BLOCKED` — Depends on external manual credentials, console toggles, or macOS/hardware unavailable in this container.
- `NOT VERIFIED` — Cannot be verified without physical devices or macOS/Xcode.

---

## 1. Android Release Configuration Audit

| Check | Current Value / Evidence | Status | Action Required |
|---|---|---|---|
| `applicationId` | `com.aistudio.safeher.vxqrmk` (`app/build.gradle.kts`) | **PASS** | Confirm final Play Console package ID before first Play upload (immutable after first Play submission). |
| `minSdk` / `targetSdk` / `compileSdk` | `24` / `36` / `36.1` | **PASS** | Meets Google Play target API requirements. |
| Versioning (`versionCode` / `versionName`) | `1` / `1.0.0` via `gradle.properties` (`safeher.versionCode`, `safeher.versionName`) | **PASS** | Increment `versionCode` strictly on every Play upload. |
| Release Kotlin & LintVital | `:app:compileReleaseKotlin` & `:app:lintVitalRelease` succeeded | **PASS** | — |
| Release AAB Packaging | `:app:packageReleaseBundle` succeeded | **PASS** | — |
| Release Upload Keystore Signing | `:app:signReleaseBundle` failed: `my-upload-key.jks` absent (expected in Git) | **BLOCKED** | Generate permanent upload keystore locally and supply via `KEYSTORE_PATH` or GitHub Secrets (`ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS=upload`, `ANDROID_KEY_PASSWORD`). |
| R8 / Code Shrinking (`isMinifyEnabled`) | Currently `false` in `app/build.gradle.kts`; keep rules added in `app/proguard-rules.pro` | **NEEDS FIX** | After physical release testing, evaluate enabling `isMinifyEnabled = true` and `isShrinkResources = true` (outside AI Studio template constraints) to reduce APK/AAB size and obfuscate code. |
| Debuggable / Cleartext / Backup Flags | `usesCleartextTraffic="false"`, `allowBackup="false"`, `network_security_config.xml` | **PASS** | — |
| Launch Theme / Cold Start | `values/themes.xml` & `values-v31/themes.xml` set `#F8F7FC` background + shield splash icon | **PASS** | Verify visually on physical Android 12–16 devices. |
| Play Policy — Storage Permissions | Zero `READ_EXTERNAL_STORAGE` / `READ_MEDIA_*`; uses Photo Picker | **PASS** | — |
| Play Policy — Foreground Service | `FOREGROUND_SERVICE_LOCATION` & `FOREGROUND_SERVICE_CONNECTED_DEVICE` declared for `EmergencyBackgroundService` | **NEEDS FIX (Declaration)** | Must submit Google Play Foreground Service declaration + demo video in Play Console before production review. |
| Play Policy — Sensitive Permissions | `ACCESS_FINE_LOCATION`, `CAMERA`, `RECORD_AUDIO`, `BLUETOOTH_*`, `NEARBY_WIFI_DEVICES`, `POST_NOTIFICATIONS` | **PASS (In-App)** | Must document exact user-triggered justification in Play Console Data Safety & Permissions forms. |
| App Check (Release) | `RecaptchaAppCheckProviderFactory` in `AppCheckHelper.kt` (`R.string.recaptcha_site_key`) | **NEEDS FIX / VERIFY** | Verify `recaptcha_site_key` is populated with a valid reCAPTCHA Enterprise / Play Integrity key and registered in Firebase App Check before enforcing App Check. |

---

## 2. iOS Release Configuration Audit

| Check | Current Value / Evidence | Status | Action Required |
|---|---|---|---|
| Bundle Identifier | `com.safeher.ios.app` (`ios/project.yml`) | **NEEDS FIX (Verify)** | Register final Bundle ID in Apple Developer Portal and Firebase iOS App settings. |
| Deployment Target | iOS `17.0` (`ios/project.yml`) | **PASS** | — |
| Versioning | `MARKETING_VERSION = 1.0.0`, `CURRENT_PROJECT_VERSION = 1` | **PASS** | Increment build number on every TestFlight / App Store upload. |
| `Info.plist` XML & Keys | Fixed malformed XML (`arm64`, `UISupportedInterfaceOrientations`, `UILaunchScreen`); validated via `plistlib` | **PASS** | Verify launch screen appearance on physical iPhone. |
| Privacy Usage Strings (`Info.plist`) | `NSLocationWhenInUseUsageDescription`, `NSBluetoothAlwaysUsageDescription`, `NSUserNotificationsUsageDescription` present | **PASS** | Review exact wording against App Store Review Guidelines 5.1.1 before submission. |
| `GoogleService-Info.plist` | Only `.example` template present in Git (secrets excluded) | **BLOCKED** | Download real `GoogleService-Info.plist` from Firebase Console and place at `ios/SafeHer/Resources/GoogleService-Info.plist` on macOS before archiving. |
| Code Signing (`DEVELOPMENT_TEAM`) | Empty string `""` in `ios/project.yml` | **BLOCKED** | Set your Apple Developer Team ID and provisioning profiles in Xcode. |
| App Icon & Assets (`AppIcon`) | Configured in `ios/project.yml` (`ASSETCATALOG_COMPILER_APPICON_NAME: AppIcon`) | **NOT VERIFIED** | Verify 1024×1024 non-transparent PNG icon in `Assets.xcassets` in Xcode before App Store upload. |
| Xcode Build / XCTests / Archive | Cannot run `xcodebuild` in Linux container | **NOT VERIFIED** | Must run `xcodegen generate`, `xcodebuild test`, and Archive on macOS 14+ / Xcode 15.4+. |
| Privacy Manifest (`PrivacyInfo.xcprivacy`) | Not yet present in `ios/SafeHer/Resources/` | **NEEDS FIX** | Add Apple `PrivacyInfo.xcprivacy` declaring UserDefaults (`CA92.1`) and any required-reason APIs before App Store Connect submission. |

---

## 3. Firebase Backend & Security Audit

| Check | Evidence | Status | Action Required |
|---|---|---|---|
| Firebase Project & Named DB | `gen-lang-client-0178664543` / `ai-studio-android-safeher-fa01a0d7-fde8-4d80-bfee-972a3cc38b99` | **PASS** | — |
| Email/Password Sign-In Provider | Fails with `PROVIDER_DISABLED` until manually enabled | **BLOCKED** | Enable manually in Firebase Console → Authentication → Sign-in method → Email/Password → Save. |
| Firestore Security Rules | `firestore.rules` — 11/11 emulator tests passed | **PASS** | Deploy latest rules with `firebase deploy --only firestore:rules,firestore:indexes` before beta. |
| Account Deletion Compliance | Android & iOS both implement in-app account & cloud data deletion | **PASS (Code)** | Verify end-to-end on real devices (Play & Apple Store mandatory requirement). |
| Crash Reporting / Telemetry | Only local `SafeHerSecurityLogger`; **Firebase Crashlytics is NOT installed** | **NEEDS FIX** | Add Firebase Crashlytics (with PII scrubbing) before external beta or public release; see `MONITORING_AND_ROLLBACK.md`. |

---

## 4. Audit Summary

- **Passed:** 16 items
- **Needs Fix / Declaration Before Public Store Launch:** 5 items (Android Play FGS declaration, App Check release key verification, iOS `PrivacyInfo.xcprivacy`, Crashlytics integration, optional R8 minification verification)
- **Blocked on External Setup:** 4 items (Firebase Email/Password console toggle, Android upload keystore, iOS `GoogleService-Info.plist` + Apple Developer team)
- **Not Verified (Environment Constraint):** Physical Android/iOS testing and macOS/Xcode build/archive.

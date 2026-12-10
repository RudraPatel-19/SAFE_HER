# SafeHer — Native iOS Application (Swift & SwiftUI)

## 1. Architecture Overview

SafeHer iOS is a native iPhone application built with **Swift 5.9+**, **SwiftUI**, **MVVM**, and **Swift Concurrency**, sharing the existing Firebase project and Cloud Firestore backend with the Android app (`app/`).

- **Minimum iOS Target:** iOS 17.0
- **Dependency Manager:** Swift Package Manager (pinned `firebase-ios-sdk` `11.10.0` via `project.yml`)
- **Shared Named Cloud Firestore Database ID:**
  `ai-studio-android-safeher-fa01a0d7-fde8-4d80-bfee-972a3cc38b99`
  (Configured in `SafeHer/Resources/Info.plist` under `SafeHerFirestoreDatabaseID` and enforced in `SafeHerFirebaseConfig.swift` with zero fallback to `(default)`.)

```text
ios/
├── project.yml                         # XcodeGen specification (SwiftPM Firebase 11.10.0)
├── GoogleService-Info.plist.example    # Sanitized Firebase template (copy to Resources/GoogleService-Info.plist)
├── .gitignore                          # Excludes real GoogleService-Info.plist & Xcode artifacts
├── README.md
├── SafeHer/
│   ├── App/                            # SafeHerApp, AppCoordinator, AppEnvironment
│   ├── Core/
│   │   ├── Firebase/                   # SafeHerFirebaseConfig (explicit named Firestore DB)
│   │   ├── Networking/                 # NetworkMonitorService (NWPathMonitor)
│   │   ├── Persistence/                # OfflineEmergencyStore (.completeFileProtection JSON queue)
│   │   └── Security/                   # KeychainPinStore (PBKDF2-HMAC-SHA256), InputValidator
│   ├── DesignSystem/
│   │   ├── Theme/                      # SafeHerTheme (#B57EDC Lavender + Light/Dark surfaces)
│   │   └── Components/                 # Cards, Buttons, Banners, 4-Digit PIN Sheet
│   ├── Models/                         # FirestoreModels (exact 10-collection Android parity)
│   ├── Repositories/                   # AuthRepository, FirestoreRepository, OfflineSyncCoordinator
│   ├── Services/                       # AppleSignInCoordinator, LocationService, MapRoutingService, NotificationService, CoreBluetoothRelayService
│   ├── ViewModels/                     # Auth, Profile/Guardians, SOS, SafeRoutes, CommunityReports
│   ├── Features/                       # Onboarding, Auth (Sign in with Apple + Email), Dashboard, SOS, SafeRoutes/SafePlaces, Community, Profile/Settings
│   └── Resources/
│       ├── Info.plist                  # Location, Bluetooth, Notifications usage descriptions
│       └── SafeHer.entitlements        # Sign in with Apple capability (com.apple.developer.applesignin)
└── SafeHerTests/
    ├── AuthFlowTests.swift
    ├── BleFrameCodecTests.swift
    ├── FirestoreSchemaTests.swift
    └── OfflineQueueAndSecurityTests.swift
```

---

## 2. Prerequisites (macOS Required)

- **macOS** 14+ with **Xcode 15.4+** (or Xcode 16+) — iOS builds cannot run in Android Studio or on Linux/Windows.
- **XcodeGen** (`brew install xcodegen`) — generates `SafeHer.xcodeproj` cleanly from `ios/project.yml`.
- An Apple Developer account (required to enable **Sign in with Apple** provisioning on a physical iPhone).
- Access to the existing SafeHer Firebase Console project.

---

## 3. Firebase & Sign in with Apple Setup (Shared Project & Named Database)

1. Open the existing SafeHer project in **Firebase Console**.
2. Register an **iOS app** with your chosen iOS Bundle ID (default in `project.yml`: `com.safeher.ios.app` — update `PRODUCT_BUNDLE_IDENTIFIER` in `ios/project.yml` if you register a custom bundle ID).
3. Download the generated `GoogleService-Info.plist` and copy it to:
   ```bash
   cp ~/Downloads/GoogleService-Info.plist ios/SafeHer/Resources/GoogleService-Info.plist
   ```
   > **Security:** Never commit the real `GoogleService-Info.plist`. It is ignored by `ios/.gitignore`.
4. In **Firebase Console → Authentication → Sign-in method**, enable **Apple** and **Email/Password**.
5. In **Apple Developer Portal → Identifiers**, enable the **Sign in with Apple** capability for your App ID (`SafeHer/Resources/SafeHer.entitlements` already declares `com.apple.developer.applesignin = ["Default"]`).
6. Confirm **Cloud Firestore** contains the named database:
   `ai-studio-android-safeher-fa01a0d7-fde8-4d80-bfee-972a3cc38b99`
   with the repository's existing `firestore.rules` deployed.

See [`../docs/authentication/AUTHENTICATION.md`](../docs/authentication/AUTHENTICATION.md) for nonce verification, Apple Private Relay handling, Keychain first-login caching, and revocation checks.

---

## 4. Generating the Xcode Project, Building & Testing

```bash
cd ios
xcodegen generate
open SafeHer.xcodeproj
```

Or build and run unit tests from the macOS terminal:

```bash
cd ios
xcodegen generate

# Build for iOS Simulator
xcodebuild \
  -project SafeHer.xcodeproj \
  -scheme SafeHer \
  -destination 'platform=iOS Simulator,name=iPhone 15' \
  build

# Run XCTest suite
xcodebuild \
  -project SafeHer.xcodeproj \
  -scheme SafeHer \
  -destination 'platform=iOS Simulator,name=iPhone 15' \
  test
```

### Physical Device & TestFlight Archiving
1. Open `SafeHer.xcodeproj` in Xcode.
2. Select target **SafeHer → Signing & Capabilities** and choose your Apple Developer Team.
3. Update `PRODUCT_BUNDLE_IDENTIFIER` to match your registered Firebase iOS Bundle ID and App Store Connect bundle ID.
4. Connect an iPhone via USB (required for testing **CoreBluetooth** and real GPS) and run (`Cmd + R`), or choose **Product → Archive** to upload to TestFlight.

---

## 5. Security, Privacy & iOS Platform Constraints

- **Owner Write-Only `emergency_events`:** The iOS client writes/updates `emergency_events/{incidentId}` and performs **zero** client-side reads on `emergency_events`, honoring `firestore.rules`.
- **Device-Local Dual PINs:** 4-digit Normal & Duress PINs are hashed with salted PBKDF2-HMAC-SHA256 (120,000 iterations) and stored in iOS Keychain (`kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly`). PINs and hashes are never uploaded to Firebase.
- **Email Verification Required for Cloud Writes:** `firestore.rules` requires `email_verified == true` for Email/Password accounts. `AuthRepository.reloadAndRefreshVerificationStatus()` reloads the user and forces an ID token refresh so Firestore accepts writes immediately after clicking the verification link.
- **CoreBluetooth iOS Background Limitation:** iOS strips `CBAdvertisementDataServiceDataKey` when advertising in the background and throttles background scanning. BLE emergency advertising (`0xFE9A`) and relay scanning on iOS operate **foreground-first** and require explicit user opt-in.
- **Emergency Dispatch Disclaimer:** SafeHer records emergencies to Cloud Firestore and optional foreground BLE; it does **not** automatically dial 911/112 or dispatch police/ambulance services.

---

## 6. Troubleshooting

- **"Missing GoogleService-Info.plist" screen on launch:** Ensure `ios/SafeHer/Resources/GoogleService-Info.plist` exists, is included in the `SafeHer` target's Copy Bundle Resources phase, and has real Firebase values (no `REPLACE_WITH_` strings).
- **"Missing or insufficient permissions" in Firestore:** Verify the user's email address and tap **I Have Verified — Refresh** in `EmailVerificationView` to refresh the Firebase ID token. Also confirm `SafeHerFirestoreDatabaseID` in `Info.plist` matches `ai-studio-android-safeher-fa01a0d7-fde8-4d80-bfee-972a3cc38b99`.
- **Bluetooth shows "Unsupported" on Simulator:** iOS Simulator does not emulate Bluetooth LE hardware. Test `0xFE9A` relay broadcasting/scanning on two physical devices (iPhone <-> iPhone or iPhone <-> Android).

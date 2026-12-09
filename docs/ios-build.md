# SafeHer iOS Build, Dependencies & TestFlight Guide

SafeHer iOS is a native **Swift + SwiftUI** application targeting **iOS 17.0+** and sharing the existing Firebase project and named Cloud Firestore database (`ai-studio-android-safeher-fa01a0d7-fde8-4d80-bfee-972a3cc38b99`).

> **Platform Requirement:** Compiling, simulating, signing, archiving, and uploading SafeHer iOS **requires macOS and Xcode**. iOS builds cannot run natively on Linux or Windows.

---

## 1. Verified iOS Toolchain & Dependencies (`ios/project.yml`)

| Component | Verified Version / Configuration |
|---|---|
| Operating System | macOS 14 (Sonoma) or newer |
| Xcode | `15.4` or newer (CI uses `macos-15` runner) |
| Swift Version | `5.9` (`SWIFT_VERSION: "5.9"`) |
| Deployment Target | **iOS 17.0** |
| Project Generator | **XcodeGen** (`ios/project.yml`) |
| Default Bundle Identifier | `com.safeher.ios.app` *(update to match your registered Firebase iOS Bundle ID)* |
| Xcode Scheme | `SafeHer` (targets: `SafeHer` app + `SafeHerTests` unit tests) |
| Dependency Manager | Swift Package Manager (pinned exact release — no floating `main` branch) |
| Firebase Apple SDK | `https://github.com/firebase/firebase-ios-sdk.git` — **exact version `11.10.0`** |
| Firebase Products Linked | `FirebaseAuth`, `FirebaseFirestore`, `FirebaseAppCheck` |
| Apple Native Frameworks | `SwiftUI`, `Combine`, `MapKit`, `CoreLocation`, `CoreBluetooth`, `UserNotifications`, `Network`, `CryptoKit`, `CommonCrypto`, `Security`, `XCTest` |

---

## 2. Setup on macOS

### Step 1 — Install XcodeGen
```bash
brew install xcodegen
```

### Step 2 — Add Real `GoogleService-Info.plist` (Never Commit)
1. Open the existing SafeHer project in **Firebase Console**.
2. Register an iOS app with your chosen Bundle ID (update `PRODUCT_BUNDLE_IDENTIFIER` in `ios/project.yml` if different from `com.safeher.ios.app`).
3. Download `GoogleService-Info.plist` and copy it to:
   ```bash
   cp ~/Downloads/GoogleService-Info.plist ios/SafeHer/Resources/GoogleService-Info.plist
   ```
   Template reference: `ios/GoogleService-Info.plist.example`. Real plists are ignored by `.gitignore` and `ios/.gitignore`.
4. Verify `ios/SafeHer/Resources/Info.plist` contains:
   ```xml
   <key>SafeHerFirestoreDatabaseID</key>
   <string>ai-studio-android-safeher-fa01a0d7-fde8-4d80-bfee-972a3cc38b99</string>
   ```

### Step 3 — Generate `ios/SafeHer.xcodeproj` & Open in Xcode
```bash
cd ios
xcodegen generate
open SafeHer.xcodeproj
```
Xcode will automatically resolve Swift Package Manager dependencies (`firebase-ios-sdk` `11.10.0`).

---

## 3. Building & Running in Xcode / CLI

### Simulator Build (No Signing Required)
```bash
cd ios
xcodebuild \
  -project SafeHer.xcodeproj \
  -scheme SafeHer \
  -destination 'generic/platform=iOS Simulator' \
  CODE_SIGNING_ALLOWED=NO \
  build
```

### Run Unit Tests on Simulator
```bash
cd ios
xcodebuild test \
  -project SafeHer.xcodeproj \
  -scheme SafeHer \
  -destination 'platform=iOS Simulator,name=iPhone 16' \
  CODE_SIGNING_ALLOWED=NO
```
*(Adjust `name=iPhone 16` to match an installed Simulator listed by `xcrun simctl list devices available`.)*

### Physical iPhone Run (Required for CoreBluetooth & Live GPS)
1. In Xcode, open target **SafeHer → Signing & Capabilities**.
2. Select your **Apple Developer Team** and confirm **Automatically manage signing** is enabled.
3. Connect an iPhone via USB, select it as the run destination, and press **Cmd + R**.
4. On iOS, **CoreBluetooth Service Data advertising (`0xFE9A`) works foreground-first only** due to Apple's background peripheral restrictions.

---

## 4. Archiving & TestFlight Distribution (iOS vs Android APK)

Unlike Android APKs, iOS `.ipa` binaries **cannot** be casually sideloaded via direct link without Apple signing and provisioning profiles. Do **not** claim an IPA is downloadable unless signed and distributed through an Apple-supported channel:

1. In Xcode, select **Any iOS Device (arm64)** as destination.
2. Choose **Product → Archive**.
3. In the **Organizer** window, click **Distribute App → TestFlight & App Store**.
4. Upload to **App Store Connect**, complete export compliance prompts, and invite internal/external testers via **TestFlight**.

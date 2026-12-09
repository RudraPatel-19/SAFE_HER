# SafeHer — iOS Release & Apple App Store / TestFlight Guide

> **Verification Notice:** Because this workspace runs on Linux without macOS or Xcode, iOS compilation, XCTests, signing, and `.ipa` archiving have **not** been executed here. All steps below must be performed on macOS 14+ with Xcode 15.4+.

## 1. Prerequisites (macOS Only)

- Mac running macOS 14+ with Xcode 15.4+ and Xcode Command Line Tools.
- XcodeGen (`brew install xcodegen`).
- Paid Apple Developer Program membership (`$99/yr`) for TestFlight & App Store distribution.
- Registered iOS App in Firebase project `gen-lang-client-0178664543` with bundle ID matching `ios/project.yml` (`com.safeher.ios.app` or your final registered bundle ID).
- Real `GoogleService-Info.plist` downloaded from Firebase Console (never commit to Git).
- **Email/Password** enabled in *Firebase Console → Authentication → Sign-in method*.

---

## 2. Generate Xcode Project & Configure Firebase

```bash
# 1. Place your real Firebase iOS config (excluded from Git via .gitignore)
cp /secure/path/GoogleService-Info.plist ios/SafeHer/Resources/GoogleService-Info.plist

# 2. Generate SafeHer.xcodeproj from project.yml
cd ios
xcodegen generate
open SafeHer.xcodeproj
```

In Xcode:
1. Select the `SafeHer` target → **Signing & Capabilities**.
2. Set your **Team** (`DEVELOPMENT_TEAM`) and confirm **Bundle Identifier** matches your Firebase iOS app and App Store Connect record.
3. Verify **Signing** uses Automatic Signing (or manual App Store Distribution profile for CI).
4. Let Swift Package Manager finish resolving `firebase-ios-sdk` `11.10.0` (`FirebaseAuth`, `FirebaseFirestore`, `FirebaseAppCheck`).
5. Confirm `ios/SafeHer/Resources/Info.plist` contains `SafeHerFirestoreDatabaseID = ai-studio-android-safeher-fa01a0d7-fde8-4d80-bfee-972a3cc38b99` and valid XML (already fixed and validated in this repo).

---

## 3. Required Pre-Submission iOS Items

1. **Privacy Manifest (`PrivacyInfo.xcprivacy`):** Add a Privacy Manifest file to `ios/SafeHer/Resources/` declaring `NSPrivacyAccessedAPICategoryUserDefaults` (reason `CA92.1` for `@AppStorage`) and confirm Firebase SDK privacy manifests are bundled cleanly.
2. **App Icon (`Assets.xcassets/AppIcon`):** Supply a 1024×1024 opaque PNG icon with SafeHer's shield branding (no alpha channel / transparency).
3. **Run Automated iOS Tests & Build:**
   ```bash
   cd ios
   xcodebuild test \
     -project SafeHer.xcodeproj \
     -scheme SafeHer \
     -destination 'platform=iOS Simulator,name=iPhone 16'
   ```
4. **Physical iPhone Testing:** Run on a real iPhone (iOS 17+) to test CoreLocation, MapKit safe routes, Keychain Dual 4-digit PINs, local notifications, foreground CoreBluetooth (`0xFE9A`) relay, and cold-start splash transition.

---

## 4. Archive & Upload to TestFlight

1. Bump `MARKETING_VERSION` (e.g., `1.0.0`) and strictly increment `CURRENT_PROJECT_VERSION` (e.g., `1 → 2`) in `ios/project.yml` and regenerate the project (or update in Xcode Build Settings).
2. In Xcode, select **Any iOS Device (arm64)** as destination.
3. Choose **Product → Archive**.
4. In **Xcode Organizer**, select the archive → **Distribute App → App Store Connect → Upload**.
5. Wait for App Store Connect processing (10–30 minutes) and complete Export Compliance (SafeHer uses standard HTTPS/TLS and iOS CryptoKit/Keychain encryption — qualify under Apple standard encryption exemption or submit annual self-classification report as applicable).

---

## 5. TestFlight & App Store Review Checklist

- **Internal TestFlight:** Add internal Apple Developer team members for immediate install (no Beta App Review required).
- **External TestFlight:** Submit build for Beta App Review (requires What to Test notes, privacy policy URL, and demo login credentials).
- **App Store Review Guidelines Specific to SafeHer:**
  - **5.1.1(v) Account Deletion:** SafeHer provides in-app account & cloud data deletion from Profile — verify it works end-to-end before submission.
  - **Location & Bluetooth Justification:** `NSLocationWhenInUseUsageDescription` and `NSBluetoothAlwaysUsageDescription` clearly state foreground-only SOS/navigation/relay purpose. Do **not** enable unused background modes (`location`, `bluetooth-peripheral`) in Signing & Capabilities unless implemented and demonstrated to App Review.
  - **Emergency Disclaimer:** Clearly state in App Store metadata and onboarding that SafeHer assists personal safety but is **not** a substitute for calling local emergency services (112 / 911).
  - **Demo Account:** Supply a dedicated test Email/Password account in App Store Connect Review Information.

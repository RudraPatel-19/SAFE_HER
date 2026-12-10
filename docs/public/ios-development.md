# SafeHer iOS Development Guide

## Requirements (macOS)

- macOS 14+ with Xcode 15.4+ (minimum target: iOS 17.0)
- `XcodeGen` (`brew install xcodegen`)
- Apple Developer account for physical device signing and Sign in with Apple testing

## Setup Steps

1. Copy `ios/GoogleService-Info.plist.example` to `ios/SafeHer/Resources/GoogleService-Info.plist` with your Firebase iOS project values (excluded by `.gitignore`).
2. Update `SafeHerFirestoreDatabaseID` in `ios/SafeHer/Resources/Info.plist` if targeting a custom named Firestore database (`<FIRESTORE_DATABASE_ID>`).
3. Generate the Xcode project and run tests:

```bash
cd ios
xcodegen generate
xcodebuild -project SafeHer.xcodeproj -scheme SafeHer -destination 'platform=iOS Simulator,name=iPhone 15' test
```

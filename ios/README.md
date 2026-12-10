# SafeHer — Native iOS Application (Swift & SwiftUI)

## Overview

SafeHer iOS is a native iPhone application built with **Swift 5.9+**, **SwiftUI**, **MVVM**, and **Swift Concurrency**, connecting to the shared SafeHer Firebase backend.

- **Minimum iOS Target:** iOS 17.0
- **Dependency Manager:** Swift Package Manager (`firebase-ios-sdk` `11.10.0` via `ios/project.yml`)
- **Firestore Binding:** Configured via `SafeHerFirestoreDatabaseID` in `SafeHer/Resources/Info.plist` (copy your environment `<FIRESTORE_DATABASE_ID>`).

## Prerequisites (macOS Required)

- **macOS 14+** with **Xcode 15.4+** (or Xcode 16+)
- **XcodeGen** (`brew install xcodegen`) to generate `SafeHer.xcodeproj` from `ios/project.yml`
- Apple Developer account for device signing and **Sign in with Apple**

## Local Setup

1. Copy `ios/GoogleService-Info.plist.example` to `ios/SafeHer/Resources/GoogleService-Info.plist` using your Firebase iOS configuration (never commit the real plist).
2. Confirm `SafeHerFirestoreDatabaseID` in `ios/SafeHer/Resources/Info.plist` matches your Firebase named Firestore database (`<FIRESTORE_DATABASE_ID>`).
3. Enable **Apple** and **Email/Password** providers in Firebase Console and enable **Sign in with Apple** in Apple Developer Portal.

## Build & Test Commands

```bash
cd ios
xcodegen generate
xcodebuild \
  -project SafeHer.xcodeproj \
  -scheme SafeHer \
  -destination 'platform=iOS Simulator,name=iPhone 15' \
  test
```

See [`../docs/public/ios-development.md`](../docs/public/ios-development.md) for full developer onboarding.

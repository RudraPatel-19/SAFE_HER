# SafeHer — Native iOS Application (Swift & SwiftUI)

## Overview

SafeHer iOS is a native iPhone application built with **Swift 5.9+**, **SwiftUI**, **MVVM**, and **Swift Concurrency**, connecting to **Firebase Authentication** (identity/sessions) and **Supabase PostgreSQL + RLS + Storage** (application data).

- **Minimum iOS Target:** iOS 17.0
- **Dependency Manager:** Swift Package Manager (`firebase-ios-sdk` `11.10.0` + `supabase-swift` `>= 2.25.0` via `ios/project.yml`)
- **Backend Architecture:** Firebase Auth (`gen-lang-client-0178664543`) + Supabase Third-Party Auth (PostgreSQL + RLS + Storage). Cloud Firestore is NOT used.

## Prerequisites (macOS Required)

- **macOS 14+** with **Xcode 15.4+** (or Xcode 16+)
- **XcodeGen** (`brew install xcodegen`) to generate `SafeHer.xcodeproj` from `ios/project.yml`
- Apple Developer account for device signing and **Sign in with Apple**

## Local Setup

1. Copy `ios/GoogleService-Info.plist.example` to `ios/SafeHer/Resources/GoogleService-Info.plist` using your Firebase iOS configuration (never commit the real plist).
2. Configure `SafeHerSupabaseURL` (`https://<project-ref>.supabase.co`) and `SafeHerSupabasePublishableKey` (`sb_publishable_...` ONLY — never `sb_secret_...`) in `ios/SafeHer/Resources/Info.plist` (or via Xcode scheme environment variables `SUPABASE_URL` / `SUPABASE_PUBLISHABLE_KEY`).
3. Enable **Email/Password** (and optionally **Apple**) in Firebase Console, deploy `firebase/functions/supabase_role_claim.js`, enable Firebase Third-Party Auth in Supabase Dashboard (`gen-lang-client-0178664543`), and apply `supabase/migrations/20261211000001_safeher_firebase_auth_schema_and_rls.sql`.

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

See [`../supabase/README.md`](../supabase/README.md) and [`../docs/public/ios-development.md`](../docs/public/ios-development.md) for full backend and developer onboarding.

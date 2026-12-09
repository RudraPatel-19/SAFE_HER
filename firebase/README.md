# SafeHer Shared Firebase Backend

Both the **Android** (Kotlin + Jetpack Compose) and **iOS** (Swift + SwiftUI) apps connect to the same Firebase project and the same named Cloud Firestore database.

## Shared Backend Identifiers

- **Named Cloud Firestore Database ID:** `ai-studio-android-safeher-fa01a0d7-fde8-4d80-bfee-972a3cc38b99`
- **Authentication Provider:** Firebase Authentication (Email/Password with email verification enforced in `firestore.rules`)
- **App Attestation:** Firebase App Check (Play Integrity / Debug on Android; App Attest / Debug on iOS)

## Configuration Files

- **Security Rules:** `firestore.rules` (at repository root in the AI Studio workspace; moved into `firebase/firestore.rules` when running `scripts/reorganize-for-github.sh` on your local GitHub clone)
- **Firebase CLI Config:** `firebase.json` (at repository root in AI Studio; moved into `firebase/firebase.json` locally)
- **Schema Blueprint:** `firebase-blueprint.json`
- **Composite Indexes:** `firebase/firestore.indexes.json`
- **Rules Emulator Tests:** `scripts/firestore.test.js`

## Deploying Rules & Indexes

```bash
# Deploy Firestore rules and indexes to your existing Firebase project
firebase deploy --only firestore:rules,firestore:indexes

# Run local Firestore security rules test suite against the emulator
FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test scripts/firestore.test.js
```

## Credential Safety

- Never commit real `google-services.json`, `GoogleService-Info.plist`, service account JSONs, or `.env` files.
- Use `app/google-services.json.example` (Android) and `ios/GoogleService-Info.plist.example` (iOS) as templates.

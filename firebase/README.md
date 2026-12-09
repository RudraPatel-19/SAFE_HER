# SafeHer Shared Firebase Backend

Both the **Android** (`app/`) and **iOS** (`ios/`) applications connect to the same Firebase project and named Cloud Firestore database:

- **Named Cloud Firestore Database ID:** `ai-studio-android-safeher-fa01a0d7-fde8-4d80-bfee-972a3cc38b99`
- **Authentication:** Firebase Authentication (Email/Password — must be enabled in Firebase Console → Authentication → Sign-in method)
- **App Attestation:** Firebase App Check (Play Integrity / Debug on Android; App Attest / Debug on iOS)
- **Storage:** Firebase Storage is not used; evidence files stay encrypted on device (`AES-256-GCM`).

## Configuration Paths

- `firestore.rules` (repository root — zero-trust rules allowing newly registered authenticated users to manage their own `users/{uid}` while blocking all cross-user private access)
- `firebase.json` (repository root — database target & local emulator config)
- `firebase-blueprint.json` (repository root — schema blueprint)
- `firebase/firestore.indexes.json` (composite Firestore indexes)
- `scripts/firestore.test.js` (10-test Firestore Emulator security rules suite)

## Commands

```bash
firebase emulators:exec --only firestore "node --test scripts/firestore.test.js"
firebase deploy --only firestore:rules,firestore:indexes
```

See [`docs/security/security-and-firebase.md`](../docs/security/security-and-firebase.md) for full security details.

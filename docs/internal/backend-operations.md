# Internal Firebase Backend Operations

> **Visibility Warning:** If this repository is public, any file tracked in `docs/internal/` is also public. Replace `<FIREBASE_PROJECT_ID>` and `<FIRESTORE_DATABASE_ID>` with values from your local secure operator vault during execution.

## Target Identifiers (Placeholders Only)

- **Firebase Project:** `<FIREBASE_PROJECT_ID>`
- **Named Firestore Database:** `<FIRESTORE_DATABASE_ID>`
- **Cloud Functions Runtime:** Node.js 20 (`firebase/functions/`, Blaze plan required for v2 triggers and scheduled cleanup)

## Standard Deployment Commands

```bash
# Test security rules locally first
firebase emulators:exec --only firestore "node --test scripts/testing/firestore.test.js"

# Deploy Firestore rules, composite indexes & Storage rules
firebase use <FIREBASE_PROJECT_ID>
firebase deploy --only firestore:rules,firestore:indexes,storage

# Build and deploy Cloud Functions v2
cd firebase/functions
npm ci && npm run build
SAFEHER_FIRESTORE_DATABASE_ID=<FIRESTORE_DATABASE_ID> firebase deploy --only functions
```

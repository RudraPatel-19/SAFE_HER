# SafeHer Shared Firebase Backend

Both the **Android** (`app/`) and **iOS** (`ios/`) applications connect to a shared Firebase project and named Cloud Firestore database (`<FIRESTORE_DATABASE_ID>`).

## Components

- **Firestore Security Rules:** `firestore.rules` (owner-isolated access & schema validation)
- **Firestore Indexes:** `firebase/firestore/firestore.indexes.json`
- **Storage Security Rules:** `firebase/storage/storage.rules` (owner-isolated access & safe media MIME allowlists)
- **Cloud Functions v2:** `firebase/functions/` (push notification dispatch & scheduled share expiration)
- **Rules Test Suite:** `scripts/testing/firestore.test.js`

## Verification

```bash
firebase emulators:exec --only firestore "node --test scripts/testing/firestore.test.js"
```

See [`../docs/internal/backend-operations.md`](../docs/internal/backend-operations.md) for deployment and operations guidance.

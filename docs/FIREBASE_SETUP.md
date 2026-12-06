# Firebase Setup & Security Audit

SafeHer uses **Firebase** exclusively for three services—**Firebase Authentication (Email/Password)**, **Cloud Firestore (named database)**, and **Firebase AI Logic protected by Firebase App Check**. Firebase Storage and Firebase Cloud Messaging (FCM) are **not** integrated in this version.

---

## 1. Required Firebase Project Configuration

1. Open the [Firebase Console](https://console.firebase.google.com/) and create (or select) a project.
2. Add an **Android app** with the exact package name from `app/build.gradle.kts`:
   - **Android package name**: `com.aistudio.safeher.vxqrmk`
   - **Debug SHA-1 fingerprint** (get it via `keytool -list -v -keystore debug.keystore -alias androiddebugkey -storepass android`)
3. Download `google-services.json` and place it at:
   ```text
   app/google-services.json
   ```
   A sanitized structure reference is provided at `app/google-services.json.example`.

---

## 2. Enable Firebase Services

### A. Firebase Authentication (Email/Password Only)
1. Go to **Build → Authentication → Sign-in method**.
2. Enable **Email/Password**.
3. Keep **Google Sign-In**, **Phone**, and **Anonymous** providers disabled (they were intentionally removed from the app).
4. Ensure email verification templates are active—SafeHer enforces an email-verification gate before allowing full cloud access (`EmailPasswordAuthHelper.kt`).

### B. Cloud Firestore (Named Database + Zero-Trust Rules)
SafeHer targets a named Firestore database ID configured in `SafeHerCloudRepository.kt` (`ai-studio-android-safeher-fa01a0d7-fde8-4d80-bfee-972a3cc38b99`), or you can update `FIRESTORE_DATABASE_ID` in `SafeHerCloudRepository.kt` to `"(default)"` if using your own Firebase project's default database.

Deploy the repository's zero-trust security rules (`firestore.rules`):
```bash
firebase deploy --only firestore:rules
```

Summary of enforced `firestore.rules` policies:
- `/users/{uid}` and all subcollections (`guardians`, `incidents`, `journeys`, `evidence`, `usage`): **strictly owner-only** (`request.auth.uid == uid`), field-validated on writes.
- `/users/{uid}/usage/ai_quota`: server-enforced rate limit (**30 AI requests/day** and **5-second cooldown**).
- `/community_reports/{reportId}` and `/volunteers/{volunteerId}`: authenticated reads; author-validated creates/updates; no unrestricted public access.

### C. Firebase AI Logic & App Check
1. In Firebase Console, enable **AI Logic** (Gemini Developer API backend).
2. Go to **Build → App Check** and register your Android app:
   - **Release**: Play Integrity / reCAPTCHA Enterprise.
   - **Debug / Local Development**: Register a Debug Token under **App Check → Apps → Manage debug tokens**, then place it in your local `.env` (never committed):
     ```properties
     FIREBASE_APPCHECK_DEBUG_TOKEN=your-debug-token-uuid
     ```

---

## 3. Firebase Configuration Security Audit

| File | Audit Finding | Action Required |
|---|---|---|
| `app/google-services.json` | Contains client-side Firebase project ID (`gen-lang-client-0178664543`) and Android client API key (`AIzaSy...`). **Kept on disk** so the AI Studio build pipeline compiles out of the box. | In Google Cloud Console (**APIs & Services → Credentials**), restrict this Android API key to package `com.aistudio.safeher.vxqrmk` + your SHA-1 fingerprints. For private/production forks, replace with your own file and uncomment `app/google-services.json` in `.gitignore`. |
| `app/google-services.json.example` | Sanitized placeholder template with zero real keys. | Safe to keep committed as contributor template. |
| `firestore.rules` | Zero-trust, deny-by-default rules with schema checks. | Always test changes locally with `firestore.test.js` before deploying. |
| `.env` / `*firebase-adminsdk*.json` | Ignored in `.gitignore`. No admin SDK or service account keys exist in the repository. | Never commit `.env` or server-side credentials. |

---

## 4. Verifying Firestore Rules Locally

If you have Node.js and the Firebase CLI installed, you can execute the local Firestore rules test suite against the Firestore emulator:

```bash
firebase emulators:exec --only firestore "node --test firestore.test.js"
```

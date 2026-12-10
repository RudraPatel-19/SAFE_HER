# SafeHer — Firebase Backend & Firestore Maintenance Guide

**Project:** `gen-lang-client-0178664543`  
**Named Database:** `ai-studio-android-safeher-fa01a0d7-fde8-4d80-bfee-972a3cc38b99`  
**Rules & Indexes:** `firestore.rules`, `storage.rules`, `firebase/firestore.indexes.json`

---

## 1. Monthly Audit Checklist

1. **Firestore Query Performance & Indexes:**
   - Review composite indexes in `firebase/firestore.indexes.json` against active queries (`community_reports`, `volunteers`, `location_shares`, `emergency_events`, `assistance_requests`).
   - Confirm all client listeners use `.limit(...)` and clean up registrations on logout/view disposal to avoid read spikes.
2. **Security Rules Integrity:**
   - Run `firebase emulators:exec --only firestore "node --test scripts/firestore.test.js"` before every rules change.
   - **Hard Rule:** Never relax `firestore.rules` or `storage.rules` to work around client sync bugs; fix the client payload or token refresh instead.
3. **Authentication Hygiene:**
   - Verify **Google**, **Apple**, and **Email/Password** providers are enabled; confirm **Anonymous** sign-in remains **disabled**.
   - Audit authorized OAuth redirect domains and Android SHA-1/SHA-256 fingerprints whenever signing keys rotate.
4. **User Profile & Data Consistency:**
   - Confirm `users/{uid}` documents conform to `UnifiedAuthContract` (`authProvider`, `linkedProviders`, `profileCompleted`, `accountStatus`, `isPrivateRelayEmail`) with zero stored credentials.
   - **Never** automatically delete user accounts or safety records without explicit owner authorization (`deleteAccountAndAllData` / `deleteAccountData`).
5. **Storage & Billing Quotas:**
   - Review Firebase Storage bucket usage (`users/*/avatar`, `community_reports`, `evidence_vault`).
   - Configure Google Cloud Billing budget alerts (50%, 80%, 100%) to prevent unexpected quota cutoffs during high-traffic safety events.

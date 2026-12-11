# SafeHer Supabase + Firebase Auth Setup

SafeHer uses **Firebase Authentication** (`gen-lang-client-0178664543`) for user identity and **Supabase PostgreSQL + Storage** for all application data. Cloud Firestore is not used.

## Required Manual Dashboard Steps

1. **Enable Email/Password in Firebase Console**
   - Open Firebase Console -> Project `gen-lang-client-0178664543` -> **Authentication -> Sign-in method -> Email/Password -> Enable -> Save**.
2. **Deploy Firebase `role: "authenticated"` Custom Claim Blocking Function**
   - Deploy `firebase/functions/supabase_role_claim.js` (`beforeUserCreated` & `beforeUserSignedIn`) so every Firebase ID token carries `{ "role": "authenticated" }`.
3. **Link Firebase Auth in Supabase Third-Party Auth**
   - Open Supabase Dashboard -> **Authentication -> Third-Party Auth -> Add Integration -> Firebase Auth**.
   - Enter Firebase Project ID: `gen-lang-client-0178664543`.
4. **Apply Database Schema & RLS Policies**
   - Run `supabase/migrations/20261211000001_safeher_firebase_auth_schema_and_rls.sql` in the Supabase SQL Editor (or via `supabase db push`).
5. **Configure Client Environment Secrets (Publishable Key Only)**
   - **Android (AI Studio Secrets panel):** set `SUPABASE_URL` (`https://<project-ref>.supabase.co`) and `SUPABASE_PUBLISHABLE_KEY` (`sb_publishable_...`).
   - **iOS (`Info.plist`):** set `SafeHerSupabaseURL` and `SafeHerSupabasePublishableKey`.
   - **NEVER** put `sb_secret_...` or `service_role` keys in mobile apps. Rotate any secret key immediately if it was ever shared in chat or source control.

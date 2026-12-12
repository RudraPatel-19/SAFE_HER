# SafeHer Supabase + Firebase Authentication Backend

SafeHer uses **Firebase Authentication** as the sole identity provider and **Supabase PostgreSQL + Storage + Realtime** for all application data and media files. Cloud Firestore is not used.

## Architecture Overview

- **Identity**: Firebase Authentication (`Email/Password`, `Google Sign-In`) issues Firebase ID tokens (JWTs) whose `sub` claim is the user's Firebase UID (`text`).
- **Database**: 17 relational PostgreSQL tables protected by Row Level Security (`public.firebase_uid()` = `auth.jwt() ->> 'sub'`), never assuming PostgreSQL UUIDs for Firebase UIDs and never using `USING (true)`.
- **Realtime**: `supabase_realtime` publication enabled with `REPLICA IDENTITY FULL` on SOS alerts, emergency recipients, notifications, journeys, live locations, and danger/community reports, backed by `realtime-kt` (`postgresChangeFlow`) and polling fallback.
- **Storage**: 5 private (`public = false`) Storage buckets enforcing `{firebase_uid}/{record_id}/{unique_filename}` path ownership via `(storage.foldername(name))[1] = public.firebase_uid()`:
  - `profile-photos` (JPEG, PNG, WebP · max 10 MB)
  - `incident-images` (JPEG, PNG, WebP · max 10 MB)
  - `incident-videos` (MP4, WebM, 3GP · max 100 MB, resumable TUS uploads)
  - `voice-recordings` (M4A, AAC, WAV, MP3, OGG · max 25 MB)
  - `sos-evidence` (Encrypted evidence blobs & attachments · max 100 MB, resumable TUS uploads)

## Folder Layout

```text
supabase/
  migrations/
    20261211000001_safeher_firebase_auth_schema_and_rls.sql
    20261211000002_complete_safeher_tables_and_storage.sql
    20261211000003_realtime_publication_and_health.sql
  policies/
    rls_policies.sql
  seed/
    safe_places_seed.sql
  README.md
```

## Required Manual Supabase & Firebase Configuration

1. **Firebase Auth Custom Claim Blocking Function**
   - Deploy `firebase/functions/supabase_role_claim.js` (`beforeUserCreated` & `beforeUserSignedIn`) so every Firebase ID token contains `{ "role": "authenticated" }` for Supabase `TO authenticated` RLS policies.
2. **Link Firebase Auth in Supabase Dashboard**
   - Open Supabase Dashboard -> **Authentication -> Third-Party Auth -> Add Integration -> Firebase Auth**.
   - Enter your Firebase Project ID (matching your `google-services.json`).
3. **Run SQL Migrations & Seed (CLI or SQL Editor)**
   - With Supabase CLI: `supabase link --project-ref <project-ref> && supabase db push`
   - Or manually in **Supabase Dashboard -> SQL Editor** in order:
     1. `supabase/migrations/20261211000001_safeher_firebase_auth_schema_and_rls.sql`
     2. `supabase/migrations/20261211000002_complete_safeher_tables_and_storage.sql`
     3. `supabase/migrations/20261211000003_realtime_publication_and_health.sql`
     4. Optional curated safe places: `supabase/seed/safe_places_seed.sql`
     5. Verify RLS policies: `supabase/policies/rls_policies.sql`
4. **Configure Android Secrets (AI Studio Secrets Panel)**
   - Set `SUPABASE_URL` and `SUPABASE_PUBLISHABLE_KEY` in the **Secrets panel in AI Studio** (or `.env` for local builds).
   - **NEVER** put `SUPABASE_SECRET_KEY` or `service_role` keys in Android or iOS client apps.
   - If a secret key was ever shared in chat or version control, rotate it immediately in **Supabase Dashboard -> Project Settings -> API Keys**.
5. **Verification Checklist**
   - Confirm all 17 tables and 5 private buckets appear in Supabase Table Editor & Storage.
   - Sign in as two distinct Firebase users in SafeHer and confirm each user can read/write only their own rows and `{firebase_uid}/...` storage objects.
   - Tap **Verify Cloud Connection** under **Profile -> Offline Sync Diagnostics** to confirm live Firebase JWT + PostgREST + Realtime connectivity.

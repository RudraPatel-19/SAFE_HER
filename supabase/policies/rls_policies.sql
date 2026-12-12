-- Consolidated SafeHer Row Level Security (RLS) & Storage Policies Reference
-- Every policy evaluates Firebase UID via public.firebase_uid() = (auth.jwt() ->> 'sub').
-- Zero USING (true) policies; unauthenticated callers are denied by default.

-- Helper verification query to audit RLS enablement across all public tables:
-- select tablename, rowsecurity from pg_tables where schemaname = 'public' order by tablename;

-- Storage bucket path convention (all 5 buckets are private: public = false):
--   profile-photos/{firebase_uid}/{record_id}/{unique_filename}
--   incident-images/{firebase_uid}/{record_id}/{unique_filename}
--   incident-videos/{firebase_uid}/{record_id}/{unique_filename}
--   voice-recordings/{firebase_uid}/{record_id}/{unique_filename}
--   sos-evidence/{firebase_uid}/{record_id}/{unique_filename}

-- Re-assert RLS enabled on all 17 primary SafeHer tables
alter table if exists public.user_profiles enable row level security;
alter table if exists public.user_settings enable row level security;
alter table if exists public.guardians enable row level security;
alter table if exists public.emergency_events enable row level security;
alter table if exists public.emergency_recipients enable row level security;
alter table if exists public.incident_reports enable row level security;
alter table if exists public.incident_media enable row level security;
alter table if exists public.safe_places enable row level security;
alter table if exists public.danger_reports enable row level security;
alter table if exists public.journeys enable row level security;
alter table if exists public.journey_locations enable row level security;
alter table if exists public.saved_routes enable row level security;
alter table if exists public.notifications enable row level security;
alter table if exists public.device_tokens enable row level security;
alter table if exists public.media_metadata enable row level security;
alter table if exists public.user_consents enable row level security;
alter table if exists public.audit_logs enable row level security;

-- Ensure private-bucket status on all 5 SafeHer Storage buckets
update storage.buckets
set public = false
where id in (
  'profile-photos',
  'incident-images',
  'incident-videos',
  'voice-recordings',
  'sos-evidence'
);

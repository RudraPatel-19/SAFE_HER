-- SafeHer Complete PostgreSQL Schema, Foreign Keys, Indexes, RLS Policies,
-- and Private Storage Buckets for Firebase Third-Party Auth.
--
-- Non-destructive additive migration building on 20261211000001_safeher_firebase_auth_schema_and_rls.sql.
-- Security invariants:
--   - Firebase UIDs are TEXT, verified via public.firebase_uid() -> (auth.jwt() ->> 'sub').
--   - Never use auth.uid() or USING (true).
--   - All private user tables and all 5 private Storage buckets enforce owner-scoped RLS.
--   - Safe places are separated from private user data and read-only for authenticated users.

-- Ensure helper functions exist
create or replace function public.firebase_uid()
returns text
language sql
stable
as $$
  select coalesce(auth.jwt() ->> 'sub', '');
$$;

create or replace function public.firebase_email()
returns text
language sql
stable
as $$
  select lower(coalesce(auth.jwt() ->> 'email', ''));
$$;

create or replace function public.set_updated_at()
returns trigger
language plpgsql
as $$
begin
  new.updated_at = timezone('utc', now());
  return new;
end;
$$;

-- Tighten community_report_confirmations select policy (remove USING (true))
drop policy if exists "report_confirmations_select_authenticated" on public.community_report_confirmations;
create policy "report_confirmations_select_authenticated"
  on public.community_report_confirmations for select to authenticated
  using (length(public.firebase_uid()) > 0);

-- Add helpful indexes to existing user_profiles, guardians, emergency_events
create index if not exists idx_user_profiles_email on public.user_profiles (lower(email));
create index if not exists idx_user_profiles_updated_at on public.user_profiles (updated_at desc);

create index if not exists idx_guardians_user_created on public.guardians (user_id, created_at desc);
create index if not exists idx_guardians_guardian_uid on public.guardians (guardian_uid) where guardian_uid <> '';

create index if not exists idx_emergency_events_status_created on public.emergency_events (user_id, status, created_at desc);
create index if not exists idx_emergency_events_incident_id on public.emergency_events (incident_id);

-- ============================================================================
-- 2. USER SETTINGS (Owner-private, 1:1 with user_profiles)
-- ============================================================================
create table if not exists public.user_settings (
  user_id text primary key references public.user_profiles(user_id) on delete cascade,
  language text not null default 'en' check (language in ('en', 'hi', 'gu')),
  notifications_enabled boolean not null default true,
  night_travel_warnings boolean not null default true,
  weather_warnings boolean not null default true,
  long_stop_alerts boolean not null default true,
  share_live_location_default boolean not null default true,
  shake_sos_enabled boolean not null default true,
  silent_sos_default boolean not null default false,
  auto_audio_record boolean not null default true,
  low_battery_warning_enabled boolean not null default true,
  voice_guard_enabled boolean not null default false,
  ble_relay_opt_in boolean not null default false,
  sos_countdown_seconds integer not null default 3 check (sos_countdown_seconds in (3, 5, 10)),
  dark_mode_enabled boolean not null default false,
  high_contrast_enabled boolean not null default false,
  home_location text not null default '',
  work_location text not null default '',
  favorite_routes text[] not null default array[]::text[],
  created_at timestamptz not null default timezone('utc', now()),
  updated_at timestamptz not null default timezone('utc', now())
);

drop trigger if exists trg_user_settings_updated_at on public.user_settings;
create trigger trg_user_settings_updated_at
  before update on public.user_settings
  for each row execute function public.set_updated_at();

create or replace function public.ensure_default_user_settings()
returns trigger
language plpgsql
security definer
set search_path = public
as $$
begin
  insert into public.user_settings (
    user_id,
    language,
    shake_sos_enabled,
    silent_sos_default,
    auto_audio_record
  )
  values (
    new.user_id,
    case when new.language in ('en', 'hi', 'gu') then new.language else 'en' end,
    new.shake_sos_enabled,
    new.silent_sos_default,
    new.auto_audio_record
  )
  on conflict (user_id) do nothing;
  return new;
end;
$$;

drop trigger if exists trg_user_profiles_create_settings on public.user_profiles;
create trigger trg_user_profiles_create_settings
  after insert on public.user_profiles
  for each row execute function public.ensure_default_user_settings();

alter table public.user_settings enable row level security;

drop policy if exists "user_settings_select_own" on public.user_settings;
create policy "user_settings_select_own"
  on public.user_settings for select to authenticated
  using (user_id = public.firebase_uid());

drop policy if exists "user_settings_insert_own" on public.user_settings;
create policy "user_settings_insert_own"
  on public.user_settings for insert to authenticated
  with check (user_id = public.firebase_uid() and length(public.firebase_uid()) > 0);

drop policy if exists "user_settings_update_own" on public.user_settings;
create policy "user_settings_update_own"
  on public.user_settings for update to authenticated
  using (user_id = public.firebase_uid())
  with check (user_id = public.firebase_uid());

drop policy if exists "user_settings_delete_own" on public.user_settings;
create policy "user_settings_delete_own"
  on public.user_settings for delete to authenticated
  using (user_id = public.firebase_uid());

-- ============================================================================
-- 5. EMERGENCY RECIPIENTS (Normalized emergency dispatch & ack per recipient)
-- ============================================================================
create table if not exists public.emergency_recipients (
  id text primary key,
  emergency_event_id text not null references public.emergency_events(id) on delete cascade,
  owner_uid text not null,
  guardian_id text references public.guardians(id) on delete set null,
  recipient_uid text not null default '',
  recipient_name text not null default '',
  recipient_phone text not null default '',
  recipient_email text not null default '',
  delivery_status text not null default 'PENDING' check (
    delivery_status in ('PENDING', 'SENT', 'DELIVERED', 'ACKNOWLEDGED', 'RESPONDING', 'FAILED')
  ),
  notified_at timestamptz,
  acknowledged_at timestamptz,
  created_at timestamptz not null default timezone('utc', now()),
  updated_at timestamptz not null default timezone('utc', now())
);

create index if not exists idx_emergency_recipients_event on public.emergency_recipients (emergency_event_id);
create index if not exists idx_emergency_recipients_owner on public.emergency_recipients (owner_uid, created_at desc);
create index if not exists idx_emergency_recipients_recipient on public.emergency_recipients (recipient_uid, created_at desc) where recipient_uid <> '';

drop trigger if exists trg_emergency_recipients_updated_at on public.emergency_recipients;
create trigger trg_emergency_recipients_updated_at
  before update on public.emergency_recipients
  for each row execute function public.set_updated_at();

alter table public.emergency_recipients enable row level security;

drop policy if exists "emergency_recipients_select_owner_or_recipient" on public.emergency_recipients;
create policy "emergency_recipients_select_owner_or_recipient"
  on public.emergency_recipients for select to authenticated
  using (
    owner_uid = public.firebase_uid()
    or (recipient_uid <> '' and recipient_uid = public.firebase_uid())
    or (recipient_email <> '' and lower(recipient_email) = public.firebase_email())
  );

drop policy if exists "emergency_recipients_insert_owner" on public.emergency_recipients;
create policy "emergency_recipients_insert_owner"
  on public.emergency_recipients for insert to authenticated
  with check (
    owner_uid = public.firebase_uid()
    and exists (
      select 1 from public.emergency_events e
      where e.id = emergency_recipients.emergency_event_id
        and e.user_id = public.firebase_uid()
    )
  );

drop policy if exists "emergency_recipients_update_owner_or_recipient" on public.emergency_recipients;
create policy "emergency_recipients_update_owner_or_recipient"
  on public.emergency_recipients for update to authenticated
  using (
    owner_uid = public.firebase_uid()
    or (recipient_uid <> '' and recipient_uid = public.firebase_uid())
  )
  with check (
    owner_uid = public.firebase_uid()
    or (recipient_uid <> '' and recipient_uid = public.firebase_uid())
  );

drop policy if exists "emergency_recipients_delete_owner" on public.emergency_recipients;
create policy "emergency_recipients_delete_owner"
  on public.emergency_recipients for delete to authenticated
  using (owner_uid = public.firebase_uid());

-- ============================================================================
-- 6. INCIDENT REPORTS (Private & community-visible safety incident records)
-- ============================================================================
create table if not exists public.incident_reports (
  id text primary key,
  user_id text not null,
  sos_incident_id text references public.sos_incidents(id) on delete set null,
  community_report_id text references public.community_reports(id) on delete set null,
  report_type text not null default 'SAFETY_INCIDENT' check (
    report_type in ('SAFETY_INCIDENT', 'SOS_INCIDENT', 'HARASSMENT', 'UNSAFE_AREA', 'OTHER')
  ),
  category text not null default 'UNSAFE_LOCATION',
  severity text not null default 'MEDIUM' check (severity in ('LOW', 'MEDIUM', 'HIGH', 'CRITICAL')),
  title text not null default '',
  description text not null default '',
  latitude double precision not null default 0.0 check (latitude between -90.0 and 90.0),
  longitude double precision not null default 0.0 check (longitude between -180.0 and 180.0),
  location_label text not null default '',
  anonymous boolean not null default false,
  visibility text not null default 'PRIVATE' check (visibility in ('PRIVATE', 'COMMUNITY', 'PUBLIC')),
  status text not null default 'OPEN' check (status in ('OPEN', 'REVIEWED', 'RESOLVED', 'DISMISSED')),
  created_at timestamptz not null default timezone('utc', now()),
  updated_at timestamptz not null default timezone('utc', now())
);

create index if not exists idx_incident_reports_user_created on public.incident_reports (user_id, created_at desc);
create index if not exists idx_incident_reports_visibility_status on public.incident_reports (visibility, status, created_at desc);

drop trigger if exists trg_incident_reports_updated_at on public.incident_reports;
create trigger trg_incident_reports_updated_at
  before update on public.incident_reports
  for each row execute function public.set_updated_at();

alter table public.incident_reports enable row level security;

drop policy if exists "incident_reports_select_owner_or_shared" on public.incident_reports;
create policy "incident_reports_select_owner_or_shared"
  on public.incident_reports for select to authenticated
  using (
    user_id = public.firebase_uid()
    or (visibility in ('COMMUNITY', 'PUBLIC') and length(public.firebase_uid()) > 0)
  );

drop policy if exists "incident_reports_insert_own" on public.incident_reports;
create policy "incident_reports_insert_own"
  on public.incident_reports for insert to authenticated
  with check (user_id = public.firebase_uid() and length(public.firebase_uid()) > 0);

drop policy if exists "incident_reports_update_own" on public.incident_reports;
create policy "incident_reports_update_own"
  on public.incident_reports for update to authenticated
  using (user_id = public.firebase_uid())
  with check (user_id = public.firebase_uid());

drop policy if exists "incident_reports_delete_own" on public.incident_reports;
create policy "incident_reports_delete_own"
  on public.incident_reports for delete to authenticated
  using (user_id = public.firebase_uid());

-- ============================================================================
-- 15. MEDIA METADATA (Central metadata registry for all Storage uploads)
-- ============================================================================
create table if not exists public.media_metadata (
  id text primary key,
  user_id text not null,
  bucket_id text not null check (
    bucket_id in (
      'profile-photos',
      'incident-images',
      'incident-videos',
      'voice-recordings',
      'sos-evidence',
      'evidence-vault',
      'safeher-media'
    )
  ),
  storage_path text not null,
  original_filename text not null default '',
  sanitized_filename text not null,
  mime_type text not null,
  file_extension text not null,
  file_size_bytes bigint not null check (file_size_bytes > 0),
  media_kind text not null check (media_kind in ('IMAGE', 'VIDEO', 'AUDIO', 'ENCRYPTED_EVIDENCE', 'DOCUMENT')),
  checksum_sha256 text not null default '',
  duration_sec integer not null default 0 check (duration_sec >= 0),
  encrypted boolean not null default false,
  encryption_mode text not null default 'NONE',
  linked_table text not null default '',
  linked_record_id text not null default '',
  latitude double precision not null default 0.0,
  longitude double precision not null default 0.0,
  location_label text not null default '',
  retention_policy text not null default 'STANDARD' check (retention_policy in ('STANDARD', 'EMERGENCY_LOCKED', 'EPHEMERAL_30D', 'USER_DELETED')),
  deleted_at timestamptz,
  created_at timestamptz not null default timezone('utc', now()),
  updated_at timestamptz not null default timezone('utc', now()),
  unique (bucket_id, storage_path)
);

create index if not exists idx_media_metadata_user_bucket_created on public.media_metadata (user_id, bucket_id, created_at desc);
create index if not exists idx_media_metadata_linked on public.media_metadata (linked_table, linked_record_id) where linked_record_id <> '';

drop trigger if exists trg_media_metadata_updated_at on public.media_metadata;
create trigger trg_media_metadata_updated_at
  before update on public.media_metadata
  for each row execute function public.set_updated_at();

alter table public.media_metadata enable row level security;

drop policy if exists "media_metadata_select_own" on public.media_metadata;
create policy "media_metadata_select_own"
  on public.media_metadata for select to authenticated
  using (user_id = public.firebase_uid());

drop policy if exists "media_metadata_insert_own" on public.media_metadata;
create policy "media_metadata_insert_own"
  on public.media_metadata for insert to authenticated
  with check (user_id = public.firebase_uid() and length(public.firebase_uid()) > 0);

drop policy if exists "media_metadata_update_own" on public.media_metadata;
create policy "media_metadata_update_own"
  on public.media_metadata for update to authenticated
  using (user_id = public.firebase_uid())
  with check (user_id = public.firebase_uid());

drop policy if exists "media_metadata_delete_own" on public.media_metadata;
create policy "media_metadata_delete_own"
  on public.media_metadata for delete to authenticated
  using (user_id = public.firebase_uid());

-- ============================================================================
-- 7. INCIDENT MEDIA (Links incidents/SOS events to Storage objects & metadata)
-- ============================================================================
create table if not exists public.incident_media (
  id text primary key,
  user_id text not null,
  incident_report_id text references public.incident_reports(id) on delete cascade,
  sos_incident_id text references public.sos_incidents(id) on delete cascade,
  emergency_event_id text references public.emergency_events(id) on delete set null,
  media_metadata_id text references public.media_metadata(id) on delete set null,
  media_kind text not null check (media_kind in ('IMAGE', 'VIDEO', 'AUDIO', 'DOCUMENT')),
  bucket_id text not null check (
    bucket_id in (
      'profile-photos',
      'incident-images',
      'incident-videos',
      'voice-recordings',
      'sos-evidence',
      'evidence-vault',
      'safeher-media'
    )
  ),
  storage_path text not null,
  mime_type text not null,
  file_size_bytes bigint not null default 0 check (file_size_bytes >= 0),
  duration_sec integer not null default 0 check (duration_sec >= 0),
  checksum_sha256 text not null default '',
  encrypted boolean not null default false,
  upload_status text not null default 'UPLOADED' check (upload_status in ('PENDING', 'UPLOADING', 'UPLOADED', 'FAILED', 'DELETED')),
  created_at timestamptz not null default timezone('utc', now()),
  updated_at timestamptz not null default timezone('utc', now())
);

create index if not exists idx_incident_media_user_created on public.incident_media (user_id, created_at desc);
create index if not exists idx_incident_media_report on public.incident_media (incident_report_id) where incident_report_id is not null;
create index if not exists idx_incident_media_sos on public.incident_media (sos_incident_id) where sos_incident_id is not null;

drop trigger if exists trg_incident_media_updated_at on public.incident_media;
create trigger trg_incident_media_updated_at
  before update on public.incident_media
  for each row execute function public.set_updated_at();

alter table public.incident_media enable row level security;

drop policy if exists "incident_media_select_own" on public.incident_media;
create policy "incident_media_select_own"
  on public.incident_media for select to authenticated
  using (user_id = public.firebase_uid());

drop policy if exists "incident_media_insert_own" on public.incident_media;
create policy "incident_media_insert_own"
  on public.incident_media for insert to authenticated
  with check (user_id = public.firebase_uid() and length(public.firebase_uid()) > 0);

drop policy if exists "incident_media_update_own" on public.incident_media;
create policy "incident_media_update_own"
  on public.incident_media for update to authenticated
  using (user_id = public.firebase_uid())
  with check (user_id = public.firebase_uid());

drop policy if exists "incident_media_delete_own" on public.incident_media;
create policy "incident_media_delete_own"
  on public.incident_media for delete to authenticated
  using (user_id = public.firebase_uid());

-- ============================================================================
-- 8. SAFE PLACES (Public/verified directory separated from private user data)
-- ============================================================================
create table if not exists public.safe_places (
  id text primary key,
  external_place_id text not null default '',
  name text not null,
  category text not null default 'VERIFIED_SAFE_PLACE' check (
    category in ('POLICE', 'HOSPITAL', 'FIRE_STATION', 'VERIFIED_SAFE_PLACE', 'EMERGENCY_ASSISTANCE', 'PHARMACY', 'TRANSIT', 'SHELTER')
  ),
  latitude double precision not null check (latitude between -90.0 and 90.0),
  longitude double precision not null check (longitude between -180.0 and 180.0),
  address text not null default '',
  phone text not null default '',
  city text not null default '',
  state text not null default '',
  open_24x7 boolean not null default true,
  verified boolean not null default false,
  source text not null default 'CURATED',
  created_at timestamptz not null default timezone('utc', now()),
  updated_at timestamptz not null default timezone('utc', now())
);

create index if not exists idx_safe_places_verified_category on public.safe_places (verified, category);
create index if not exists idx_safe_places_coords on public.safe_places (latitude, longitude);

drop trigger if exists trg_safe_places_updated_at on public.safe_places;
create trigger trg_safe_places_updated_at
  before update on public.safe_places
  for each row execute function public.set_updated_at();

alter table public.safe_places enable row level security;

drop policy if exists "safe_places_select_verified_authenticated" on public.safe_places;
create policy "safe_places_select_verified_authenticated"
  on public.safe_places for select to authenticated
  using (verified = true and length(public.firebase_uid()) > 0);

-- ============================================================================
-- 9. DANGER REPORTS (Community safety hazard reports)
-- ============================================================================
create table if not exists public.danger_reports (
  id text primary key,
  user_id text not null,
  community_report_id text references public.community_reports(id) on delete set null,
  category text not null default 'UNSAFE_LOCATION',
  severity text not null default 'MEDIUM' check (severity in ('LOW', 'MEDIUM', 'HIGH', 'CRITICAL')),
  title text not null default '',
  description text not null,
  latitude double precision not null default 0.0 check (latitude between -90.0 and 90.0),
  longitude double precision not null default 0.0 check (longitude between -180.0 and 180.0),
  location_label text not null default '',
  anonymous boolean not null default false,
  visibility text not null default 'COMMUNITY' check (visibility in ('COMMUNITY', 'PUBLIC', 'PRIVATE')),
  status text not null default 'OPEN' check (status in ('OPEN', 'VERIFIED', 'RESOLVED', 'DISMISSED')),
  confirmations_count integer not null default 0 check (confirmations_count >= 0),
  created_at timestamptz not null default timezone('utc', now()),
  updated_at timestamptz not null default timezone('utc', now())
);

create index if not exists idx_danger_reports_visibility_created on public.danger_reports (visibility, status, created_at desc);
create index if not exists idx_danger_reports_user_created on public.danger_reports (user_id, created_at desc);
create index if not exists idx_danger_reports_coords on public.danger_reports (latitude, longitude);

drop trigger if exists trg_danger_reports_updated_at on public.danger_reports;
create trigger trg_danger_reports_updated_at
  before update on public.danger_reports
  for each row execute function public.set_updated_at();

alter table public.danger_reports enable row level security;

drop policy if exists "danger_reports_select_authenticated" on public.danger_reports;
create policy "danger_reports_select_authenticated"
  on public.danger_reports for select to authenticated
  using (
    user_id = public.firebase_uid()
    or (visibility in ('COMMUNITY', 'PUBLIC') and length(public.firebase_uid()) > 0)
  );

drop policy if exists "danger_reports_insert_own" on public.danger_reports;
create policy "danger_reports_insert_own"
  on public.danger_reports for insert to authenticated
  with check (user_id = public.firebase_uid() and length(public.firebase_uid()) > 0);

drop policy if exists "danger_reports_update_own" on public.danger_reports;
create policy "danger_reports_update_own"
  on public.danger_reports for update to authenticated
  using (user_id = public.firebase_uid())
  with check (user_id = public.firebase_uid());

drop policy if exists "danger_reports_delete_own" on public.danger_reports;
create policy "danger_reports_delete_own"
  on public.danger_reports for delete to authenticated
  using (user_id = public.firebase_uid());

-- ============================================================================
-- 10. JOURNEYS (Owner-private active and historical journeys)
-- ============================================================================
create table if not exists public.journeys (
  id text primary key,
  user_id text not null,
  origin_label text not null,
  destination_label text not null,
  origin_lat double precision not null default 0.0,
  origin_lng double precision not null default 0.0,
  destination_lat double precision not null default 0.0,
  destination_lng double precision not null default 0.0,
  route_type text not null default 'SAFEST_LIT',
  eta_minutes integer not null default 20 check (eta_minutes > 0),
  check_in_minutes integer not null default 5 check (check_in_minutes > 0),
  status text not null default 'ACTIVE' check (
    status in ('ACTIVE', 'PAUSED', 'COMPLETED', 'CANCELLED', 'DELAYED', 'DEVIATED', 'ESCALATED', 'SOS_ESCALATED')
  ),
  shared_with_guardians boolean not null default true,
  auto_sos_enabled boolean not null default true,
  missed_check_ins integer not null default 0 check (missed_check_ins >= 0),
  started_at timestamptz not null default timezone('utc', now()),
  ended_at timestamptz,
  created_at timestamptz not null default timezone('utc', now()),
  updated_at timestamptz not null default timezone('utc', now())
);

create index if not exists idx_journeys_user_created on public.journeys (user_id, created_at desc);
create index if not exists idx_journeys_user_status on public.journeys (user_id, status);

drop trigger if exists trg_journeys_updated_at on public.journeys;
create trigger trg_journeys_updated_at
  before update on public.journeys
  for each row execute function public.set_updated_at();

alter table public.journeys enable row level security;

drop policy if exists "journeys_select_own" on public.journeys;
create policy "journeys_select_own"
  on public.journeys for select to authenticated
  using (user_id = public.firebase_uid());

drop policy if exists "journeys_insert_own" on public.journeys;
create policy "journeys_insert_own"
  on public.journeys for insert to authenticated
  with check (user_id = public.firebase_uid() and length(public.firebase_uid()) > 0);

drop policy if exists "journeys_update_own" on public.journeys;
create policy "journeys_update_own"
  on public.journeys for update to authenticated
  using (user_id = public.firebase_uid())
  with check (user_id = public.firebase_uid());

drop policy if exists "journeys_delete_own" on public.journeys;
create policy "journeys_delete_own"
  on public.journeys for delete to authenticated
  using (user_id = public.firebase_uid());

-- ============================================================================
-- 11. JOURNEY LOCATIONS (Owner-private GPS breadcrumb trail)
-- ============================================================================
create table if not exists public.journey_locations (
  id text primary key,
  journey_id text references public.journeys(id) on delete cascade,
  user_id text not null,
  latitude double precision not null check (latitude between -90.0 and 90.0),
  longitude double precision not null check (longitude between -180.0 and 180.0),
  accuracy_meters double precision not null default -1.0,
  speed_mps double precision not null default 0.0,
  location_label text not null default '',
  source text not null default 'GPS' check (source in ('GPS', 'LAST_KNOWN', 'JOURNEY', 'NETWORK', 'MANUAL')),
  recorded_at timestamptz not null default timezone('utc', now()),
  created_at timestamptz not null default timezone('utc', now())
);

create index if not exists idx_journey_locations_journey_recorded on public.journey_locations (journey_id, recorded_at desc);
create index if not exists idx_journey_locations_user_recorded on public.journey_locations (user_id, recorded_at desc);

alter table public.journey_locations enable row level security;

drop policy if exists "journey_locations_select_own" on public.journey_locations;
create policy "journey_locations_select_own"
  on public.journey_locations for select to authenticated
  using (user_id = public.firebase_uid());

drop policy if exists "journey_locations_insert_own" on public.journey_locations;
create policy "journey_locations_insert_own"
  on public.journey_locations for insert to authenticated
  with check (user_id = public.firebase_uid() and length(public.firebase_uid()) > 0);

drop policy if exists "journey_locations_delete_own" on public.journey_locations;
create policy "journey_locations_delete_own"
  on public.journey_locations for delete to authenticated
  using (user_id = public.firebase_uid());

-- ============================================================================
-- 12. SAVED ROUTES (Owner-private favorite & safe destinations)
-- ============================================================================
create table if not exists public.saved_routes (
  id text primary key,
  user_id text not null,
  name text not null,
  origin_label text not null default '',
  destination_label text not null,
  origin_lat double precision not null default 0.0,
  origin_lng double precision not null default 0.0,
  destination_lat double precision not null default 0.0,
  destination_lng double precision not null default 0.0,
  preferred_route_type text not null default 'SAFEST_LIT',
  safety_score integer not null default 85 check (safety_score between 0 and 100),
  is_favorite boolean not null default true,
  created_at timestamptz not null default timezone('utc', now()),
  updated_at timestamptz not null default timezone('utc', now())
);

create index if not exists idx_saved_routes_user_fav on public.saved_routes (user_id, is_favorite, updated_at desc);

drop trigger if exists trg_saved_routes_updated_at on public.saved_routes;
create trigger trg_saved_routes_updated_at
  before update on public.saved_routes
  for each row execute function public.set_updated_at();

alter table public.saved_routes enable row level security;

drop policy if exists "saved_routes_select_own" on public.saved_routes;
create policy "saved_routes_select_own"
  on public.saved_routes for select to authenticated
  using (user_id = public.firebase_uid());

drop policy if exists "saved_routes_insert_own" on public.saved_routes;
create policy "saved_routes_insert_own"
  on public.saved_routes for insert to authenticated
  with check (user_id = public.firebase_uid() and length(public.firebase_uid()) > 0);

drop policy if exists "saved_routes_update_own" on public.saved_routes;
create policy "saved_routes_update_own"
  on public.saved_routes for update to authenticated
  using (user_id = public.firebase_uid())
  with check (user_id = public.firebase_uid());

drop policy if exists "saved_routes_delete_own" on public.saved_routes;
create policy "saved_routes_delete_own"
  on public.saved_routes for delete to authenticated
  using (user_id = public.firebase_uid());

-- ============================================================================
-- 13. NOTIFICATIONS (Owner-private alerts and delivery records)
-- ============================================================================
create table if not exists public.notifications (
  id text primary key,
  user_id text not null,
  title text not null,
  body text not null,
  category text not null default 'SAFETY',
  severity text not null default 'INFO' check (severity in ('INFO', 'WARNING', 'CRITICAL', 'SUCCESS')),
  status text not null default 'CREATED' check (status in ('CREATED', 'SENT', 'DELIVERED', 'READ', 'ACKNOWLEDGED', 'FAILED')),
  incident_id text not null default '',
  request_id text not null default '',
  read boolean not null default false,
  acknowledged_at timestamptz,
  created_at timestamptz not null default timezone('utc', now()),
  updated_at timestamptz not null default timezone('utc', now())
);

create index if not exists idx_notifications_user_read_created on public.notifications (user_id, read, created_at desc);
create index if not exists idx_notifications_user_created on public.notifications (user_id, created_at desc);

drop trigger if exists trg_notifications_updated_at on public.notifications;
create trigger trg_notifications_updated_at
  before update on public.notifications
  for each row execute function public.set_updated_at();

alter table public.notifications enable row level security;

drop policy if exists "notifications_select_own" on public.notifications;
create policy "notifications_select_own"
  on public.notifications for select to authenticated
  using (user_id = public.firebase_uid());

drop policy if exists "notifications_insert_own" on public.notifications;
create policy "notifications_insert_own"
  on public.notifications for insert to authenticated
  with check (user_id = public.firebase_uid() and length(public.firebase_uid()) > 0);

drop policy if exists "notifications_update_own" on public.notifications;
create policy "notifications_update_own"
  on public.notifications for update to authenticated
  using (user_id = public.firebase_uid())
  with check (user_id = public.firebase_uid());

drop policy if exists "notifications_delete_own" on public.notifications;
create policy "notifications_delete_own"
  on public.notifications for delete to authenticated
  using (user_id = public.firebase_uid());

-- ============================================================================
-- 14. DEVICE TOKENS (Owner-private push tokens per device)
-- ============================================================================
create table if not exists public.device_tokens (
  id text primary key,
  user_id text not null,
  device_id text not null,
  fcm_token text not null,
  platform text not null default 'ANDROID' check (platform in ('ANDROID', 'IOS')),
  app_version text not null default '1.0.0',
  is_active boolean not null default true,
  last_seen_at timestamptz not null default timezone('utc', now()),
  created_at timestamptz not null default timezone('utc', now()),
  updated_at timestamptz not null default timezone('utc', now()),
  unique (user_id, device_id)
);

create index if not exists idx_device_tokens_user_active on public.device_tokens (user_id, is_active);

drop trigger if exists trg_device_tokens_updated_at on public.device_tokens;
create trigger trg_device_tokens_updated_at
  before update on public.device_tokens
  for each row execute function public.set_updated_at();

alter table public.device_tokens enable row level security;

drop policy if exists "device_tokens_select_own" on public.device_tokens;
create policy "device_tokens_select_own"
  on public.device_tokens for select to authenticated
  using (user_id = public.firebase_uid());

drop policy if exists "device_tokens_insert_own" on public.device_tokens;
create policy "device_tokens_insert_own"
  on public.device_tokens for insert to authenticated
  with check (user_id = public.firebase_uid() and length(public.firebase_uid()) > 0);

drop policy if exists "device_tokens_update_own" on public.device_tokens;
create policy "device_tokens_update_own"
  on public.device_tokens for update to authenticated
  using (user_id = public.firebase_uid())
  with check (user_id = public.firebase_uid());

drop policy if exists "device_tokens_delete_own" on public.device_tokens;
create policy "device_tokens_delete_own"
  on public.device_tokens for delete to authenticated
  using (user_id = public.firebase_uid());

-- ============================================================================
-- 16. USER CONSENTS (Owner-private privacy & sensor consent ledger)
-- ============================================================================
create table if not exists public.user_consents (
  id text primary key,
  user_id text not null,
  consent_type text not null check (
    consent_type in (
      'PRIVACY_POLICY',
      'TERMS_OF_SERVICE',
      'AUTO_AUDIO_RECORDING',
      'BACKGROUND_LOCATION',
      'GUARDIAN_LIVE_SHARE',
      'BLE_MESH_RELAY',
      'AI_SAFETY_ASSISTANT'
    )
  ),
  granted boolean not null default false,
  policy_version text not null default '1.0',
  source text not null default 'ANDROID_APP',
  granted_at timestamptz,
  revoked_at timestamptz,
  created_at timestamptz not null default timezone('utc', now()),
  updated_at timestamptz not null default timezone('utc', now()),
  unique (user_id, consent_type)
);

create index if not exists idx_user_consents_user on public.user_consents (user_id, consent_type);

drop trigger if exists trg_user_consents_updated_at on public.user_consents;
create trigger trg_user_consents_updated_at
  before update on public.user_consents
  for each row execute function public.set_updated_at();

alter table public.user_consents enable row level security;

drop policy if exists "user_consents_select_own" on public.user_consents;
create policy "user_consents_select_own"
  on public.user_consents for select to authenticated
  using (user_id = public.firebase_uid());

drop policy if exists "user_consents_insert_own" on public.user_consents;
create policy "user_consents_insert_own"
  on public.user_consents for insert to authenticated
  with check (user_id = public.firebase_uid() and length(public.firebase_uid()) > 0);

drop policy if exists "user_consents_update_own" on public.user_consents;
create policy "user_consents_update_own"
  on public.user_consents for update to authenticated
  using (user_id = public.firebase_uid())
  with check (user_id = public.firebase_uid());

drop policy if exists "user_consents_delete_own" on public.user_consents;
create policy "user_consents_delete_own"
  on public.user_consents for delete to authenticated
  using (user_id = public.firebase_uid());

-- ============================================================================
-- 17. AUDIT LOGS (Owner-private append-only security & activity ledger)
-- ============================================================================
create table if not exists public.audit_logs (
  id text primary key,
  user_id text not null,
  action text not null,
  resource_type text not null default '',
  resource_id text not null default '',
  status text not null default 'SUCCESS' check (status in ('SUCCESS', 'DENIED', 'FAILED')),
  metadata jsonb not null default '{}'::jsonb,
  platform text not null default 'ANDROID',
  created_at timestamptz not null default timezone('utc', now())
);

create index if not exists idx_audit_logs_user_created on public.audit_logs (user_id, created_at desc);
create index if not exists idx_audit_logs_action_created on public.audit_logs (action, created_at desc);

alter table public.audit_logs enable row level security;

drop policy if exists "audit_logs_select_own" on public.audit_logs;
create policy "audit_logs_select_own"
  on public.audit_logs for select to authenticated
  using (user_id = public.firebase_uid());

drop policy if exists "audit_logs_insert_own" on public.audit_logs;
create policy "audit_logs_insert_own"
  on public.audit_logs for insert to authenticated
  with check (user_id = public.firebase_uid() and length(public.firebase_uid()) > 0);

-- Append-only: no UPDATE or DELETE policies for authenticated clients on audit_logs.

-- ============================================================================
-- PRIVATE STORAGE BUCKETS (All 5 buckets public = false)
-- Path format: {firebase_uid}/{record_id}/{unique_filename}
-- ============================================================================
insert into storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
values
  ('profile-photos', 'profile-photos', false, 10485760, array['image/jpeg', 'image/png', 'image/webp']),
  ('incident-images', 'incident-images', false, 10485760, array['image/jpeg', 'image/png', 'image/webp']),
  ('incident-videos', 'incident-videos', false, 104857600, array['video/mp4', 'video/webm', 'video/3gpp']),
  ('voice-recordings', 'voice-recordings', false, 26214400, array['audio/mp4', 'audio/aac', 'audio/x-aac', 'audio/wav', 'audio/x-wav', 'audio/mpeg', 'audio/ogg', 'video/mp4']),
  ('sos-evidence', 'sos-evidence', false, 104857600, array['application/octet-stream', 'image/jpeg', 'image/png', 'image/webp', 'video/mp4', 'audio/mp4', 'audio/aac', 'audio/wav', 'audio/mpeg', 'application/json'])
on conflict (id) do update set
  public = excluded.public,
  file_size_limit = excluded.file_size_limit,
  allowed_mime_types = excluded.allowed_mime_types;

-- Storage RLS Policies: strict first-folder ownership check (storage.foldername(name))[1] = public.firebase_uid()
do $$
declare
  b text;
begin
  foreach b in array array['profile-photos', 'incident-images', 'incident-videos', 'voice-recordings', 'sos-evidence']
  loop
    execute format('drop policy if exists %I on storage.objects', b || '_select_own');
    execute format(
      'create policy %I on storage.objects for select to authenticated using (bucket_id = %L and (storage.foldername(name))[1] = public.firebase_uid() and length(public.firebase_uid()) > 0)',
      b || '_select_own', b
    );

    execute format('drop policy if exists %I on storage.objects', b || '_insert_own');
    execute format(
      'create policy %I on storage.objects for insert to authenticated with check (bucket_id = %L and (storage.foldername(name))[1] = public.firebase_uid() and length(public.firebase_uid()) > 0)',
      b || '_insert_own', b
    );

    execute format('drop policy if exists %I on storage.objects', b || '_update_own');
    execute format(
      'create policy %I on storage.objects for update to authenticated using (bucket_id = %L and (storage.foldername(name))[1] = public.firebase_uid()) with check (bucket_id = %L and (storage.foldername(name))[1] = public.firebase_uid())',
      b || '_update_own', b, b
    );

    execute format('drop policy if exists %I on storage.objects', b || '_delete_own');
    execute format(
      'create policy %I on storage.objects for delete to authenticated using (bucket_id = %L and (storage.foldername(name))[1] = public.firebase_uid())',
      b || '_delete_own', b
    );
  end loop;
end $$;

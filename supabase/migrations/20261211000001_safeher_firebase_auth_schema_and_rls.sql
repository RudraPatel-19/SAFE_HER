-- SafeHer PostgreSQL Schema & Row Level Security (RLS) for Firebase Third-Party Auth
--
-- Prerequisites in Supabase Dashboard:
--   1. Authentication -> Third-Party Auth -> Add Integration -> Firebase Auth
--      Firebase Project ID: gen-lang-client-0178664543
--   2. Deploy Firebase Auth Blocking Functions (firebase/functions/supabase_role_claim.js)
--      so every Firebase user JWT includes custom claim: { "role": "authenticated" }.
--   3. Apply this migration in Supabase SQL Editor or via `supabase db push`.
--
-- Security invariants:
--   - Firebase UIDs are alphanumeric strings (TEXT), never PostgreSQL UUIDs.
--   - Ownership is verified via `public.firebase_uid()` (`auth.jwt() ->> 'sub'`), never `auth.uid()`.
--   - Every table has RLS enabled and defaults to DENY for unauthenticated (`anon`) callers.
--   - Never embed `sb_secret_...` / service-role keys in Android or iOS client apps.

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

-- ============================================================================
-- 1. USER PROFILES (Owner-private)
-- ============================================================================
create table if not exists public.user_profiles (
  user_id text primary key,
  full_name text not null default '',
  email text not null default '',
  phone text not null default '',
  dob text not null default '',
  address text not null default '',
  blood_group text not null default '',
  medical_notes text not null default '',
  photo_uri text not null default '',
  language text not null default 'en',
  two_factor_enabled boolean not null default false,
  volunteer_mode boolean not null default false,
  shake_sos_enabled boolean not null default true,
  silent_sos_default boolean not null default false,
  auto_audio_record boolean not null default true,
  trusted_devices_count integer not null default 1 check (trusted_devices_count >= 1),
  auth_provider text not null default 'password',
  linked_providers text[] not null default array[]::text[],
  profile_completed boolean not null default false,
  account_status text not null default 'ACTIVE',
  is_private_relay_email boolean not null default false,
  created_at timestamptz not null default timezone('utc', now()),
  updated_at timestamptz not null default timezone('utc', now())
);

drop trigger if exists trg_user_profiles_updated_at on public.user_profiles;
create trigger trg_user_profiles_updated_at
  before update on public.user_profiles
  for each row execute function public.set_updated_at();

alter table public.user_profiles enable row level security;

drop policy if exists "user_profiles_select_own" on public.user_profiles;
create policy "user_profiles_select_own"
  on public.user_profiles for select to authenticated
  using (user_id = public.firebase_uid());

drop policy if exists "user_profiles_insert_own" on public.user_profiles;
create policy "user_profiles_insert_own"
  on public.user_profiles for insert to authenticated
  with check (user_id = public.firebase_uid() and length(public.firebase_uid()) > 0);

drop policy if exists "user_profiles_update_own" on public.user_profiles;
create policy "user_profiles_update_own"
  on public.user_profiles for update to authenticated
  using (user_id = public.firebase_uid())
  with check (user_id = public.firebase_uid());

drop policy if exists "user_profiles_delete_own" on public.user_profiles;
create policy "user_profiles_delete_own"
  on public.user_profiles for delete to authenticated
  using (user_id = public.firebase_uid());

-- ============================================================================
-- 2. AI DAILY USAGE QUOTA (Owner-private, enforced via RPC)
-- ============================================================================
create table if not exists public.user_ai_usage (
  user_id text not null,
  day_key text not null,
  ai_requests_count integer not null default 0 check (ai_requests_count >= 0 and ai_requests_count <= 30),
  last_request_at timestamptz not null default timezone('utc', now()),
  updated_at timestamptz not null default timezone('utc', now()),
  primary key (user_id, day_key)
);

alter table public.user_ai_usage enable row level security;

drop policy if exists "user_ai_usage_select_own" on public.user_ai_usage;
create policy "user_ai_usage_select_own"
  on public.user_ai_usage for select to authenticated
  using (user_id = public.firebase_uid());

drop policy if exists "user_ai_usage_insert_own" on public.user_ai_usage;
create policy "user_ai_usage_insert_own"
  on public.user_ai_usage for insert to authenticated
  with check (user_id = public.firebase_uid());

drop policy if exists "user_ai_usage_update_own" on public.user_ai_usage;
create policy "user_ai_usage_update_own"
  on public.user_ai_usage for update to authenticated
  using (user_id = public.firebase_uid())
  with check (user_id = public.firebase_uid());

drop policy if exists "user_ai_usage_delete_own" on public.user_ai_usage;
create policy "user_ai_usage_delete_own"
  on public.user_ai_usage for delete to authenticated
  using (user_id = public.firebase_uid());

create or replace function public.consume_daily_ai_quota(
  p_day_key text,
  p_max_daily integer default 30,
  p_cooldown_seconds integer default 5
)
returns jsonb
language plpgsql
security invoker
as $$
declare
  v_uid text := public.firebase_uid();
  v_row public.user_ai_usage%rowtype;
  v_now timestamptz := timezone('utc', now());
begin
  if v_uid = '' then
    raise exception 'Authentication required' using errcode = '42501';
  end if;

  select * into v_row
  from public.user_ai_usage
  where user_id = v_uid and day_key = p_day_key
  for update;

  if not found then
    insert into public.user_ai_usage (user_id, day_key, ai_requests_count, last_request_at, updated_at)
    values (v_uid, p_day_key, 1, v_now, v_now);
    return jsonb_build_object('allowed', true, 'count', 1);
  end if;

  if v_row.ai_requests_count >= p_max_daily then
    return jsonb_build_object('allowed', false, 'reason', 'DAILY_LIMIT', 'count', v_row.ai_requests_count);
  end if;

  if extract(epoch from (v_now - v_row.last_request_at)) < p_cooldown_seconds then
    return jsonb_build_object('allowed', false, 'reason', 'COOLDOWN', 'count', v_row.ai_requests_count);
  end if;

  update public.user_ai_usage
  set ai_requests_count = v_row.ai_requests_count + 1,
      last_request_at = v_now,
      updated_at = v_now
  where user_id = v_uid and day_key = p_day_key;

  return jsonb_build_object('allowed', true, 'count', v_row.ai_requests_count + 1);
end;
$$;

-- ============================================================================
-- 3. EMERGENCY CONTACTS / GUARDIANS (Owner-private)
-- ============================================================================
create table if not exists public.guardians (
  id text primary key,
  user_id text not null,
  name text not null,
  phone text not null,
  email text not null default '',
  guardian_uid text not null default '',
  relation text not null default 'Family',
  priority integer not null default 1 check (priority >= 1 and priority <= 10),
  verified boolean not null default false,
  live_share_enabled boolean not null default true,
  invite_status text not null default 'INVITED',
  created_at timestamptz not null default timezone('utc', now()),
  updated_at timestamptz not null default timezone('utc', now())
);

create index if not exists idx_guardians_user_priority on public.guardians (user_id, priority);

drop trigger if exists trg_guardians_updated_at on public.guardians;
create trigger trg_guardians_updated_at
  before update on public.guardians
  for each row execute function public.set_updated_at();

alter table public.guardians enable row level security;

drop policy if exists "guardians_select_own" on public.guardians;
create policy "guardians_select_own"
  on public.guardians for select to authenticated
  using (user_id = public.firebase_uid());

drop policy if exists "guardians_insert_own" on public.guardians;
create policy "guardians_insert_own"
  on public.guardians for insert to authenticated
  with check (user_id = public.firebase_uid());

drop policy if exists "guardians_update_own" on public.guardians;
create policy "guardians_update_own"
  on public.guardians for update to authenticated
  using (user_id = public.firebase_uid())
  with check (user_id = public.firebase_uid());

drop policy if exists "guardians_delete_own" on public.guardians;
create policy "guardians_delete_own"
  on public.guardians for delete to authenticated
  using (user_id = public.firebase_uid());

-- ============================================================================
-- 4. SOS INCIDENTS (Owner-private)
-- ============================================================================
create table if not exists public.sos_incidents (
  id text primary key,
  user_id text not null,
  trigger_type text not null default 'BUTTON',
  status text not null default 'ACTIVE' check (status in ('ACTIVE', 'RESOLVED', 'CANCELLED')),
  silent_mode boolean not null default false,
  latitude double precision not null default 0.0,
  longitude double precision not null default 0.0,
  location_label text not null default 'Location unavailable',
  delivery_status text not null default 'SYNCED_CLOUD',
  mesh_hops integer not null default 0 check (mesh_hops >= 0),
  ai_summary text not null default '',
  audio_evidence_id text not null default '',
  notes text not null default '',
  created_at timestamptz not null default timezone('utc', now()),
  updated_at timestamptz not null default timezone('utc', now())
);

create index if not exists idx_sos_incidents_user_created on public.sos_incidents (user_id, created_at desc);

drop trigger if exists trg_sos_incidents_updated_at on public.sos_incidents;
create trigger trg_sos_incidents_updated_at
  before update on public.sos_incidents
  for each row execute function public.set_updated_at();

alter table public.sos_incidents enable row level security;

drop policy if exists "sos_incidents_select_own" on public.sos_incidents;
create policy "sos_incidents_select_own"
  on public.sos_incidents for select to authenticated
  using (user_id = public.firebase_uid());

drop policy if exists "sos_incidents_insert_own" on public.sos_incidents;
create policy "sos_incidents_insert_own"
  on public.sos_incidents for insert to authenticated
  with check (user_id = public.firebase_uid());

drop policy if exists "sos_incidents_update_own" on public.sos_incidents;
create policy "sos_incidents_update_own"
  on public.sos_incidents for update to authenticated
  using (user_id = public.firebase_uid())
  with check (user_id = public.firebase_uid());

drop policy if exists "sos_incidents_delete_own" on public.sos_incidents;
create policy "sos_incidents_delete_own"
  on public.sos_incidents for delete to authenticated
  using (user_id = public.firebase_uid());

-- ============================================================================
-- 5. SAFE JOURNEYS (Owner-private)
-- ============================================================================
create table if not exists public.safe_journeys (
  id text primary key,
  user_id text not null,
  origin_label text not null,
  destination_label text not null,
  route_type text not null default 'SAFEST_LIT',
  eta_minutes integer not null default 20 check (eta_minutes > 0),
  check_in_minutes integer not null default 5 check (check_in_minutes > 0),
  status text not null default 'ACTIVE' check (status in ('ACTIVE', 'COMPLETED', 'CANCELLED', 'DELAYED', 'DEVIATED', 'ESCALATED', 'SOS_ESCALATED')),
  shared_with_guardians boolean not null default true,
  auto_sos_enabled boolean not null default true,
  missed_check_ins integer not null default 0 check (missed_check_ins >= 0),
  created_at timestamptz not null default timezone('utc', now()),
  updated_at timestamptz not null default timezone('utc', now())
);

create index if not exists idx_safe_journeys_user_created on public.safe_journeys (user_id, created_at desc);

drop trigger if exists trg_safe_journeys_updated_at on public.safe_journeys;
create trigger trg_safe_journeys_updated_at
  before update on public.safe_journeys
  for each row execute function public.set_updated_at();

alter table public.safe_journeys enable row level security;

drop policy if exists "safe_journeys_select_own" on public.safe_journeys;
create policy "safe_journeys_select_own"
  on public.safe_journeys for select to authenticated
  using (user_id = public.firebase_uid());

drop policy if exists "safe_journeys_insert_own" on public.safe_journeys;
create policy "safe_journeys_insert_own"
  on public.safe_journeys for insert to authenticated
  with check (user_id = public.firebase_uid());

drop policy if exists "safe_journeys_update_own" on public.safe_journeys;
create policy "safe_journeys_update_own"
  on public.safe_journeys for update to authenticated
  using (user_id = public.firebase_uid())
  with check (user_id = public.firebase_uid());

drop policy if exists "safe_journeys_delete_own" on public.safe_journeys;
create policy "safe_journeys_delete_own"
  on public.safe_journeys for delete to authenticated
  using (user_id = public.firebase_uid());

-- ============================================================================
-- 6. ENCRYPTED EVIDENCE METADATA (Owner-private)
-- ============================================================================
create table if not exists public.evidence_metadata (
  id text primary key,
  user_id text not null,
  media_type text not null default 'AUDIO',
  title text not null,
  encrypted boolean not null default true,
  checksum text not null default '',
  latitude double precision not null default 0.0,
  longitude double precision not null default 0.0,
  location_label text not null default '',
  local_file_name text not null default '',
  storage_url text not null default '',
  incident_id text not null default '',
  duration_sec integer not null default 0 check (duration_sec >= 0),
  file_size_bytes bigint not null default 0 check (file_size_bytes >= 0),
  encryption_mode text not null default 'DEVICE_KEYSTORE_AES256_GCM',
  point_count integer not null default 0 check (point_count >= 0),
  created_at timestamptz not null default timezone('utc', now()),
  updated_at timestamptz not null default timezone('utc', now())
);

create index if not exists idx_evidence_metadata_user_created on public.evidence_metadata (user_id, created_at desc);

drop trigger if exists trg_evidence_metadata_updated_at on public.evidence_metadata;
create trigger trg_evidence_metadata_updated_at
  before update on public.evidence_metadata
  for each row execute function public.set_updated_at();

alter table public.evidence_metadata enable row level security;

drop policy if exists "evidence_metadata_select_own" on public.evidence_metadata;
create policy "evidence_metadata_select_own"
  on public.evidence_metadata for select to authenticated
  using (user_id = public.firebase_uid());

drop policy if exists "evidence_metadata_insert_own" on public.evidence_metadata;
create policy "evidence_metadata_insert_own"
  on public.evidence_metadata for insert to authenticated
  with check (user_id = public.firebase_uid());

drop policy if exists "evidence_metadata_update_own" on public.evidence_metadata;
create policy "evidence_metadata_update_own"
  on public.evidence_metadata for update to authenticated
  using (user_id = public.firebase_uid())
  with check (user_id = public.firebase_uid());

drop policy if exists "evidence_metadata_delete_own" on public.evidence_metadata;
create policy "evidence_metadata_delete_own"
  on public.evidence_metadata for delete to authenticated
  using (user_id = public.firebase_uid());

-- ============================================================================
-- 7. COMMUNITY SAFETY REPORTS, CONFIRMATIONS & FLAGS (Authenticated community)
-- ============================================================================
create table if not exists public.community_reports (
  id text primary key,
  author_uid text not null,
  visibility text not null default 'COMMUNITY' check (visibility in ('COMMUNITY', 'PUBLIC')),
  anonymous boolean not null default false,
  reporter_label text not null default 'SafeHer Member',
  category text not null default 'UNSAFE_LOCATION',
  severity text not null default 'MEDIUM' check (severity in ('LOW', 'MEDIUM', 'HIGH', 'CRITICAL')),
  location_label text not null,
  map_x double precision not null default 0.5,
  map_y double precision not null default 0.5,
  latitude double precision not null default 0.0,
  longitude double precision not null default 0.0,
  has_real_coordinates boolean not null default false,
  description text not null,
  has_evidence_photo boolean not null default false,
  media_url text not null default '',
  status text not null default 'OPEN' check (status in ('OPEN', 'REVIEWED', 'RESOLVED')),
  created_at timestamptz not null default timezone('utc', now()),
  updated_at timestamptz not null default timezone('utc', now())
);

create index if not exists idx_community_reports_created on public.community_reports (created_at desc);
create index if not exists idx_community_reports_author on public.community_reports (author_uid);

drop trigger if exists trg_community_reports_updated_at on public.community_reports;
create trigger trg_community_reports_updated_at
  before update on public.community_reports
  for each row execute function public.set_updated_at();

alter table public.community_reports enable row level security;

drop policy if exists "community_reports_select_authenticated" on public.community_reports;
create policy "community_reports_select_authenticated"
  on public.community_reports for select to authenticated
  using (visibility in ('COMMUNITY', 'PUBLIC') or author_uid = public.firebase_uid());

drop policy if exists "community_reports_insert_author" on public.community_reports;
create policy "community_reports_insert_author"
  on public.community_reports for insert to authenticated
  with check (author_uid = public.firebase_uid());

drop policy if exists "community_reports_update_author" on public.community_reports;
create policy "community_reports_update_author"
  on public.community_reports for update to authenticated
  using (author_uid = public.firebase_uid())
  with check (author_uid = public.firebase_uid());

drop policy if exists "community_reports_delete_author" on public.community_reports;
create policy "community_reports_delete_author"
  on public.community_reports for delete to authenticated
  using (author_uid = public.firebase_uid());

create table if not exists public.community_report_confirmations (
  report_id text not null references public.community_reports(id) on delete cascade,
  uid text not null,
  created_at timestamptz not null default timezone('utc', now()),
  primary key (report_id, uid)
);

alter table public.community_report_confirmations enable row level security;

drop policy if exists "report_confirmations_select_authenticated" on public.community_report_confirmations;
create policy "report_confirmations_select_authenticated"
  on public.community_report_confirmations for select to authenticated
  using (true);

drop policy if exists "report_confirmations_insert_own" on public.community_report_confirmations;
create policy "report_confirmations_insert_own"
  on public.community_report_confirmations for insert to authenticated
  with check (uid = public.firebase_uid());

drop policy if exists "report_confirmations_delete_own" on public.community_report_confirmations;
create policy "report_confirmations_delete_own"
  on public.community_report_confirmations for delete to authenticated
  using (uid = public.firebase_uid());

create table if not exists public.community_report_flags (
  id text primary key,
  uid text not null,
  report_id text not null references public.community_reports(id) on delete cascade,
  reason text not null default 'INACCURATE' check (reason in ('INACCURATE', 'SPAM', 'ABUSIVE', 'DUPLICATE', 'RESOLVED_ON_SITE')),
  details text not null default '',
  created_at timestamptz not null default timezone('utc', now())
);

alter table public.community_report_flags enable row level security;

drop policy if exists "report_flags_select_own" on public.community_report_flags;
create policy "report_flags_select_own"
  on public.community_report_flags for select to authenticated
  using (uid = public.firebase_uid());

drop policy if exists "report_flags_insert_own" on public.community_report_flags;
create policy "report_flags_insert_own"
  on public.community_report_flags for insert to authenticated
  with check (uid = public.firebase_uid());

drop policy if exists "report_flags_delete_own" on public.community_report_flags;
create policy "report_flags_delete_own"
  on public.community_report_flags for delete to authenticated
  using (uid = public.firebase_uid());

-- ============================================================================
-- 8. SAFETY AREAS & VERIFIED SAFE PLACES (Read-only for authenticated users)
-- ============================================================================
create table if not exists public.safety_areas (
  id text primary key,
  area_id text not null,
  visibility text not null default 'COMMUNITY',
  name text not null,
  center_lat double precision not null,
  center_lng double precision not null,
  radius_meters double precision not null default 500.0,
  verified boolean not null default false,
  data_sample_count integer not null default 0,
  verified_safe_places_count integer not null default 0,
  emergency_services_count integer not null default 0,
  recent_reports_count integer not null default 0,
  high_severity_reports_count integer not null default 0,
  confidence_level text not null default 'INSUFFICIENT' check (confidence_level in ('HIGH', 'MEDIUM', 'LOW', 'INSUFFICIENT')),
  baseline_score integer,
  source text not null default 'SUPABASE_AGGREGATE',
  updated_at timestamptz not null default timezone('utc', now())
);

alter table public.safety_areas enable row level security;

drop policy if exists "safety_areas_select_authenticated" on public.safety_areas;
create policy "safety_areas_select_authenticated"
  on public.safety_areas for select to authenticated
  using (visibility in ('COMMUNITY', 'PUBLIC'));

create table if not exists public.verified_safe_places (
  id text primary key,
  place_id text not null,
  visibility text not null default 'PUBLIC',
  verified boolean not null default false,
  name text not null,
  category text not null default 'VERIFIED_SAFE_PLACE',
  latitude double precision not null,
  longitude double precision not null,
  address text not null default '',
  phone text not null default '',
  open_24x7 boolean not null default true,
  updated_at timestamptz not null default timezone('utc', now())
);

alter table public.verified_safe_places enable row level security;

drop policy if exists "verified_safe_places_select_authenticated" on public.verified_safe_places;
create policy "verified_safe_places_select_authenticated"
  on public.verified_safe_places for select to authenticated
  using (visibility = 'PUBLIC' and verified = true);

-- ============================================================================
-- 9. VOLUNTEER PROFILES (Readable by authenticated, writable only by owner)
-- ============================================================================
create table if not exists public.volunteer_profiles (
  user_id text primary key,
  visibility text not null default 'PUBLIC' check (visibility in ('PUBLIC', 'PRIVATE')),
  display_name text not null,
  area_label text not null,
  available boolean not null default true,
  radius_km integer not null default 5 check (radius_km >= 1 and radius_km <= 50),
  skills text not null default 'First Response & Safe Escort',
  verification_status text not null default 'SELF_REGISTERED',
  latitude double precision not null default 0.0,
  longitude double precision not null default 0.0,
  location_sharing_enabled boolean not null default false,
  created_at timestamptz not null default timezone('utc', now()),
  updated_at timestamptz not null default timezone('utc', now())
);

drop trigger if exists trg_volunteer_profiles_updated_at on public.volunteer_profiles;
create trigger trg_volunteer_profiles_updated_at
  before update on public.volunteer_profiles
  for each row execute function public.set_updated_at();

alter table public.volunteer_profiles enable row level security;

drop policy if exists "volunteer_profiles_select_authenticated" on public.volunteer_profiles;
create policy "volunteer_profiles_select_authenticated"
  on public.volunteer_profiles for select to authenticated
  using (visibility = 'PUBLIC' or user_id = public.firebase_uid());

drop policy if exists "volunteer_profiles_insert_own" on public.volunteer_profiles;
create policy "volunteer_profiles_insert_own"
  on public.volunteer_profiles for insert to authenticated
  with check (user_id = public.firebase_uid());

drop policy if exists "volunteer_profiles_update_own" on public.volunteer_profiles;
create policy "volunteer_profiles_update_own"
  on public.volunteer_profiles for update to authenticated
  using (user_id = public.firebase_uid())
  with check (user_id = public.firebase_uid());

drop policy if exists "volunteer_profiles_delete_own" on public.volunteer_profiles;
create policy "volunteer_profiles_delete_own"
  on public.volunteer_profiles for delete to authenticated
  using (user_id = public.firebase_uid());

-- ============================================================================
-- 10. EMERGENCY EVENTS, ACKNOWLEDGMENTS & BLE RELAY LOGS
-- ============================================================================
create table if not exists public.emergency_events (
  id text primary key,
  incident_id text not null,
  incident_token text not null default '',
  user_id text not null,
  emergency_type text not null default 'NORMAL' check (emergency_type in ('NORMAL', 'DURESS')),
  status text not null default 'ACTIVE' check (status in ('ACTIVE', 'RESOLVED', 'CANCELLED')),
  lifecycle_status text not null default 'CREATED',
  authorized_recipient_uids text[] not null default array[]::text[],
  location_latitude double precision not null default 0.0,
  location_longitude double precision not null default 0.0,
  location_label text not null default 'Location unavailable',
  location_available boolean not null default false,
  location_accuracy double precision not null default -1.0,
  relay_status text not null default 'NONE',
  created_at timestamptz not null default timezone('utc', now()),
  updated_at timestamptz not null default timezone('utc', now())
);

create index if not exists idx_emergency_events_user on public.emergency_events (user_id, created_at desc);
create index if not exists idx_emergency_events_recipients on public.emergency_events using gin (authorized_recipient_uids);

drop trigger if exists trg_emergency_events_updated_at on public.emergency_events;
create trigger trg_emergency_events_updated_at
  before update on public.emergency_events
  for each row execute function public.set_updated_at();

alter table public.emergency_events enable row level security;

drop policy if exists "emergency_events_select_owner_or_recipient" on public.emergency_events;
create policy "emergency_events_select_owner_or_recipient"
  on public.emergency_events for select to authenticated
  using (
    user_id = public.firebase_uid()
    or public.firebase_uid() = any(authorized_recipient_uids)
  );

drop policy if exists "emergency_events_insert_owner" on public.emergency_events;
create policy "emergency_events_insert_owner"
  on public.emergency_events for insert to authenticated
  with check (user_id = public.firebase_uid());

drop policy if exists "emergency_events_update_owner" on public.emergency_events;
create policy "emergency_events_update_owner"
  on public.emergency_events for update to authenticated
  using (user_id = public.firebase_uid())
  with check (user_id = public.firebase_uid());

drop policy if exists "emergency_events_delete_owner" on public.emergency_events;
create policy "emergency_events_delete_owner"
  on public.emergency_events for delete to authenticated
  using (user_id = public.firebase_uid());

create table if not exists public.emergency_acknowledgments (
  id text primary key,
  incident_id text not null references public.emergency_events(id) on delete cascade,
  responder_uid text not null,
  responder_name text not null,
  response_status text not null default 'ACKNOWLEDGED' check (response_status in ('ACKNOWLEDGED', 'RESPONDING')),
  note text not null default '',
  acknowledged_at timestamptz not null default timezone('utc', now())
);

alter table public.emergency_acknowledgments enable row level security;

drop policy if exists "emergency_ack_select_authorized" on public.emergency_acknowledgments;
create policy "emergency_ack_select_authorized"
  on public.emergency_acknowledgments for select to authenticated
  using (
    responder_uid = public.firebase_uid()
    or exists (
      select 1 from public.emergency_events e
      where e.id = emergency_acknowledgments.incident_id
        and (e.user_id = public.firebase_uid() or public.firebase_uid() = any(e.authorized_recipient_uids))
    )
  );

drop policy if exists "emergency_ack_insert_recipient" on public.emergency_acknowledgments;
create policy "emergency_ack_insert_recipient"
  on public.emergency_acknowledgments for insert to authenticated
  with check (
    responder_uid = public.firebase_uid()
    and exists (
      select 1 from public.emergency_events e
      where e.id = emergency_acknowledgments.incident_id
        and (e.user_id = public.firebase_uid() or public.firebase_uid() = any(e.authorized_recipient_uids))
    )
  );

drop policy if exists "emergency_ack_update_responder" on public.emergency_acknowledgments;
create policy "emergency_ack_update_responder"
  on public.emergency_acknowledgments for update to authenticated
  using (responder_uid = public.firebase_uid())
  with check (responder_uid = public.firebase_uid());

create table if not exists public.emergency_relay_logs (
  id text primary key,
  incident_id text not null,
  relay_user_id text not null,
  relay_device_reference text not null default '',
  relay_status text not null default 'DETECTED',
  hop_count integer not null default 0 check (hop_count >= 0 and hop_count <= 10),
  received_at timestamptz not null default timezone('utc', now()),
  forwarded_at timestamptz not null default timezone('utc', now())
);

alter table public.emergency_relay_logs enable row level security;

drop policy if exists "emergency_relay_select_own" on public.emergency_relay_logs;
create policy "emergency_relay_select_own"
  on public.emergency_relay_logs for select to authenticated
  using (relay_user_id = public.firebase_uid());

drop policy if exists "emergency_relay_insert_own" on public.emergency_relay_logs;
create policy "emergency_relay_insert_own"
  on public.emergency_relay_logs for insert to authenticated
  with check (relay_user_id = public.firebase_uid());

-- ============================================================================
-- 11. LIVE LOCATION SHARES (Owner + listed guardians while active & unexpired)
-- ============================================================================
create table if not exists public.live_location_shares (
  owner_uid text primary key,
  owner_name text not null default '',
  latitude double precision not null default 0.0,
  longitude double precision not null default 0.0,
  accuracy_meters double precision not null default -1.0,
  location_label text not null default '',
  shared_with_emails text[] not null default array[]::text[],
  shared_with_uids text[] not null default array[]::text[],
  active boolean not null default true,
  expires_at_ms bigint not null default 0,
  created_at timestamptz not null default timezone('utc', now()),
  updated_at timestamptz not null default timezone('utc', now())
);

create index if not exists idx_live_location_shares_uids on public.live_location_shares using gin (shared_with_uids);
create index if not exists idx_live_location_shares_emails on public.live_location_shares using gin (shared_with_emails);

drop trigger if exists trg_live_location_shares_updated_at on public.live_location_shares;
create trigger trg_live_location_shares_updated_at
  before update on public.live_location_shares
  for each row execute function public.set_updated_at();

alter table public.live_location_shares enable row level security;

drop policy if exists "live_location_select_owner_or_recipient" on public.live_location_shares;
create policy "live_location_select_owner_or_recipient"
  on public.live_location_shares for select to authenticated
  using (
    owner_uid = public.firebase_uid()
    or (
      active = true
      and expires_at_ms > (extract(epoch from timezone('utc', now())) * 1000)::bigint
      and (
        public.firebase_uid() = any(shared_with_uids)
        or (public.firebase_email() <> '' and public.firebase_email() = any(shared_with_emails))
      )
    )
  );

drop policy if exists "live_location_insert_owner" on public.live_location_shares;
create policy "live_location_insert_owner"
  on public.live_location_shares for insert to authenticated
  with check (owner_uid = public.firebase_uid());

drop policy if exists "live_location_update_owner" on public.live_location_shares;
create policy "live_location_update_owner"
  on public.live_location_shares for update to authenticated
  using (owner_uid = public.firebase_uid())
  with check (owner_uid = public.firebase_uid());

drop policy if exists "live_location_delete_owner" on public.live_location_shares;
create policy "live_location_delete_owner"
  on public.live_location_shares for delete to authenticated
  using (owner_uid = public.firebase_uid());

-- ============================================================================
-- 12. COMMUNITY ASSISTANCE REQUESTS (Requester + assigned volunteer only)
-- ============================================================================
create table if not exists public.community_assistance_requests (
  id text primary key,
  requester_uid text not null,
  requester_name text not null,
  volunteer_uid text not null,
  volunteer_name text not null default '',
  message text not null,
  location_label text not null default '',
  latitude double precision not null default 0.0,
  longitude double precision not null default 0.0,
  status text not null default 'PENDING' check (status in ('PENDING', 'ACCEPTED', 'DECLINED', 'RESOLVED', 'CANCELLED')),
  expires_at_ms bigint not null default 0,
  created_at timestamptz not null default timezone('utc', now()),
  updated_at timestamptz not null default timezone('utc', now())
);

create index if not exists idx_assistance_requester on public.community_assistance_requests (requester_uid, created_at desc);
create index if not exists idx_assistance_volunteer on public.community_assistance_requests (volunteer_uid, created_at desc);

drop trigger if exists trg_assistance_requests_updated_at on public.community_assistance_requests;
create trigger trg_assistance_requests_updated_at
  before update on public.community_assistance_requests
  for each row execute function public.set_updated_at();

alter table public.community_assistance_requests enable row level security;

drop policy if exists "assistance_select_participants" on public.community_assistance_requests;
create policy "assistance_select_participants"
  on public.community_assistance_requests for select to authenticated
  using (requester_uid = public.firebase_uid() or volunteer_uid = public.firebase_uid());

drop policy if exists "assistance_insert_requester" on public.community_assistance_requests;
create policy "assistance_insert_requester"
  on public.community_assistance_requests for insert to authenticated
  with check (requester_uid = public.firebase_uid() and volunteer_uid <> public.firebase_uid());

drop policy if exists "assistance_update_participants" on public.community_assistance_requests;
create policy "assistance_update_participants"
  on public.community_assistance_requests for update to authenticated
  using (requester_uid = public.firebase_uid() or volunteer_uid = public.firebase_uid())
  with check (requester_uid = public.firebase_uid() or volunteer_uid = public.firebase_uid());

drop policy if exists "assistance_delete_requester" on public.community_assistance_requests;
create policy "assistance_delete_requester"
  on public.community_assistance_requests for delete to authenticated
  using (requester_uid = public.firebase_uid());

-- ============================================================================
-- 13. USER NOTIFICATIONS, FCM TOKENS & USER FEEDBACK (Owner-private)
-- ============================================================================
create table if not exists public.user_notifications (
  id text primary key,
  user_id text not null,
  title text not null,
  body text not null,
  category text not null default 'SAFETY',
  severity text not null default 'INFO',
  status text not null default 'CREATED',
  incident_id text not null default '',
  request_id text not null default '',
  failure_reason text not null default '',
  read boolean not null default false,
  acknowledged_at timestamptz,
  created_at timestamptz not null default timezone('utc', now())
);

create index if not exists idx_user_notifications_user_created on public.user_notifications (user_id, created_at desc);

alter table public.user_notifications enable row level security;

drop policy if exists "user_notifications_select_own" on public.user_notifications;
create policy "user_notifications_select_own"
  on public.user_notifications for select to authenticated
  using (user_id = public.firebase_uid());

drop policy if exists "user_notifications_insert_own" on public.user_notifications;
create policy "user_notifications_insert_own"
  on public.user_notifications for insert to authenticated
  with check (user_id = public.firebase_uid());

drop policy if exists "user_notifications_update_own" on public.user_notifications;
create policy "user_notifications_update_own"
  on public.user_notifications for update to authenticated
  using (user_id = public.firebase_uid())
  with check (user_id = public.firebase_uid());

drop policy if exists "user_notifications_delete_own" on public.user_notifications;
create policy "user_notifications_delete_own"
  on public.user_notifications for delete to authenticated
  using (user_id = public.firebase_uid());

create table if not exists public.fcm_tokens (
  id text primary key,
  user_id text not null,
  token text not null,
  platform text not null default 'ANDROID' check (platform in ('ANDROID', 'IOS')),
  device_id text not null,
  created_at timestamptz not null default timezone('utc', now()),
  updated_at timestamptz not null default timezone('utc', now())
);

create index if not exists idx_fcm_tokens_user on public.fcm_tokens (user_id);

drop trigger if exists trg_fcm_tokens_updated_at on public.fcm_tokens;
create trigger trg_fcm_tokens_updated_at
  before update on public.fcm_tokens
  for each row execute function public.set_updated_at();

alter table public.fcm_tokens enable row level security;

drop policy if exists "fcm_tokens_select_own" on public.fcm_tokens;
create policy "fcm_tokens_select_own"
  on public.fcm_tokens for select to authenticated
  using (user_id = public.firebase_uid());

drop policy if exists "fcm_tokens_insert_own" on public.fcm_tokens;
create policy "fcm_tokens_insert_own"
  on public.fcm_tokens for insert to authenticated
  with check (user_id = public.firebase_uid());

drop policy if exists "fcm_tokens_update_own" on public.fcm_tokens;
create policy "fcm_tokens_update_own"
  on public.fcm_tokens for update to authenticated
  using (user_id = public.firebase_uid())
  with check (user_id = public.firebase_uid());

drop policy if exists "fcm_tokens_delete_own" on public.fcm_tokens;
create policy "fcm_tokens_delete_own"
  on public.fcm_tokens for delete to authenticated
  using (user_id = public.firebase_uid());

create table if not exists public.user_feedback (
  id text primary key,
  user_id text not null,
  type text not null default 'FEEDBACK',
  category text not null default 'GENERAL',
  rating integer not null default 5 check (rating >= 1 and rating <= 5),
  message text not null,
  platform text not null default 'ANDROID',
  app_version text not null default '1.0.0',
  created_at timestamptz not null default timezone('utc', now())
);

alter table public.user_feedback enable row level security;

drop policy if exists "user_feedback_select_own" on public.user_feedback;
create policy "user_feedback_select_own"
  on public.user_feedback for select to authenticated
  using (user_id = public.firebase_uid());

drop policy if exists "user_feedback_insert_own" on public.user_feedback;
create policy "user_feedback_insert_own"
  on public.user_feedback for insert to authenticated
  with check (user_id = public.firebase_uid());

drop policy if exists "user_feedback_delete_own" on public.user_feedback;
create policy "user_feedback_delete_own"
  on public.user_feedback for delete to authenticated
  using (user_id = public.firebase_uid());

-- ============================================================================
-- 14. SUPABASE STORAGE BUCKETS & OWNER-SCOPED RLS POLICIES
-- ============================================================================
insert into storage.buckets (id, name, public)
values ('evidence-vault', 'evidence-vault', false)
on conflict (id) do nothing;

insert into storage.buckets (id, name, public)
values ('safeher-media', 'safeher-media', false)
on conflict (id) do nothing;

drop policy if exists "evidence_vault_owner_all" on storage.objects;
create policy "evidence_vault_owner_all"
  on storage.objects for all to authenticated
  using (
    bucket_id = 'evidence-vault'
    and (storage.foldername(name))[1] = public.firebase_uid()
  )
  with check (
    bucket_id = 'evidence-vault'
    and (storage.foldername(name))[1] = public.firebase_uid()
  );

drop policy if exists "safeher_media_owner_write" on storage.objects;
create policy "safeher_media_owner_write"
  on storage.objects for insert to authenticated
  with check (
    bucket_id = 'safeher-media'
    and (storage.foldername(name))[1] in ('avatars', 'community_reports')
    and (storage.foldername(name))[2] = public.firebase_uid()
  );

drop policy if exists "safeher_media_owner_update" on storage.objects;
create policy "safeher_media_owner_update"
  on storage.objects for update to authenticated
  using (
    bucket_id = 'safeher-media'
    and (storage.foldername(name))[1] in ('avatars', 'community_reports')
    and (storage.foldername(name))[2] = public.firebase_uid()
  )
  with check (
    bucket_id = 'safeher-media'
    and (storage.foldername(name))[1] in ('avatars', 'community_reports')
    and (storage.foldername(name))[2] = public.firebase_uid()
  );

drop policy if exists "safeher_media_owner_update_delete" on storage.objects;
create policy "safeher_media_owner_update_delete"
  on storage.objects for delete to authenticated
  using (
    bucket_id = 'safeher-media'
    and (storage.foldername(name))[1] in ('avatars', 'community_reports')
    and (storage.foldername(name))[2] = public.firebase_uid()
  );

drop policy if exists "safeher_media_authenticated_read" on storage.objects;
create policy "safeher_media_authenticated_read"
  on storage.objects for select to authenticated
  using (
    bucket_id = 'safeher-media'
    and (
      (storage.foldername(name))[1] = 'community_reports'
      or (
        (storage.foldername(name))[1] = 'avatars'
        and (storage.foldername(name))[2] = public.firebase_uid()
      )
    )
  );

-- SafeHer Supabase Realtime Publication & Connection Health Migration
-- Non-destructive additive migration building on 20261211000001 & 20261211000002.
--
-- Enables Supabase Realtime (PostgreSQL CDC over WebSockets) ONLY on tables that require
-- live client synchronization (SOS status, emergency alerts/recipients, acknowledgments,
-- notifications, journeys, live location shares, and community hazard alerts).
-- All subscriptions remain protected by Row Level Security (public.firebase_uid()).

do $$
declare
  realtime_tables text[] := array[
    'sos_incidents',
    'emergency_events',
    'emergency_recipients',
    'emergency_acknowledgments',
    'notifications',
    'user_notifications',
    'journeys',
    'safe_journeys',
    'journey_locations',
    'live_location_shares',
    'community_reports',
    'danger_reports'
  ];
  tbl text;
begin
  if exists (select 1 from pg_publication where pubname = 'supabase_realtime') then
    foreach tbl in array realtime_tables
    loop
      if exists (
        select 1 from information_schema.tables
        where table_schema = 'public' and table_name = tbl
      ) then
        execute format('alter table public.%I replica identity full', tbl);
        if not exists (
          select 1 from pg_publication_tables
          where pubname = 'supabase_realtime'
            and schemaname = 'public'
            and tablename = tbl
        ) then
          execute format('alter publication supabase_realtime add table public.%I', tbl);
        end if;
      end if;
    end loop;
  end if;
end $$;

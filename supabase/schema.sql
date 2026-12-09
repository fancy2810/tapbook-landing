-- TapBook Owner/Staff sync + telemetry. Paste into the Supabase SQL editor.
-- Required for join_code workspaces, payment upserts, and device_telemetry.

create extension if not exists pgcrypto;

create table if not exists public.workspaces (
  id uuid primary key default gen_random_uuid(),
  join_code text not null,
  created_at timestamptz not null default now(),
  constraint workspaces_join_code_unique unique (join_code)
);

create index if not exists workspaces_join_code_idx
  on public.workspaces (join_code);

create table if not exists public.payments (
  id uuid primary key default gen_random_uuid(),
  workspace_id uuid not null references public.workspaces(id) on delete cascade,
  sms_hash text not null,
  timestamp bigint not null,
  amount double precision not null,
  currency text not null,
  payer_name text,
  payer_phone text,
  sender_id text,
  channel_id text not null,
  reason text,
  reference text,
  mode text,
  direction text not null default 'in',
  account_suffix text,
  constraint payments_workspace_sms_hash_unique unique (workspace_id, sms_hash)
);

alter table public.payments add column if not exists direction text;
alter table public.payments alter column direction set default 'in';
update public.payments set direction = 'in' where direction is null;
do $$
begin
  alter table public.payments alter column direction set not null;
exception when others then
  null;
end $$;
alter table public.payments add column if not exists account_suffix text;

create index if not exists payments_workspace_timestamp_idx
  on public.payments (workspace_id, timestamp desc);

create index if not exists payments_workspace_sms_hash_idx
  on public.payments (workspace_id, sms_hash);

-- Sales/Staff membership for an Owner workspace (selective remove).
create table if not exists public.workspace_members (
  id uuid primary key default gen_random_uuid(),
  workspace_id uuid not null references public.workspaces(id) on delete cascade,
  device_id text not null,
  display_name text,
  join_code text,
  role text not null default 'STAFF',
  status text not null default 'active',
  joined_at timestamptz not null default now(),
  last_seen_at bigint,
  revoked_at timestamptz,
  constraint workspace_members_ws_device unique (workspace_id, device_id)
);

create index if not exists workspace_members_workspace_status_idx
  on public.workspace_members (workspace_id, status);

create index if not exists workspace_members_device_idx
  on public.workspace_members (device_id);

create table if not exists public.device_telemetry (
  device_id text primary key,
  join_code text,
  workspace_id text,
  role text,
  app_mode text,
  plan_state text,
  trial_days_left integer,
  last_seen_at bigint,
  country_code text,
  updated_at timestamptz not null default now()
);

create index if not exists device_telemetry_join_code_idx
  on public.device_telemetry (join_code);

create index if not exists device_telemetry_last_seen_at_idx
  on public.device_telemetry (last_seen_at desc);

create table if not exists public.sponsors (
  id uuid primary key default gen_random_uuid(),
  title_am text,
  title_en text,
  subtitle_am text,
  subtitle_en text,
  cta_label text,
  action_url text,
  image_url_1 text,
  image_url_2 text,
  bg_color_hex text,
  sort_order int default 0,
  is_active boolean default true,
  -- Paid campaign window. Banners auto-hide after ends_at unless renewed.
  starts_at timestamptz,
  ends_at timestamptz,
  months int default 1,
  sponsor_tier text default 'standard', -- standard | featured | premium
  audience_users int default 0,
  price_etb numeric default 10000, -- base 10,000 ETB / month before scaling
  created_at timestamptz default now()
);

alter table public.sponsors add column if not exists starts_at timestamptz;
alter table public.sponsors add column if not exists ends_at timestamptz;
alter table public.sponsors add column if not exists months int default 1;
alter table public.sponsors add column if not exists sponsor_tier text default 'standard';
alter table public.sponsors add column if not exists audience_users int default 0;
alter table public.sponsors add column if not exists price_etb numeric default 10000;

alter table public.workspaces enable row level security;
alter table public.payments enable row level security;
alter table public.workspace_members enable row level security;
alter table public.device_telemetry enable row level security;
alter table public.sponsors enable row level security;

drop policy if exists workspaces_anon_all on public.workspaces;
create policy workspaces_anon_all on public.workspaces
  for all to anon using (true) with check (true);

drop policy if exists workspaces_authenticated_all on public.workspaces;
create policy workspaces_authenticated_all on public.workspaces
  for all to authenticated using (true) with check (true);

drop policy if exists payments_anon_all on public.payments;
create policy payments_anon_all on public.payments
  for all to anon using (true) with check (true);

drop policy if exists payments_authenticated_all on public.payments;
create policy payments_authenticated_all on public.payments
  for all to authenticated using (true) with check (true);

drop policy if exists workspace_members_anon_all on public.workspace_members;
create policy workspace_members_anon_all on public.workspace_members
  for all to anon using (true) with check (true);

drop policy if exists workspace_members_authenticated_all on public.workspace_members;
create policy workspace_members_authenticated_all on public.workspace_members
  for all to authenticated using (true) with check (true);

drop policy if exists device_telemetry_anon_all on public.device_telemetry;
create policy device_telemetry_anon_all on public.device_telemetry
  for all to anon using (true) with check (true);

drop policy if exists device_telemetry_authenticated_all on public.device_telemetry;
create policy device_telemetry_authenticated_all on public.device_telemetry
  for all to authenticated using (true) with check (true);

drop policy if exists sponsors_anon_select on public.sponsors;
create policy sponsors_anon_select on public.sponsors
  for select to anon using (true);

drop policy if exists sponsors_anon_upsert on public.sponsors;
create policy sponsors_anon_upsert on public.sponsors
  for insert to anon with check (true);

drop policy if exists sponsors_anon_update on public.sponsors;
create policy sponsors_anon_update on public.sponsors
  for update to anon using (true) with check (true);

grant usage on schema public to anon, authenticated;
grant select, insert, update, delete on table public.workspaces to anon, authenticated;
grant select, insert, update, delete on table public.payments to anon, authenticated;
grant select, insert, update, delete on table public.workspace_members to anon, authenticated;
grant select, insert, update, delete on table public.device_telemetry to anon, authenticated;
grant select, insert, update on table public.sponsors to anon, authenticated;

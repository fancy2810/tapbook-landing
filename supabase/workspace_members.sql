-- Paste into Supabase SQL editor (required for Owner Sales member list / Remove).
-- Safe to re-run.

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

alter table public.workspace_members enable row level security;

drop policy if exists workspace_members_anon_all on public.workspace_members;
create policy workspace_members_anon_all on public.workspace_members
  for all to anon using (true) with check (true);

drop policy if exists workspace_members_authenticated_all on public.workspace_members;
create policy workspace_members_authenticated_all on public.workspace_members
  for all to authenticated using (true) with check (true);

grant select, insert, update, delete on table public.workspace_members to anon, authenticated;

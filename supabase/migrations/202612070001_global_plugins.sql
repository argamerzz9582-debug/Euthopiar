-- Global Cinemo plugin catalog.
-- Apply with the Supabase SQL editor or `supabase db push` before enabling catalog clients.
-- Authorization trusts ONLY server-controlled app_metadata.role claims in the signed JWT.

begin;

create table if not exists public.global_plugins (
    id text primary key,
    name text not null check (length(trim(name)) between 1 and 160),
    description text not null default '',
    version text not null default '1.0.0',
    manifest jsonb not null,
    enabled boolean not null default false,
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now(),
    published_by uuid references auth.users(id) on delete set null
);

create index if not exists global_plugins_enabled_updated_idx
    on public.global_plugins (enabled, updated_at desc);

-- A public, data-free revision signal lets every client detect disabled/deleted rows
-- without granting normal users read access to disabled plugin records.
create table if not exists public.global_plugin_catalog_revision (
    id smallint primary key check (id = 1),
    revision bigint not null default 0,
    updated_at timestamptz not null default now()
);
insert into public.global_plugin_catalog_revision (id, revision)
values (1, 0)
on conflict (id) do nothing;
alter table public.global_plugin_catalog_revision enable row level security;
alter table public.global_plugin_catalog_revision replica identity full;
drop policy if exists "catalog revision is readable by everyone" on public.global_plugin_catalog_revision;
create policy "catalog revision is readable by everyone"
    on public.global_plugin_catalog_revision
    for select to anon, authenticated using (true);
revoke all on table public.global_plugin_catalog_revision from public, anon, authenticated;
grant select on table public.global_plugin_catalog_revision to anon, authenticated;

create or replace function public.bump_global_plugin_catalog_revision()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
begin
    update public.global_plugin_catalog_revision
       set revision = revision + 1, updated_at = pg_catalog.now()
     where id = 1;
    if tg_op = 'DELETE' then
        return old;
    end if;
    return new;
end;
$$;
revoke all on function public.bump_global_plugin_catalog_revision() from public, anon, authenticated;

drop trigger if exists global_plugins_bump_catalog_revision on public.global_plugins;
create trigger global_plugins_bump_catalog_revision
    after insert or update or delete on public.global_plugins
    for each row execute function public.bump_global_plugin_catalog_revision();

create or replace function public.set_global_plugins_updated_at()
returns trigger
language plpgsql
set search_path = ''
as $$
begin
    new.updated_at = pg_catalog.now();
    if auth.uid() is not null then
        new.published_by = auth.uid();
    end if;
    return new;
end;
$$;

drop trigger if exists global_plugins_set_updated_at on public.global_plugins;
create trigger global_plugins_set_updated_at
    before insert or update on public.global_plugins
    for each row execute function public.set_global_plugins_updated_at();

alter table public.global_plugins enable row level security;
alter table public.global_plugins replica identity full;

-- Remove prior policies so this migration can be safely re-applied.
drop policy if exists "enabled plugins are readable by everyone" on public.global_plugins;
drop policy if exists "admins manage global plugins" on public.global_plugins;

create policy "enabled plugins are readable by everyone"
    on public.global_plugins
    for select
    to anon, authenticated
    using (enabled = true);

create policy "admins manage global plugins"
    on public.global_plugins
    for all
    to authenticated
    using ((select auth.jwt() -> 'app_metadata' ->> 'role') = 'admin')
    with check ((select auth.jwt() -> 'app_metadata' ->> 'role') = 'admin');

revoke all on table public.global_plugins from public, anon, authenticated;
grant select on table public.global_plugins to anon, authenticated;
grant insert, update, delete on table public.global_plugins to authenticated;

-- Realtime delivers INSERT/UPDATE/DELETE catalog changes to clients. RLS still
-- governs table access; clients must also refresh the enabled catalog on resume.
do $$
begin
    if not exists (
        select 1
        from pg_catalog.pg_publication_tables
        where pubname = 'supabase_realtime'
          and schemaname = 'public'
          and tablename = 'global_plugins'
    ) then
        alter publication supabase_realtime add table public.global_plugins;
    end if;
    if not exists (
        select 1
        from pg_catalog.pg_publication_tables
        where pubname = 'supabase_realtime'
          and schemaname = 'public'
          and tablename = 'global_plugin_catalog_revision'
    ) then
        alter publication supabase_realtime add table public.global_plugin_catalog_revision;
    end if;
end;
$$;

commit;

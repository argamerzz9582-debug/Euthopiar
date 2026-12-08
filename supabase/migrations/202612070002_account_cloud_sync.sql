-- Core per-user cloud-sync schema used by SupabaseRestClient.
-- Keep the existing legacy cinebox_* tables untouched; the app targets these
-- dedicated public tables and every row is isolated by auth.uid().

begin;

create table if not exists public.user_accounts (
    user_id uuid primary key references auth.users(id) on delete cascade,
    email text,
    display_name text,
    avatar_url text,
    active_profile_id text not null default 'default_user',
    client_updated_at_ms bigint not null default 0,
    updated_at timestamptz not null default now()
);

create table if not exists public.profiles (
    user_id uuid not null references auth.users(id) on delete cascade,
    profile_id text not null,
    name text not null,
    profile_type text not null default 'STANDARD',
    avatar_id text not null default 'default1',
    custom_avatar_url text,
    pin_hash text,
    pin_salt text,
    is_deleted boolean not null default false,
    client_updated_at_ms bigint not null default 0,
    updated_at timestamptz not null default now(),
    equipped_cosmetics jsonb not null default '{}'::jsonb,
    primary key (user_id, profile_id)
);

create table if not exists public.user_settings (
    user_id uuid primary key references auth.users(id) on delete cascade,
    settings_json jsonb not null default '{}'::jsonb,
    schema_version integer not null default 1,
    updated_at timestamptz not null default now()
);

create table if not exists public.playback_history (
    user_id uuid not null references auth.users(id) on delete cascade,
    profile_id text not null default 'default_user',
    provider text not null default 'default',
    media_id text not null,
    title text not null,
    episode_title text,
    season_number integer,
    episode_number integer,
    poster_url text,
    backdrop_url text,
    current_position_ms bigint not null default 0,
    duration_ms bigint not null default 0,
    is_completed boolean not null default false,
    is_dismissed boolean not null default false,
    is_deleted boolean not null default false,
    media_type text not null default 'MOVIE',
    episode_data text,
    last_watched_timestamp bigint not null default 0,
    updated_at timestamptz not null default now(),
    primary key (user_id, profile_id, provider, media_id)
);

create table if not exists public.watchlist (
    user_id uuid not null references auth.users(id) on delete cascade,
    profile_id text not null default 'default_user',
    media_id text not null,
    title text not null,
    poster_url text,
    backdrop_url text,
    media_type text not null default 'MOVIE',
    rating double precision,
    release_year integer,
    status text not null default 'TO_BE_WATCHED',
    is_deleted boolean not null default false,
    added_timestamp bigint not null default 0,
    client_updated_at_ms bigint not null default 0,
    updated_at timestamptz not null default now(),
    primary key (user_id, profile_id, media_id)
);

create table if not exists public.user_playlists (
    user_id uuid not null references auth.users(id) on delete cascade,
    profile_id text not null default 'default_user',
    playlist_id text not null,
    title text not null,
    is_system boolean not null default false,
    items_json jsonb not null default '[]'::jsonb,
    created_at_ms bigint not null default 0,
    last_played_at_ms bigint not null default 0,
    is_deleted boolean not null default false,
    client_updated_at_ms bigint not null default 0,
    updated_at timestamptz not null default now(),
    primary key (user_id, profile_id, playlist_id)
);

create table if not exists public.user_addons (
    user_id uuid not null references auth.users(id) on delete cascade,
    manifest_url text not null,
    addon_type text not null default 'stremio',
    name text,
    is_deleted boolean not null default false,
    client_updated_at_ms bigint not null default 0,
    updated_at timestamptz not null default now(),
    primary key (user_id, manifest_url)
);

create index if not exists playback_history_user_updated_idx
    on public.playback_history (user_id, updated_at);
create index if not exists watchlist_user_updated_idx
    on public.watchlist (user_id, updated_at);
create index if not exists user_playlists_user_updated_idx
    on public.user_playlists (user_id, updated_at);
create index if not exists user_addons_user_updated_idx
    on public.user_addons (user_id, updated_at);

create or replace function public.set_cloud_sync_updated_at()
returns trigger
language plpgsql
set search_path = ''
as $$
begin
    new.updated_at = pg_catalog.now();
    return new;
end;
$$;

revoke all on function public.set_cloud_sync_updated_at() from public, anon, authenticated;

do $$
declare
    table_name text;
begin
    foreach table_name in array array[
        'user_accounts', 'profiles', 'user_settings', 'playback_history',
        'watchlist', 'user_playlists', 'user_addons'
    ] loop
        execute format('drop trigger if exists set_updated_at on public.%I', table_name);
        execute format(
            'create trigger set_updated_at before insert or update on public.%I for each row execute function public.set_cloud_sync_updated_at()',
            table_name
        );
    end loop;
end;
$$;

-- Every account-owned table is strictly isolated to the signed-in user.
do $$
declare
    table_name text;
begin
    foreach table_name in array array[
        'user_accounts', 'profiles', 'user_settings', 'playback_history',
        'watchlist', 'user_playlists', 'user_addons'
    ] loop
        execute format('alter table public.%I enable row level security', table_name);
        execute format('drop policy if exists user_owns_rows on public.%I', table_name);
        execute format(
            'create policy user_owns_rows on public.%I for all to authenticated using ((select auth.uid()) = user_id) with check ((select auth.uid()) = user_id)',
            table_name
        );
        execute format('revoke all on table public.%I from public, anon, authenticated', table_name);
        execute format('grant select, insert, update, delete on table public.%I to authenticated', table_name);
    end loop;
end;
$$;

-- Merge timestamped per-setting values without letting an older device overwrite
-- a newer value. Payload entries have the shape {"setting_key":{"val":"…","ts":123}}.
create or replace function public.merge_user_settings(p_incoming_settings jsonb)
returns void
language plpgsql
security invoker
set search_path = ''
as $$
declare
    v_user_id uuid := auth.uid();
    v_existing jsonb;
    v_merged jsonb;
    v_item record;
    v_old_ts bigint;
    v_new_ts bigint;
begin
    if v_user_id is null then
        raise exception 'Authentication required';
    end if;

    select settings_json into v_existing
      from public.user_settings
     where user_id = v_user_id
     for update;

    v_existing := coalesce(v_existing, '{}'::jsonb);
    v_merged := v_existing;

    for v_item in
        select key, value
          from pg_catalog.jsonb_each(coalesce(p_incoming_settings, '{}'::jsonb))
    loop
        v_old_ts := coalesce((v_existing -> v_item.key ->> 'ts')::bigint, 0);
        v_new_ts := coalesce((v_item.value ->> 'ts')::bigint, 0);
        if v_new_ts >= v_old_ts then
            v_merged := v_merged || pg_catalog.jsonb_build_object(v_item.key, v_item.value);
        end if;
    end loop;

    insert into public.user_settings as current_settings (user_id, settings_json, schema_version)
    values (v_user_id, v_merged, 1)
    on conflict (user_id) do update
       set settings_json = excluded.settings_json,
           schema_version = greatest(current_settings.schema_version, excluded.schema_version);
end;
$$;

revoke all on function public.merge_user_settings(jsonb) from public, anon;
grant execute on function public.merge_user_settings(jsonb) to authenticated;

commit;

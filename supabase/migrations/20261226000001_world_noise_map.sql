-- World Noise Map (v1.4.50 Beta) - Supabase PostgreSQL Schema, RLS, and RPCs
-- Privacy & Security Design:
--   1. Only coarse ~0.05 deg (~5.5 km) grid cells and anonymized weekly-rotating SHA-256
--      contributor hashes are accepted and stored. Raw GPS coordinates and audio data
--      are never persisted or exposed.
--   2. public.noise_reports has RLS enabled with ZERO anon/authenticated policies.
--      All writes flow through SECURITY DEFINER submit_noise_report(...), which validates
--      bounds, finite values, timestamps, weighting mode, and per-contributor rate limits,
--      and re-quantizes coordinates server-side.
--   3. public.noise_cells is readable only when contributor_count >= 3, and get_noise_cells(...)
--      aggregates dynamically from indexed noise_reports using logarithmic sound-energy
--      averaging with HAVING count(distinct contributor_hash) >= 3.
--
-- Unauthenticated `anon` RPC Sybil Limitation & Optional Hardening Path:
--   Because the mobile client submits using the public Supabase `anon` key without mandatory
--   user accounts, a script invoking submit_noise_report directly with fabricated 64-hex
--   contributor_hash values could attempt Sybil inflation against the 3-contributor minimum.
--   If stricter Sybil defense is desired without collecting PII, enable Supabase Anonymous Auth
--   (auth.uid()) and bind rate-limiting / contributor identity derivation to auth.uid() inside
--   submit_noise_report, plus add edge/API-gateway rate limiting or App Attest / Play Integrity
--   verification before issuing anonymous sessions.

create extension if not exists pgcrypto;

-- PostgreSQL provides built-in isfinite() for date/timestamp/interval, but not double precision.
-- Define an IMMUTABLE, STRICT helper so CHECK constraints and RPCs explicitly reject NaN and +/-Infinity
-- (in PostgreSQL, 'NaN'::float8 >= 15.0 evaluates to true without an explicit finite check).
create or replace function public.isfinite(val double precision)
returns boolean
language sql
immutable
strict
parallel safe
as $$
    select val <> 'NaN'::double precision
       and val <> 'Infinity'::double precision
       and val <> '-Infinity'::double precision;
$$;

create table if not exists public.noise_reports (
    report_id uuid primary key default gen_random_uuid(),
    contributor_hash text not null check (contributor_hash ~ '^[a-f0-9]{64}$'),
    cell_id text not null check (cell_id ~ '^g_-?[0-9]+_-?[0-9]+$'),
    cell_lat double precision not null check (public.isfinite(cell_lat) and cell_lat between -85.0 and 85.0),
    cell_lon double precision not null check (public.isfinite(cell_lon) and cell_lon between -180.0 and 180.0),
    estimated_db double precision not null check (public.isfinite(estimated_db) and estimated_db >= 15.0 and estimated_db <= 140.0),
    weighting_mode text not null check (weighting_mode in ('A', 'Z')),
    measured_at timestamptz not null,
    created_at timestamptz not null default now(),
    app_version text not null check (char_length(trim(app_version)) between 1 and 32),
    quality_meta jsonb not null default '{}'::jsonb check (
        jsonb_typeof(quality_meta) = 'object'
        and octet_length(quality_meta::text) <= 4096
    )
);

create index if not exists idx_noise_reports_cell_created
    on public.noise_reports (cell_id, created_at desc);

create index if not exists idx_noise_reports_contributor_created
    on public.noise_reports (contributor_hash, created_at desc);

create index if not exists idx_noise_reports_created_at
    on public.noise_reports (created_at desc);

create table if not exists public.noise_cells (
    cell_id text not null,
    time_window text not null check (time_window in ('live', '1h', '24h', '7d')),
    cell_lat double precision not null check (public.isfinite(cell_lat) and cell_lat between -85.0 and 85.0),
    cell_lon double precision not null check (public.isfinite(cell_lon) and cell_lon between -180.0 and 180.0),
    avg_db double precision not null check (public.isfinite(avg_db) and avg_db >= 15.0 and avg_db <= 140.0),
    contributor_count integer not null check (contributor_count >= 0),
    report_count integer not null check (report_count >= 0),
    area_label text,
    updated_at timestamptz not null default now(),
    primary key (cell_id, time_window)
);

create index if not exists idx_noise_cells_window_geo
    on public.noise_cells (time_window, cell_lat, cell_lon)
    where contributor_count >= 3;

-- Strict Row Level Security
alter table public.noise_reports enable row level security;
alter table public.noise_cells enable row level security;

revoke all on table public.noise_reports from public, anon, authenticated;
revoke all on table public.noise_cells from public, anon, authenticated;
grant select on table public.noise_cells to anon, authenticated;

-- noise_reports intentionally has NO policies for anon or authenticated (deny-all direct access).
drop policy if exists "Public read aggregated cells with >= 3 contributors" on public.noise_cells;
create policy "Public read aggregated cells with >= 3 contributors"
    on public.noise_cells
    for select
    to anon, authenticated
    using (contributor_count >= 3);

create or replace function public.submit_noise_report(
    p_contributor_hash text,
    p_coarse_lat double precision,
    p_coarse_lon double precision,
    p_estimated_db double precision,
    p_weighting_mode text,
    p_client_measured_at timestamptz,
    p_app_version text,
    p_quality_meta jsonb default '{}'::jsonb
)
returns jsonb
language plpgsql
security definer
set search_path = public
as $$
declare
    v_now timestamptz := now();
    v_clamped_lat double precision;
    v_clamped_lon double precision;
    v_lat_idx integer;
    v_lon_idx integer;
    v_cell_lat double precision;
    v_cell_lon double precision;
    v_cell_id text;
    v_last_created_at timestamptz;
    v_hourly_count integer;
    v_report_id uuid;
    v_quality_meta jsonb := coalesce(p_quality_meta, '{}'::jsonb);
    v_win record;
    v_avg_db double precision;
    v_contrib_count integer;
    v_report_count integer;
begin
    if p_contributor_hash is null or p_contributor_hash !~ '^[a-f0-9]{64}$' then
        raise exception 'invalid_contributor_hash' using errcode = '22023';
    end if;

    if p_coarse_lat is null or not public.isfinite(p_coarse_lat)
       or p_coarse_lon is null or not public.isfinite(p_coarse_lon) then
        raise exception 'invalid_coordinates' using errcode = '22023';
    end if;

    if p_estimated_db is null or not public.isfinite(p_estimated_db)
       or p_estimated_db < 15.0 or p_estimated_db > 140.0 then
        raise exception 'invalid_estimated_db' using errcode = '22023';
    end if;

    if p_weighting_mode is null or p_weighting_mode not in ('A', 'Z') then
        raise exception 'invalid_weighting_mode' using errcode = '22023';
    end if;

    if p_client_measured_at is null
       or p_client_measured_at < (v_now - interval '10 minutes')
       or p_client_measured_at > (v_now + interval '2 minutes') then
        raise exception 'invalid_measurement_timestamp' using errcode = '22023';
    end if;

    if p_app_version is null or char_length(trim(p_app_version)) < 1 or char_length(trim(p_app_version)) > 32 then
        raise exception 'invalid_app_version' using errcode = '22023';
    end if;

    if jsonb_typeof(v_quality_meta) <> 'object' or octet_length(v_quality_meta::text) > 4096 then
        raise exception 'invalid_quality_meta' using errcode = '22023';
    end if;

    -- Server-side clamping & symmetric grid quantization matching CoarseLocationGrid.kt
    v_clamped_lat := least(85.0, greatest(-85.0, p_coarse_lat));
    v_clamped_lon := least(180.0, greatest(-180.0, p_coarse_lon));
    v_lat_idx := floor(v_clamped_lat * 20.0 + 0.5)::integer;
    v_lon_idx := floor(v_clamped_lon * 20.0 + 0.5)::integer;
    if v_lon_idx = 3600 then
        v_lon_idx := -3600;
    end if;
    v_cell_lat := (v_lat_idx * 5)::double precision / 100.0;
    v_cell_lon := (v_lon_idx * 5)::double precision / 100.0;
    v_cell_id := 'g_' || v_lat_idx::text || '_' || v_lon_idx::text;

    -- Serialize concurrent requests from the same anonymous contributor hash
    perform pg_advisory_xact_lock(hashtext(p_contributor_hash));

    select max(r.created_at)
      into v_last_created_at
      from public.noise_reports r
     where r.contributor_hash = p_contributor_hash
       and r.created_at >= (v_now - interval '60 seconds');

    if v_last_created_at is not null then
        raise exception 'rate_limit_exceeded: cooldown_60s' using errcode = 'P0001';
    end if;

    select count(*)::integer
      into v_hourly_count
      from public.noise_reports r
     where r.contributor_hash = p_contributor_hash
       and r.created_at >= (v_now - interval '1 hour');

    if v_hourly_count >= 30 then
        raise exception 'rate_limit_exceeded: hourly_cap_30' using errcode = 'P0001';
    end if;

    insert into public.noise_reports (
        contributor_hash,
        cell_id,
        cell_lat,
        cell_lon,
        estimated_db,
        weighting_mode,
        measured_at,
        created_at,
        app_version,
        quality_meta
    )
    values (
        p_contributor_hash,
        v_cell_id,
        v_cell_lat,
        v_cell_lon,
        p_estimated_db,
        p_weighting_mode,
        p_client_measured_at,
        v_now,
        trim(p_app_version),
        v_quality_meta
    )
    returning report_id into v_report_id;

    -- Recompute summary cell rows across all supported time windows using logarithmic energy averaging
    for v_win in
        select * from (
            values
                ('live'::text, interval '15 minutes'),
                ('1h'::text, interval '1 hour'),
                ('24h'::text, interval '24 hours'),
                ('7d'::text, interval '7 days')
        ) as windows(win_name, win_interval)
    loop
        select
            least(
                140.0,
                greatest(
                    15.0,
                    (10.0 * log(10.0, avg(power(10.0, r.estimated_db / 10.0))::numeric))::double precision
                )
            ),
            count(distinct r.contributor_hash)::integer,
            count(*)::integer
          into v_avg_db, v_contrib_count, v_report_count
          from public.noise_reports r
         where r.cell_id = v_cell_id
           and r.created_at >= (v_now - v_win.win_interval);

        if v_report_count > 0 and v_avg_db is not null then
            insert into public.noise_cells (
                cell_id,
                time_window,
                cell_lat,
                cell_lon,
                avg_db,
                contributor_count,
                report_count,
                area_label,
                updated_at
            )
            values (
                v_cell_id,
                v_win.win_name,
                v_cell_lat,
                v_cell_lon,
                v_avg_db,
                v_contrib_count,
                v_report_count,
                null,
                v_now
            )
            on conflict (cell_id, time_window) do update set
                cell_lat = excluded.cell_lat,
                cell_lon = excluded.cell_lon,
                avg_db = excluded.avg_db,
                contributor_count = excluded.contributor_count,
                report_count = excluded.report_count,
                area_label = coalesce(public.noise_cells.area_label, excluded.area_label),
                updated_at = excluded.updated_at;
        end if;
    end loop;

    return jsonb_build_object(
        'status', 'accepted',
        'report_id', v_report_id,
        'cell_id', v_cell_id,
        'cell_lat', v_cell_lat,
        'cell_lon', v_cell_lon,
        'created_at', v_now
    );
end;
$$;

create or replace function public.get_noise_cells(
    p_time_window text,
    p_min_lat double precision,
    p_min_lon double precision,
    p_max_lat double precision,
    p_max_lon double precision
)
returns table (
    cell_id text,
    cell_lat double precision,
    cell_lon double precision,
    avg_db double precision,
    contributor_count integer,
    report_count integer,
    area_label text,
    updated_at timestamptz
)
language plpgsql
stable
security definer
set search_path = public
as $$
declare
    v_window_interval interval;
    v_cutoff timestamptz;
    v_min_lat double precision;
    v_max_lat double precision;
    v_min_lon double precision;
    v_max_lon double precision;
begin
    if p_time_window is null or p_time_window not in ('live', '1h', '24h', '7d') then
        raise exception 'invalid_time_window' using errcode = '22023';
    end if;

    if p_min_lat is null or not public.isfinite(p_min_lat)
       or p_min_lon is null or not public.isfinite(p_min_lon)
       or p_max_lat is null or not public.isfinite(p_max_lat)
       or p_max_lon is null or not public.isfinite(p_max_lon) then
        raise exception 'invalid_bounds' using errcode = '22023';
    end if;

    if p_min_lat > p_max_lat then
        raise exception 'invalid_latitude_bounds' using errcode = '22023';
    end if;

    v_min_lat := least(85.0, greatest(-85.0, p_min_lat));
    v_max_lat := least(85.0, greatest(-85.0, p_max_lat));
    v_min_lon := least(180.0, greatest(-180.0, p_min_lon));
    v_max_lon := least(180.0, greatest(-180.0, p_max_lon));

    v_window_interval := case p_time_window
        when 'live' then interval '15 minutes'
        when '1h' then interval '1 hour'
        when '24h' then interval '24 hours'
        when '7d' then interval '7 days'
    end;
    v_cutoff := now() - v_window_interval;

    return query
    select
        r.cell_id,
        r.cell_lat,
        r.cell_lon,
        least(
            140.0,
            greatest(
                15.0,
                (10.0 * log(10.0, avg(power(10.0, r.estimated_db / 10.0))::numeric))::double precision
            )
        ) as avg_db,
        count(distinct r.contributor_hash)::integer as contributor_count,
        count(*)::integer as report_count,
        c.area_label,
        max(r.created_at) as updated_at
    from public.noise_reports r
    left join public.noise_cells c
        on c.cell_id = r.cell_id
       and c.time_window = p_time_window
    where r.created_at >= v_cutoff
      and r.cell_lat between v_min_lat and v_max_lat
      and (
          (v_min_lon <= v_max_lon and r.cell_lon between v_min_lon and v_max_lon)
          or
          (v_min_lon > v_max_lon and (r.cell_lon >= v_min_lon or r.cell_lon <= v_max_lon))
      )
    group by r.cell_id, r.cell_lat, r.cell_lon, c.area_label
    having count(distinct r.contributor_hash) >= 3
    order by updated_at desc
    limit 400;
end;
$$;

revoke all on function public.isfinite(double precision) from public;
grant execute on function public.isfinite(double precision) to anon, authenticated;

revoke all on function public.submit_noise_report(text, double precision, double precision, double precision, text, timestamptz, text, jsonb) from public;
grant execute on function public.submit_noise_report(text, double precision, double precision, double precision, text, timestamptz, text, jsonb) to anon, authenticated;

revoke all on function public.get_noise_cells(text, double precision, double precision, double precision, double precision) from public;
grant execute on function public.get_noise_cells(text, double precision, double precision, double precision, double precision) to anon, authenticated;

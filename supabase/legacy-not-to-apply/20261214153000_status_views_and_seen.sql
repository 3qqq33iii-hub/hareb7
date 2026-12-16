-- Track unique status views and expose views_count + seen state for store_statuses.
alter table public.store_statuses
  add column if not exists views_count integer not null default 0;

create table if not exists public.store_status_views (
  status_id uuid not null references public.store_statuses(id) on delete cascade,
  viewer_key text not null,
  seen_at timestamptz not null default now(),
  primary key (status_id, viewer_key)
);

create index if not exists store_status_views_viewer_idx
  on public.store_status_views (viewer_key, status_id);

alter table public.store_status_views enable row level security;
revoke all on public.store_status_views from public;
grant select on public.store_status_views to anon, authenticated;

drop policy if exists store_status_views_read_own on public.store_status_views;
create policy store_status_views_read_own
  on public.store_status_views for select to anon, authenticated
  using (
    viewer_key = (select auth.jwt()->>'sub')
    and (select auth.jwt()->>'iss') = 'https://securetoken.google.com/hareb77-2e2e0'
    and (select auth.jwt()->>'aud') = 'hareb77-2e2e0'
  );

create or replace function public.record_store_status_view(
  p_status_id uuid,
  p_device_key text default null
)
returns integer
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
  v_viewer text;
  v_inserted integer := 0;
  v_count integer := 0;
begin
  if (select auth.jwt()->>'iss') = 'https://securetoken.google.com/hareb77-2e2e0'
     and (select auth.jwt()->>'aud') = 'hareb77-2e2e0'
     and nullif(trim(coalesce(auth.jwt()->>'sub', '')), '') is not null then
    v_viewer := trim(auth.jwt()->>'sub');
  elsif nullif(trim(coalesce(p_device_key, '')), '') is not null then
    v_viewer := 'device:' || left(trim(p_device_key), 120);
  else
    select coalesce(views_count, 0) into v_count
    from public.store_statuses
    where id = p_status_id;
    return coalesce(v_count, 0);
  end if;

  insert into public.store_status_views (status_id, viewer_key)
  select s.id, v_viewer
  from public.store_statuses s
  where s.id = p_status_id
    and s.expires_at > now()
  on conflict (status_id, viewer_key) do nothing;

  get diagnostics v_inserted = row_count;

  if v_inserted > 0 then
    update public.store_statuses
    set views_count = views_count + 1
    where id = p_status_id
    returning views_count into v_count;
  else
    select coalesce(views_count, 0) into v_count
    from public.store_statuses
    where id = p_status_id;
  end if;

  return coalesce(v_count, 0);
end;
$$;

revoke all on function public.record_store_status_view(uuid, text) from public;
grant execute on function public.record_store_status_view(uuid, text) to anon, authenticated;

notify pgrst, 'reload schema';

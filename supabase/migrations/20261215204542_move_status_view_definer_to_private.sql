-- Keep the elevated view-counter implementation outside the exposed API schema.
create or replace function private.record_store_status_view_impl(
  p_status_id uuid,
  p_device_key text default null
)
returns integer
language plpgsql
security definer
set search_path = ''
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
  else
    select coalesce(s.views_count, 0) into v_count
    from public.store_statuses s
    where s.id = p_status_id and s.expires_at > now();
    return coalesce(v_count, 0);
  end if;
  insert into public.store_status_views(status_id, viewer_key)
  select s.id, v_viewer from public.store_statuses s
  where s.id = p_status_id and s.expires_at > now()
  on conflict (status_id, viewer_key) do nothing;
  get diagnostics v_inserted = row_count;
  if v_inserted > 0 then
    update public.store_statuses set views_count = views_count + 1
    where id = p_status_id and expires_at > now()
    returning views_count into v_count;
  else
    select coalesce(s.views_count, 0) into v_count
    from public.store_statuses s where s.id = p_status_id and s.expires_at > now();
  end if;
  return coalesce(v_count, 0);
end;
$$;

revoke all on function public.record_store_status_view(uuid, text) from public, anon, authenticated;
revoke all on function private.record_store_status_view_impl(uuid, text) from public;
grant execute on function private.record_store_status_view_impl(uuid, text) to anon, authenticated;

create or replace function public.record_store_status_view(p_status_id uuid, p_device_key text default null)
returns integer
language sql
security invoker
set search_path = ''
as $$ select private.record_store_status_view_impl(p_status_id, p_device_key); $$;

grant execute on function public.record_store_status_view(uuid, text) to anon, authenticated;
notify pgrst, 'reload schema';



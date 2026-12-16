-- Keep the permission-checked SECURITY DEFINER implementation outside the exposed public API schema.
create or replace function private.set_user_verified_badge_impl(
  p_user_id text,
  p_verified boolean
)
returns void
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_match_count integer;
  v_target_id uuid;
  v_target_email text;
  v_updated_count integer;
  v_issuer text := auth.jwt() ->> 'iss';
  v_audience text := auth.jwt() ->> 'aud';
begin
  if v_issuer <> 'https://securetoken.google.com/hareb77-2e2e0'
     or v_audience <> 'hareb77-2e2e0' then
    raise exception 'رمز Firebase غير صالح';
  end if;

  if not coalesce(private.staff_has_permission('manage_verified_badge'), false) then
    raise exception 'غير مصرح: لا تملك صلاحية إدارة شارة التوثيق';
  end if;

  if p_user_id is null or btrim(p_user_id) = '' then
    raise exception 'معرف المستخدم غير صالح';
  end if;

  select count(*) into v_match_count
  from public.profiles p
  where p.id::text = btrim(p_user_id)
     or p.firebase_uid = btrim(p_user_id);

  if v_match_count <> 1 then
    raise exception 'يجب أن يطابق المعرف مستخدماً واحداً فقط';
  end if;

  select p.id, lower(btrim(p.email))
    into v_target_id, v_target_email
  from public.profiles p
  where p.id::text = btrim(p_user_id)
     or p.firebase_uid = btrim(p_user_id)
  limit 1;

  if v_target_email = 'harib1store@gmail.com' then
    raise exception 'لا يمكن تعديل شارة التوثيق لحساب الأدمن الرئيسي';
  end if;

  update public.profiles
  set verified_badge = p_verified
  where id = v_target_id
    and lower(btrim(email)) <> 'harib1store@gmail.com';

  get diagnostics v_updated_count = row_count;
  if v_updated_count <> 1 then
    raise exception 'تعذر تحديث شارة التوثيق للمستخدم المستهدف';
  end if;
end;
$$;

revoke all on function private.set_user_verified_badge_impl(text, boolean) from public;
grant usage on schema private to anon, authenticated;
grant execute on function private.set_user_verified_badge_impl(text, boolean) to anon, authenticated;

create or replace function public.set_user_verified_badge(p_user_id text, p_verified boolean)
returns void
language sql
security invoker
set search_path = ''
as $$
  select private.set_user_verified_badge_impl(p_user_id, p_verified);
$$;

revoke all on function public.set_user_verified_badge(text, boolean) from public;
grant execute on function public.set_user_verified_badge(text, boolean) to anon, authenticated;

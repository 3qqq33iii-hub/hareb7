-- Harden staff hierarchy, profile moderation, verified badge RPC-only writes, and ads-images path scopes.
-- No business rows or stored objects are deleted or rewritten.

-- 1) Fail closed when a delegated permission key is missing or malformed.
create or replace function private.staff_has_permission(p_key text)
returns boolean
language plpgsql
stable
security invoker
set search_path = ''
as $$
declare
  v_role text := private.current_app_staff_role();
  v_raw text;
  v_config jsonb;
  v_role_json jsonb;
begin
  if v_role = 'admin' then
    return true;
  end if;

  if v_role is null or v_role not in ('supervisor', 'monitor', 'assistant') then
    return false;
  end if;

  select s.marquee_text
    into v_raw
  from public.app_display_settings s
  where s.id = 'staff_permissions'
  limit 1;

  if v_raw is null or btrim(v_raw) = '' then
    return false;
  end if;

  begin
    v_config := v_raw::jsonb;
  exception when others then
    return false;
  end;

  v_role_json := v_config -> v_role;
  if v_role_json is null or jsonb_typeof(v_role_json) <> 'object' then
    return false;
  end if;

  begin
    return coalesce((v_role_json ->> p_key)::boolean, false);
  exception when others then
    return false;
  end;
end;
$$;

revoke all on function private.staff_has_permission(text) from public;
grant execute on function private.staff_has_permission(text) to anon, authenticated;

-- 2) Protect staff hierarchy in the database, not only in the Android UI.
create or replace function private.guard_app_staff_mutations()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_jwt_role text := coalesce(
    nullif(current_setting('request.jwt.claim.role', true), ''),
    nullif((select auth.role()), ''),
    ''
  );
  v_caller_role text := private.current_app_staff_role();
  v_caller_email text := lower(btrim(coalesce(auth.jwt() ->> 'email', '')));
  v_target_email text;
  v_old_role text;
  v_new_role text;
begin
  if v_jwt_role = 'service_role' then
    if tg_op = 'DELETE' then return old; else return new; end if;
  end if;

  if tg_op in ('UPDATE', 'DELETE') then
    v_target_email := lower(btrim(coalesce(old.email, '')));
    v_old_role := lower(btrim(coalesce(old.role, '')));
  end if;

  if tg_op in ('INSERT', 'UPDATE') then
    v_new_role := lower(btrim(coalesce(new.role, '')));
    if tg_op = 'INSERT' then
      v_target_email := lower(btrim(coalesce(new.email, '')));
    end if;
  end if;

  if v_target_email = 'harib1store@gmail.com'
     or (tg_op <> 'DELETE' and lower(btrim(coalesce(new.email, ''))) = 'harib1store@gmail.com') then
    raise exception 'الحساب الإداري الأساسي محمي ولا يمكن تعديله أو حذفه';
  end if;

  if tg_op <> 'INSERT' and v_target_email = v_caller_email then
    raise exception 'لا يمكنك تعديل أو حذف سجلك الوظيفي بنفسك';
  end if;

  if v_caller_role = 'admin' then
    if tg_op in ('INSERT', 'UPDATE')
       and v_new_role not in ('admin', 'supervisor', 'monitor', 'assistant') then
      raise exception 'رتبة غير صالحة';
    end if;
    if tg_op = 'DELETE' then return old; else return new; end if;
  end if;

  if v_caller_role = 'supervisor' then
    if tg_op = 'INSERT' and v_new_role not in ('monitor', 'assistant') then
      raise exception 'المشرف يمكنه فقط إضافة مراقب أو مساعد';
    elsif tg_op = 'UPDATE'
       and (v_old_role not in ('monitor', 'assistant')
         or v_new_role not in ('monitor', 'assistant')) then
      raise exception 'المشرف يمكنه فقط تعديل المراقبين والمساعدين';
    elsif tg_op = 'DELETE' and v_old_role not in ('monitor', 'assistant') then
      raise exception 'المشرف لا يمكنه حذف مشرف أو أدمن';
    end if;
    if tg_op = 'DELETE' then return old; else return new; end if;
  end if;

  raise exception 'غير مصرح بإجراء هذه العملية على جدول الموظفين';
end;
$$;

drop trigger if exists guard_app_staff_mutations_trigger on public.app_staff;
create trigger guard_app_staff_mutations_trigger
before insert or update or delete on public.app_staff
for each row execute function private.guard_app_staff_mutations();

revoke all on function private.guard_app_staff_mutations() from public;

-- 3) Remove verified-badge permission from direct staff profile UPDATE authorization.
drop policy if exists profiles_staff_moderation_update on public.profiles;
create policy profiles_staff_moderation_update
on public.profiles
for update to anon, authenticated
using (
  lower(coalesce(email, '')) <> 'harib1store@gmail.com'
  and coalesce(firebase_uid, '') <> coalesce((select auth.jwt() ->> 'sub'), '')
  and (
    private.staff_has_permission('manage_restrictions')
    or private.staff_has_permission('delete_users')
  )
)
with check (
  lower(coalesce(email, '')) <> 'harib1store@gmail.com'
  and coalesce(firebase_uid, '') <> coalesce((select auth.jwt() ->> 'sub'), '')
  and (
    private.staff_has_permission('manage_restrictions')
    or private.staff_has_permission('delete_users')
  )
);

-- 4) Protect both the existing and proposed primary-admin email on profile updates.
create or replace function private.protect_profile_moderation_fields()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_jwt_role text := coalesce(
    nullif(current_setting('request.jwt.claim.role', true), ''),
    nullif((select auth.role()), ''),
    ''
  );
  v_caller_email text := lower(btrim(coalesce(auth.jwt() ->> 'email', '')));
  v_is_admin boolean := coalesce(private.is_app_admin(), false);
  v_is_protected_primary boolean :=
    lower(btrim(coalesce(old.email, ''))) = 'harib1store@gmail.com'
    or lower(btrim(coalesce(new.email, ''))) = 'harib1store@gmail.com';
  v_can_restrict boolean := not v_is_protected_primary
    and coalesce(private.staff_has_permission('manage_restrictions'), false);
  v_can_verify boolean := not v_is_protected_primary
    and coalesce(private.staff_has_permission('manage_verified_badge'), false);
  v_can_delete boolean := not v_is_protected_primary
    and coalesce(private.staff_has_permission('delete_users'), false);
begin
  if v_is_protected_primary then
    if v_jwt_role = 'service_role'
       or (v_is_admin and v_caller_email = 'harib1store@gmail.com') then
      return new;
    end if;
    raise exception 'حساب الأدمن الأساسي محمي ولا يمكن تعديله أو تقييده';
  end if;

  if v_jwt_role = 'service_role' or v_is_admin then
    return new;
  end if;

  if not v_can_restrict and not (v_can_delete and coalesce(new.is_deleted, false)) then
    new.is_restricted := old.is_restricted;
    new.restrict_posting := old.restrict_posting;
    new.restrict_messaging := old.restrict_messaging;
    new.moderation_updated_at := old.moderation_updated_at;
    new.moderation_updated_by_email := old.moderation_updated_by_email;
  end if;

  if not v_can_verify then
    new.verified_badge := old.verified_badge;
  end if;

  if not v_can_delete then
    new.is_deleted := old.is_deleted;
    new.deleted_at := old.deleted_at;
    new.deleted_by_email := old.deleted_by_email;
  end if;

  return new;
end;
$$;

drop trigger if exists protect_profile_moderation_fields_trigger on public.profiles;
create trigger protect_profile_moderation_fields_trigger
before update on public.profiles
for each row execute function private.protect_profile_moderation_fields();

-- 5) Make the verified badge writable only through this permission-checked RPC.
-- Keep all existing profile PATCH operations working, but do not grant direct UPDATE on verified_badge.
revoke update on table public.profiles from anon, authenticated;
grant update (
  full_name,
  phone,
  email,
  is_restricted,
  restrict_posting,
  restrict_messaging,
  moderation_updated_at,
  moderation_updated_by_email,
  is_deleted,
  deleted_at,
  deleted_by_email
) on table public.profiles to anon, authenticated;

create or replace function public.set_user_verified_badge(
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

revoke all on function public.set_user_verified_badge(text, boolean) from public, anon, authenticated;
grant execute on function public.set_user_verified_badge(text, boolean) to anon, authenticated;

-- 6) Restrict delegated Storage appearance permissions to appearance folders.
drop policy if exists ads_images_staff_appearance_access on storage.objects;
drop policy if exists ads_images_staff_appearance_delete on storage.objects;
drop policy if exists ads_images_staff_content_delete on storage.objects;
drop policy if exists ads_images_staff_delegated_access on storage.objects;
drop policy if exists ads_images_staff_delegated_delete on storage.objects;

drop policy if exists ads_images_staff_appearance_insert on storage.objects;
create policy ads_images_staff_appearance_insert
on storage.objects
for insert to anon, authenticated
with check (
  bucket_id = 'ads-images'
  and private.staff_has_permission('manage_appearance')
  and (
    name like 'header-backgrounds/%'
    or name like 'category-frames/%'
    or name like 'category-icons/%'
  )
);

drop policy if exists ads_images_staff_appearance_update on storage.objects;
create policy ads_images_staff_appearance_update
on storage.objects
for update to anon, authenticated
using (
  bucket_id = 'ads-images'
  and private.staff_has_permission('manage_appearance')
  and (
    name like 'header-backgrounds/%'
    or name like 'category-frames/%'
    or name like 'category-icons/%'
  )
)
with check (
  bucket_id = 'ads-images'
  and private.staff_has_permission('manage_appearance')
  and (
    name like 'header-backgrounds/%'
    or name like 'category-frames/%'
    or name like 'category-icons/%'
  )
);

create policy ads_images_staff_delegated_delete
on storage.objects
for delete to anon, authenticated
using (
  bucket_id = 'ads-images'
  and (
    (
      private.staff_has_permission('manage_appearance')
      and (
        name like 'header-backgrounds/%'
        or name like 'category-frames/%'
        or name like 'category-icons/%'
      )
    )
    or
    (
      (private.staff_has_permission('delete_ads')
       or private.staff_has_permission('delete_statuses'))
      and name ~ '^[^/]+/[^/]+$'
    )
  )
);

notify pgrst, 'reload schema';

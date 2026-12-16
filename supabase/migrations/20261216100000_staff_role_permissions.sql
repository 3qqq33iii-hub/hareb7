-- Enterprise-Grade Hardened Staff Role Permissions Migration (v2 - Recursion-Free RLS & Trigger Guard)
-- Addresses all expert security audit findings:
-- 1. Conditional check constraint on app_display_settings.marquee_text (500 for global, 10000 for staff_permissions).
-- 2. Staff hierarchy & promotion protection enforced via SECURITY DEFINER trigger (avoiding RLS recursion on app_staff).
-- 3. Profiles UPDATE RLS revoked for staff; moderation changes enforced via secure RPCs and trigger guard.
-- 4. Trigger protect_profile_moderation_fields guards primary admin (harib1store@gmail.com) and unauthorized field mutations.
-- 5. set_user_verified_badge RPC enforces strict target validation, primary admin immunity, and affected row check.
-- 6. Path-scoped storage RLS policies cleanly separate appearance assets (insert, update, delete) from user ad/status content.

-- 1. Conditional check constraint on app_display_settings.marquee_text length
do $$
declare
  r record;
begin
  for r in (
    select conname
    from pg_constraint c
    join pg_class t on t.oid = c.conrelid
    where t.relname = 'app_display_settings'
      and c.contype = 'c'
      and (pg_get_constraintdef(c.oid) ilike '%marquee_text%' or c.conname ilike '%marquee_text%')
  ) loop
    execute 'alter table public.app_display_settings drop constraint if exists ' || quote_ident(r.conname);
  end loop;
end $$;

alter table public.app_display_settings
  drop constraint if exists app_display_settings_marquee_text_conditional_len_check;

alter table public.app_display_settings
  add constraint app_display_settings_marquee_text_conditional_len_check
  check (
    (id = 'global' and length(marquee_text) <= 500)
    or
    (id = 'staff_permissions' and length(marquee_text) <= 10000)
    or
    (id not in ('global', 'staff_permissions') and length(marquee_text) <= 10000)
  );

-- 2. Permission helper reading public.app_display_settings (id = 'staff_permissions') with SECURITY INVOKER (Fail-Closed)
create or replace function private.staff_has_permission(p_key text)
returns boolean
language plpgsql
stable
security invoker
as $$
declare
  v_role text := private.current_app_staff_role();
  v_raw text;
  v_config jsonb;
  v_role_json jsonb;
  v_default boolean := false;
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
    return v_default;
  end if;

  begin
    v_config := v_raw::jsonb;
  exception
    when others then
      return v_default;
  end;

  v_role_json := v_config -> v_role;
  if v_role_json is null or jsonb_typeof(v_role_json) <> 'object' then
    return v_default;
  end if;

  return coalesce((v_role_json ->> p_key)::boolean, v_default);
end;
$$;

revoke all on function private.staff_has_permission(text) from public;
grant execute on function private.staff_has_permission(text) to anon, authenticated;

-- 3. app_display_settings policies
drop policy if exists app_display_settings_admin_modify on public.app_display_settings;
create policy app_display_settings_admin_modify
  on public.app_display_settings for all to anon, authenticated
  using (
    private.is_app_admin()
    or (id = 'staff_permissions' and private.is_app_admin())
    or (id <> 'staff_permissions' and private.staff_has_permission('manage_appearance'))
  )
  with check (
    private.is_app_admin()
    or (id = 'staff_permissions' and private.is_app_admin())
    or (id <> 'staff_permissions' and private.staff_has_permission('manage_appearance'))
  );

-- 4. category_frame_settings & category_icons policies
drop policy if exists category_frame_settings_admin_insert on public.category_frame_settings;
drop policy if exists category_frame_settings_admin_update on public.category_frame_settings;
drop policy if exists category_frame_settings_admin_delete on public.category_frame_settings;
drop policy if exists category_icons_admin_modify on public.category_icons;

create policy category_frame_settings_admin_insert
  on public.category_frame_settings for insert to anon, authenticated
  with check (private.staff_has_permission('manage_appearance'));

create policy category_frame_settings_admin_update
  on public.category_frame_settings for update to anon, authenticated
  using (private.staff_has_permission('manage_appearance'))
  with check (private.staff_has_permission('manage_appearance'));

create policy category_frame_settings_admin_delete
  on public.category_frame_settings for delete to anon, authenticated
  using (private.staff_has_permission('manage_appearance'));

create policy category_icons_admin_modify
  on public.category_icons for all to anon, authenticated
  using (private.staff_has_permission('manage_appearance'))
  with check (private.staff_has_permission('manage_appearance'));

-- 5. ads and store_statuses deletion policies
drop policy if exists ads_staff_delete on public.ads;
create policy ads_staff_delete
  on public.ads for delete to anon, authenticated
  using (private.staff_has_permission('delete_ads'));

drop policy if exists store_statuses_delete_firebase_owner on public.store_statuses;
create policy store_statuses_delete_firebase_owner
  on public.store_statuses for delete to anon, authenticated
  using (
    (
      firebase_uid = (select auth.jwt()->>'sub')
      and (select auth.jwt()->>'iss') = 'https://securetoken.google.com/hareb77-2e2e0'
      and (select auth.jwt()->>'aud') = 'hareb77-2e2e0'
    )
    or private.staff_has_permission('delete_statuses')
  );

-- 6. contact_messages policies
drop policy if exists contact_messages_read_admin_or_owner on public.contact_messages;
drop policy if exists contact_messages_admin_update on public.contact_messages;
drop policy if exists contact_messages_admin_delete on public.contact_messages;

create policy contact_messages_read_admin_or_owner
  on public.contact_messages for select to anon, authenticated
  using (
    private.staff_has_permission('manage_support')
    or (
      firebase_uid is not null
      and firebase_uid = (select auth.jwt()->>'sub')
      and (select auth.jwt()->>'iss') = 'https://securetoken.google.com/hareb77-2e2e0'
      and (select auth.jwt()->>'aud') = 'hareb77-2e2e0'
    )
  );

create policy contact_messages_admin_update
  on public.contact_messages for update to anon, authenticated
  using (private.staff_has_permission('manage_support'))
  with check (private.staff_has_permission('manage_support'));

create policy contact_messages_admin_delete
  on public.contact_messages for delete to anon, authenticated
  using (private.staff_has_permission('manage_support'));

-- 7. app_staff policies (Recursion-free RLS + Security Definer Guard Trigger)
drop policy if exists app_staff_read_self_or_admin on public.app_staff;
drop policy if exists app_staff_admin_insert on public.app_staff;
drop policy if exists app_staff_admin_update on public.app_staff;
drop policy if exists app_staff_admin_delete on public.app_staff;

create policy app_staff_read_self_or_admin
  on public.app_staff for select to anon, authenticated
  using (
    lower(btrim(email)) = lower(btrim(coalesce(auth.jwt() ->> 'email', '')))
    or private.staff_has_permission('manage_roles')
  );

-- RLS allows anyone with manage_roles permission to attempt DML; the trigger enforces strict hierarchy and safety.
create policy app_staff_admin_insert
  on public.app_staff for insert to anon, authenticated
  with check (private.staff_has_permission('manage_roles'));

create policy app_staff_admin_update
  on public.app_staff for update to anon, authenticated
  using (private.staff_has_permission('manage_roles'))
  with check (private.staff_has_permission('manage_roles'));

create policy app_staff_admin_delete
  on public.app_staff for delete to anon, authenticated
  using (private.staff_has_permission('manage_roles'));

-- Security Definer Trigger to guard app_staff mutations and prevent recursion or privilege escalation
create or replace function private.guard_app_staff_mutations()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_caller_role text := private.current_app_staff_role();
  v_caller_email text := lower(btrim(coalesce(auth.jwt() ->> 'email', '')));
  v_target_email text;
  v_old_role text;
  v_new_role text;
begin
  if tg_op in ('UPDATE', 'DELETE') then
    v_target_email := lower(btrim(coalesce(old.email, '')));
    v_old_role := lower(btrim(coalesce(old.role, '')));
  end if;

  if tg_op in ('INSERT', 'UPDATE') then
    v_new_role := lower(btrim(coalesce(new.email, ''))); -- will assign new.role below
    v_target_email := coalesce(v_target_email, lower(btrim(coalesce(new.email, ''))));
    v_new_role := lower(btrim(coalesce(new.role, '')));
  end if;

  -- 1. Protect primary admin email absolutely
  if v_target_email = 'harib1store@gmail.com' then
    if v_caller_email = 'harib1store@gmail.com' and v_caller_role = 'admin' then
      return coalesce(new, old);
    else
      raise exception 'غير مصرح: حساب الأدمن الرئيسي محمي ولا يمكن تعديله أو حذفه';
    end if;
  end if;

  -- 2. Prevent self-modification or self-deletion of staff record
  if tg_op in ('UPDATE', 'DELETE') and v_target_email = v_caller_email then
    raise exception 'لا يمكنك تعديل أو حذف سجلك الوظيفي بنفسك';
  end if;

  -- 3. General Admin can manage everything except self
  if v_caller_role = 'admin' then
    if tg_op = 'INSERT' and v_new_role not in ('admin', 'supervisor', 'monitor', 'assistant') then
      raise exception 'رتبة غير صالحة';
    end if;
    if tg_op = 'UPDATE' and v_new_role not in ('admin', 'supervisor', 'monitor', 'assistant') then
      raise exception 'رتبة غير صالحة';
    end if;
    return coalesce(new, old);
  end if;

  -- 4. Supervisor hierarchy rules (can only manage monitor and assistant, cannot promote anyone to admin or supervisor)
  if v_caller_role = 'supervisor' then
    if tg_op = 'INSERT' then
      if v_new_role not in ('monitor', 'assistant') then
        raise exception 'المشرف يمكنه فقط إضافة مراقب أو مساعد';
      end if;
    end if;
    if tg_op = 'UPDATE' then
      if v_old_role not in ('monitor', 'assistant') or v_new_role not in ('monitor', 'assistant') then
        raise exception 'المشرف يمكنه فقط تعديل رتب المراقبين والمساعدين ضمن نطاقهم';
      end if;
    end if;
    if tg_op = 'DELETE' then
      if v_old_role not in ('monitor', 'assistant') then
        raise exception 'المشرف لا يمكنه حذف مشرف أو أدمن';
      end if;
    end if;
    return coalesce(new, old);
  end if;

  raise exception 'غير مصرح بإجراء هذه العملية على جدول الموظفين';
end;
$$;

drop trigger if exists guard_app_staff_mutations_trigger on public.app_staff;
create trigger guard_app_staff_mutations_trigger
  before insert or update or delete on public.app_staff
  for each row
  execute function private.guard_app_staff_mutations();

-- 8. profiles: STAFF DIRECT TABLE UPDATE IS REVOKED ENTIRELY. Moderation updates must go through secure RPCs.
drop policy if exists profiles_staff_read on public.profiles;
drop policy if exists profiles_staff_moderation_update on public.profiles;
drop policy if exists profiles_admin_full_access on public.profiles;

create policy profiles_staff_read
  on public.profiles for select to anon, authenticated
  using (private.staff_has_permission('view_users'));

create policy profiles_admin_full_access
  on public.profiles for all to anon, authenticated
  using (private.is_app_admin())
  with check (private.is_app_admin());

-- 9. Trigger protecting primary admin (harib1store@gmail.com) and unauthorized moderation changes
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
  v_is_admin boolean := coalesce(private.is_app_admin(), false);
  v_is_protected_primary boolean := lower(btrim(coalesce(old.email, ''))) = 'harib1store@gmail.com' or lower(btrim(coalesce(new.email, ''))) = 'harib1store@gmail.com';
  v_can_restrict boolean := not v_is_protected_primary and coalesce(private.staff_has_permission('manage_restrictions'), false);
  v_can_verify boolean := not v_is_protected_primary and coalesce(private.staff_has_permission('manage_verified_badge'), false);
  v_can_delete boolean := not v_is_protected_primary and coalesce(private.staff_has_permission('delete_users'), false);
begin
  -- 1. Absolute protection for primary admin row
  if v_is_protected_primary then
    if v_jwt_role = 'service_role' or (v_is_admin and lower(btrim(coalesce(auth.jwt()->>'email',''))) = 'harib1store@gmail.com') then
      return new;
    else
      raise exception 'غير مصرح: حساب الأدمن الرئيسي محمي ولا يمكن تعديله أو تقييده';
    end if;
  end if;

  if v_jwt_role = 'service_role' or v_is_admin then
    return new;
  end if;

  if not v_can_restrict and not (v_can_delete and coalesce(new.is_deleted, false) = true) then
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
  for each row
  execute function private.protect_profile_moderation_fields();

-- 10. Secure isolated RPC function for verified badge modification with exact row targeting and primary admin immunity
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
  v_updated_count int;
  v_target_email text;
begin
  if not coalesce(private.staff_has_permission('manage_verified_badge'), false) then
    raise exception 'غير مصرح: لا تملك صلاحية إدارة شارة التوثيق';
  end if;

  select lower(btrim(email)) into v_target_email
  from public.profiles
  where id::text = p_user_id or firebase_uid = p_user_id
  limit 1;

  if v_target_email = 'harib1store@gmail.com' then
    raise exception 'لا يمكن تعديل شارة التوثيق لحساب الأدمن الرئيسي';
  end if;

  update public.profiles
  set verified_badge = p_verified
  where (id::text = p_user_id or firebase_uid = p_user_id)
    and lower(btrim(email)) <> 'harib1store@gmail.com';

  get diagnostics v_updated_count = row_count;
  if v_updated_count = 0 then
    raise exception 'لم يتم العثور على المستخدم المستهدف';
  end if;
end;
$$;

revoke all on function public.set_user_verified_badge(text, boolean) from public;
grant execute on function public.set_user_verified_badge(text, boolean) to anon, authenticated;

-- 11. storage.objects: Clean up legacy policies and establish precise path-scoped policies (INSERT, UPDATE, DELETE separated)
drop policy if exists ads_images_admin_full_access on storage.objects;
drop policy if exists ads_images_staff_appearance_access on storage.objects;
drop policy if exists ads_images_staff_content_delete on storage.objects;
drop policy if exists ads_images_staff_appearance_insert on storage.objects;
drop policy if exists ads_images_staff_appearance_update on storage.objects;
drop policy if exists ads_images_delete_firebase_owner on storage.objects;
drop policy if exists ads_images_update_firebase_owner on storage.objects;
drop policy if exists ads_images_staff_delegated_access on storage.objects;
drop policy if exists ads_images_staff_delegated_delete on storage.objects;

-- Admin full access
create policy ads_images_admin_full_access
  on storage.objects for all to anon, authenticated
  using (bucket_id = 'ads-images' and private.is_app_admin())
  with check (bucket_id = 'ads-images' and private.is_app_admin());

-- Staff appearance assets INSERT / UPDATE / DELETE
create policy ads_images_staff_appearance_insert
  on storage.objects for insert to anon, authenticated
  with check (
    bucket_id = 'ads-images'
    and private.staff_has_permission('manage_appearance')
    and (name like 'header-backgrounds/%' or name like 'category-frames/%' or name like 'category-icons/%')
  );

create policy ads_images_staff_appearance_update
  on storage.objects for update to anon, authenticated
  using (
    bucket_id = 'ads-images'
    and private.staff_has_permission('manage_appearance')
    and (name like 'header-backgrounds/%' or name like 'category-frames/%' or name like 'category-icons/%')
  )
  with check (
    bucket_id = 'ads-images'
    and private.staff_has_permission('manage_appearance')
    and (name like 'header-backgrounds/%' or name like 'category-frames/%' or name like 'category-icons/%')
  );

create policy ads_images_staff_appearance_delete
  on storage.objects for delete to anon, authenticated
  using (
    bucket_id = 'ads-images'
    and private.staff_has_permission('manage_appearance')
    and (name like 'header-backgrounds/%' or name like 'category-frames/%' or name like 'category-icons/%')
  );

-- Staff content delete (ads & statuses images, strictly excluding appearance paths)
create policy ads_images_staff_content_delete
  on storage.objects for delete to anon, authenticated
  using (
    bucket_id = 'ads-images'
    and (private.staff_has_permission('delete_ads') or private.staff_has_permission('delete_statuses'))
    and name not like 'header-backgrounds/%'
    and name not like 'category-frames/%'
    and name not like 'category-icons/%'
  );

notify pgrst, 'reload schema';

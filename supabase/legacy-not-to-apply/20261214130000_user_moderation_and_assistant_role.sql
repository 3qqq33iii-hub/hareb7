-- User moderation flags, assistant staff role, and full user management support for Matjar Hareb.

-- 1. Allow 'assistant' in public.app_staff alongside 'admin', 'supervisor', 'monitor'
alter table public.app_staff
  drop constraint if exists app_staff_role_check;

alter table public.app_staff
  add constraint app_staff_role_check
  check (role in ('admin', 'supervisor', 'monitor', 'assistant'));

drop policy if exists app_staff_admin_insert on public.app_staff;
create policy app_staff_admin_insert
  on public.app_staff for insert to anon, authenticated
  with check (private.is_app_admin() and role in ('supervisor', 'monitor', 'assistant'));

drop policy if exists app_staff_admin_update on public.app_staff;
create policy app_staff_admin_update
  on public.app_staff for update to anon, authenticated
  using (private.is_app_admin())
  with check (private.is_app_admin() and role in ('supervisor', 'monitor', 'assistant'));

drop policy if exists app_staff_admin_delete on public.app_staff;
create policy app_staff_admin_delete
  on public.app_staff for delete to anon, authenticated
  using (private.is_app_admin() and role in ('supervisor', 'monitor', 'assistant'));

-- 2. Add moderation / restriction columns to public.profiles
alter table public.profiles
  add column if not exists is_restricted boolean not null default false,
  add column if not exists restrict_posting boolean not null default false,
  add column if not exists restrict_messaging boolean not null default false,
  add column if not exists moderation_updated_at timestamptz,
  add column if not exists moderation_updated_by_email text;

-- 3. Grant delete permission on public.profiles and expose full staff read & admin management over Firebase JWT (anon, authenticated)
grant select, insert, update, delete on public.profiles to anon, authenticated;

drop policy if exists profiles_staff_read on public.profiles;
create policy profiles_staff_read
  on public.profiles for select to anon, authenticated
  using (private.current_app_staff_role() in ('admin', 'supervisor', 'monitor', 'assistant'));

drop policy if exists profiles_admin_full_access on public.profiles;
create policy profiles_admin_full_access
  on public.profiles for all to anon, authenticated
  using (private.is_app_admin())
  with check (private.is_app_admin());

-- 4. Prevent regular users from resetting their own moderation flags during profile updates
create or replace function private.protect_profile_moderation_fields()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
begin
  if current_user <> 'service_role' and not coalesce(private.is_app_admin(), false) then
    new.is_restricted := old.is_restricted;
    new.restrict_posting := old.restrict_posting;
    new.restrict_messaging := old.restrict_messaging;
    new.moderation_updated_at := old.moderation_updated_at;
    new.moderation_updated_by_email := old.moderation_updated_by_email;
  end if;
  return new;
end;
$$;

drop trigger if exists protect_profile_moderation_fields_trigger on public.profiles;
create trigger protect_profile_moderation_fields_trigger
  before update on public.profiles
  for each row
  execute function private.protect_profile_moderation_fields();

-- 5. Enforce posting restrictions on public.ads inserts
drop policy if exists ads_insert_firebase_owner on public.ads;
create policy ads_insert_firebase_owner
  on public.ads for insert to anon, authenticated
  with check (
    firebase_uid = (select auth.jwt()->>'sub')
    and (select auth.jwt()->>'iss') = 'https://securetoken.google.com/hareb77-2e2e0'
    and (select auth.jwt()->>'aud') = 'hareb77-2e2e0'
    and exists (
      select 1 from public.profiles p
      where p.id = ads.user_id
        and p.firebase_uid = (select auth.jwt()->>'sub')
        and coalesce(p.is_restricted, false) = false
        and coalesce(p.restrict_posting, false) = false
    )
  );

notify pgrst, 'reload schema';

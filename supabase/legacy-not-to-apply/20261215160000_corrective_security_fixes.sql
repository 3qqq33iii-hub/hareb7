-- Corrective security and RLS hardening migration for Matjar Harib.
-- Fixes:
-- 1. store_statuses INSERT policy requires an active non-restricted, non-deleted row in public.profiles.
-- 2. private.protect_profile_moderation_fields() checks JWT claim role instead of current_user inside SECURITY DEFINER.
-- 3. category_icons & set_user_verified_badge grants support Firebase third-party JWTs (anon, authenticated) safely.

-- 1. Fix protect_profile_moderation_fields() JWT role check inside SECURITY DEFINER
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
begin
  if v_jwt_role <> 'service_role' and not coalesce(private.is_app_admin(), false) then
    new.is_restricted := old.is_restricted;
    new.restrict_posting := old.restrict_posting;
    new.restrict_messaging := old.restrict_messaging;
    new.moderation_updated_at := old.moderation_updated_at;
    new.moderation_updated_by_email := old.moderation_updated_by_email;
    new.verified_badge := old.verified_badge;
    new.is_deleted := old.is_deleted;
    new.deleted_at := old.deleted_at;
    new.deleted_by_email := old.deleted_by_email;
  end if;
  return new;
end;
$$;

-- 2. Fix store_statuses INSERT policy so missing profile row is blocked (fail-closed)
drop policy if exists store_statuses_insert_firebase_owner on public.store_statuses;
create policy store_statuses_insert_firebase_owner
  on public.store_statuses for insert to anon, authenticated
  with check (
    firebase_uid = (select auth.jwt()->>'sub')
    and (select auth.jwt()->>'iss') = 'https://securetoken.google.com/hareb77-2e2e0'
    and (select auth.jwt()->>'aud') = 'hareb77-2e2e0'
    and exists (
      select 1 from public.profiles p
      where p.firebase_uid = (select auth.jwt()->>'sub')
        and coalesce(p.is_deleted, false) = false
        and coalesce(p.is_restricted, false) = false
        and coalesce(p.restrict_posting, false) = false
    )
  );

-- 3. Ensure category_icons works cleanly with Firebase third-party JWTs while keeping admin-only writes
grant select, insert, update, delete on public.category_icons to anon, authenticated;

drop policy if exists category_icons_admin_modify on public.category_icons;
create policy category_icons_admin_modify
  on public.category_icons for all to anon, authenticated
  using (private.is_app_admin())
  with check (private.is_app_admin());

-- 4. Harden set_user_verified_badge search_path and grants for Firebase third-party JWTs
create or replace function public.set_user_verified_badge(
  p_user_id text,
  p_verified boolean
)
returns void
language plpgsql
security definer
set search_path = ''
as $$
begin
  if not coalesce(private.is_app_admin(), false) then
    raise exception 'غير مصرح: هذه الصلاحية للأدمن فقط';
  end if;

  update public.profiles
  set verified_badge = p_verified
  where id::text = p_user_id or firebase_uid = p_user_id;
end;
$$;

revoke all on function public.set_user_verified_badge(text, boolean) from public;
grant execute on function public.set_user_verified_badge(text, boolean) to anon, authenticated;

notify pgrst, 'reload schema';

-- Migration: 20261215190000_close_permission_loopholes.sql
-- Closes permission loopholes on public.profiles:
-- 1. Protects restriction and deletion log fields (moderation_updated_at, moderation_updated_by_email, deleted_at, deleted_by_email) during profile creation.
-- 2. Prevents restricted (is_restricted, restrict_posting, restrict_messaging) and deleted (is_deleted) users from updating their profile via profiles_update_firebase_owner.

drop policy if exists profiles_insert_firebase_owner on public.profiles;
create policy profiles_insert_firebase_owner
  on public.profiles for insert to anon, authenticated
  with check (
    firebase_uid = (select auth.jwt()->>'sub')
    and (select auth.jwt()->>'iss') = 'https://securetoken.google.com/hareb77-2e2e0'
    and (select auth.jwt()->>'aud') = 'hareb77-2e2e0'
    and coalesce(is_restricted, false) = false
    and coalesce(restrict_posting, false) = false
    and coalesce(restrict_messaging, false) = false
    and coalesce(is_deleted, false) = false
    and coalesce(verified_badge, false) = false
    and moderation_updated_at is null
    and moderation_updated_by_email is null
    and deleted_at is null
    and deleted_by_email is null
  );

drop policy if exists profiles_update_firebase_owner on public.profiles;
create policy profiles_update_firebase_owner
  on public.profiles for update to anon, authenticated
  using (
    firebase_uid = (select auth.jwt()->>'sub')
    and (select auth.jwt()->>'iss') = 'https://securetoken.google.com/hareb77-2e2e0'
    and (select auth.jwt()->>'aud') = 'hareb77-2e2e0'
    and coalesce(is_restricted, false) = false
    and coalesce(restrict_posting, false) = false
    and coalesce(restrict_messaging, false) = false
    and coalesce(is_deleted, false) = false
  )
  with check (
    firebase_uid = (select auth.jwt()->>'sub')
    and (select auth.jwt()->>'iss') = 'https://securetoken.google.com/hareb77-2e2e0'
    and (select auth.jwt()->>'aud') = 'hareb77-2e2e0'
    and coalesce(is_restricted, false) = false
    and coalesce(restrict_posting, false) = false
    and coalesce(restrict_messaging, false) = false
    and coalesce(is_deleted, false) = false
  );

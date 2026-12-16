-- Reconciliation copy of the migration already recorded in production.
-- Production history contains version 20261216154801; do not re-apply manually.
-- Firebase Auth ID tokens are validated by issuer, audience and subject.
-- Update is restricted to the active, non-restricted owner; delete to the active owner.
-- Existing admin policy remains unchanged for explicitly authorized app administrators.

drop policy if exists ads_update_firebase_owner on public.ads;
create policy ads_update_firebase_owner
on public.ads
for update
to anon, authenticated
using (
  firebase_uid = (select auth.jwt() ->> 'sub')
  and (select auth.jwt() ->> 'iss') = 'https://securetoken.google.com/hareb77-2e2e0'
  and (select auth.jwt() ->> 'aud') = 'hareb77-2e2e0'
  and exists (
    select 1
    from public.profiles p
    where p.id = ads.user_id
      and p.firebase_uid = (select auth.jwt() ->> 'sub')
      and coalesce(p.is_deleted, false) = false
      and coalesce(p.is_restricted, false) = false
      and coalesce(p.restrict_posting, false) = false
  )
)
with check (
  firebase_uid = (select auth.jwt() ->> 'sub')
  and (select auth.jwt() ->> 'iss') = 'https://securetoken.google.com/hareb77-2e2e0'
  and (select auth.jwt() ->> 'aud') = 'hareb77-2e2e0'
  and exists (
    select 1
    from public.profiles p
    where p.id = ads.user_id
      and p.firebase_uid = (select auth.jwt() ->> 'sub')
      and coalesce(p.is_deleted, false) = false
      and coalesce(p.is_restricted, false) = false
      and coalesce(p.restrict_posting, false) = false
  )
);

drop policy if exists ads_delete_firebase_owner on public.ads;
create policy ads_delete_firebase_owner
on public.ads
for delete
to anon, authenticated
using (
  firebase_uid = (select auth.jwt() ->> 'sub')
  and (select auth.jwt() ->> 'iss') = 'https://securetoken.google.com/hareb77-2e2e0'
  and (select auth.jwt() ->> 'aud') = 'hareb77-2e2e0'
  and exists (
    select 1
    from public.profiles p
    where p.id = ads.user_id
      and p.firebase_uid = (select auth.jwt() ->> 'sub')
      and coalesce(p.is_deleted, false) = false
  )
);

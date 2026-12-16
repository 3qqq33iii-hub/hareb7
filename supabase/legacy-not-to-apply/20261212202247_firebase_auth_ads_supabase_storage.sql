-- Link Firebase Auth identities to Supabase ads and Storage without enabling Supabase Auth.
-- Firebase ID tokens are validated by the Supabase Firebase third-party auth integration.
-- RLS checks issuer, audience, and subject; no service-role key is used by the Android client.

alter table public.profiles
  alter column id set default gen_random_uuid(),
  add column if not exists firebase_uid text;

alter table public.profiles
  drop constraint if exists profiles_id_fkey;

create unique index if not exists profiles_firebase_uid_uidx
  on public.profiles(firebase_uid)
  where firebase_uid is not null;

alter table public.ads
  add column if not exists firebase_uid text;

drop policy if exists profiles_select_own on public.profiles;
drop policy if exists profiles_insert_own on public.profiles;
drop policy if exists profiles_update_own on public.profiles;

create policy profiles_select_firebase_owner
  on public.profiles for select to anon, authenticated
  using (
    firebase_uid = (select auth.jwt()->>'sub')
    and (select auth.jwt()->>'iss') = 'https://securetoken.google.com/hareb77-2e2e0'
    and (select auth.jwt()->>'aud') = 'hareb77-2e2e0'
  );

create policy profiles_insert_firebase_owner
  on public.profiles for insert to anon, authenticated
  with check (
    firebase_uid = (select auth.jwt()->>'sub')
    and (select auth.jwt()->>'iss') = 'https://securetoken.google.com/hareb77-2e2e0'
    and (select auth.jwt()->>'aud') = 'hareb77-2e2e0'
  );

create policy profiles_update_firebase_owner
  on public.profiles for update to anon, authenticated
  using (
    firebase_uid = (select auth.jwt()->>'sub')
    and (select auth.jwt()->>'iss') = 'https://securetoken.google.com/hareb77-2e2e0'
    and (select auth.jwt()->>'aud') = 'hareb77-2e2e0'
  )
  with check (
    firebase_uid = (select auth.jwt()->>'sub')
    and (select auth.jwt()->>'iss') = 'https://securetoken.google.com/hareb77-2e2e0'
    and (select auth.jwt()->>'aud') = 'hareb77-2e2e0'
  );

drop policy if exists ads_insert_own on public.ads;
drop policy if exists ads_update_own on public.ads;
drop policy if exists ads_delete_own on public.ads;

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
    )
  );

create policy ads_update_firebase_owner
  on public.ads for update to anon, authenticated
  using (
    firebase_uid = (select auth.jwt()->>'sub')
    and (select auth.jwt()->>'iss') = 'https://securetoken.google.com/hareb77-2e2e0'
    and (select auth.jwt()->>'aud') = 'hareb77-2e2e0'
  )
  with check (
    firebase_uid = (select auth.jwt()->>'sub')
    and (select auth.jwt()->>'iss') = 'https://securetoken.google.com/hareb77-2e2e0'
    and (select auth.jwt()->>'aud') = 'hareb77-2e2e0'
  );

create policy ads_delete_firebase_owner
  on public.ads for delete to anon, authenticated
  using (
    firebase_uid = (select auth.jwt()->>'sub')
    and (select auth.jwt()->>'iss') = 'https://securetoken.google.com/hareb77-2e2e0'
    and (select auth.jwt()->>'aud') = 'hareb77-2e2e0'
  );

drop policy if exists ads_images_insert_own_folder on storage.objects;
drop policy if exists ads_images_update_own_folder on storage.objects;
drop policy if exists ads_images_delete_own_folder on storage.objects;

create policy ads_images_insert_firebase_owner
  on storage.objects for insert to anon, authenticated
  with check (
    bucket_id = 'ads-images'
    and (storage.foldername(name))[1] = (select auth.jwt()->>'sub')
    and (select auth.jwt()->>'iss') = 'https://securetoken.google.com/hareb77-2e2e0'
    and (select auth.jwt()->>'aud') = 'hareb77-2e2e0'
  );

create policy ads_images_update_firebase_owner
  on storage.objects for update to anon, authenticated
  using (
    bucket_id = 'ads-images'
    and (storage.foldername(name))[1] = (select auth.jwt()->>'sub')
    and (select auth.jwt()->>'iss') = 'https://securetoken.google.com/hareb77-2e2e0'
    and (select auth.jwt()->>'aud') = 'hareb77-2e2e0'
  )
  with check (
    bucket_id = 'ads-images'
    and (storage.foldername(name))[1] = (select auth.jwt()->>'sub')
    and (select auth.jwt()->>'iss') = 'https://securetoken.google.com/hareb77-2e2e0'
    and (select auth.jwt()->>'aud') = 'hareb77-2e2e0'
  );

create policy ads_images_delete_firebase_owner
  on storage.objects for delete to anon, authenticated
  using (
    bucket_id = 'ads-images'
    and (storage.foldername(name))[1] = (select auth.jwt()->>'sub')
    and (select auth.jwt()->>'iss') = 'https://securetoken.google.com/hareb77-2e2e0'
    and (select auth.jwt()->>'aud') = 'hareb77-2e2e0'
  );

grant usage on schema public to anon, authenticated;
grant select, insert, update on public.profiles to anon, authenticated;
grant select, insert, update, delete on public.ads to anon, authenticated;



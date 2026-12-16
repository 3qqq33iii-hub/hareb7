-- Atomic user purge RPC (service_role only) + remaining SQL RLS & legacy category hardening.
-- Ensures no partial Postgres data loss during permanent deletion and fixes remaining RLS edge cases.

-- 1. Atomic transactional purge function callable ONLY by service_role (Edge Function)
create or replace function public.admin_purge_user_supabase(
  p_firebase_uid text default null,
  p_profile_id uuid default null,
  p_email text default null
)
returns jsonb
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_uid text := nullif(btrim(coalesce(p_firebase_uid, '')), '');
  v_email text := nullif(lower(btrim(coalesce(p_email, ''))), '');
  v_ads_deleted integer := 0;
  v_statuses_deleted integer := 0;
  v_views_deleted integer := 0;
  v_support_deleted integer := 0;
  v_staff_deleted integer := 0;
  v_profiles_deleted integer := 0;
begin
  if v_email = 'harib1store@gmail.com' then
    raise exception 'لا يمكن حذف حساب الأدمن الأساسي';
  end if;

  if v_uid is not null then
    delete from public.store_status_views
    where viewer_key = v_uid
       or status_id in (select id from public.store_statuses where firebase_uid = v_uid);
    get diagnostics v_views_deleted = row_count;

    delete from public.store_statuses
    where firebase_uid = v_uid;
    get diagnostics v_statuses_deleted = row_count;

    delete from public.contact_messages
    where firebase_uid = v_uid;
    get diagnostics v_support_deleted = row_count;
  end if;

  delete from public.ads
  where (v_uid is not null and firebase_uid = v_uid)
     or (p_profile_id is not null and user_id = p_profile_id);
  get diagnostics v_ads_deleted = row_count;

  if v_email is not null then
    delete from public.app_staff
    where email = v_email and email <> 'harib1store@gmail.com';
    get diagnostics v_staff_deleted = row_count;
  end if;

  delete from public.profiles
  where (p_profile_id is not null and id = p_profile_id)
     or (v_uid is not null and firebase_uid = v_uid);
  get diagnostics v_profiles_deleted = row_count;

  return jsonb_build_object(
    'ads_deleted', v_ads_deleted,
    'statuses_deleted', v_statuses_deleted,
    'views_deleted', v_views_deleted,
    'support_deleted', v_support_deleted,
    'staff_deleted', v_staff_deleted,
    'profiles_deleted', v_profiles_deleted
  );
end;
$$;

revoke all on function public.admin_purge_user_supabase(text, uuid, text) from public, anon, authenticated;
grant execute on function public.admin_purge_user_supabase(text, uuid, text) to service_role;

-- 2. Harden profiles INSERT & UPDATE policies so non-admins cannot self-verify or update deleted profiles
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
  );

drop policy if exists profiles_update_firebase_owner on public.profiles;
create policy profiles_update_firebase_owner
  on public.profiles for update to anon, authenticated
  using (
    firebase_uid = (select auth.jwt()->>'sub')
    and (select auth.jwt()->>'iss') = 'https://securetoken.google.com/hareb77-2e2e0'
    and (select auth.jwt()->>'aud') = 'hareb77-2e2e0'
    and coalesce(is_deleted, false) = false
  )
  with check (
    firebase_uid = (select auth.jwt()->>'sub')
    and (select auth.jwt()->>'iss') = 'https://securetoken.google.com/hareb77-2e2e0'
    and (select auth.jwt()->>'aud') = 'hareb77-2e2e0'
    and coalesce(is_deleted, false) = false
  );

-- 3. Harden ads UPDATE so restricted or deleted users cannot edit ads
drop policy if exists ads_update_firebase_owner on public.ads;
create policy ads_update_firebase_owner
  on public.ads for update to anon, authenticated
  using (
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
  )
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

-- 4. Harden contact_messages INSERT so callers cannot spoof another firebase_uid or forge admin replies
drop policy if exists contact_messages_insert on public.contact_messages;
create policy contact_messages_insert
  on public.contact_messages for insert to anon, authenticated
  with check (
    length(btrim(sender_name)) > 0
    and length(btrim(phone_or_email)) > 0
    and length(btrim(message)) between 1 and 5000
    and is_read = false
    and read_at is null
    and admin_reply is null
    and replied_at is null
    and (
      firebase_uid is null
      or (
        firebase_uid = (select auth.jwt()->>'sub')
        and (select auth.jwt()->>'iss') = 'https://securetoken.google.com/hareb77-2e2e0'
        and (select auth.jwt()->>'aud') = 'hareb77-2e2e0'
      )
    )
  );

-- 5. Idempotently map any legacy ad category names before enforcing the canonical 19 publishable categories
alter table public.ads
  drop constraint if exists ads_category_check;

update public.ads
set category = case category
  when 'ملابس وإكسسوارات' then 'ملابس'
  when 'جوالات وإلكترونيات' then 'جوالات'
  when 'أواني ومفروشات' then 'أواني منزلية'
  when 'مواشي' then 'المواشي'
  when 'سيارات ومولدات' then 'سيارات ومعدات'
  when 'عقارات' then 'أخرى'
  when 'وظائف وخدمات' then 'أخرى'
  else category
end
where category in (
  'ملابس وإكسسوارات',
  'جوالات وإلكترونيات',
  'أواني ومفروشات',
  'مواشي',
  'سيارات ومولدات',
  'عقارات',
  'وظائف وخدمات'
);

update public.ads
set category = 'أخرى'
where category not in (
  'مواد غذائية','ملابس','عطور وتجميل','إكسسوارات','جوالات','أواني منزلية',
  'مفروشات','أجهزة منزلية','إلكترونيات','مكتبة','ألعاب','مطاعم',
  'المواشي','اللحوم','الخضروات','كهرباء وسباكة','حرف وصناعة',
  'سيارات ومعدات','أخرى'
);

alter table public.ads
  add constraint ads_category_check
  check (category = any (array[
    'مواد غذائية','ملابس','عطور وتجميل','إكسسوارات','جوالات','أواني منزلية',
    'مفروشات','أجهزة منزلية','إلكترونيات','مكتبة','ألعاب','مطاعم',
    'المواشي','اللحوم','الخضروات','كهرباء وسباكة','حرف وصناعة',
    'سيارات ومعدات','أخرى'
  ]::text[]));

notify pgrst, 'reload schema';

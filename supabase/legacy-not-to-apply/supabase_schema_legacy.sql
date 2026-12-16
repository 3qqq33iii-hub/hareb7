-- Matjar Harib (متجر حريب) — Complete Final Reference Schema
-- Matches the cumulative production migrations through 20261215160000_corrective_security_fixes.sql.
-- Safe and idempotent for fresh provisioning or verification.

create extension if not exists pgcrypto;

create schema if not exists private;
revoke all on schema private from public;
grant usage on schema private to anon, authenticated;

-- 1. Staff & Admin Roles
create table if not exists public.app_staff (
  email text primary key,
  role text not null check (role in ('admin', 'supervisor', 'monitor', 'assistant')),
  active boolean not null default true,
  created_by_email text,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  constraint app_staff_email_lowercase check (email = lower(btrim(email)) and position('@' in email) > 1)
);

alter table public.app_staff enable row level security;
revoke all on public.app_staff from public;
grant select, insert, update, delete on public.app_staff to anon, authenticated;

create or replace function private.current_app_staff_role()
returns text
language sql
stable
security definer
set search_path = ''
as $$
  select s.role
  from public.app_staff s
  where s.email = lower(coalesce(auth.jwt() ->> 'email', ''))
    and s.active = true
    and coalesce((auth.jwt() ->> 'email_verified')::boolean, false) = true
    and auth.jwt() ->> 'iss' = 'https://securetoken.google.com/hareb77-2e2e0'
    and auth.jwt() ->> 'aud' = 'hareb77-2e2e0'
  limit 1;
$$;

create or replace function private.is_app_admin()
returns boolean
language sql
stable
security definer
set search_path = ''
as $$
  select coalesce(private.current_app_staff_role() = 'admin', false);
$$;

revoke all on function private.current_app_staff_role() from public;
revoke all on function private.is_app_admin() from public;
grant execute on function private.current_app_staff_role() to anon, authenticated;
grant execute on function private.is_app_admin() to anon, authenticated;

drop policy if exists app_staff_read_self_or_admin on public.app_staff;
create policy app_staff_read_self_or_admin
  on public.app_staff for select to anon, authenticated
  using (email = lower(coalesce(auth.jwt() ->> 'email', '')) or private.is_app_admin());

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

insert into public.app_staff(email, role, active, created_by_email)
values ('harib1store@gmail.com', 'admin', true, 'system')
on conflict (email) do update set role = 'admin', active = true, updated_at = now();

-- 2. User Profiles (Firebase Auth UID linked)
create table if not exists public.profiles (
  id uuid primary key default gen_random_uuid(),
  firebase_uid text,
  full_name text not null,
  phone text not null default '',
  email text not null default '',
  is_restricted boolean not null default false,
  restrict_posting boolean not null default false,
  restrict_messaging boolean not null default false,
  moderation_updated_at timestamptz,
  moderation_updated_by_email text,
  verified_badge boolean not null default false,
  is_deleted boolean not null default false,
  deleted_at timestamptz,
  deleted_by_email text,
  created_at timestamptz not null default now()
);

create unique index if not exists profiles_firebase_uid_uidx
  on public.profiles(firebase_uid)
  where firebase_uid is not null;

alter table public.profiles enable row level security;
revoke all on public.profiles from public;
grant select, insert, update, delete on public.profiles to anon, authenticated;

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

drop trigger if exists protect_profile_moderation_fields_trigger on public.profiles;
create trigger protect_profile_moderation_fields_trigger
  before update on public.profiles
  for each row
  execute function private.protect_profile_moderation_fields();

drop policy if exists profiles_select_firebase_owner on public.profiles;
create policy profiles_select_firebase_owner
  on public.profiles for select to anon, authenticated
  using (
    firebase_uid = (select auth.jwt()->>'sub')
    and (select auth.jwt()->>'iss') = 'https://securetoken.google.com/hareb77-2e2e0'
    and (select auth.jwt()->>'aud') = 'hareb77-2e2e0'
  );

drop policy if exists profiles_read_verified_public on public.profiles;
create policy profiles_read_verified_public
  on public.profiles for select to anon, authenticated
  using (verified_badge = true and coalesce(is_deleted, false) = false);

drop policy if exists profiles_staff_read on public.profiles;
create policy profiles_staff_read
  on public.profiles for select to anon, authenticated
  using (private.current_app_staff_role() in ('admin', 'supervisor', 'monitor', 'assistant'));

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

drop policy if exists profiles_admin_full_access on public.profiles;
create policy profiles_admin_full_access
  on public.profiles for all to anon, authenticated
  using (private.is_app_admin())
  with check (private.is_app_admin());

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

-- 3. Ads
create table if not exists public.ads (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references public.profiles(id) on delete cascade,
  firebase_uid text,
  title text not null check (length(btrim(title)) between 1 and 160),
  price numeric(14,2) not null check (price >= 0),
  category text not null check (category = any (array[
    'مواد غذائية','ملابس','عطور وتجميل','إكسسوارات','جوالات','أواني منزلية',
    'مفروشات','أجهزة منزلية','إلكترونيات','مكتبة','ألعاب','مطاعم',
    'المواشي','اللحوم','الخضروات','كهرباء وسباكة','حرف وصناعة',
    'سيارات ومعدات','أخرى'
  ]::text[])),
  seller_name text not null,
  whatsapp_number text not null,
  image_url text not null,
  image_urls text[] not null default '{}',
  size text,
  color text,
  description text,
  contact_method text not null default 'whatsapp' check (contact_method in ('whatsapp', 'chat')),
  created_at timestamptz not null default now()
);

create index if not exists ads_category_created_at_idx on public.ads (category, created_at desc);
create index if not exists ads_user_created_at_idx on public.ads (user_id, created_at desc);
create index if not exists ads_firebase_uid_created_at_idx on public.ads (firebase_uid, created_at desc);

alter table public.ads enable row level security;
revoke all on public.ads from public;
grant select, insert, update, delete on public.ads to anon, authenticated;

drop policy if exists ads_public_read on public.ads;
create policy ads_public_read
  on public.ads for select to anon, authenticated
  using (true);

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
        and coalesce(p.is_deleted, false) = false
        and coalesce(p.is_restricted, false) = false
        and coalesce(p.restrict_posting, false) = false
    )
  );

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

drop policy if exists ads_delete_firebase_owner on public.ads;
create policy ads_delete_firebase_owner
  on public.ads for delete to anon, authenticated
  using (
    firebase_uid = (select auth.jwt()->>'sub')
    and (select auth.jwt()->>'iss') = 'https://securetoken.google.com/hareb77-2e2e0'
    and (select auth.jwt()->>'aud') = 'hareb77-2e2e0'
  );

drop policy if exists ads_admin_full_access on public.ads;
create policy ads_admin_full_access
  on public.ads for all to anon, authenticated
  using (private.is_app_admin())
  with check (private.is_app_admin());

-- 4. Store Banners (optional Supabase fallback)
create table if not exists public.banners (
  id uuid primary key default gen_random_uuid(),
  image_url text not null,
  title text,
  sort_order integer not null default 0,
  is_active boolean not null default true,
  created_at timestamptz not null default now()
);

create index if not exists banners_active_sort_order_idx on public.banners (is_active, sort_order);

alter table public.banners enable row level security;
revoke all on public.banners from public;
grant select on public.banners to anon, authenticated;

drop policy if exists banners_read_active on public.banners;
create policy banners_read_active
  on public.banners for select to anon, authenticated
  using (is_active = true);

-- 5. Support / Contact Messages (Single Source of Truth)
create table if not exists public.contact_messages (
  id uuid primary key default gen_random_uuid(),
  sender_name text not null,
  phone_or_email text not null,
  message text not null check (length(btrim(message)) between 1 and 5000),
  firebase_uid text,
  is_read boolean not null default false,
  read_at timestamptz,
  admin_reply text,
  replied_at timestamptz,
  created_at timestamptz not null default now()
);

create index if not exists contact_messages_unread_created_idx on public.contact_messages (is_read, created_at desc);
create index if not exists contact_messages_uid_created_idx on public.contact_messages (firebase_uid, created_at desc);

alter table public.contact_messages enable row level security;
revoke all on public.contact_messages from public;
grant select, insert, update, delete on public.contact_messages to anon, authenticated;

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

drop policy if exists contact_messages_read_admin_or_owner on public.contact_messages;
create policy contact_messages_read_admin_or_owner
  on public.contact_messages for select to anon, authenticated
  using (
    private.is_app_admin()
    or (
      firebase_uid is not null
      and firebase_uid = (select auth.jwt()->>'sub')
      and (select auth.jwt()->>'iss') = 'https://securetoken.google.com/hareb77-2e2e0'
      and (select auth.jwt()->>'aud') = 'hareb77-2e2e0'
    )
  );

drop policy if exists contact_messages_admin_update on public.contact_messages;
create policy contact_messages_admin_update
  on public.contact_messages for update to anon, authenticated
  using (private.is_app_admin())
  with check (private.is_app_admin());

drop policy if exists contact_messages_admin_delete on public.contact_messages;
create policy contact_messages_admin_delete
  on public.contact_messages for delete to anon, authenticated
  using (private.is_app_admin());

-- 6. App Display Settings (Marquee, Header, Ad Card Colors & Fluorescent Borders)
create table if not exists public.app_display_settings (
  id text primary key default 'global',
  marquee_text text not null default 'مرحباً بكم في متجر حريب',
  marquee_font_size double precision not null default 14,
  marquee_text_color text not null default '#FFFFFF',
  marquee_background_color text not null default '#1B4D46',
  marquee_border_color text not null default '#D4AF37',
  marquee_border_width double precision not null default 0,
  marquee_speed double precision not null default 60,
  header_background_color text not null default '#F7F1E3',
  header_background_image_url text,
  ad_card_background_color text not null default '#1B4D46',
  ad_card_border_enabled boolean not null default false,
  ad_card_border_color text not null default '#39FF14',
  ad_card_border_width double precision not null default 2.5,
  ad_card_double_border_enabled boolean not null default false,
  ad_card_inner_border_color text not null default '#00E5FF',
  ad_card_inner_border_width double precision not null default 2.0,
  updated_by_email text,
  updated_at timestamptz not null default now()
);

alter table public.app_display_settings enable row level security;
revoke all on public.app_display_settings from public;
grant select, insert, update on public.app_display_settings to anon, authenticated;

drop policy if exists app_display_settings_public_read on public.app_display_settings;
create policy app_display_settings_public_read
  on public.app_display_settings for select to anon, authenticated
  using (true);

drop policy if exists app_display_settings_admin_modify on public.app_display_settings;
create policy app_display_settings_admin_modify
  on public.app_display_settings for all to anon, authenticated
  using (private.is_app_admin())
  with check (private.is_app_admin());

-- 7. Category Frames & Custom Category Icons
create table if not exists public.category_frame_settings (
  category_key text primary key check (
    category_key = any (array[
      'GLOBAL','FOOD','CLOTHING','BEAUTY','ACCESSORIES','PHONES','HOMEWARE',
      'FURNISHINGS','HOME_APPLIANCES','ELECTRONICS','BOOKS','TOYS','RESTAURANTS',
      'LIVESTOCK','MEAT','VEGETABLES','ELECTRICAL_PLUMBING','CRAFTS','CARS_EQUIPMENT','OTHER'
    ]::text[])
  ),
  image_url text,
  background_color text not null default '#FFF1D1' check (background_color ~ '^#[0-9A-Fa-f]{6}$'),
  frame_width_dp integer not null default 174,
  frame_height_dp integer not null default 136,
  updated_by_email text,
  updated_at timestamptz not null default now()
);

alter table public.category_frame_settings enable row level security;
revoke all on public.category_frame_settings from public;
grant select, insert, update, delete on public.category_frame_settings to anon, authenticated;

drop policy if exists category_frame_settings_public_read on public.category_frame_settings;
create policy category_frame_settings_public_read
  on public.category_frame_settings for select to anon, authenticated
  using (true);

drop policy if exists category_frame_settings_admin_insert on public.category_frame_settings;
create policy category_frame_settings_admin_insert
  on public.category_frame_settings for insert to anon, authenticated
  with check (private.is_app_admin());

drop policy if exists category_frame_settings_admin_update on public.category_frame_settings;
create policy category_frame_settings_admin_update
  on public.category_frame_settings for update to anon, authenticated
  using (private.is_app_admin())
  with check (private.is_app_admin());

drop policy if exists category_frame_settings_admin_delete on public.category_frame_settings;
create policy category_frame_settings_admin_delete
  on public.category_frame_settings for delete to anon, authenticated
  using (private.is_app_admin());

create table if not exists public.category_icons (
  category_key text primary key,
  image_url text not null,
  updated_at timestamptz not null default now()
);

alter table public.category_icons enable row level security;
revoke all on public.category_icons from public;
grant select, insert, update, delete on public.category_icons to anon, authenticated;

drop policy if exists category_icons_public_read on public.category_icons;
create policy category_icons_public_read
  on public.category_icons for select to anon, authenticated
  using (true);

drop policy if exists category_icons_admin_modify on public.category_icons;
create policy category_icons_admin_modify
  on public.category_icons for all to anon, authenticated
  using (private.is_app_admin())
  with check (private.is_app_admin());

-- 8. 24-Hour Store Statuses & Unique View Tracking
create table if not exists public.store_statuses (
  id uuid primary key default gen_random_uuid(),
  firebase_uid text not null,
  author_name text not null default 'معلن',
  caption text not null default '',
  image_url text,
  background_color text not null default '#1B4D46' check (background_color ~ '^#[0-9A-Fa-f]{6}$'),
  views_count integer not null default 0,
  created_at timestamptz not null default now(),
  expires_at timestamptz not null default (now() + interval '24 hours')
);

create index if not exists store_statuses_expires_at_idx on public.store_statuses (expires_at desc);

alter table public.store_statuses enable row level security;
revoke all on public.store_statuses from public;
grant select, insert, delete on public.store_statuses to anon, authenticated;

drop policy if exists store_statuses_public_read on public.store_statuses;
create policy store_statuses_public_read
  on public.store_statuses for select to anon, authenticated
  using (expires_at > now());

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

drop policy if exists store_statuses_delete_firebase_owner on public.store_statuses;
create policy store_statuses_delete_firebase_owner
  on public.store_statuses for delete to anon, authenticated
  using (
    (
      firebase_uid = (select auth.jwt()->>'sub')
      and (select auth.jwt()->>'iss') = 'https://securetoken.google.com/hareb77-2e2e0'
      and (select auth.jwt()->>'aud') = 'hareb77-2e2e0'
    )
    or private.is_app_admin()
  );

create table if not exists public.store_status_views (
  status_id uuid not null references public.store_statuses(id) on delete cascade,
  viewer_key text not null,
  seen_at timestamptz not null default now(),
  primary key (status_id, viewer_key)
);

create index if not exists store_status_views_viewer_idx on public.store_status_views (viewer_key, status_id);

alter table public.store_status_views enable row level security;
revoke all on public.store_status_views from public;
grant select on public.store_status_views to anon, authenticated;

drop policy if exists store_status_views_read_own on public.store_status_views;
create policy store_status_views_read_own
  on public.store_status_views for select to anon, authenticated
  using (
    viewer_key = (select auth.jwt()->>'sub')
    and (select auth.jwt()->>'iss') = 'https://securetoken.google.com/hareb77-2e2e0'
    and (select auth.jwt()->>'aud') = 'hareb77-2e2e0'
  );

create or replace function public.record_store_status_view(
  p_status_id uuid,
  p_device_key text default null
)
returns integer
language plpgsql
security definer
set search_path = public, pg_temp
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
  elsif nullif(trim(coalesce(p_device_key, '')), '') is not null then
    v_viewer := 'device:' || left(trim(p_device_key), 120);
  else
    select coalesce(views_count, 0) into v_count
    from public.store_statuses
    where id = p_status_id;
    return coalesce(v_count, 0);
  end if;

  insert into public.store_status_views (status_id, viewer_key)
  select s.id, v_viewer
  from public.store_statuses s
  where s.id = p_status_id
    and s.expires_at > now()
  on conflict (status_id, viewer_key) do nothing;

  get diagnostics v_inserted = row_count;

  if v_inserted > 0 then
    update public.store_statuses
    set views_count = views_count + 1
    where id = p_status_id
    returning views_count into v_count;
  else
    select coalesce(views_count, 0) into v_count
    from public.store_statuses
    where id = p_status_id;
  end if;

  return coalesce(v_count, 0);
end;
$$;

revoke all on function public.record_store_status_view(uuid, text) from public;
grant execute on function public.record_store_status_view(uuid, text) to anon, authenticated;

-- 9. Storage Bucket & Policies (ads-images)
insert into storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
values ('ads-images', 'ads-images', true, 10485760, array['image/jpeg', 'image/png', 'image/webp'])
on conflict (id) do update set
  public = excluded.public,
  file_size_limit = excluded.file_size_limit,
  allowed_mime_types = excluded.allowed_mime_types;

drop policy if exists ads_images_public_read on storage.objects;
create policy ads_images_public_read
  on storage.objects for select to anon, authenticated
  using (bucket_id = 'ads-images');

drop policy if exists ads_images_insert_firebase_owner on storage.objects;
create policy ads_images_insert_firebase_owner
  on storage.objects for insert to anon, authenticated
  with check (
    bucket_id = 'ads-images'
    and (storage.foldername(name))[1] = (select auth.jwt()->>'sub')
    and (select auth.jwt()->>'iss') = 'https://securetoken.google.com/hareb77-2e2e0'
    and (select auth.jwt()->>'aud') = 'hareb77-2e2e0'
  );

drop policy if exists ads_images_update_firebase_owner on storage.objects;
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

drop policy if exists ads_images_delete_firebase_owner on storage.objects;
create policy ads_images_delete_firebase_owner
  on storage.objects for delete to anon, authenticated
  using (
    bucket_id = 'ads-images'
    and (storage.foldername(name))[1] = (select auth.jwt()->>'sub')
    and (select auth.jwt()->>'iss') = 'https://securetoken.google.com/hareb77-2e2e0'
    and (select auth.jwt()->>'aud') = 'hareb77-2e2e0'
  );

drop policy if exists ads_images_admin_full_access on storage.objects;
create policy ads_images_admin_full_access
  on storage.objects for all to anon, authenticated
  using (bucket_id = 'ads-images' and private.is_app_admin())
  with check (bucket_id = 'ads-images' and private.is_app_admin());

notify pgrst, 'reload schema';



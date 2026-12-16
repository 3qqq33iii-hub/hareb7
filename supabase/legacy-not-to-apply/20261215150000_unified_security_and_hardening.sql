-- Unified idempotent hardening migration for Matjar Harib.
-- Safe to run on top of any existing production database without modifying or re-running older migrations.

create schema if not exists private;
revoke all on schema private from public;
grant usage on schema private to anon, authenticated;

-- 1. Ensure app_display_settings exists with all display, header, and ad card columns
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

alter table public.app_display_settings
  add column if not exists marquee_text text not null default 'مرحباً بكم في متجر حريب',
  add column if not exists marquee_font_size double precision not null default 14,
  add column if not exists marquee_text_color text not null default '#FFFFFF',
  add column if not exists marquee_background_color text not null default '#1B4D46',
  add column if not exists marquee_border_color text not null default '#D4AF37',
  add column if not exists marquee_border_width double precision not null default 0,
  add column if not exists marquee_speed double precision not null default 60,
  add column if not exists header_background_color text not null default '#F7F1E3',
  add column if not exists header_background_image_url text,
  add column if not exists ad_card_background_color text not null default '#1B4D46',
  add column if not exists ad_card_border_enabled boolean not null default false,
  add column if not exists ad_card_border_color text not null default '#39FF14',
  add column if not exists ad_card_border_width double precision not null default 2.5,
  add column if not exists ad_card_double_border_enabled boolean not null default false,
  add column if not exists ad_card_inner_border_color text not null default '#00E5FF',
  add column if not exists ad_card_inner_border_width double precision not null default 2.0,
  add column if not exists updated_by_email text,
  add column if not exists updated_at timestamptz not null default now();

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

-- 2. Profiles: moderation, verified badge, and permanent deletion tombstone columns
alter table public.profiles
  add column if not exists email text not null default '',
  add column if not exists is_restricted boolean not null default false,
  add column if not exists restrict_posting boolean not null default false,
  add column if not exists restrict_messaging boolean not null default false,
  add column if not exists moderation_updated_at timestamptz,
  add column if not exists moderation_updated_by_email text,
  add column if not exists verified_badge boolean not null default false,
  add column if not exists is_deleted boolean not null default false,
  add column if not exists deleted_at timestamptz,
  add column if not exists deleted_by_email text;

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

-- Prevent deleted or restricted users from inserting ads or statuses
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

drop policy if exists store_statuses_insert_firebase_owner on public.store_statuses;
create policy store_statuses_insert_firebase_owner
  on public.store_statuses for insert to anon, authenticated
  with check (
    firebase_uid = (select auth.jwt()->>'sub')
    and (select auth.jwt()->>'iss') = 'https://securetoken.google.com/hareb77-2e2e0'
    and (select auth.jwt()->>'aud') = 'hareb77-2e2e0'
    and not exists (
      select 1 from public.profiles p
      where p.firebase_uid = (select auth.jwt()->>'sub')
        and (
          coalesce(p.is_deleted, false) = true
          or coalesce(p.is_restricted, false) = true
          or coalesce(p.restrict_posting, false) = true
        )
    )
  );

-- 3. Categories & per-category frames + icons (including CARS_EQUIPMENT / سيارات ومعدات)
alter table public.ads
  drop constraint if exists ads_category_check;

alter table public.ads
  add constraint ads_category_check
  check (category = any (array[
    'مواد غذائية',
    'ملابس',
    'عطور وتجميل',
    'إكسسوارات',
    'جوالات',
    'أواني منزلية',
    'مفروشات',
    'أجهزة منزلية',
    'إلكترونيات',
    'مكتبة',
    'ألعاب',
    'مطاعم',
    'المواشي',
    'اللحوم',
    'الخضروات',
    'كهرباء وسباكة',
    'حرف وصناعة',
    'سيارات ومعدات',
    'أخرى'
  ]::text[]));

alter table public.category_frame_settings
  add column if not exists frame_width_dp integer not null default 174,
  add column if not exists frame_height_dp integer not null default 136;

alter table public.category_frame_settings
  drop constraint if exists category_frame_settings_category_key_check;

alter table public.category_frame_settings
  add constraint category_frame_settings_category_key_check
  check (category_key = any (array[
    'GLOBAL','ALL','FOOD','CLOTHING','BEAUTY','ACCESSORIES','PHONES','HOMEWARE',
    'FURNISHINGS','HOME_APPLIANCES','ELECTRONICS','BOOKS','TOYS','RESTAURANTS',
    'LIVESTOCK','MEAT','VEGETABLES','ELECTRICAL_PLUMBING','CRAFTS','CARS_EQUIPMENT','OTHER'
  ]::text[]));

grant select, insert, update, delete on public.category_frame_settings to anon, authenticated;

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
grant select on public.category_icons to anon, authenticated;
grant insert, update, delete on public.category_icons to authenticated;

drop policy if exists category_icons_public_read on public.category_icons;
create policy category_icons_public_read
  on public.category_icons for select to anon, authenticated
  using (true);

drop policy if exists category_icons_admin_modify on public.category_icons;
create policy category_icons_admin_modify
  on public.category_icons for all to authenticated
  using (private.is_app_admin())
  with check (private.is_app_admin());

-- 4. Admin verified badge RPC
create or replace function public.set_user_verified_badge(
  p_user_id text,
  p_verified boolean
)
returns void
language plpgsql
security definer
set search_path = public, pg_temp
as $$
begin
  if not private.is_app_admin() then
    raise exception 'غير مصرح: هذه الصلاحية للأدمن فقط';
  end if;

  update public.profiles
  set verified_badge = p_verified
  where id::text = p_user_id or firebase_uid = p_user_id;
end;
$$;

revoke all on function public.set_user_verified_badge(text, boolean) from public;
grant execute on function public.set_user_verified_badge(text, boolean) to authenticated;

notify pgrst, 'reload schema';

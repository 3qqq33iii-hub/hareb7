-- Hareb77 / Matjar Hareb: initial production schema
-- Category labels must match StoreCategory.title in the Android application.

create extension if not exists pgcrypto;

create table public.profiles (
  id uuid primary key references auth.users(id) on delete cascade,
  full_name text not null,
  phone text not null default '',
  created_at timestamptz not null default now()
);

create table public.ads (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references public.profiles(id) on delete cascade,
  title text not null check (length(btrim(title)) between 1 and 160),
  price numeric(14,2) not null check (price >= 0),
  category text not null check (category in (
    'ملابس وإكسسوارات','عطور وتجميل','جوالات وإلكترونيات','أواني ومفروشات',
    'سيارات ومولدات','عقارات','وظائف وخدمات','مطاعم','مواشي','أخرى'
  )),
  seller_name text not null,
  whatsapp_number text not null,
  image_url text not null,
  created_at timestamptz not null default now()
);

create table public.banners (
  id uuid primary key default gen_random_uuid(),
  image_url text not null,
  title text,
  sort_order integer not null default 0,
  is_active boolean not null default true,
  created_at timestamptz not null default now()
);

create table public.contact_messages (
  id uuid primary key default gen_random_uuid(),
  sender_name text not null,
  phone_or_email text not null,
  message text not null check (length(btrim(message)) between 1 and 5000),
  created_at timestamptz not null default now()
);

create index ads_category_created_at_idx on public.ads (category, created_at desc);
create index ads_user_created_at_idx on public.ads (user_id, created_at desc);
create index banners_active_sort_order_idx on public.banners (is_active, sort_order);

alter table public.profiles enable row level security;
alter table public.ads enable row level security;
alter table public.banners enable row level security;
alter table public.contact_messages enable row level security;

create policy "profiles_select_own" on public.profiles
  for select to authenticated using ((select auth.uid()) = id);
create policy "profiles_insert_own" on public.profiles
  for insert to authenticated with check ((select auth.uid()) = id);
create policy "profiles_update_own" on public.profiles
  for update to authenticated
  using ((select auth.uid()) = id)
  with check ((select auth.uid()) = id);

create policy "ads_public_read" on public.ads
  for select to anon, authenticated using (true);
create policy "ads_insert_own" on public.ads
  for insert to authenticated with check ((select auth.uid()) = user_id);
create policy "ads_update_own" on public.ads
  for update to authenticated
  using ((select auth.uid()) = user_id)
  with check ((select auth.uid()) = user_id);
create policy "ads_delete_own" on public.ads
  for delete to authenticated using ((select auth.uid()) = user_id);

create policy "banners_read_active" on public.banners
  for select to anon, authenticated using (is_active = true);
create policy "contact_messages_insert" on public.contact_messages
  for insert to anon, authenticated
  with check (
    length(btrim(sender_name)) > 0
    and length(btrim(phone_or_email)) > 0
    and length(btrim(message)) between 1 and 5000
  );

create or replace function public.handle_new_user()
returns trigger
language plpgsql
security definer
set search_path = public, pg_temp
as $$
begin
  insert into public.profiles (id, full_name, phone)
  values (
    new.id,
    coalesce(nullif(btrim(new.raw_user_meta_data ->> 'full_name'), ''), 'مستخدم'),
    coalesce(new.raw_user_meta_data ->> 'phone', '')
  )
  on conflict (id) do nothing;
  return new;
end;
$$;

revoke all on function public.handle_new_user() from public, anon, authenticated;
drop trigger if exists on_auth_user_created on auth.users;
create trigger on_auth_user_created after insert on auth.users
  for each row execute function public.handle_new_user();

-- New public tables are not automatically exposed by the Data API on current projects.
grant usage on schema public to anon, authenticated;
grant select, insert, update on public.profiles to authenticated;
grant select on public.ads to anon, authenticated;
grant insert, update, delete on public.ads to authenticated;
grant select on public.banners to anon, authenticated;
grant insert on public.contact_messages to anon, authenticated;

insert into storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
values ('ads-images','ads-images',true,10485760,array['image/jpeg','image/png','image/webp'])
on conflict (id) do update set
  public = excluded.public,
  file_size_limit = excluded.file_size_limit,
  allowed_mime_types = excluded.allowed_mime_types;

create policy "ads_images_public_read" on storage.objects
  for select to anon, authenticated using (bucket_id = 'ads-images');
create policy "ads_images_insert_own_folder" on storage.objects
  for insert to authenticated with check (
    bucket_id = 'ads-images'
    and (storage.foldername(name))[1] = (select auth.uid())::text
  );
create policy "ads_images_update_own_folder" on storage.objects
  for update to authenticated
  using (bucket_id = 'ads-images' and (storage.foldername(name))[1] = (select auth.uid())::text)
  with check (bucket_id = 'ads-images' and (storage.foldername(name))[1] = (select auth.uid())::text);
create policy "ads_images_delete_own_folder" on storage.objects
  for delete to authenticated using (
    bucket_id = 'ads-images'
    and (storage.foldername(name))[1] = (select auth.uid())::text
  );



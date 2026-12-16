-- Per-category frame artwork and background settings for Matjar Hareb.
create table if not exists public.category_frame_settings (
  category_key text primary key check (
    category_key = any (array[
      'ALL','FOOD','CLOTHING','BEAUTY','ACCESSORIES','PHONES','HOMEWARE',
      'FURNISHINGS','HOME_APPLIANCES','ELECTRONICS','BOOKS','TOYS','RESTAURANTS',
      'LIVESTOCK','MEAT','VEGETABLES','ELECTRICAL_PLUMBING','CRAFTS','OTHER'
    ]::text[])
  ),
  image_url text,
  background_color text not null default '#FFF1D1'
    check (background_color ~ '^#[0-9A-Fa-f]{6}$'),
  updated_by_email text,
  updated_at timestamptz not null default now()
);

alter table public.category_frame_settings enable row level security;
revoke all on public.category_frame_settings from public;
grant select, insert, update on public.category_frame_settings to anon, authenticated;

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

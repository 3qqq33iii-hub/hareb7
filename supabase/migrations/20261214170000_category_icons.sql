-- Category icons storage and management for Matjar Harib admin.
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

notify pgrst, 'reload schema';

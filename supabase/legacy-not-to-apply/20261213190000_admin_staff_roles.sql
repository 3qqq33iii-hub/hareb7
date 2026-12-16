-- Hareb77 staff roles and admin access.
create schema if not exists private;
revoke all on schema private from public;
grant usage on schema private to anon, authenticated;

create table if not exists public.app_staff (
  email text primary key,
  role text not null check (role in ('admin','supervisor','monitor')),
  active boolean not null default true,
  created_by_email text,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  constraint app_staff_email_lowercase check (email = lower(btrim(email)) and position('@' in email) > 1)
);

alter table public.app_staff enable row level security;
revoke all on public.app_staff from anon;
grant select, insert, update, delete on public.app_staff to anon, authenticated;

create or replace function private.current_app_staff_role()
returns text language sql stable security definer set search_path = ''
as $$
  select s.role from public.app_staff s
  where s.email = lower(coalesce(auth.jwt() ->> 'email', ''))
    and s.active = true
    and coalesce((auth.jwt() ->> 'email_verified')::boolean, false) = true
    and auth.jwt() ->> 'iss' = 'https://securetoken.google.com/hareb77-2e2e0'
    and auth.jwt() ->> 'aud' = 'hareb77-2e2e0'
  limit 1;
$$;

create or replace function private.is_app_admin()
returns boolean language sql stable security definer set search_path = ''
as $$ select coalesce(private.current_app_staff_role() = 'admin', false); $$;

revoke all on function private.current_app_staff_role() from public;
revoke all on function private.is_app_admin() from public;
grant execute on function private.current_app_staff_role() to anon, authenticated;
grant execute on function private.is_app_admin() to anon, authenticated;

drop policy if exists app_staff_read_self_or_admin on public.app_staff;
create policy app_staff_read_self_or_admin on public.app_staff for select to anon, authenticated
using (email = lower(coalesce(auth.jwt() ->> 'email', '')) or private.is_app_admin());
drop policy if exists app_staff_admin_insert on public.app_staff;
create policy app_staff_admin_insert on public.app_staff for insert to anon, authenticated
with check (private.is_app_admin() and role in ('supervisor','monitor'));
drop policy if exists app_staff_admin_update on public.app_staff;
create policy app_staff_admin_update on public.app_staff for update to anon, authenticated
using (private.is_app_admin()) with check (private.is_app_admin() and role in ('supervisor','monitor'));
drop policy if exists app_staff_admin_delete on public.app_staff;
create policy app_staff_admin_delete on public.app_staff for delete to anon, authenticated
using (private.is_app_admin() and role in ('supervisor','monitor'));

insert into public.app_staff(email, role, active, created_by_email)
values ('harib1store@gmail.com', 'admin', true, 'system')
on conflict (email) do update set role='admin', active=true, updated_at=now();

drop policy if exists ads_admin_full_access on public.ads;
create policy ads_admin_full_access on public.ads for all to anon, authenticated
using (private.is_app_admin()) with check (private.is_app_admin());
drop policy if exists profiles_admin_full_access on public.profiles;
create policy profiles_admin_full_access on public.profiles for all to authenticated
using (private.is_app_admin()) with check (private.is_app_admin());

drop policy if exists ads_images_admin_full_access on storage.objects;
create policy ads_images_admin_full_access on storage.objects
for all to anon, authenticated
using (bucket_id = 'ads-images' and private.is_app_admin())
with check (bucket_id = 'ads-images' and private.is_app_admin());

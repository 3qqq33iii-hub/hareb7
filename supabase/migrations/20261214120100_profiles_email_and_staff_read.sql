-- Add email column to public.profiles and grant SELECT on profiles to admin, supervisor, and monitor staff roles.
alter table public.profiles
  add column if not exists email text not null default '';

drop policy if exists profiles_staff_read on public.profiles;
create policy profiles_staff_read
  on public.profiles for select to anon, authenticated
  using (private.current_app_staff_role() in ('admin', 'supervisor', 'monitor'));

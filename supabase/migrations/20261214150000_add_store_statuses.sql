-- 24-hour Store Statuses (الحالات) for Matjar Hareb.
create table if not exists public.store_statuses (
  id uuid primary key default gen_random_uuid(),
  firebase_uid text not null,
  author_name text not null default 'معلن',
  caption text not null default '',
  image_url text,
  background_color text not null default '#1B4D46'
    check (background_color ~ '^#[0-9A-Fa-f]{6}$'),
  created_at timestamptz not null default now(),
  expires_at timestamptz not null default (now() + interval '24 hours')
);

create index if not exists store_statuses_expires_at_idx
  on public.store_statuses (expires_at desc);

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
    and not exists (
      select 1 from public.profiles p
      where p.firebase_uid = (select auth.jwt()->>'sub')
        and (coalesce(p.is_restricted, false) = true or coalesce(p.restrict_posting, false) = true)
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

notify pgrst, 'reload schema';

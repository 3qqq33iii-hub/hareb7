-- Upgrade public.contact_messages for Admin Support Inbox, unread notifications, and replies.
alter table public.contact_messages
  add column if not exists firebase_uid text,
  add column if not exists is_read boolean not null default false,
  add column if not exists read_at timestamptz,
  add column if not exists admin_reply text,
  add column if not exists replied_at timestamptz;

create index if not exists contact_messages_unread_created_idx
  on public.contact_messages (is_read, created_at desc);

create index if not exists contact_messages_uid_created_idx
  on public.contact_messages (firebase_uid, created_at desc);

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

notify pgrst, 'reload schema';

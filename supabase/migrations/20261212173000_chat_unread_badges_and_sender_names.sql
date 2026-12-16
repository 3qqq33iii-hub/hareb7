alter table public.chat_messages
  add column if not exists read_at timestamptz,
  add column if not exists sender_name text not null default 'مستخدم';

create index if not exists chat_messages_unread_recipient_ad_idx
  on public.chat_messages(recipient_id, ad_id)
  where read_at is null;

drop policy if exists chat_messages_mark_own_received_read on public.chat_messages;
create policy chat_messages_mark_own_received_read
on public.chat_messages for update to authenticated
using ((select auth.uid()) = recipient_id)
with check ((select auth.uid()) = recipient_id);

grant update (read_at) on public.chat_messages to authenticated;

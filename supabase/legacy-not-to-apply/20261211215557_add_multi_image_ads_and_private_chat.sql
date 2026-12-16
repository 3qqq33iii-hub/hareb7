-- Multi-image product ads and private buyer/seller messaging.
alter table public.ads
  add column if not exists image_urls text[] not null default '{}',
  add column if not exists size text,
  add column if not exists color text,
  add column if not exists contact_method text not null default 'whatsapp'
    check (contact_method in ('whatsapp','chat'));

update public.ads set image_urls = array[image_url]
where cardinality(image_urls) = 0 and image_url is not null and image_url <> '';

create table if not exists public.chat_messages (
  id uuid primary key default gen_random_uuid(),
  ad_id uuid not null references public.ads(id) on delete cascade,
  sender_id uuid not null references public.profiles(id) on delete cascade,
  recipient_id uuid not null references public.profiles(id) on delete cascade,
  body text not null check (length(btrim(body)) between 1 and 4000),
  created_at timestamptz not null default now(),
  constraint chat_messages_no_self_chat check (sender_id <> recipient_id)
);
create index if not exists chat_messages_ad_created_idx on public.chat_messages(ad_id, created_at asc);
create index if not exists chat_messages_participants_idx on public.chat_messages(sender_id, recipient_id, created_at desc);
alter table public.chat_messages enable row level security;
drop policy if exists chat_messages_read_participants on public.chat_messages;
create policy chat_messages_read_participants on public.chat_messages for select to authenticated
using ((select auth.uid()) = sender_id or (select auth.uid()) = recipient_id);
drop policy if exists chat_messages_send_to_ad_owner on public.chat_messages;
create policy chat_messages_send_to_ad_owner on public.chat_messages for insert to authenticated
with check (
  (select auth.uid()) = sender_id and exists (
    select 1 from public.ads a where a.id = ad_id
      and a.user_id = recipient_id and a.user_id <> (select auth.uid())
  )
);
grant select, insert on public.chat_messages to authenticated;



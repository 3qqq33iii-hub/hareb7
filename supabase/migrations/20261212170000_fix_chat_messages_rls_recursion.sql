-- Fix recursive RLS evaluation for private chat inserts.
-- Keep buyer-initiated conversations and allow the ad owner to reply only
-- after the buyer has sent the first message.

create schema if not exists private;
revoke all on schema private from public;
grant usage on schema private to authenticated;

create or replace function private.can_reply_to_chat(
  p_ad_id uuid,
  p_recipient_id uuid,
  p_sender_id uuid
)
returns boolean
language sql
stable
security definer
set search_path = ''
as $function$
  select
    (select auth.uid()) = p_sender_id
    and exists (
      select 1
      from public.ads a
      where a.id = p_ad_id
        and a.user_id = p_sender_id
    )
    and exists (
      select 1
      from public.chat_messages prior
      where prior.ad_id = p_ad_id
        and prior.sender_id = p_recipient_id
        and prior.recipient_id = p_sender_id
    );
$function$;

revoke all on function private.can_reply_to_chat(uuid, uuid, uuid) from public, anon;
grant execute on function private.can_reply_to_chat(uuid, uuid, uuid) to authenticated;

drop policy if exists chat_messages_send_between_buyer_and_owner on public.chat_messages;

create policy chat_messages_send_between_buyer_and_owner
on public.chat_messages
for insert
to authenticated
with check (
  (select auth.uid()) = sender_id
  and exists (
    select 1
    from public.ads a
    where a.id = ad_id
      and (
        (a.user_id = recipient_id and a.user_id <> sender_id)
        or (
          a.user_id = sender_id
          and private.can_reply_to_chat(ad_id, recipient_id, sender_id)
        )
      )
  )
);

-- Allow the ad owner to reply only after the buyer has opened the conversation.
drop policy if exists chat_messages_send_to_ad_owner on public.chat_messages;
create policy chat_messages_send_between_buyer_and_owner on public.chat_messages
for insert to authenticated
with check (
  (select auth.uid()) = sender_id
  and exists (
    select 1 from public.ads a where a.id = ad_id and (
      (a.user_id = recipient_id and a.user_id <> sender_id)
      or (a.user_id = sender_id and exists (
        select 1 from public.chat_messages prior
        where prior.ad_id = a.id and prior.sender_id = recipient_id
          and prior.recipient_id = sender_id
      ))
    )
  )
);



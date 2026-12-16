-- Keep SECURITY DEFINER implementations in the non-exposed private schema.
-- Public RPC endpoints are SECURITY INVOKER wrappers with explicit grants.

create or replace function private.get_my_chat_messages_impl(p_ad_id uuid default null)
returns table (
  id uuid, ad_id uuid, sender_uid text, recipient_uid text,
  body text, sender_name text, created_at timestamptz, read_at timestamptz
)
language plpgsql stable security definer set search_path = ''
as $$
declare
  v_uid text := nullif(btrim(coalesce(auth.jwt() ->> 'sub', '')), '');
  v_profile_id uuid;
begin
  if (auth.jwt() ->> 'iss') <> 'https://securetoken.google.com/hareb77-2e2e0'
     or (auth.jwt() ->> 'aud') <> 'hareb77-2e2e0' or v_uid is null then
    raise exception 'غير مصرح: رمز Firebase غير صالح';
  end if;
  select p.id into v_profile_id from public.profiles p
  where p.firebase_uid = v_uid and coalesce(p.is_deleted, false) = false limit 1;
  if v_profile_id is null then raise exception 'ملف الحساب غير موجود أو محذوف'; end if;
  return query
  select m.id, m.ad_id, sender.firebase_uid, recipient.firebase_uid,
         m.body, m.sender_name, m.created_at, m.read_at
  from public.chat_messages m
  join public.profiles sender on sender.id = m.sender_id
  join public.profiles recipient on recipient.id = m.recipient_id
  where (m.sender_id = v_profile_id or m.recipient_id = v_profile_id)
    and (p_ad_id is null or m.ad_id = p_ad_id)
  order by m.created_at asc;
end;
$$;

create or replace function private.get_my_chat_unread_counts_impl()
returns table (ad_id uuid, unread_count bigint)
language plpgsql stable security definer set search_path = ''
as $$
declare
  v_uid text := nullif(btrim(coalesce(auth.jwt() ->> 'sub', '')), '');
  v_profile_id uuid;
begin
  if (auth.jwt() ->> 'iss') <> 'https://securetoken.google.com/hareb77-2e2e0'
     or (auth.jwt() ->> 'aud') <> 'hareb77-2e2e0' or v_uid is null then
    raise exception 'غير مصرح: رمز Firebase غير صالح';
  end if;
  select p.id into v_profile_id from public.profiles p
  where p.firebase_uid = v_uid and coalesce(p.is_deleted, false) = false limit 1;
  if v_profile_id is null then raise exception 'ملف الحساب غير موجود أو محذوف'; end if;
  return query
  select m.ad_id, count(*)::bigint
  from public.chat_messages m
  where m.recipient_id = v_profile_id and m.read_at is null
  group by m.ad_id;
end;
$$;

create or replace function private.mark_my_chat_messages_read_impl(p_ad_id uuid, p_other_firebase_uid text)
returns integer
language plpgsql security definer set search_path = ''
as $$
declare
  v_uid text := nullif(btrim(coalesce(auth.jwt() ->> 'sub', '')), '');
  v_profile_id uuid;
  v_other_profile_id uuid;
  v_updated integer := 0;
begin
  if (auth.jwt() ->> 'iss') <> 'https://securetoken.google.com/hareb77-2e2e0'
     or (auth.jwt() ->> 'aud') <> 'hareb77-2e2e0' or v_uid is null then
    raise exception 'غير مصرح: رمز Firebase غير صالح';
  end if;
  select p.id into v_profile_id from public.profiles p
  where p.firebase_uid = v_uid and coalesce(p.is_deleted, false) = false limit 1;
  select p.id into v_other_profile_id from public.profiles p
  where p.firebase_uid = p_other_firebase_uid and coalesce(p.is_deleted, false) = false limit 1;
  if v_profile_id is null or v_other_profile_id is null or v_profile_id = v_other_profile_id then
    raise exception 'المشاركون في المحادثة غير صالحين';
  end if;
  update public.chat_messages m set read_at = now()
  where m.ad_id = p_ad_id and m.sender_id = v_other_profile_id
    and m.recipient_id = v_profile_id and m.read_at is null;
  get diagnostics v_updated = row_count;
  return v_updated;
end;
$$;

create or replace function private.send_chat_message_impl(
  p_ad_id uuid, p_recipient_firebase_uid text, p_body text, p_sender_name text default null
)
returns uuid
language plpgsql security definer set search_path = ''
as $$
declare
  v_uid text := nullif(btrim(coalesce(auth.jwt() ->> 'sub', '')), '');
  v_sender_id uuid;
  v_recipient_id uuid;
  v_sender_name text;
  v_ad_owner_id uuid;
  v_message_id uuid;
  v_body text := btrim(coalesce(p_body, ''));
begin
  if (auth.jwt() ->> 'iss') <> 'https://securetoken.google.com/hareb77-2e2e0'
     or (auth.jwt() ->> 'aud') <> 'hareb77-2e2e0' or v_uid is null then
    raise exception 'غير مصرح: رمز Firebase غير صالح';
  end if;
  if length(v_body) < 1 or length(v_body) > 4000 then raise exception 'الرسالة فارغة أو طويلة جداً'; end if;
  select p.id, coalesce(nullif(btrim(p.full_name), ''), nullif(btrim(p_sender_name), ''), 'مستخدم')
  into v_sender_id, v_sender_name
  from public.profiles p
  where p.firebase_uid = v_uid and coalesce(p.is_deleted, false) = false
    and coalesce(p.is_restricted, false) = false and coalesce(p.restrict_messaging, false) = false
  limit 1;
  if v_sender_id is null then raise exception 'الحساب غير موجود أو ممنوع من المراسلة'; end if;
  select p.id into v_recipient_id from public.profiles p
  where p.firebase_uid = p_recipient_firebase_uid and coalesce(p.is_deleted, false) = false limit 1;
  if v_recipient_id is null or v_recipient_id = v_sender_id then raise exception 'المستلم غير صالح'; end if;
  select a.user_id into v_ad_owner_id from public.ads a where a.id = p_ad_id limit 1;
  if v_ad_owner_id is null then raise exception 'الإعلان غير موجود'; end if;
  if not (
    (v_ad_owner_id = v_recipient_id and v_ad_owner_id <> v_sender_id)
    or (v_ad_owner_id = v_sender_id and exists (
      select 1 from public.chat_messages prior
      where prior.ad_id = p_ad_id and prior.sender_id = v_recipient_id and prior.recipient_id = v_sender_id
    ))
  ) then raise exception 'لا يسمح بإرسال رسالة خارج محادثة الإعلان'; end if;
  insert into public.chat_messages(ad_id, sender_id, recipient_id, body, sender_name)
  values (p_ad_id, v_sender_id, v_recipient_id, v_body, v_sender_name)
  returning id into v_message_id;
  return v_message_id;
end;
$$;

revoke all on function public.get_my_chat_messages(uuid) from public, anon, authenticated;
revoke all on function public.get_my_chat_unread_counts() from public, anon, authenticated;
revoke all on function public.mark_my_chat_messages_read(uuid, text) from public, anon, authenticated;
revoke all on function public.send_chat_message(uuid, text, text, text) from public, anon, authenticated;

create or replace function public.get_my_chat_messages(p_ad_id uuid default null)
returns table (
  id uuid, ad_id uuid, sender_uid text, recipient_uid text,
  body text, sender_name text, created_at timestamptz, read_at timestamptz
)
language sql stable security invoker set search_path = ''
as $$ select * from private.get_my_chat_messages_impl(p_ad_id); $$;

create or replace function public.get_my_chat_unread_counts()
returns table (ad_id uuid, unread_count bigint)
language sql stable security invoker set search_path = ''
as $$ select * from private.get_my_chat_unread_counts_impl(); $$;

create or replace function public.mark_my_chat_messages_read(p_ad_id uuid, p_other_firebase_uid text)
returns integer
language sql security invoker set search_path = ''
as $$ select private.mark_my_chat_messages_read_impl(p_ad_id, p_other_firebase_uid); $$;

create or replace function public.send_chat_message(
  p_ad_id uuid, p_recipient_firebase_uid text, p_body text, p_sender_name text default null
)
returns uuid
language sql security invoker set search_path = ''
as $$ select private.send_chat_message_impl(p_ad_id, p_recipient_firebase_uid, p_body, p_sender_name); $$;

grant usage on schema private to anon, authenticated;
revoke all on function private.get_my_chat_messages_impl(uuid) from public;
revoke all on function private.get_my_chat_unread_counts_impl() from public;
revoke all on function private.mark_my_chat_messages_read_impl(uuid, text) from public;
revoke all on function private.send_chat_message_impl(uuid, text, text, text) from public;
grant execute on function private.get_my_chat_messages_impl(uuid) to anon, authenticated;
grant execute on function private.get_my_chat_unread_counts_impl() to anon, authenticated;
grant execute on function private.mark_my_chat_messages_read_impl(uuid, text) to anon, authenticated;
grant execute on function private.send_chat_message_impl(uuid, text, text, text) to anon, authenticated;
grant execute on function public.get_my_chat_messages(uuid) to anon, authenticated;
grant execute on function public.get_my_chat_unread_counts() to anon, authenticated;
grant execute on function public.mark_my_chat_messages_read(uuid, text) to anon, authenticated;
grant execute on function public.send_chat_message(uuid, text, text, text) to anon, authenticated;
notify pgrst, 'reload schema';



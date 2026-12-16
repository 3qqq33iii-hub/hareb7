-- Add verified_badge (شارة التوثيق الزرقاء) to public.profiles.
alter table public.profiles
  add column if not exists verified_badge boolean not null default false;

create or replace function public.set_user_verified_badge(
  p_user_id text,
  p_verified boolean
)
returns void
language plpgsql
security definer
set search_path = public, pg_temp
as $$
begin
  if not private.is_app_admin() then
    raise exception 'غير مصرح: هذه الصلاحية للأدمن فقط';
  end if;

  update public.profiles
  set verified_badge = p_verified
  where id::text = p_user_id or firebase_uid = p_user_id;
end;
$$;

revoke all on function public.set_user_verified_badge(text, boolean) from public;
grant execute on function public.set_user_verified_badge(text, boolean) to authenticated;

notify pgrst, 'reload schema';

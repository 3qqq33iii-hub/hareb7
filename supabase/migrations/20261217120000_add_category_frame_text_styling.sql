-- Add optional category-name typography settings without changing existing frame data.
-- Safe to apply to the current Hareb77 schema: existing rows receive defaults.
alter table public.category_frame_settings
  add column if not exists text_color text not null default '#2E3A45',
  add column if not exists text_size_sp integer not null default 14;

do $$
begin
  if not exists (
    select 1 from pg_constraint
    where conrelid = 'public.category_frame_settings'::regclass
      and conname = 'category_frame_settings_text_color_hex_check'
  ) then
    alter table public.category_frame_settings
      add constraint category_frame_settings_text_color_hex_check
      check (text_color ~ '^#[0-9A-Fa-f]{6}$');
  end if;

  if not exists (
    select 1 from pg_constraint
    where conrelid = 'public.category_frame_settings'::regclass
      and conname = 'category_frame_settings_text_size_sp_check'
  ) then
    alter table public.category_frame_settings
      add constraint category_frame_settings_text_size_sp_check
      check (text_size_sp between 10 and 24);
  end if;
end
$$;

notify pgrst, 'reload schema';

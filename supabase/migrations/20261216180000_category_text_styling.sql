-- Add text_color and text_size_sp columns to category_frame_settings if not present
do $$
begin
  if not exists (select 1 from information_schema.columns where table_schema = 'public' and table_name = 'category_frame_settings' and column_name = 'text_color') then
    alter table public.category_frame_settings add column text_color text not null default '#2E3A45';
  end if;
  if not exists (select 1 from information_schema.columns where table_schema = 'public' and table_name = 'category_frame_settings' and column_name = 'text_size_sp') then
    alter table public.category_frame_settings add column text_size_sp int not null default 14;
  end if;
end $$;

notify pgrst, 'reload schema';

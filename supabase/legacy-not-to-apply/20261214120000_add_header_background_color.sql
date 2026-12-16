-- Ensure header_background_color exists on public.app_display_settings.
alter table public.app_display_settings
  add column if not exists header_background_color text not null default '#F7F1E3';

update public.app_display_settings
set header_background_color = '#F7F1E3'
where header_background_color is null
   or header_background_color !~ '^#[0-9A-Fa-f]{6}$';

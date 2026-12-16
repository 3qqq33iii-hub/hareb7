-- Add header background image URL support to public.app_display_settings.
alter table public.app_display_settings
  add column if not exists header_background_image_url text;

notify pgrst, 'reload schema';

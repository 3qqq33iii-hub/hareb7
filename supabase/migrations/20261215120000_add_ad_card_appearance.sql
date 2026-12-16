-- Add customizable ad card background and single/double neon border columns to public.app_display_settings.
ALTER TABLE public.app_display_settings
  ADD COLUMN IF NOT EXISTS ad_card_background_color text NOT NULL DEFAULT '#1B4D46',
  ADD COLUMN IF NOT EXISTS ad_card_border_enabled boolean NOT NULL DEFAULT false,
  ADD COLUMN IF NOT EXISTS ad_card_border_color text NOT NULL DEFAULT '#39FF14',
  ADD COLUMN IF NOT EXISTS ad_card_border_width double precision NOT NULL DEFAULT 2.5,
  ADD COLUMN IF NOT EXISTS ad_card_double_border_enabled boolean NOT NULL DEFAULT false,
  ADD COLUMN IF NOT EXISTS ad_card_inner_border_color text NOT NULL DEFAULT '#00E5FF',
  ADD COLUMN IF NOT EXISTS ad_card_inner_border_width double precision NOT NULL DEFAULT 2.0;

NOTIFY pgrst, 'reload schema';

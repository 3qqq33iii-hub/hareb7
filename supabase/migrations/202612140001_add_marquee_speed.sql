-- Add persisted marquee speed without changing existing display settings.
alter table public.app_display_settings
  add column if not exists marquee_speed double precision not null default 60;

update public.app_display_settings
set marquee_speed = 60
where marquee_speed is null
   or marquee_speed < 20
   or marquee_speed > 180;

-- Remove legacy 'ALL' category frame setting so 'الكل' always uses the default/GLOBAL frame like other categories.
delete from public.category_frame_settings
where category_key = 'ALL';

alter table public.category_frame_settings
  drop constraint if exists category_frame_settings_category_key_check;

alter table public.category_frame_settings
  add constraint category_frame_settings_category_key_check
  check (category_key = any (array[
    'GLOBAL','FOOD','CLOTHING','BEAUTY','ACCESSORIES','PHONES','HOMEWARE',
    'FURNISHINGS','HOME_APPLIANCES','ELECTRONICS','BOOKS','TOYS','RESTAURANTS',
    'LIVESTOCK','MEAT','VEGETABLES','ELECTRICAL_PLUMBING','CRAFTS','CARS_EQUIPMENT','OTHER'
  ]::text[]));

notify pgrst, 'reload schema';

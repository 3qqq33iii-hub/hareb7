-- Canonical store category set and ordering is defined by StoreCategory in the Android app.
-- Existing legacy categories are mapped to the closest new category without deleting ads.
alter table public.ads
  drop constraint if exists ads_category_check;

update public.ads
set category = case category
  when 'ملابس وإكسسوارات' then 'ملابس'
  when 'جوالات وإلكترونيات' then 'جوالات'
  when 'أواني ومفروشات' then 'أواني منزلية'
  when 'مواشي' then 'المواشي'
  when 'سيارات ومولدات' then 'أخرى'
  when 'عقارات' then 'أخرى'
  when 'وظائف وخدمات' then 'أخرى'
  else category
end;

alter table public.ads
  add constraint ads_category_check
  check (category = any (array[
    'مواد غذائية',
    'ملابس',
    'عطور وتجميل',
    'إكسسوارات',
    'جوالات',
    'أواني منزلية',
    'مفروشات',
    'أجهزة منزلية',
    'إلكترونيات',
    'مكتبة',
    'ألعاب',
    'مطاعم',
    'المواشي',
    'اللحوم',
    'الخضروات',
    'كهرباء وسباكة',
    'حرف وصناعة',
    'أخرى'
  ]::text[]));

create index if not exists ads_category_created_at_idx
  on public.ads (category, created_at desc);



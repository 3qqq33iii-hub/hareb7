# ترحيلات قديمة ومحجوبة عن التطبيق التلقائي (Legacy & Quarantined Migrations)

تم عزل هذه الملفات ونقلها بالكامل خارج مجلد `supabase/migrations/` النشط منعاً لتطبيقها أو تشغيلها تلقائياً على قاعدة بيانات الإنتاج أو أثناء عمليات النشر:

1. **`20261215170000_remove_all_category_frame.sql`**:
   - سبب العزل: يحتوي على استعلام حذف (`delete from public.category_frame_settings where category_key = 'ALL';`)، وهو ما يخالف قواعد الحماية الإلزامية ويحذف إعداد إطار قسم الكل.
   - الحالة: محجوب ومؤرشف هنا كمرجع تاريخي فقط.

2. **`20261215180000_atomic_purge_and_rls_fixes.sql`**:
   - سبب العزل: يحتوي على دالة حذف متسلسلة (`admin_purge_user_supabase`) مع عمليات `delete from` جماعية على الجداول، إضافة إلى تعديلات تصنيفات قسرية قد تمس بيانات قديمة.
   - الحالة: محجوب ومؤرشف هنا كمرجع تاريخي فقط.

3. **الملفات المرجعية القديمة**:
   - `20261211213602_initial_hareb_store_schema.sql`
   - `20261211215557_add_multi_image_ads_and_private_chat.sql`
   - `20261211215752_allow_ad_owner_chat_replies.sql`
   - `20261212202247_firebase_auth_ads_supabase_storage.sql`
   - `20261212212019_add_ad_description.sql`
   - `20261213174739_restructure_store_categories.sql`
   - `supabase_schema_legacy.sql`

## تأكيد السلامة
- مجلد `supabase/migrations/` النشط الحالي نظيف 100% ولا يحتوي على أي ملفات أو عمليات تخريبية (`DROP TABLE`, `DROP COLUMN`, `DELETE FROM`, `TRUNCATE`).
- لم يتم تنفيذ أي استعلام SQL على قاعدة الإنتاج.

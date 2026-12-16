# ترحيلات قديمة ووظائف محجوبة عن التطبيق التلقائي (Legacy & Quarantined)

تم عزل الملفات التالية خارج مجلد `supabase/migrations/` النشط لمنع تطبيقها تلقائياً:

1. **`20261215170000_remove_all_category_frame.sql`**
   - يحتوي على حذف إعداد `category_key = 'ALL'` من `category_frame_settings`.
   - محجوب لأنه قد يحذف إعداد إطار محفوظاً.

2. **`20261215180000_atomic_purge_and_rls_fixes.sql`**
   - يحتوي على مسار حذف متسلسل لبيانات المستخدم.
   - محجوب لأنه قد يمس بيانات الإعلانات والمحادثات والحسابات.

3. **`delete-user-permanently` Edge Function**
   - أزيلت من مسار الوظائف القابل للنشر `supabase/functions/`.
   - احتوت على حذف متسلسل لبيانات Supabase وFirestore وFirebase Auth وStorage.
   - لم تكن منشورة في مشروع Supabase عند الفحص؛ قائمة الوظائف النشطة أظهرت `admin-user-management` فقط.
   - المصدر الأصلي محفوظ في تاريخ Git في commit:
     `3422159b8981e5cb91c794438f6aaf5d2dcf1ae1`
   - لا تستعدها ولا تنشرها. وظيفة `admin-user-management` الحالية تحذف بيانات Firebase Auth فقط وتحافظ على سجلات Supabase.

## مراجع ترحيلات تاريخية
الملفات المرجعية القديمة التالية موجودة هنا للأرشفة ولا ينبغي إعادة تطبيقها على الإنتاج:
- `20261211213602_initial_hareb_store_schema.sql`
- `20261211215557_add_multi_image_ads_and_private_chat.sql`
- `20261211215752_allow_ad_owner_chat_replies.sql`
- `20261212202247_firebase_auth_ads_supabase_storage.sql`
- `20261212212019_add_ad_description.sql`
- `20261213174739_restructure_store_categories.sql`
- `supabase_schema_legacy.sql`

## سجل الإنتاج ومطابقة المستودع
- قاعدة الإنتاج `niitdwgaeqnlgutnpxda` تسجل الترحيل `20261216154801_enforce_ads_owner_identity_on_update_delete`.
- يوجد ملف الترحيل المطابق في مجلد `supabase/migrations/` النشط لتوثيق المخطط ومزامنة سجل المستودع مع الإنتاج. لا تعِد تطبيقه يدوياً على الإنتاج.
- هذا الترحيل يضبط سياسات تحديث/حذف الإعلانات فقط؛ لا يحذف أو يعدل صفوف الإعلانات.
- فحص الإنتاج أكد وجود 4 إعلانات وقت الفحص، ولم تنفذ هذه المراجعة أي تعديل على صفوفها أو على ملفات Storage.
- لم تُشغّل الترحيلات التاريخية المحجوبة على الإنتاج.

## قواعد إلزامية
- لا تنفذ `DROP TABLE` أو `DROP COLUMN` أو `TRUNCATE` أو حذفاً جماعياً.
- لا تحذف أو تعدّل حسابات أو إعلانات أو رسائل أو حالات أو إعدادات أو إطارات أو ملفات Storage دون طلب صريح.
- Firebase Auth للمصادقة فقط؛ بيانات التطبيق تبقى في Supabase.

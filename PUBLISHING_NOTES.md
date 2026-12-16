# ملاحظات البناء والنشر وإصلاح الأخطاء (متجر حريب / Matjar Harib)

> **تصحيح معتمد بتاريخ 16 ديسمبر 2026:** القيمة الفعلية الحالية في `app/build.gradle.kts` هي `versionCode = 37` و`versionName = "37.0"`. أي تقرير سابق يذكر الإصدار 35 قديم ولا يمثل إعداد البناء الحالي.

## 1. ثوابت الهوية والتوقيع
في `app/build.gradle.kts` يجب الحفاظ على:
- `applicationId = "com.matjarharib.xkrpzm"`
- `namespace = "com.example"`
- إعدادات التوقيع الحالية كما هي ما لم يطلب المالك تغييرها صراحةً.
- لا تستبدل ملف keystore أو alias أو بصمة شهادة الرفع، ولا تغيّر إعدادات Google Play App Signing.

## 2. رقم الإصدار
- الإصدار الموجود حالياً في الملف: `versionCode = 37` و`versionName = "37.0"`.
- قبل النشر، تأكد أن `versionCode` أكبر من آخر إصدار منشور فعلياً على Google Play؛ لا تخفضه مطلقاً.

## 3. توزيع الخدمات
- Firebase Auth للمصادقة فقط: البريد، Google، التحقق، واستعادة كلمة المرور.
- Supabase لجميع بيانات التطبيق وملفاته وصلاحياته.
- لا تنشر قواعد Firestore ولا تضف Firebase Firestore SDK إلى التطبيق.
- لا تضع مفتاح Supabase `service_role` داخل APK أو أي ملف عميل.

## 4. Edge Function
- الدالة المنشورة حالياً: `admin-user-management`، وحالتها ACTIVE و`verify_jwt = false` مع تحقق داخلي من Firebase ID token.
- يوجد اختلاف فعلي بين نسخة الدالة المنشورة ونسخة المستودع في مصدر بيانات الإشراف: المنشورة تستخدم `user_moderation`، والمستودع يستخدم `profiles`. **لا تنشر أو تستبدل الدالة قبل إتمام مطابقة كل عملياتها مع كود التطبيق ومخطط الإنتاج واختبارها.**
- الأسرار الخادمية: `SUPABASE_URL`, `SUPABASE_SERVICE_ROLE_KEY`, `FIREBASE_SERVICE_ACCOUNT`.
- إجراء `delete_user` يحذف حساب Firebase Auth فقط ويحافظ على بيانات Supabase؛ يجب أن يسبق ذلك تعليم ملف المستخدم `is_deleted = true` في Supabase.
- لا تنشر نسخة `delete-user-permanently` أو أي وظيفة حذف جماعي؛ راجعها أولاً لأنها ليست الوظيفة المنشورة المعتمدة.

## 5. التحقق قبل النشر
1. `./gradlew testDebugUnitTest assembleDebug`
2. `./gradlew :app:compileReleaseKotlin :app:lintVitalAnalyzeRelease :app:minifyReleaseWithR8` مع إعدادات التوقيع الرسمية.
3. راجع سياسات RLS وStorage ونتائج Supabase Issues بعد أي ترحيل.
4. اختبر تسجيل الدخول، إنشاء ملف Supabase، قراءة الإعلانات، رفع الصور، إرسال واستلام الرسائل، تحديث حالة القراءة، القيود، وإدارة المستخدمين بحسابين مختلفين.

## 6. حماية البيانات
- لا تنفذ `DROP TABLE`, `TRUNCATE`, حذفاً جماعياً أو إعادة تهيئة للجداول.
- لا تحذف الإعلانات أو الصور أو المحادثات عند حذف حساب Firebase Auth؛ تُحفظ بيانات Supabase التاريخية.
- لا تحذف أو تعدّل إعدادات الإطارات أو الأقسام أو الإعلانات إلا بطلب صريح ومحدد.
- قبل أي ترحيل إنتاجي، تحقق من وجود نسخة احتياطية وخطة رجوع، ولا تستخدم `supabase db push` مع وجود اختلاف غير محلول في سجل الهجرات.


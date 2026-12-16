# ملاحظات البناء والنشر وإصلاح الأخطاء (متجر حريب / Matjar Harib)

## 1. ثوابت الهوية والتوقيع
في `app/build.gradle.kts` يجب الحفاظ على:
- `applicationId = "com.matjarharib.xkrpzm"`
- `namespace = "com.example"`
- إعدادات التوقيع الحالية كما هي ما لم يطلب المالك تغييرها صراحةً.

## 2. رقم الإصدار
- الإصدار الحالي المعتمد بحسب تأكيد مالك المشروع: `versionCode = 39` و`versionName = "39.0"`.
- يجب ألا يقل `versionCode` عن 39، ويجب أن يكون أي إصدار جديد للنشر أعلى من 39 وأعلى من آخر رقم سبق رفعه فعلياً إلى Google Play.

## 3. توزيع الخدمات
- Firebase Auth للمصادقة فقط: البريد، Google، التحقق، واستعادة كلمة المرور.
- Supabase لجميع بيانات التطبيق وملفاته وصلاحياته.
- لا تنشر قواعد Firestore ولا تضف Firebase Firestore SDK إلى التطبيق.
- لا تضع مفتاح Supabase `service_role` داخل APK أو أي ملف عميل.

## 4. Edge Function
- الدالة المعتمدة: `supabase/functions/admin-user-management/index.ts`.
- إعداد الدالة الحالي يتطلب `verify_jwt = false` لأنها تتحقق بنفسها من Firebase ID token؛ لا تغيّر هذا دون مراجعة آلية التحقق.
- الأسرار الخادمية: `SUPABASE_URL`, `SUPABASE_SERVICE_ROLE_KEY`, `FIREBASE_SERVICE_ACCOUNT`.
- إجراء `delete_user` يحذف حساب Firebase Auth فقط ويحافظ على بيانات Supabase؛ يجب أن يسبق ذلك تعليم ملف المستخدم `is_deleted = true` في Supabase.
- لا تعِد نشر أي نسخة قديمة من `delete-user-permanently`؛ كانت تحتوي على مسارات Firestore وحذف بيانات متسلسل.

## 5. التحقق قبل النشر
1. `./gradlew testDebugUnitTest assembleDebug`
2. `./gradlew :app:compileReleaseKotlin :app:lintVitalAnalyzeRelease :app:minifyReleaseWithR8` مع إعدادات التوقيع الرسمية.
3. راجع سياسات RLS وStorage ونتائج Supabase Advisors بعد أي ترحيل.
4. اختبر تسجيل الدخول، إنشاء ملف Supabase، قراءة الإعلانات، رفع الصور، إرسال واستلام الرسائل، تحديث حالة القراءة، القيود، وإدارة المستخدمين بحسابين مختلفين.

## 6. حماية البيانات
- لا تنفذ `DROP TABLE`, `TRUNCATE`, حذفاً جماعياً أو إعادة تهيئة للجداول.
- لا تحذف الإعلانات أو الصور أو المحادثات عند حذف حساب Firebase Auth؛ تُحفظ بيانات Supabase التاريخية.
- لا تحذف أو تعدّل إعدادات الإطارات أو الأقسام أو الإعلانات إلا بطلب صريح ومحدد.



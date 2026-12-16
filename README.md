# متجر حريب (Matjar Harib)

تطبيق أندرويد بـ **Kotlin / Jetpack Compose / Material 3** للإعلانات المصوّرة، والحالات اليومية (24 ساعة)، والدردشة الخاصة، ولوحة الإدارة والرقابة.

## ثوابت المشروع
- **Application ID:** `com.matjarharib.xkrpzm`
- **Namespace:** `com.example`
- **Min / Target SDK:** `24` / `36`
- **Gradle / AGP / Java:** Gradle `9.3.1`، Android Gradle Plugin `9.1.1`، Java `17`

## البنية المعتمدة
- **Firebase Authentication فقط:** إنشاء الحسابات، تسجيل الدخول بالبريد أو Google، التحقق من البريد، واستعادة كلمة المرور.
- **Supabase فقط لبيانات التطبيق:** ملفات المستخدمين، الإعلانات، الصور والملفات في Storage، المحادثات، رسائل الدعم، الحالات، المشرفون، الصلاحيات، الأيقونات، الإطارات، والواجهة.
- لا يعتمد التطبيق على Firestore كمصدر بيانات، ولا يضع `service_role` داخل التطبيق.
- يرسل التطبيق Firebase ID token إلى Supabase، وتتحقق سياسات RLS ودوال RPC من مشروع Firebase المحدد.

## البناء والاختبارات

```bash
./gradlew testDebugUnitTest assembleDebug
```

## Supabase
- ترحيلات قاعدة البيانات موجودة في `supabase/migrations/`.
- محادثات التطبيق الخاصة تستخدم RPC محمية: `get_my_chat_messages`, `get_my_chat_unread_counts`, `mark_my_chat_messages_read`, `send_chat_message`.
- واجهات RPC العامة `SECURITY INVOKER`، وتوجد عمليات التنفيذ ذات الصلاحيات المرتفعة في مخطط `private` مع تحقق من Firebase issuer/audience/uid.
- لا تمنح صلاحيات مباشرة لقراءة أو كتابة `chat_messages` من العميل؛ استخدم RPC فقط.
- الصور في bucket `ads-images`، ومفتاح `service_role` يبقى على الخادم فقط.

## إدارة المستخدمين
- دالة Edge Function المعتمدة: `admin-user-management`.
- تتحقق الدالة من Firebase ID token ومن بريد الأدمن العام ودوره في `app_staff`.
- حذف المستخدم يحذف بيانات المصادقة من Firebase Auth فقط، ويُعلّم ملفه في Supabase كمحذوف/مقيّد مع الاحتفاظ بالإعلانات والصور والرسائل والبيانات التاريخية.
- السر الخادمي المطلوب في Supabase Edge Functions: `FIREBASE_SERVICE_ACCOUNT`، إضافة إلى `SUPABASE_URL` و`SUPABASE_SERVICE_ROLE_KEY`.
- دالة `delete-user-permanently` القديمة نُقلت إلى `supabase/legacy-not-to-deploy/` خارج مسار اكتشاف Supabase CLI؛ لا تنشرها أو تعِدها إلى `supabase/functions/` لأنها تعتمد على Firestore ومسارات حذف متسلسل. الوظيفة الوحيدة المعتمدة هي `admin-user-management`.

## CI وGoogle Play
- مهمة `verify-debug` في `.github/workflows/android-build.yml` تشغّل اختبارات الوحدة وبناء debug.
- مهمة `build-release` منفصلة ولا تستخدم مفاتيح توقيع وهمية؛ تتطلب أسرار التوقيع الرسمية (`KEYSTORE_BASE64`, `STORE_PASSWORD`, `KEY_PASSWORD`).



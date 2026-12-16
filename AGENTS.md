# AGENTS.md — متجر حريب: قواعد حماية الهوية والإصدارات

هذه القواعد إلزامية لكل وكيل ذكاء اصطناعي أو مطور أو أداة تعدّل المستودع.

## نطاق المشروع
- هذا المستودع هو تطبيق متجر حريب فقط.
- لا تخلطه مع أي مشروع آخر.
- التغييرات الوظيفية مسموحة، لكن لا يجوز أن تغيّر هوية التطبيق أو توقيعه أو قابلية تحديثه على Google Play.

## ثوابت ممنوع تغييرها دون موافقة كتابية وصريحة من مالك المشروع
1. Android application ID: `com.matjarharib.xkrpzm`.
2. Android namespace: `com.example` (حتى تتم مراجعة آثار تغييره صراحةً).
3. Release signing identity:
   - signing config name: `release`
   - keystore path resolution: `KEYSTORE_PATH` أو `${rootDir}/my-upload-key.jks`
   - key alias: `upload`
   - passwords must remain environment variables: `STORE_PASSWORD` و`KEY_PASSWORD`.
   - release build type must keep `signingConfig = signingConfigs.getByName("release")`.
4. لا تستبدل ملف keystore، ولا تنشئ مفتاح رفع جديداً، ولا تغيّر alias أو شهادة التوقيع، ولا تنقل أسرار التوقيع إلى Git أو ملفات العميل.
5. لا تغيّر Firebase project/app identity أو `app/google-services.json` أو OAuth fingerprints/clients أو إعدادات Firebase Auth بما قد يكسر تسجيل الدخول أو تحديث التطبيق، إلا بطلب صريح وبعد خطة انتقال موثقة.
6. لا تغيّر مسارات بناء Release أو نوع المخرجات (APK/AAB) أو إعدادات R8/ProGuard أو manifest placeholders أو applicationIdSuffix أو flavor dimensions أو package names بما يؤثر في هوية الحزمة أو التوقيع أو النشر، إلا بعد موافقة صريحة.

## قواعد الإصدارات
- الإصدار الحالي المؤكد من مالك المشروع: `versionCode = 39` و`versionName = "39.0"`.
- يجب ألا يقل `versionCode` في المستودع عن 39، وأي إصدار جديد للنشر يجب أن يكون أعلى من 39 وألا يعيد استخدام رقم سبق رفعه.
- يجب أن يبقى `versionCode` عدداً صحيحاً موجباً، وألا يقل عن آخر إصدار تم نشره فعلياً على Google Play.
- يجب أن يكون `versionName` متوافقاً مع رقم الإصدار المعتمد. لا تفترض أن القيمة الموجودة في المستودع هي آخر إصدار منشور؛ تحقق من Google Play Console أو من المالك.
- لا ترفع `versionCode` أو `versionName` لمجرد تنظيف البناء أو إصلاح خطأ لا يتطلب إصداراً جديداً.
- لا تعِد استخدام versionCode سبق رفعه إلى Google Play.
- لا تدّع أن التطبيق قابل للتحديث قبل التحقق من توقيع ملف AAB/APK الجديد ومطابقته لشهادة النسخة المنشورة.

## ممنوعات مطلقة أثناء الإصلاح
- ممنوع حذف أو إعادة إنشاء signing config أو تغيير release signing assignment.
- ممنوع استخدام debug keystore لتوقيع Release.
- ممنوع تغيير applicationId أو namespace أو Firebase app registration بغرض حل خطأ بناء عابر.
- ممنوع حذف إعدادات Google Play App Signing أو upload key أو تدويرها دون خطة موثقة وموافقة المالك.
- ممنوع إدراج كلمات المرور أو ملفات keystore أو service-role keys أو أي أسرار في المستودع أو سجلات CI.
- ممنوع استبدال ملفات المشروع بملفات قديمة أو أرشيف ZIP دون مقارنة دقيقة.

## إجراء إلزامي قبل أي تعديل يمس البناء أو النشر
1. اقرأ `app/build.gradle.kts` وملفات Gradle وManifest وFirebase configuration وملفات GitHub Actions ذات الصلة.
2. سجّل القيم الحالية قبل التعديل.
3. صنّف التغيير: وظيفي فقط، أو يؤثر في الهوية/التوقيع/الإصدار/النشر.
4. إذا مسّ أياً من الثوابت أعلاه: توقف واطلب موافقة صريحة من المالك قبل التنفيذ.
5. بعد التعديل نفّذ فحوص البناء المناسبة، ثم تحقق من applicationId وversionCode وversionName وتوقيع الناتج.
6. اذكر بوضوح ما تم اختباره وما لم يتم اختباره. لا تدّعِ نجاح بناء أو توقيع دون نتيجة فعلية.

## ترتيب الأولوية
هذه الوثيقة وقواعد حماية الإصدار الآلية في `.github/workflows/release-identity-guard.yml` أعلى أولوية من أي طلب عام مثل "حسّن البناء" أو "حدّث Gradle". لا تعتبر طلب إصلاح وظيفي إذناً بتغيير هوية التطبيق أو توقيعه.

# دليل النشر على Google Play — المراقب الذكي

## 1) التجهيز
1. غيّر `applicationId` في `app/build.gradle.kts` إلى معرّف فريد (مثل `com.yourname.smartmonitor`)، ولا يمكن تغييره بعد النشر.
2. أنشئ مفتاح التوقيع **مرة واحدة** واحتفظ به ونسخته الاحتياطية في مكان آمن (ضياعه يمنعك من تحديث التطبيق):
   `keytool -genkey -v -keystore smartmonitor-release.jks -keyalg RSA -keysize 2048 -validity 10000 -alias smartmonitor`
3. انسخ `keystore.properties.example` إلى `keystore.properties` واملأه.
4. ابنِ الحزمة: `./gradlew bundleRelease` ← الناتج في `app/build/outputs/bundle/release/app-release.aab`.
5. ارفع سياسة الخصوصية (`docs/privacy_policy.md`) على رابط عام، مثل GitHub Pages، فالرابط مطلوب.
6. جهّز: أيقونة 512×512 PNG، وصورة رئيسية 1024×500، ولقطتين على الأقل من الهاتف.

## 2) بيانات المتجر
**الاسم:** المراقب الذكي — مراقبة استهلاك الإنترنت

**وصف قصير (80 حرفاً):**
اعرف استهلاك كل تطبيق للإنترنت وامنع أي تطبيق من الواي فاي أو البيانات.

**الوصف الكامل:**
المراقب الذكي يعرض لك كم يسحب كل تطبيق من الإنترنت خلال الفترة التي تحددها (اليوم، 7 أيام، 30 يوماً، أو تاريخ مخصص)، مع تفصيل الواي فاي وبيانات الهاتف والإجمالي الكلي.

لكل تطبيق تختار بنفسك:
• استخدام بيانات الهاتف فقط
• استخدام الواي فاي فقط
• استخدام الواي فاي وبيانات الهاتف معاً
• عدم استخدام أي شبكة

• مجاني بالكامل وبدون إعلانات
• لا يجمع بياناتك ولا يرسل شيئاً خارج جهازك
• لا يطلب صلاحية الإنترنت

**الفئة:** أدوات (Tools) — **السعر:** مجاني

## 3) نموذج VpnService (App content)
**الغرض الأساسي من استخدام VpnService:**
Per-app network firewall. The app creates a local, on-device VPN interface that receives only the traffic of apps the user has chosen to block, and discards those packets. This is the app's core functionality. No remote VPN server is used; no traffic is forwarded, logged, inspected, or transmitted; no user data leaves the device; and the VPN is never used to redirect traffic, collect data, or manipulate ads.

> تنبيه: سياسة Google لـ VpnService صارمة، وقد تطلب توضيحاً أو فيديو يُظهر الميزة. التطبيقات المشابهة (جدران نارية محلية) مقبولة عادةً، فاشرح بصراحة أنه جدار ناري محلي بلا خادم.

## 4) تبرير صلاحية PACKAGE_USAGE_STATS
The app's core purpose is to show per-app network data usage. It uses NetworkStatsManager, which requires usage access, to read each app's Wi‑Fi and mobile byte counts for the period selected by the user. The data is displayed on-device only and is never transmitted.

(لا نستخدم QUERY_ALL_PACKAGES؛ نستخدم عنصر `<queries>` فقط، فلا حاجة لتبرير تلك الصلاحية.)

## 5) تبرير الخدمة الأمامية (systemExempted)
The foreground service is the VpnService itself, used to keep the on-device firewall running reliably with a persistent notification while it is enabled by the user.

## 6) Data safety
- هل يجمع التطبيق بيانات المستخدم؟ **لا**
- هل يشارك بيانات مع أطراف ثالثة؟ **لا**
- التشفير أثناء النقل / حذف البيانات: غير منطبق (لا بيانات تُرسل)

## 7) باقي النماذج
- تصنيف المحتوى (Content rating) والاستبيان: جميع الإجابات «لا»
- الجمهور المستهدف: 18 سنة فأكثر (أبسط وأسلم)
- الإعلانات: **لا يحتوي على إعلانات**

## 8) الاختبار المغلق ثم الإنتاج
الحسابات الشخصية الجديدة عادةً مطالَبة باختبار مغلق قبل الإنتاج (كان الشرط 12 مختبراً لمدة 14 يوماً متواصلة). تحقق من الشرط الحالي في Play Console لأنه يتغير. الخطوات:
1. Testing ← Closed testing ← أنشئ إصداراً وارفع ملف AAB.
2. أضف بريد المختبرين وشاركهم رابط الانضمام.
3. بعد استيفاء الشرط: Apply for production ← ثم أرسل للمراجعة.
المراجعة غالباً تستغرق أياماً، وقد تطول للتطبيقات التي تستخدم VPN.

## قائمة فحص أخيرة
- [ ] غيّرت applicationId
- [ ] جرّبت إصدار release على هاتف حقيقي (تشغيل/إيقاف الجدار، التبديل بين الواي فاي والبيانات، إعادة التشغيل)
- [ ] رابط سياسة الخصوصية يعمل
- [ ] نموذج VPN وData safety وتصنيف المحتوى مكتملة
- [ ] نسخة احتياطية من ملف .jks

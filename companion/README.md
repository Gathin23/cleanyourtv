# تطبيق المواقيت المرافق

يحسب مواقيت الصلاة على التلفزيون نفسه (بلا إنترنت)، ويعرض شريطًا قبل الأذان بعشر دقائق وشاشة أذان في وقته، ويجلب
درجة الحرارة من Open-Meteo. المشغّل يقرأ منه المواقيت والحرارة فقط، ويبقى بلا إذن إنترنت.

- **البناء:** `cd companion && ./gradlew assembleRelease testReleaseUnitTest` (JDK 17 وAndroid SDK 34). يُوقَّع بمفتاح المشغّل نفسه.
- **إذنان بعد التثبيت:**
  `appops set com.gathin.tvhome.prayer SYSTEM_ALERT_WINDOW allow` للظهور فوق التطبيقات،
  و`cmd notification allow_listener com.gathin.tvhome.prayer/.PlayingApps` لمعرفة التطبيق الذي يعمل وإيقافه.
- **أذان من ملفاتك:** ضع ملف mp3 في `/sdcard/Android/data/com.gathin.tvhome.prayer/files/adhan/` فيظهر في قائمة الأصوات.
- **المقارنة الرسمية:** `app/src/test/resources/official-cairo.csv`، ويختبرها `EgyptTest`.
- التراخيص في `CREDITS.md`.

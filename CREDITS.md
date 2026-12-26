# مصادر الشاشة العربية وتراخيصها

هذه القائمة لما أُضيف في هذه النسخة الخاصة فقط. المشغّل نفسه من مشروع
[CleanYourTV](https://github.com/Gathin23/cleanyourtv) برخصة MIT (الملف `LICENSE`).

## النصوص

الملف `launcher/app/src/main/assets/texts.tsv` فيه 59 نصًا: 51 آية و8 أحاديث، منقولة كما هي، ومع كل نص بصمة
SHA-256 يفحصها الاختبار `VersesTest`. لا يُعدَّل هذا الملف باليد.

| النص | المصدر | الترخيص |
|---|---|---|
| القرآن الكريم، الرسم العثماني | Tanzil Project، <https://tanzil.net> | Creative Commons Attribution 3.0، ولا يجوز تغيير النص |
| الأربعون النووية: 7 و20 و21 و34 و41 | [fawazahmed0/hadith-api](https://github.com/fawazahmed0/hadith-api) | Unlicense (متاح للجميع) |
| الأربعون القدسية: 1 و4 و23 | المصدر نفسه | Unlicense (متاح للجميع) |

إشعار Tanzil كما يطلبه المشروع:

> Tanzil Quran Text (Uthmani, Version 1.1), Copyright (C) 2007-2026 Tanzil Project, License: Creative Commons
> Attribution 3.0. The full notice travels with the texts, unchanged: `launcher/app/src/main/assets/tanzil-notice.txt`.

قورنت الأحاديث بنسخة [AhmedBaset/hadith-json](https://github.com/AhmedBaset/hadith-json)، للمقارنة فقط ولم يُنقل منها
شيء. المصدران على الأغلب من أصل رقمي واحد، فتطابقهما ليس مراجعة علمية مستقلة.

## الخطوط

| الخط | الاستعمال | الترخيص |
|---|---|---|
| Amiri Quran | الآيات | SIL OFL 1.1: `licenses/AmiriQuran-OFL.txt` |
| IBM Plex Sans Arabic | بقية الشاشة والأحاديث | SIL OFL 1.1: `licenses/IBMPlexSansArabic-OFL.txt` |

## الصور

قُصّت الصور إلى 16:9، ويُعتِمها المشغّل عند العرض. صور rawpixel منشورة بترخيص CC0، وبياناتها لا تذكر اسم المصوّر.
الترخيص مأخوذ من فهرس [Openverse](https://openverse.org).

| الملف في `assets/bg` | الصورة | المصدر |
|---|---|---|
| fajr-1 | مسجد على بحيرة | <https://www.rawpixel.com/image/5918168> |
| fajr-2 | المسجد النبوي | <https://www.rawpixel.com/image/5922850> |
| day-1 | مسجد السلطان أحمد، إسطنبول | <https://www.rawpixel.com/image/6039982> |
| day-2 | المسجد الحرام | <https://www.rawpixel.com/image/5919676> |
| maghrib-1 | المسجد النبوي | <https://www.rawpixel.com/image/5922875> |
| maghrib-2 | مآذن وقت الغروب | <https://www.rawpixel.com/image/5922699> |
| maghrib-3 | مكة المكرمة من الجبال | <https://www.rawpixel.com/image/5952945> |
| night-1 | المسجد الحرام | <https://www.rawpixel.com/image/5922887> |
| night-2 | جامع الشيخ زايد، أبوظبي | <https://www.rawpixel.com/image/5923671> |
| night-3 | مسجد السلطان أحمد، إسطنبول | <https://www.rawpixel.com/image/6040887> |
| night-4 | السماء ودرب التبانة، NASA/Bill Ingalls | <https://images.nasa.gov/details/NHQ202108110005> (صور NASA غير محمية بحقوق نشر عادةً) |

## تطبيق المواقيت المرافق (`companion/`)

| الشيء | المصدر | الترخيص |
|---|---|---|
| حساب المواقيت | [adhan-java 1.2.1](https://github.com/batoulapps/adhan-java)، Batoul Apps | MIT: `licenses/adhan-java-MIT.txt` |
| المدن وأسماؤها العربية | [GeoNames](https://www.geonames.org) (اختيرت مدن 40 بلدًا، وعُدّلت كتابة بعض الأسماء) | CC BY 4.0 |
| الطقس | [Open-Meteo](https://open-meteo.com) | CC BY 4.0، للاستعمال غير التجاري |
| أذان بيروت | «Mosque Call for Prayer.wav»، The_Sound_Side، <https://freesound.org/s/262229/> | CC BY 4.0 |
| أذان هامترامك | «Islamic Call to Prayer (Dhuhr Adhan…)»، RJStefanski، <https://freesound.org/s/255231/> | CC BY 3.0 |
| أذان باتارا | «patara-ezan.wav»، sazman، <https://freesound.org/s/28775/> | CC BY 4.0 |
| النغمة الهادئة | صُنعت لهذا المشروع: `work/phase5/build_data.py` | بلا قيود |

التسجيلات الثلاثة هي نسخ MP3 التي يعرضها Freesound للاستماع، ولم تُعدَّل.

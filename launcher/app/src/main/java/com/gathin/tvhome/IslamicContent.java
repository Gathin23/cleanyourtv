package com.gathin.tvhome;

import java.util.Calendar;
import java.util.Locale;

public final class IslamicContent {

    public static class Entry {
        public final String category;
        public final String text;
        public final String source;

        public Entry(String category, String text, String source) {
            this.category = category;
            this.text = text;
            this.source = source;
        }
    }

    private static final Entry[] ENTRIES = {
            new Entry(
                    "— حديث قدسي —",
                    "عَنْ أَبِي هُرَيْرَةَ رَضِيَ اللَّهُ عَنْهُ قَالَ: قَالَ رَسُولُ اللَّهِ ﷺ: قَالَ اللَّهُ: أَعْدَدْتُ لِعِبَادِي الصَّالِحِينَ مَا لَا عَيْنٌ رَأَتْ، وَلَا أُذُنٌ سَمِعَتْ، وَلَا خَطَرَ عَلَى قَلْبِ بَشَرٍ: فَلَا تَعْلَمُ نَفْسٌ مَا أُخْفِيَ لَهُمْ مِنْ قُرَّةِ أَعْيُنٍ",
                    "رواه البخاري ومسلم والترمذي وابن ماجه - الأحاديث القدسية (37)"
            ),
            new Entry(
                    "— حديث نبوي شريف —",
                    "قَالَ رَسُولُ اللَّهِ ﷺ: «مَنْ سَلَكَ طَرِيقًا يَلْتَمِسُ فِيهِ عِلْمًا، سَهَّلَ اللَّهُ لَهُ بِهِ طَرِيقًا إِلَى الْجَنَّةِ، وَإِنَّ الْمَلَائِكَةَ لَتَضَعُ أَجْنِحَتَهَا رِضًا لِطَالِبِ الْعِلْمِ»",
                    "رواه مسلم (2699)"
            ),
            new Entry(
                    "— آية كريمة —",
                    "﴿ الَّذِينَ آمَنُوا وَتَطْمَئِنُّ قُلُوبُهُم بِذِكْرِ اللَّهِ ۗ أَلَا بِذِكْرِ اللَّهِ تَطْمَئِنُّ الْقُلُوبُ ﴾",
                    "سورة الرعد - الآية 28"
            ),
            new Entry(
                    "— حديث نبوي شريف —",
                    "قَالَ رَسُولُ اللَّهِ ﷺ: «أَحَبُّ الأَعْمَالِ إِلَى اللَّهِ تَعَالَى أَدْوَمُهَا وَإِنْ قَلَّ»",
                    "متفق عليه (صحيح البخاري وصحيح مسلم)"
            ),
            new Entry(
                    "— آية كريمة —",
                    "﴿ وَإِذَا سَأَلَكَ عِبَادِي عَنِّي فَإِنِّي قَرِيبٌ ۖ أُجِيبُ دَعْوَةَ الدَّاعِ إِذَا دَعَانِ ۖ فَلْيَسْتَجِيبُوا لِي وَلْيُؤْمِنُوا بِي لَعَلَّهُمْ يَرْشُدُونَ ﴾",
                    "سورة البقرة - الآية 186"
            ),
            new Entry(
                    "— حديث نبوي شريف —",
                    "قَالَ رَسُولُ اللَّهِ ﷺ: «اتَّقِ اللَّهَ حَيْثُمَا كُنْتَ، وَأَتْبِعِ السَّيِّئَةَ الْحَسَنَةَ تَمْحُهَا، وَخَالِقِ النَّاسَ بِخُلُقٍ حَسَنٍ»",
                    "رواه الترمذي وقال حديث حسن صحيح"
            ),
            new Entry(
                    "— حديث قدسي —",
                    "قَالَ اللَّهُ تَبَارَكَ وَتَعَالَى: «يَا ابْنَ آدَمَ إِنَّكَ مَا دَعَوْتَنِي وَرَجَوْتَنِي غَفَرْتُ لَكَ عَلَى مَا كَانَ فِيكَ وَلَا أُبَالِي، يَا ابْنَ آدَمَ لَوْ بَلَغَتْ ذُنُوبُكَ عَنَانَ السَّمَاءِ ثُمَّ اسْتَغْفَرْتَنِي غَفَرْتُ لَكَ»",
                    "سنن الترمذي (3540)"
            )
    };

    private static int manualOffset = 0;

    private IslamicContent() {}

    public static Entry getTodayEntry(Calendar now) {
        int day = now.get(Calendar.DAY_OF_YEAR) + manualOffset;
        int idx = Math.abs(day) % ENTRIES.length;
        return ENTRIES[idx];
    }

    public static Entry nextEntry(Calendar now) {
        manualOffset++;
        return getTodayEntry(now);
    }

    private static final String[] HIJRI_MONTHS = {
            "محرم", "صفر", "ربيع الأول", "ربيع الآخر", "جمادى الأولى", "جمادى الآخرة",
            "رجب", "شعبان", "رمضان", "شوال", "ذو القعدة", "ذو الحجة"
    };

    private static final String[] ARABIC_DAYS = {
            "الأحد", "الإثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت"
    };

    private static final String[] GREGORIAN_MONTHS_AR = {
            "يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو",
            "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر"
    };

    public static String getFullArabicDate(Calendar now) {
        int dayOfWeek = now.get(Calendar.DAY_OF_WEEK) - 1;
        String dayName = (dayOfWeek >= 0 && dayOfWeek < ARABIC_DAYS.length) ? ARABIC_DAYS[dayOfWeek] : "";
        int gDay = now.get(Calendar.DAY_OF_MONTH);
        int gMonth = now.get(Calendar.MONTH);
        int gYear = now.get(Calendar.YEAR);
        String gMonthName = (gMonth >= 0 && gMonth < GREGORIAN_MONTHS_AR.length) ? GREGORIAN_MONTHS_AR[gMonth] : "";

        int hDay = 29, hMonth = 3, hYear = 1448;
        try {
            java.time.LocalDate ld = java.time.LocalDate.of(gYear, gMonth + 1, gDay);
            java.time.chrono.HijrahDate hDate = java.time.chrono.HijrahDate.from(ld);
            hYear = hDate.get(java.time.temporal.ChronoField.YEAR);
            hMonth = hDate.get(java.time.temporal.ChronoField.MONTH_OF_YEAR) - 1;
            hDay = hDate.get(java.time.temporal.ChronoField.DAY_OF_MONTH);
        } catch (Throwable t) {
            try {
                android.icu.util.IslamicCalendar hijri = new android.icu.util.IslamicCalendar();
                hijri.setTime(now.getTime());
                hYear = hijri.get(android.icu.util.IslamicCalendar.YEAR);
                hMonth = hijri.get(android.icu.util.IslamicCalendar.MONTH);
                hDay = hijri.get(android.icu.util.IslamicCalendar.DAY_OF_MONTH);
            } catch (Throwable ignored) {
            }
        }
        String hMonthName = (hMonth >= 0 && hMonth < HIJRI_MONTHS.length) ? HIJRI_MONTHS[hMonth] : "";

        return String.format("%d %s %d - %d %s %d هـ",
                gDay, gMonthName, gYear, hDay, hMonthName, hYear);
    }

    public static class RamadanCountdown {
        public final int days;
        public final String approxDate;

        public RamadanCountdown(int days, String approxDate) {
            this.days = days;
            this.approxDate = approxDate;
        }
    }

    public static class RamadanInfo {
        public enum State {
            COUNTDOWN,
            FASTING_DAY,
            IFTAR_TIME,
            SUHOOR_NIGHT,
            EID_MUBARAK
        }

        public final State state;
        public final String title;
        public final String mainText;
        public final String subText;
        public final int iconRes;

        public RamadanInfo(State state, String title, String mainText, String subText, int iconRes) {
            this.state = state;
            this.title = title;
            this.mainText = mainText;
            this.subText = subText;
            this.iconRes = iconRes;
        }
    }

    public static RamadanInfo getRamadanInfo(Calendar now, int fajrMinute, int maghribMinute) {
        return getRamadanInfo(now, fajrMinute, maghribMinute, 0);
    }

    public static RamadanInfo getRamadanInfo(Calendar now, int fajrMinute, int maghribMinute, int observationOffsetDays) {
        int hMonth = -1;
        int hDay = -1;
        try {
            Calendar checkCal = (Calendar) now.clone();
            if (observationOffsetDays != 0) {
                checkCal.add(Calendar.DAY_OF_YEAR, observationOffsetDays);
            }
            java.time.LocalDate ld = java.time.LocalDate.of(
                    checkCal.get(Calendar.YEAR),
                    checkCal.get(Calendar.MONTH) + 1,
                    checkCal.get(Calendar.DAY_OF_MONTH)
            );
            java.time.chrono.HijrahDate hDate = java.time.chrono.HijrahDate.from(ld);
            hMonth = hDate.get(java.time.temporal.ChronoField.MONTH_OF_YEAR); // 9 for Ramadan, 10 for Shawwal
            hDay = hDate.get(java.time.temporal.ChronoField.DAY_OF_MONTH);
        } catch (Throwable t) {
            try {
                android.icu.util.IslamicCalendar hijri = new android.icu.util.IslamicCalendar();
                Calendar checkCal = (Calendar) now.clone();
                if (observationOffsetDays != 0) {
                    checkCal.add(Calendar.DAY_OF_YEAR, observationOffsetDays);
                }
                hijri.setTime(checkCal.getTime());
                hMonth = hijri.get(android.icu.util.IslamicCalendar.MONTH) + 1;
                hDay = hijri.get(android.icu.util.IslamicCalendar.DAY_OF_MONTH);
            } catch (Throwable ignored) {
            }
        }

        int nowMin = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE);

        // 1. Ramadan Month (hMonth == 9)
        if (hMonth == 9) {
            if (nowMin >= maghribMinute && nowMin < maghribMinute + 30) {
                // Iftar moment! (Maghrib to Maghrib + 30m)
                return new RamadanInfo(
                        RamadanInfo.State.IFTAR_TIME,
                        "حان موعد الإفطار",
                        "هنيئاً لكم الصيام",
                        "تقبّل الله صيامكم وطاعتكم",
                        R.drawable.ic_maghrib
                );
            } else if (nowMin >= fajrMinute && nowMin < maghribMinute) {
                // Daytime fasting: countdown to Iftar (Maghrib)
                int diff = maghribMinute - nowMin;
                int h = diff / 60;
                int m = diff % 60;
                String timeStr = (h > 0) ? String.format(Locale.ROOT, "بعد %d س و %d د", h, m)
                        : String.format(Locale.ROOT, "بعد %d دقيقة", m);
                return new RamadanInfo(
                        RamadanInfo.State.FASTING_DAY,
                        "موعد الإفطار (المغرب)",
                        timeStr,
                        "اليوم " + hDay + " من شهر رمضان المبارك",
                        R.drawable.ic_maghrib
                );
            } else {
                // Nighttime: countdown to Suhoor / Imsak (Fajr)
                int diff;
                if (nowMin < fajrMinute) {
                    diff = fajrMinute - nowMin;
                } else {
                    diff = (1440 - nowMin) + fajrMinute;
                }
                int h = diff / 60;
                int m = diff % 60;
                String timeStr = (h > 0) ? String.format(Locale.ROOT, "بعد %d س و %d د", h, m)
                        : String.format(Locale.ROOT, "بعد %d دقيقة", m);
                int nextDay = (nowMin >= maghribMinute) ? (hDay + 1) : hDay;
                return new RamadanInfo(
                        RamadanInfo.State.SUHOOR_NIGHT,
                        "موعد الإمساك (الفجر)",
                        timeStr,
                        "وقت السحور · ليلة " + nextDay + " رمضان",
                        R.drawable.ic_fajr
                );
            }
        }

        // 2. Eid Al-Fitr (Shawwal 1 - 3, hMonth == 10)
        if (hMonth == 10 && hDay <= 3) {
            return new RamadanInfo(
                    RamadanInfo.State.EID_MUBARAK,
                    "عيد فطر مبارك",
                    "تقبّل الله طاعتكم",
                    "كل عام وأنتم بخير وصحة وسلامة",
                    R.drawable.ic_isha
            );
        }

        // 3. Regular days: Countdown to Ramadan
        RamadanCountdown countdown = calculateRamadanCountdown(now, observationOffsetDays);
        return new RamadanInfo(
                RamadanInfo.State.COUNTDOWN,
                "باقٍ على رمضان",
                countdown.days + " يوماً",
                countdown.approxDate,
                R.drawable.ic_isha
        );
    }

    public static RamadanCountdown calculateRamadanCountdown(Calendar now) {
        return calculateRamadanCountdown(now, 0);
    }

    public static RamadanCountdown calculateRamadanCountdown(Calendar now, int observationOffsetDays) {
        Calendar cursor = (Calendar) now.clone();
        cursor.set(Calendar.HOUR_OF_DAY, 0);
        cursor.set(Calendar.MINUTE, 0);
        cursor.set(Calendar.SECOND, 0);
        cursor.set(Calendar.MILLISECOND, 0);
        if (observationOffsetDays != 0) {
            cursor.add(Calendar.DAY_OF_YEAR, observationOffsetDays);
        }
        for (int days = 1; days <= 370; days++) {
            cursor.add(Calendar.DAY_OF_YEAR, 1);
            boolean isRamadanOne = false;
            try {
                java.time.LocalDate ld = java.time.LocalDate.of(
                        cursor.get(Calendar.YEAR),
                        cursor.get(Calendar.MONTH) + 1,
                        cursor.get(Calendar.DAY_OF_MONTH)
                );
                java.time.chrono.HijrahDate hDate = java.time.chrono.HijrahDate.from(ld);
                if (hDate.get(java.time.temporal.ChronoField.MONTH_OF_YEAR) == 9
                        && hDate.get(java.time.temporal.ChronoField.DAY_OF_MONTH) == 1) {
                    isRamadanOne = true;
                }
            } catch (Throwable t) {
                try {
                    android.icu.util.IslamicCalendar hijri = new android.icu.util.IslamicCalendar();
                    hijri.setTime(cursor.getTime());
                    if (hijri.get(android.icu.util.IslamicCalendar.MONTH) == 8
                            && hijri.get(android.icu.util.IslamicCalendar.DAY_OF_MONTH) == 1) {
                        isRamadanOne = true;
                    }
                } catch (Throwable ignored) {
                    break;
                }
            }
            if (isRamadanOne) {
                String[] arabicDays = {"الأحد", "الإثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت"};
                String[] arabicMonths = {
                        "يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو",
                        "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر"
                };
                int dow = cursor.get(Calendar.DAY_OF_WEEK) - 1;
                int dom = cursor.get(Calendar.DAY_OF_MONTH);
                int mon = cursor.get(Calendar.MONTH);
                String dayName = (dow >= 0 && dow < arabicDays.length) ? arabicDays[dow] : "";
                String monthName = (mon >= 0 && mon < arabicMonths.length) ? arabicMonths[mon] : "";
                String note = (observationOffsetDays != 0)
                        ? String.format(Locale.ROOT, "يوافق %s %d %s تقريباً (تعديل الرؤية %d يوم)", dayName, dom, monthName, observationOffsetDays)
                        : String.format(Locale.ROOT, "يوافق %s %d %s تقريباً · خاضع للرؤية المحلية", dayName, dom, monthName);
                return new RamadanCountdown(days, note);
            }
        }
        return new RamadanCountdown(1, "غرة شهر رمضان المبارك تقريباً · خاضع للرؤية المحلية");
    }
}

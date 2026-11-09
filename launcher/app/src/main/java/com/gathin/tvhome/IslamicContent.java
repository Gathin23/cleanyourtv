package com.gathin.tvhome;

import java.util.Calendar;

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

        // Hijri computation via Android ICU (API 24+)
        int hDay = 29, hMonth = 3, hYear = 1448;
        try {
            android.icu.util.IslamicCalendar hijri = new android.icu.util.IslamicCalendar();
            hijri.setTime(now.getTime());
            hYear = hijri.get(android.icu.util.IslamicCalendar.YEAR);
            hMonth = hijri.get(android.icu.util.IslamicCalendar.MONTH);
            hDay = hijri.get(android.icu.util.IslamicCalendar.DAY_OF_MONTH);
        } catch (Throwable ignored) {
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

    public static RamadanCountdown calculateRamadanCountdown(Calendar now) {
        int year = now.get(Calendar.YEAR);
        Calendar target = Calendar.getInstance();
        target.clear();

        if (year <= 2026) {
            target.set(2027, Calendar.FEBRUARY, 8, 0, 0, 0);
        } else if (year == 2027) {
            Calendar ramadan2027 = Calendar.getInstance();
            ramadan2027.set(2027, Calendar.FEBRUARY, 8, 0, 0, 0);
            if (now.before(ramadan2027)) {
                target = ramadan2027;
            } else {
                target.set(2028, Calendar.JANUARY, 28, 0, 0, 0);
            }
        } else {
            target.set(year + 1, Calendar.JANUARY, 17, 0, 0, 0);
        }

        long diffMs = target.getTimeInMillis() - now.getTimeInMillis();
        long diffDays = Math.max(1, diffMs / (1000L * 60 * 60 * 24));

        String dateStr;
        if (target.get(Calendar.YEAR) == 2027) {
            dateStr = "يوافق الاثنين 8 فبراير تقريباً";
        } else if (target.get(Calendar.YEAR) == 2028) {
            dateStr = "يوافق الجمعة 28 يناير تقريباً";
        } else {
            dateStr = "غرة شهر رمضان المبارك تقريباً";
        }

        return new RamadanCountdown((int) diffDays, dateStr);
    }
}

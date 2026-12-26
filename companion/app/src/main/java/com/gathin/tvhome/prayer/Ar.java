package com.gathin.tvhome.prayer;

import java.time.LocalDate;
import java.time.chrono.HijrahChronology;
import java.time.chrono.HijrahDate;
import java.time.temporal.ChronoField;

/** Arabic wording for the Islamic home screen: digits, counted nouns, clock times and the Hijri date. */
final class Ar {
    private static final String[] MONTHS = {"محرم", "صفر", "ربيع الأول", "ربيع الآخر", "جمادى الأولى", "جمادى الآخرة",
            "رجب", "شعبان", "رمضان", "شوال", "ذو القعدة", "ذو الحجة"};
    private static final int RAMADAN = 9;

    private Ar() {
    }

    /** The number (or any text) with Arabic-Indic digits. */
    static String digits(Object value) {
        StringBuilder out = new StringBuilder();
        for (char c : String.valueOf(value).toCharArray()) out.append(c >= '0' && c <= '9' ? (char) (c - '0' + '٠') : c);
        return out.toString();
    }

    /** Minutes after midnight as a 12-hour time: ٥:٠٥. */
    static String time(int minutes) {
        int h = (minutes / 60 + 11) % 12 + 1, m = minutes % 60;
        return digits(h + ":" + (m < 10 ? "0" : "") + m);
    }

    /** بعد ساعتين و١٥ دقيقة */
    static String remaining(int minutes) {
        int h = minutes / 60, m = minutes % 60;
        String hours = h == 0 ? "" : count(h, "ساعة", "ساعتين", "ساعات", "ساعة");
        String mins = m == 0 ? "" : count(m, "دقيقة", "دقيقتين", "دقائق", "دقيقة");
        if (h == 0 && m == 0) return "الآن";
        return "بعد " + hours + (h > 0 && m > 0 ? " و" : "") + mins;
    }

    private static String count(int n, String one, String two, String few, String many) {
        if (n == 1) return one;
        if (n == 2) return two;
        return digits(n) + " " + (n % 100 >= 3 && n % 100 <= 10 ? few : many);
    }

    /** The counted noun under a number of days: ٣ أيام, ٤٤ يومًا, ١٠٠ يوم. */
    static String dayWord(int n) {
        int r = n % 100;
        return n == 2 ? "يومان" : r >= 3 && r <= 10 ? "أيام" : r >= 11 ? "يومًا" : "يوم";
    }

    /** ١٧ رجب ١٤٤٨ هـ, from the Umm al-Qura calendar moved by the owner's correction in days. */
    static String hijri(LocalDate day, int adjust) {
        HijrahDate d = HijrahDate.from(day.plusDays(adjust));
        return digits(d.get(ChronoField.DAY_OF_MONTH)) + " " + MONTHS[d.get(ChronoField.MONTH_OF_YEAR) - 1] + " "
                + digits(d.get(ChronoField.YEAR_OF_ERA)) + " هـ";
    }

    /** Days until 1 Ramadan; 0 or less inside Ramadan, where 0 is its first day, -1 the second. */
    static int daysToRamadan(LocalDate day, int adjust) {
        LocalDate shifted = day.plusDays(adjust);
        HijrahDate d = HijrahDate.from(shifted);
        int month = d.get(ChronoField.MONTH_OF_YEAR), year = d.get(ChronoField.YEAR_OF_ERA);
        HijrahDate first = HijrahChronology.INSTANCE.date(month <= RAMADAN ? year : year + 1, RAMADAN, 1);
        return (int) (first.toEpochDay() - shifted.toEpochDay());
    }
}

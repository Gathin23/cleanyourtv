package com.majnioui.tv.prayer;

/**
 * Which prayer comes next in a day's times, given as minutes after midnight in {@link PrayerScheduler#NAMES} order.
 * In a northern summer Isha falls after midnight (Amsterdam in June: Maghrib 22:06, Isha 00:09). The day's times then
 * give it as 00:09, but it belongs to the night after that day's Maghrib.
 */
final class NextPrayer {
    static final int DAY = 24 * 60;
    /** For {@code lastNight}: the times of the day before are not known. */
    static final int UNKNOWN = -2;
    /** For {@code lastNight}: the day before had its Isha before midnight. */
    static final int NONE = -1;

    private static final int SUNRISE = 1, MAGHRIB = 4, ISHA = 5;

    /** Index into the day's times. */
    final int index;
    /** Minutes after today's midnight; {@link #DAY} or more is tomorrow. */
    final int minute;

    private NextPrayer(int index, int minute) {
        this.index = index;
        this.minute = minute;
    }

    /** The minute past midnight at which this day's Isha comes the next morning, or {@link #NONE}. */
    static int lateIsha(int[] minutes) {
        return minutes[ISHA] >= 0 && minutes[ISHA] < minutes[MAGHRIB] ? minutes[ISHA] : NONE;
    }

    /**
     * The next prayer after {@code now}, or null when none is left before tomorrow's Fajr. {@code lastNight} is
     * {@link #lateIsha} of the day before; when that is {@link #UNKNOWN} today's Isha, a minute or two away from it,
     * stands in.
     */
    static NextPrayer after(int[] minutes, int now, int lastNight) {
        int late = lateIsha(minutes);
        int early = lastNight == UNKNOWN ? late : lastNight;
        if (early > now) return new NextPrayer(ISHA, early);
        for (int i = 0; i < minutes.length; i++) {
            if (i == SUNRISE || i == ISHA && late != NONE) continue;   // sunrise is not a prayer
            if (minutes[i] > now) return new NextPrayer(i, minutes[i]);
        }
        return late == NONE ? null : new NextPrayer(ISHA, DAY + late);
    }
}

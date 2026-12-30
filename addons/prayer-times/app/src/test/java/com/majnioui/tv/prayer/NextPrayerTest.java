package com.majnioui.tv.prayer;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class NextPrayerTest {
    private static final int FAJR = 0, DHUHR = 2, MAGHRIB = 4, ISHA = 5;

    /** Casablanca-like: Isha before midnight. */
    private static final int[] EARLY = {at(5, 12), at(6, 40), at(12, 30), at(15, 50), at(18, 20), at(19, 40)};
    /** Amsterdam on 21 June 2026, Muslim World League. */
    private static final int[] LATE = {at(3, 9), at(5, 18), at(13, 42), at(18, 7), at(22, 6), at(0, 9)};

    private static int at(int hour, int minute) {
        return hour * 60 + minute;
    }

    private static void check(int[] minutes, int now, int lastNight, int index, int minute) {
        NextPrayer next = NextPrayer.after(minutes, now, lastNight);
        assertEquals(index, next.index);
        assertEquals(minute, next.minute);
    }

    @Test
    public void ishaBeforeMidnightEndsTheDay() {
        check(EARLY, at(0, 0), NextPrayer.UNKNOWN, FAJR, at(5, 12));
        check(EARLY, at(5, 12), NextPrayer.UNKNOWN, DHUHR, at(12, 30));   // sunrise is skipped
        check(EARLY, at(18, 20), NextPrayer.UNKNOWN, ISHA, at(19, 40));
        assertNull(NextPrayer.after(EARLY, at(19, 40), NextPrayer.UNKNOWN));
    }

    @Test
    public void ishaAfterMidnightFollowsMaghrib() {
        check(LATE, at(18, 7), NextPrayer.UNKNOWN, MAGHRIB, at(22, 6));
        check(LATE, at(22, 6), NextPrayer.UNKNOWN, ISHA, NextPrayer.DAY + at(0, 9));
        check(LATE, at(23, 59), NextPrayer.UNKNOWN, ISHA, NextPrayer.DAY + at(0, 9));
    }

    @Test
    public void lastNightsIshaIsNextUntilItComes() {
        check(LATE, at(0, 5), at(0, 8), ISHA, at(0, 8));
        // It came at 00:08: today's 00:09 is tomorrow morning's, not a second one now.
        check(LATE, at(0, 8), at(0, 8), FAJR, at(3, 9));
        // Without last night's times today's stand in for them.
        check(LATE, at(0, 5), NextPrayer.UNKNOWN, ISHA, at(0, 9));
        check(LATE, at(0, 9), NextPrayer.UNKNOWN, FAJR, at(3, 9));
    }

    @Test
    public void theNightsWhereIshaCrossesMidnight() {
        // The first late night: last night's Isha was at 23:59.
        check(LATE, at(0, 0), NextPrayer.NONE, FAJR, at(3, 9));
        // The last one: today's Isha is before midnight again, last night's is still to come.
        check(EARLY, at(0, 0), at(0, 1), ISHA, at(0, 1));
    }

    @Test
    public void ishaAtMidnightIsTomorrow() {
        int[] midnight = LATE.clone();
        midnight[ISHA] = 0;
        check(midnight, at(22, 6), NextPrayer.UNKNOWN, ISHA, NextPrayer.DAY);
        check(midnight, 0, NextPrayer.UNKNOWN, FAJR, at(3, 9));
    }
}

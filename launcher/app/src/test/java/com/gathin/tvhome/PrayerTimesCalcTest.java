package com.gathin.tvhome;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Calendar;
import java.util.TimeZone;
import org.junit.Test;

/**
 * Unit tests covering prayer calculation and calendar edge cases:
 * - DST transitions
 * - Midnight rollover
 * - Next-day Fajr
 * - High-latitude fallback (summer night-share & midnight sun)
 * - Madhhab (Hanafi vs Shafi)
 * - Calculation methods & manual offsets
 */
public class PrayerTimesCalcTest {

    private static Calendar createCalendar(int year, int month, int day, int hour, int minute, String zone) {
        Calendar cal = Calendar.getInstance(TimeZone.getTimeZone(zone));
        cal.clear();
        cal.set(year, month - 1, day, hour, minute, 0);
        return cal;
    }

    private static Calendar day(int year, int month, int day, String zone) {
        return createCalendar(year, month, day, 12, 0, zone);
    }

    private static void assertOrdered(int[] times) {
        for (int i = 1; i < times.length; i++) {
            assertTrue("time " + i + " (" + times[i] + ") follows time " + (i - 1) + " (" + times[i - 1] + ")",
                    times[i] >= times[i - 1]);
        }
    }

    @Test
    public void newcastleWinterTimesAreOrdered() {
        int[] times = PrayerTimesCalc.calculate(day(2026, 11, 15, "Europe/London"), 54.9783, -1.6178);
        assertOrdered(times);
    }

    @Test
    public void daylightSavingTransitionsHandledCorrectly() {
        // Spring forward transition (2026-03-29 in Europe/London):
        // Clocks advance from 01:00 to 02:00
        int[] springBefore = PrayerTimesCalc.calculate(day(2026, 3, 28, "Europe/London"), 54.9783, -1.6178);
        int[] springOn = PrayerTimesCalc.calculate(day(2026, 3, 29, "Europe/London"), 54.9783, -1.6178);
        int[] springAfter = PrayerTimesCalc.calculate(day(2026, 3, 30, "Europe/London"), 54.9783, -1.6178);
        assertOrdered(springBefore);
        assertOrdered(springOn);
        assertOrdered(springAfter);
        // Due to 1h shift into BST, local clock time for Dhuhr jumps ~60 minutes forward
        assertTrue("Dhuhr jumps forward on DST start", springAfter[2] > springBefore[2] + 50);

        // Autumn fall back transition (2026-10-25 in Europe/London):
        // Clocks shift back from 02:00 to 01:00
        int[] fallBefore = PrayerTimesCalc.calculate(day(2026, 10, 24, "Europe/London"), 54.9783, -1.6178);
        int[] fallAfter = PrayerTimesCalc.calculate(day(2026, 10, 26, "Europe/London"), 54.9783, -1.6178);
        assertOrdered(fallBefore);
        assertOrdered(fallAfter);
        // Local clock time for Dhuhr shifts ~60 minutes back
        assertTrue("Dhuhr shifts back on DST end", fallBefore[2] > fallAfter[2] + 50);
    }

    @Test
    public void highLatitudeSummerFallback() {
        // Newcastle in mid-summer (July 15, 54.97° N):
        // Sun does not dip 18° below horizon. Without fallback, Fajr/Isha angle is NaN.
        int[] summer = PrayerTimesCalc.calculate(day(2026, 7, 15, "Europe/London"), 54.9783, -1.6178, "mwl", "shafi", 0);
        assertOrdered(summer);
        assertTrue("Fajr is positive", summer[0] > 0);
        assertTrue("Fajr precedes sunrise", summer[0] < summer[1]);
        assertTrue("Isha follows sunset", summer[5] > summer[4]);

        // Extreme latitude: Tromsø, Norway (69.65° N) during midnight sun (June 21):
        // The sun does not set below 0.833° at all.
        int[] tromso = PrayerTimesCalc.calculate(day(2026, 6, 21, "Europe/Oslo"), 69.6492, 18.9553, "mwl", "shafi", 0);
        assertOrdered(tromso);
        for (int t : tromso) {
            assertTrue("Tromso time is valid minute of day", t >= 0 && t < 1440);
        }
    }

    @Test
    public void hanafiAsrIsLaterThanShafi() {
        Calendar cal = day(2026, 5, 20, "Asia/Riyadh");
        double lat = 24.7136;
        double lon = 46.6753;
        int[] shafi = PrayerTimesCalc.calculate(cal, lat, lon, "mwl", "shafi", 0);
        int[] hanafi = PrayerTimesCalc.calculate(cal, lat, lon, "mwl", "hanafi", 0);

        // Fajr, Sunrise, Dhuhr, Maghrib, Isha must be identical
        assertEquals(shafi[0], hanafi[0]);
        assertEquals(shafi[1], hanafi[1]);
        assertEquals(shafi[2], hanafi[2]);
        assertEquals(shafi[4], hanafi[4]);
        assertEquals(shafi[5], hanafi[5]);

        // Hanafi Asr (shadow factor = 2) must be strictly later than Shafi Asr (shadow factor = 1)
        assertTrue("Hanafi Asr (" + hanafi[3] + ") is later than Shafi Asr (" + shafi[3] + ")",
                hanafi[3] > shafi[3]);
    }

    @Test
    public void calculationMethodsProduceExpectedVariations() {
        Calendar cal = day(2026, 4, 15, "Africa/Cairo");
        double lat = 30.0444;
        double lon = 31.2357;

        // Egypt uses 19.5° Fajr, ISNA uses 15° Fajr
        int[] egypt = PrayerTimesCalc.calculate(cal, lat, lon, "egypt", "shafi", 0);
        int[] isna = PrayerTimesCalc.calculate(cal, lat, lon, "isna", "shafi", 0);

        // A higher depression angle means earlier dawn (smaller minute of day)
        assertTrue("Egypt Fajr is earlier than ISNA Fajr", egypt[0] < isna[0]);

        // Makkah fixed 90-minute Isha interval
        int[] makkah = PrayerTimesCalc.calculate(cal, lat, lon, "makkah", "shafi", 0);
        assertEquals("Makkah Isha is exactly 90 minutes after Maghrib", makkah[4] + 90, makkah[5]);
    }

    @Test
    public void manualOffsetShiftsTimes() {
        Calendar cal = day(2026, 6, 1, "Europe/London");
        int[] baseline = PrayerTimesCalc.calculate(cal, 51.5074, -0.1278, "mwl", "shafi", 0);
        int[] plusFive = PrayerTimesCalc.calculate(cal, 51.5074, -0.1278, "mwl", "shafi", 5);
        int[] minusThree = PrayerTimesCalc.calculate(cal, 51.5074, -0.1278, "mwl", "shafi", -3);

        for (int i = 0; i < 6; i++) {
            assertEquals((baseline[i] + 5) % 1440, plusFive[i]);
            assertEquals((baseline[i] - 3 + 1440) % 1440, minusThree[i]);
        }
    }

    @Test
    public void ukUnifiedFajrMatchesLocalTimetable() {
        Calendar cal = day(2026, 11, 16, "Europe/London");
        int[] times = PrayerTimesCalc.calculate(cal, 54.9783, -1.6178, "uk14", "shafi", 0);
        // Fajr for Newcastle on 16 Nov with 14.0° angle is exactly 05:59 (359 min)
        assertEquals("Fajr at 05:59", 5 * 60 + 59, times[0]);
    }

    @Test
    public void midnightRolloverAndNextDayFajr() {
        double lat = 54.9783;
        double lon = -1.6178;
        String tz = "Europe/London";

        // Day baseline: 2026-11-15
        Calendar today = day(2026, 11, 15, tz);
        int[] timesToday = PrayerTimesCalc.calculate(today, lat, lon, "mwl", "shafi", 0);
        int ishaTime = timesToday[5]; // around 18:00 (1080 min)

        // Case 1: Time is 23:45 (past Isha, before midnight)
        Calendar lateNight = createCalendar(2026, 11, 15, 23, 45, tz);
        PrayerTimesCalc.NextPrayer nextLate = PrayerTimesCalc.getNextPrayer(lateNight, lat, lon, "mwl", "shafi", 0);

        assertEquals("Next prayer past Isha is Fajr (0)", 0, nextLate.prayerIndex);
        assertTrue("Next prayer is tomorrow's Fajr", nextLate.isTomorrow);
        // Minutes to midnight = 15; plus tomorrow's Fajr minutes
        Calendar tomorrow = day(2026, 11, 16, tz);
        int[] timesTomorrow = PrayerTimesCalc.calculate(tomorrow, lat, lon, "mwl", "shafi", 0);
        assertEquals("Countdown bridges midnight accurately", 15 + timesTomorrow[0], nextLate.diffMinutes);

        // Case 2: Time is 00:30 (past midnight, before today's Fajr)
        Calendar earlyMorning = createCalendar(2026, 11, 16, 0, 30, tz);
        PrayerTimesCalc.NextPrayer nextEarly = PrayerTimesCalc.getNextPrayer(earlyMorning, lat, lon, "mwl", "shafi", 0);
        assertEquals("Next prayer after midnight before Fajr is Fajr (0)", 0, nextEarly.prayerIndex);
        assertFalse("Same day Fajr", nextEarly.isTomorrow);
        assertEquals("Diff is Fajr - 30 min", timesTomorrow[0] - 30, nextEarly.diffMinutes);
    }

    @Test
    public void livePrayerWindowDetection() {
        double lat = 21.4225;
        double lon = 39.8262;
        String tz = "Asia/Riyadh";

        Calendar cal = day(2026, 10, 10, tz);
        int[] times = PrayerTimesCalc.calculate(cal, lat, lon, "makkah", "shafi", 0);
        int maghrib = times[4];

        // 5 minutes after Maghrib: active in 20-min window
        Calendar justAfter = createCalendar(2026, 10, 10, maghrib / 60, (maghrib % 60) + 5, tz);
        PrayerTimesCalc.NextPrayer next1 = PrayerTimesCalc.getNextPrayer(justAfter, lat, lon, "makkah", "shafi", 0);
        assertEquals("Live prayer is Maghrib (4)", 4, next1.livePrayerIndex);

        // 25 minutes after Maghrib: past 20-min window
        Calendar later = createCalendar(2026, 10, 10, maghrib / 60, (maghrib % 60) + 25, tz);
        PrayerTimesCalc.NextPrayer next2 = PrayerTimesCalc.getNextPrayer(later, lat, lon, "makkah", "shafi", 0);
        assertEquals("No live prayer active", -1, next2.livePrayerIndex);
        assertEquals("Next prayer is Isha (5)", 5, next2.prayerIndex);
    }
}

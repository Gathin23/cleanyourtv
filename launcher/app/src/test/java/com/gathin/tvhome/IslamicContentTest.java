package com.gathin.tvhome;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.util.Calendar;
import java.util.TimeZone;
import org.junit.Test;

/**
 * Unit tests for IslamicContent:
 * - Long-term Ramadan countdown accuracy across years
 * - Ramadan daily fasting / iftar / suhoor transitions
 * - Eid Al-Fitr celebration boundary (Shawwal 1-3)
 * - Local observation adjustment
 */
public class IslamicContentTest {

    private static Calendar createCalendar(int year, int month, int day, int hour, int minute) {
        Calendar cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        cal.clear();
        cal.set(year, month - 1, day, hour, minute, 0);
        return cal;
    }

    @Test
    public void ramadanCountdownCalculatesForFutureYears() {
        // Test that countdown runs dynamically for years 2026, 2027, 2028, 2029, 2030
        int[] testYears = {2026, 2027, 2028, 2029, 2030};
        for (int y : testYears) {
            Calendar now = createCalendar(y, 1, 1, 12, 0);
            IslamicContent.RamadanCountdown countdown = IslamicContent.calculateRamadanCountdown(now);
            assertNotNull(countdown);
            assertTrue("Days to Ramadan must be positive for year " + y, countdown.days > 0);
            assertTrue("Days to Ramadan must be within a lunar year (~365 days)", countdown.days <= 366);
            assertNotNull(countdown.approxDate);
            assertTrue("Approx date contains local observation note",
                    countdown.approxDate.contains("تقريباً") || countdown.approxDate.contains("الرؤية"));
        }
    }

    @Test
    public void localObservationAdjustmentReflected() {
        Calendar now = createCalendar(2027, 1, 1, 12, 0);
        IslamicContent.RamadanCountdown base = IslamicContent.calculateRamadanCountdown(now, 0);
        IslamicContent.RamadanCountdown adjusted = IslamicContent.calculateRamadanCountdown(now, 1);

        assertNotNull(base);
        assertNotNull(adjusted);
        assertTrue("Adjusted date string reflects observation adjustment",
                adjusted.approxDate.contains("تعديل الرؤية 1 يوم") || adjusted.approxDate.contains("خاضع للرؤية"));
    }

    @Test
    public void ramadanAndEidStates() {
        // Find Ramadan 1 date for 2027
        Calendar cal = createCalendar(2027, 1, 1, 12, 0);
        for (int i = 0; i < 100; i++) {
            cal.add(Calendar.DAY_OF_YEAR, 1);
            java.time.LocalDate ld = java.time.LocalDate.of(
                    cal.get(Calendar.YEAR),
                    cal.get(Calendar.MONTH) + 1,
                    cal.get(Calendar.DAY_OF_MONTH)
            );
            java.time.chrono.HijrahDate hDate = java.time.chrono.HijrahDate.from(ld);
            if (hDate.get(java.time.temporal.ChronoField.MONTH_OF_YEAR) == 9
                    && hDate.get(java.time.temporal.ChronoField.DAY_OF_MONTH) == 1) {
                break;
            }
        }

        // Set hours for Fajr=300 (05:00), Maghrib=1100 (18:20)
        int fajr = 300;
        int maghrib = 1100;

        // Daytime during Ramadan (e.g. 12:00 -> 720 min): FASTING_DAY
        Calendar daytime = (Calendar) cal.clone();
        daytime.set(Calendar.HOUR_OF_DAY, 12);
        daytime.set(Calendar.MINUTE, 0);
        IslamicContent.RamadanInfo dayInfo = IslamicContent.getRamadanInfo(daytime, fajr, maghrib, 0);
        assertEquals("Daytime during Ramadan is FASTING_DAY",
                IslamicContent.RamadanInfo.State.FASTING_DAY, dayInfo.state);

        // At Maghrib (18:25 -> 1105 min): IFTAR_TIME
        Calendar iftarTime = (Calendar) cal.clone();
        iftarTime.set(Calendar.HOUR_OF_DAY, 18);
        iftarTime.set(Calendar.MINUTE, 25);
        IslamicContent.RamadanInfo iftarInfo = IslamicContent.getRamadanInfo(iftarTime, fajr, maghrib, 0);
        assertEquals("Maghrib moment is IFTAR_TIME",
                IslamicContent.RamadanInfo.State.IFTAR_TIME, iftarInfo.state);

        // Nighttime (23:00 -> 1380 min): SUHOOR_NIGHT
        Calendar nightTime = (Calendar) cal.clone();
        nightTime.set(Calendar.HOUR_OF_DAY, 23);
        nightTime.set(Calendar.MINUTE, 0);
        IslamicContent.RamadanInfo suhoorInfo = IslamicContent.getRamadanInfo(nightTime, fajr, maghrib, 0);
        assertEquals("Nighttime is SUHOOR_NIGHT",
                IslamicContent.RamadanInfo.State.SUHOOR_NIGHT, suhoorInfo.state);

        // Shawwal 1 (Eid Al-Fitr): 30 days after Ramadan 1
        Calendar eidDay = (Calendar) cal.clone();
        eidDay.add(Calendar.DAY_OF_YEAR, 30);
        eidDay.set(Calendar.HOUR_OF_DAY, 10);
        IslamicContent.RamadanInfo eidInfo = IslamicContent.getRamadanInfo(eidDay, fajr, maghrib, 0);
        assertEquals("Shawwal 1 is EID_MUBARAK",
                IslamicContent.RamadanInfo.State.EID_MUBARAK, eidInfo.state);
    }
}

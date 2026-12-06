package com.gathin.hindipanchang;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.time.LocalDate;
import org.junit.Test;

public class PanchangFestivalFixesTest {
    private static final LocationStore.Place DELHI = new LocationStore.Place(
            "New Delhi", "Delhi, India", 28.6139, 77.2090, "Asia/Kolkata");

    @Test
    public void makarSankrantiAppearsOncePerYear() {
        for (int year = 2024; year <= 2028; year++) {
            int count = 0;
            for (int day = 13; day <= 16; day++) {
                PanchangEngine.DayPanchang p = PanchangEngine.calculate(LocalDate.of(year, 1, day), DELHI);
                if (p.festivalsEn.contains("Makar Sankranti / Uttarayan")) {
                    count++;
                }
            }
            assertEquals("Expected exactly 1 Makar Sankranti in " + year, 1, count);
        }
    }

    private static int makarSankrantiDay(int year) {
        for (int day = 13; day <= 16; day++) {
            PanchangEngine.DayPanchang p = PanchangEngine.calculate(LocalDate.of(year, 1, day), DELHI);
            if (p.festivalsEn.contains("Makar Sankranti / Uttarayan")) {
                return day;
            }
        }
        return -1;
    }

    @Test
    public void makarSankrantiFollowsSunsetRule() {
        // Engine crossing of sidereal 270 (IST): 2025 Jan 14 08:38, 2026 Jan 14 14:47, 2027 Jan 14 20:56 (after sunset).
        assertEquals(14, makarSankrantiDay(2025));
        assertEquals(14, makarSankrantiDay(2026));
        assertEquals(15, makarSankrantiDay(2027));
    }

    private static int baisakhiDay(int year) {
        for (int day = 12; day <= 16; day++) {
            PanchangEngine.DayPanchang p = PanchangEngine.calculate(LocalDate.of(year, 4, day), DELHI);
            if (p.festivalsEn.contains("Baisakhi / Mesha Sankranti")) {
                return day;
            }
        }
        return -1;
    }

    @Test
    public void baisakhiAppearsEveryYearOnSunsetRuleDay() {
        // Engine crossing of sidereal 0 (IST): 2026 Apr 14 09:06, 2027 Apr 14 15:15, 2028 Apr 13 21:24 (after sunset).
        assertEquals(14, baisakhiDay(2026));
        assertEquals(14, baisakhiDay(2027));
        assertEquals(14, baisakhiDay(2028));
        for (int year = 2024; year <= 2032; year++) {
            assertTrue("Baisakhi missing in " + year, baisakhiDay(year) > 0);
        }
    }

    @Test
    public void adhikMonthNeverShowsKarwaChauthBanner() {
        // Adhik Jyeshtha in May 2026 & Adhik Shravan in July 2023 must not show Karwa Chauth
        for (LocalDate d : new LocalDate[]{LocalDate.of(2026, 5, 20), LocalDate.of(2023, 7, 21)}) {
            PanchangEngine.DayPanchang p = PanchangEngine.calculate(d, DELHI);
            assertFalse(p.vratTitleEn.contains("Karwa Chauth"));
        }
    }
}

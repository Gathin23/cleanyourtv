package com.gathin.hindipanchang;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.time.LocalDate;

public class PanchangFestivalKaalTest {

    private static final LocationStore.Place DELHI =
            new LocationStore.Place("New Delhi", "Delhi, India", 28.6139, 77.2090, "Asia/Kolkata");

    private static boolean hasFestival(LocalDate date, String expectedEnSubstring) {
        PanchangEngine.DayPanchang d = PanchangEngine.calculate(date, DELHI);
        for (String f : d.festivalsEn) {
            if (f.contains(expectedEnSubstring)) return true;
        }
        return false;
    }

    @Test
    public void mahaShivaratriMatchesNishitaKaal2025to2027() {
        assertTrue("2025 Maha Shivaratri on Feb 26", hasFestival(LocalDate.of(2025, 2, 26), "Maha Shivaratri"));
        assertTrue("2026 Maha Shivaratri on Feb 15", hasFestival(LocalDate.of(2026, 2, 15), "Maha Shivaratri"));
        assertTrue("2027 Maha Shivaratri on Mar 6", hasFestival(LocalDate.of(2027, 3, 6), "Maha Shivaratri"));
    }

    @Test
    public void holikaDahanMatchesPradoshKaal2025to2027() {
        assertTrue("2025 Holika Dahan on Mar 13", hasFestival(LocalDate.of(2025, 3, 13), "Holika Dahan"));
        assertTrue("2026 Holika Dahan on Mar 2 (Pradosh Purnima)", hasFestival(LocalDate.of(2026, 3, 2), "Holika Dahan"));
        assertTrue("2027 Holika Dahan on Mar 21 (Pradosh Purnima)", hasFestival(LocalDate.of(2027, 3, 21), "Holika Dahan"));
    }

    @Test
    public void diwaliMatchesPradoshKaal2025to2027() {
        assertTrue("2025 Diwali on Oct 20", hasFestival(LocalDate.of(2025, 10, 20), "Diwali"));
        assertTrue("2026 Diwali on Nov 8", hasFestival(LocalDate.of(2026, 11, 8), "Diwali"));
        assertTrue("2027 Diwali on Oct 29", hasFestival(LocalDate.of(2027, 10, 29), "Diwali"));
    }

    @Test
    public void pradoshFestivalsDoNotAppearOnAdjacentDays() {
        // Negative assertions around Pradosh Kaal tithi transitions: festival must land on one day only.
        assertFalse("Day before 2025 Diwali must not have Diwali", hasFestival(LocalDate.of(2025, 10, 19), "Diwali"));
        assertFalse("Day after 2025 Diwali must not have Diwali", hasFestival(LocalDate.of(2025, 10, 21), "Diwali"));

        assertFalse("Day before 2026 Holika Dahan must not have Holika Dahan", hasFestival(LocalDate.of(2026, 3, 1), "Holika Dahan"));
        assertFalse("Day after 2026 Holika Dahan must not have Holika Dahan", hasFestival(LocalDate.of(2026, 3, 3), "Holika Dahan"));

        assertFalse("Day before 2026 Maha Shivaratri must not have Maha Shivaratri", hasFestival(LocalDate.of(2026, 2, 14), "Maha Shivaratri"));
        assertFalse("Day after 2026 Maha Shivaratri must not have Maha Shivaratri", hasFestival(LocalDate.of(2026, 2, 16), "Maha Shivaratri"));

        // Makar Sankranti 2026 is Jan 14 (solar ingress); Jan 13 and Jan 15 must not have it.
        assertTrue("2026 Makar Sankranti on Jan 14", hasFestival(LocalDate.of(2026, 1, 14), "Makar Sankranti"));
        assertFalse("Day before 2026 Makar Sankranti must not have it", hasFestival(LocalDate.of(2026, 1, 13), "Makar Sankranti"));
        assertFalse("Day after 2026 Makar Sankranti must not have it", hasFestival(LocalDate.of(2026, 1, 15), "Makar Sankranti"));

        // Any occurrence of major Kaal/Sankranti festivals in 2025-2026 must not bleed onto adjacent days.
        String[] singleDayFestivals = {"Diwali", "Holika Dahan", "Maha Shivaratri", "Sri Krishna Janmashtami", "Ganesh Chaturthi", "Makar Sankranti"};
        for (String fest : singleDayFestivals) {
            int hits = 0;
            for (LocalDate d = LocalDate.of(2025, 1, 1); !d.isAfter(LocalDate.of(2025, 12, 31)); d = d.plusDays(1)) {
                if (hasFestival(d, fest)) {
                    hits++;
                    assertFalse(fest + " must not appear on day before " + d, hasFestival(d.minusDays(1), fest));
                    assertFalse(fest + " must not appear on day after " + d, hasFestival(d.plusDays(1), fest));
                }
            }
            assertTrue("Expected at least 1 occurrence in 2025 for " + fest, hits >= 1);
        }
    }
}

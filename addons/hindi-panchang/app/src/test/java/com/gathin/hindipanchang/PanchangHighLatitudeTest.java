package com.gathin.hindipanchang;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.time.LocalDate;

public class PanchangHighLatitudeTest {

    private static final LocationStore.Place TROMSO =
            new LocationStore.Place("Tromso", "Norway", 69.6492, 18.9553, "Europe/Oslo");

    @Test
    public void shortWinterDayIntervalsStayInsideSunriseToSunset() {
        // Walk late November through mid-January in Tromsø to cover short winter days (< 2h).
        LocalDate start = LocalDate.of(2026, 11, 18);
        LocalDate end = LocalDate.of(2027, 1, 20);
        int shortDaysChecked = 0;

        for (LocalDate d = start; !d.isAfter(end); d = d.plusDays(1)) {
            PanchangEngine.DayPanchang p = PanchangEngine.calculate(d, TROMSO);
            if (p.sunState == PanchangEngine.SUN_NORMAL) {
                int realSpan = Math.max(0, p.sunsetMin - p.sunriseMin);
                if (realSpan < 120) {
                    shortDaysChecked++;
                }

                assertTrue("Sunrise must not exceed sunset on " + d, p.sunriseMin <= p.sunsetMin);
                assertTrue("Rahu Kaal starts before sunrise on " + d, p.rahuStartMin >= p.sunriseMin);
                assertTrue("Rahu Kaal ends after sunset on " + d, p.rahuEndMin <= p.sunsetMin);
                assertTrue("Abhijit starts before sunrise on " + d, p.abhijitStartMin >= p.sunriseMin);
                assertTrue("Abhijit ends after sunset on " + d, p.abhijitEndMin <= p.sunsetMin);

                assertEquals("Expected 8 daytime Choghadiya slots on " + d, 8, p.dayChoghadiya.size());
                int prevEnd = p.sunriseMin;
                for (PanchangEngine.ChoghadiyaSlot slot : p.dayChoghadiya) {
                    assertTrue("Slot start < prevEnd on " + d, slot.startMin >= prevEnd);
                    assertTrue("Slot end < start on " + d, slot.endMin >= slot.startMin);
                    assertTrue("Slot end > sunset on " + d, slot.endMin <= p.sunsetMin);
                    prevEnd = slot.endMin;
                }
                assertEquals("Last daytime Choghadiya must end at sunset on " + d, p.sunsetMin, prevEnd);
            } else {
                assertTrue("Polar day/night must omit Choghadiya on " + d, p.dayChoghadiya.isEmpty());
                assertTrue("Polar day/night must mark Rahu Kaal unavailable on " + d,
                        p.rahuKaalFormatted.contains("Unavailable"));
            }
        }

        assertTrue("Expected short winter days (< 2h) in Tromsø", shortDaysChecked > 0);
    }

    @Test
    public void polarNightInTromsoReportsNoSunriseOrSunset() {
        PanchangEngine.DayPanchang p = PanchangEngine.calculate(LocalDate.of(2026, 12, 21), TROMSO);
        assertEquals(PanchangEngine.SUN_POLAR_NIGHT, p.sunState);
        assertEquals("0h 00m", p.dayLengthFormatted);
        assertTrue("Expected polar night sunrise label, got: " + p.sunriseFormatted,
                p.sunriseFormatted.contains("No sunrise") && p.sunriseFormatted.contains("Polar night"));
        assertTrue("Expected polar night sunset label, got: " + p.sunsetFormatted,
                p.sunsetFormatted.contains("No sunset") && p.sunsetFormatted.contains("Polar night"));
        assertEquals(p.sunriseMin, p.sunsetMin);
        assertEquals("Unavailable (Polar night)", p.rahuKaalFormatted);
        assertEquals("Unavailable (Polar night)", p.abhijitFormatted);
        assertEquals("Unavailable (Polar night)", p.brahmaMuhuratFormatted);
        assertTrue(p.dayChoghadiya.isEmpty());
        assertTrue(p.nightChoghadiya.isEmpty());
        assertFalse(p.isInRahuKaal(720));
        assertFalse(p.isInAbhijit(720));
        assertNull(p.activeChoghadiyaAt(720));
    }

    @Test
    public void polarDayInTromsoReportsNoSunsetAndFullDaylight() {
        PanchangEngine.DayPanchang p = PanchangEngine.calculate(LocalDate.of(2026, 6, 21), TROMSO);
        assertEquals(PanchangEngine.SUN_POLAR_DAY, p.sunState);
        assertEquals("24h 00m", p.dayLengthFormatted);
        assertTrue("Expected polar day sunrise label, got: " + p.sunriseFormatted,
                p.sunriseFormatted.contains("No sunrise") && p.sunriseFormatted.contains("Polar day"));
        assertTrue("Expected polar day sunset label, got: " + p.sunsetFormatted,
                p.sunsetFormatted.contains("No sunset") && p.sunsetFormatted.contains("Polar day"));
        assertEquals(0, p.sunriseMin);
        assertEquals(1440, p.sunsetMin);
        assertEquals("Unavailable (Polar day)", p.rahuKaalFormatted);
        assertEquals("Unavailable (Polar day)", p.abhijitFormatted);
        assertEquals("Unavailable (Polar day)", p.brahmaMuhuratFormatted);
        assertTrue(p.dayChoghadiya.isEmpty());
        assertTrue(p.nightChoghadiya.isEmpty());
        assertFalse(p.isInRahuKaal(720));
        assertFalse(p.isInAbhijit(720));
        assertNull(p.activeChoghadiyaAt(720));
    }

    @Test
    public void midLatitudeDelhiHasNormalSunriseAndSunset() {
        LocationStore.Place delhi = LocationStore.PRESETS[0];
        PanchangEngine.DayPanchang winter = PanchangEngine.calculate(LocalDate.of(2026, 12, 21), delhi);
        PanchangEngine.DayPanchang summer = PanchangEngine.calculate(LocalDate.of(2026, 6, 21), delhi);
        assertEquals(PanchangEngine.SUN_NORMAL, winter.sunState);
        assertEquals(PanchangEngine.SUN_NORMAL, summer.sunState);
        assertTrue(winter.sunriseMin > 360 && winter.sunriseMin < 480);
        assertTrue(summer.sunriseMin > 280 && summer.sunriseMin < 380);
    }

    @Test
    public void polarNightSkipsSunsetBasedPradoshAndNishitaFestivals() {
        // Tromso is in polar night throughout December; sunset-dependent Pradosh/Nishita
        // observances (Diwali, Holika Dahan, Mahashivaratri, Janmashtami) must not trigger
        // from placeholder sunset values.
        LocalDate start = LocalDate.of(2026, 12, 1);
        int pradoshBannerCount = 0;
        for (int i = 0; i < 31; i++) {
            PanchangEngine.DayPanchang p = PanchangEngine.calculate(start.plusDays(i), TROMSO);
            assertEquals(PanchangEngine.SUN_POLAR_NIGHT, p.sunState);
            for (String f : p.festivalsEn) {
                assertFalse("Should not emit Pradosh/Nishita festival in polar night: " + f,
                        f.contains("Diwali") || f.contains("Holika")
                                || f.contains("Shivaratri") || f.contains("Janmashtami"));
            }
            if (p.hasVratBanner && p.vratTitleEn.contains("Pradosh Vrat")) {
                pradoshBannerCount++;
                assertTrue("Expected unavailable Pradosh window in polar night, got: " + p.vratRuleEn,
                        p.vratRuleEn.contains("Unavailable (Polar night"));
            }
        }
        assertTrue("Expected at least one Pradosh Vrat day in Dec 2026", pradoshBannerCount >= 1);
    }
}

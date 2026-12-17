package com.gathin.hindipanchang;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.time.LocalDate;
import org.junit.Test;

public class PanchangShortDayTest {
    private static final LocationStore.Place TROMSO = new LocationStore.Place(
            "Tromso", "Norway", 69.6492, 18.9553, "Europe/Oslo");

    private static void assertWithinDay(PanchangEngine.DayPanchang p, int startMin, int endMin, String what) {
        assertTrue(what + " starts before sunrise on " + p.gregorianDate, startMin >= p.sunriseMin);
        assertTrue(what + " ends after sunset on " + p.gregorianDate, endMin <= p.sunsetMin);
        assertTrue(what + " is not ordered on " + p.gregorianDate, startMin <= endMin);
    }

    @Test
    public void shortWinterDayIntervalsStayInsideDaylight() {
        int shortDays = 0;
        for (LocalDate d = LocalDate.of(2025, 11, 20); d.isBefore(LocalDate.of(2026, 1, 20)); d = d.plusDays(1)) {
            PanchangEngine.DayPanchang p = PanchangEngine.calculate(d, TROMSO);
            if (p.sunState != PanchangEngine.SUN_NORMAL) continue; // polar day or night: #4924 marks the times unavailable
            int len = p.sunsetMin - p.sunriseMin;
            if (len >= 120) continue;
            shortDays++;
            assertEquals(String.format("%dh %02dm", len / 60, len % 60), p.dayLengthFormatted);
            assertWithinDay(p, p.rahuStartMin, p.rahuEndMin, "Rahu Kaal");
            assertWithinDay(p, p.abhijitStartMin, p.abhijitEndMin, "Abhijit");
            for (PanchangEngine.ChoghadiyaSlot s : p.dayChoghadiya) {
                assertWithinDay(p, s.startMin, s.endMin, "Day Choghadiya");
            }
            for (PanchangEngine.ChoghadiyaSlot s : p.nightChoghadiya) {
                assertTrue("Night Choghadiya before sunset on " + p.gregorianDate, s.startMin >= p.sunsetMin);
                assertTrue("Night Choghadiya past next sunrise on " + p.gregorianDate, s.endMin <= 1440 + p.sunriseMin);
            }
        }
        assertTrue("test window must contain days shorter than 2 hours", shortDays > 0);
    }
}

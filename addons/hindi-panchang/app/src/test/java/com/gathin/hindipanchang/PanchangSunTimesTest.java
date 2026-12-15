package com.gathin.hindipanchang;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.time.LocalDate;
import org.junit.Test;

public class PanchangSunTimesTest {

    private static final LocationStore.Place LONDON =
            new LocationStore.Place("London", "United Kingdom", 51.5074, -0.1278, "Europe/London");
    private static final LocationStore.Place DELHI =
            new LocationStore.Place("New Delhi", "Delhi, India", 28.6139, 77.2090, "Asia/Kolkata");
    private static final LocationStore.Place TROMSO =
            new LocationStore.Place("Tromso", "Norway", 69.65, 18.96, "Europe/Oslo");

    @Test
    public void londonMidsummerSunsetIsAfterNinePm() {
        PanchangEngine.DayPanchang d = PanchangEngine.calculate(LocalDate.of(2026, 6, 21), LONDON);
        assertEquals(1281, d.sunsetMin, 3);
        assertNotNull(d.sunsetFormatted);
    }

    @Test
    public void londonMidwinterSunsetIsBeforeFourPm() {
        PanchangEngine.DayPanchang d = PanchangEngine.calculate(LocalDate.of(2025, 12, 21), LONDON);
        assertEquals(953, d.sunsetMin, 3);
    }

    @Test
    public void delhiMidsummerSunTimesAreUnchanged() {
        PanchangEngine.DayPanchang d = PanchangEngine.calculate(LocalDate.of(2026, 6, 21), DELHI);
        assertEquals(323, d.sunriseMin);
        assertEquals(1162, d.sunsetMin);
    }

    @Test
    public void farNorthSolsticesHandlePolarDayAndPolarNight() {
        PanchangEngine.DayPanchang summer = PanchangEngine.calculate(LocalDate.of(2026, 6, 21), TROMSO);
        assertEquals(PanchangEngine.SUN_POLAR_DAY, summer.sunState);
        assertTrue("Polar day sunset >= sunrise", summer.sunsetMin > summer.sunriseMin);

        PanchangEngine.DayPanchang winter = PanchangEngine.calculate(LocalDate.of(2026, 12, 21), TROMSO);
        assertEquals(PanchangEngine.SUN_POLAR_NIGHT, winter.sunState);
        assertEquals("Polar night has zero daylight span", winter.sunriseMin, winter.sunsetMin);
    }

    @Test
    public void dstTransitionComputesNextLocalSunriseForTithiSpan() {
        LocationStore.Place chicago = new LocationStore.Place(
                "Chicago", "US", 41.8781, -87.6298, "America/Chicago");
        PanchangEngine.DayPanchang springEve = PanchangEngine.calculate(LocalDate.of(2026, 3, 7), chicago);
        PanchangEngine.DayPanchang springDay = PanchangEngine.calculate(LocalDate.of(2026, 3, 8), chicago);
        assertEquals(PanchangEngine.SUN_NORMAL, springEve.sunState);
        assertEquals(PanchangEngine.SUN_NORMAL, springDay.sunState);
        // After spring-forward (CST -> CDT), local sunrise jumps ~+58 min on 2026-03-08.
        assertTrue("Expected spring-forward local sunrise jump, eve=" + springEve.sunriseMin
                + " day=" + springDay.sunriseMin,
                springDay.sunriseMin - springEve.sunriseMin > 45);

        PanchangEngine.DayPanchang fallEve = PanchangEngine.calculate(LocalDate.of(2026, 10, 31), chicago);
        PanchangEngine.DayPanchang fallDay = PanchangEngine.calculate(LocalDate.of(2026, 11, 1), chicago);
        assertEquals(PanchangEngine.SUN_NORMAL, fallEve.sunState);
        assertEquals(PanchangEngine.SUN_NORMAL, fallDay.sunState);
        // After fall-back (CDT -> CST), local sunrise jumps ~-59 min on 2026-11-01.
        assertTrue("Expected fall-back local sunrise drop, eve=" + fallEve.sunriseMin
                + " day=" + fallDay.sunriseMin,
                fallEve.sunriseMin - fallDay.sunriseMin > 45);
    }
}

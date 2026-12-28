package com.gathin.hindipanchang;

import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertSame;

import org.junit.Test;

import java.time.LocalDate;

public class PanchangCacheTest {

    private static final LocationStore.Place DELHI =
            new LocationStore.Place("New Delhi", "Delhi, India", 28.6139, 77.2090, "Asia/Kolkata");
    private static final LocationStore.Place LONDON =
            new LocationStore.Place("London", "United Kingdom", 51.5074, -0.1278, "Europe/London");

    @Test
    public void repeatedCalculateReturnsCachedInstanceForSameDateAndPlace() {
        PanchangEngine.clearCache();
        LocalDate d = LocalDate.of(2026, 10, 25);
        PanchangEngine.DayPanchang first = PanchangEngine.calculate(d, DELHI);
        PanchangEngine.DayPanchang second = PanchangEngine.calculate(d, DELHI);
        assertSame("Expected cached DayPanchang for identical (date, place)", first, second);

        PanchangEngine.DayPanchang otherPlace = PanchangEngine.calculate(d, LONDON);
        assertNotSame("Different place must not reuse Delhi cache entry", first, otherPlace);

        PanchangEngine.DayPanchang otherDate = PanchangEngine.calculate(d.plusDays(1), DELHI);
        assertNotSame("Different date must not reuse previous date cache entry", first, otherDate);
    }
}

package io.github.abhaymhatre.marathipanchang;

import static org.junit.Assert.assertEquals;

import java.time.LocalDate;
import java.time.ZonedDateTime;
import org.junit.Test;

/** Marathi names against dates printed Marathi calendars agree on, read at sunrise in Mumbai. */
public class MarathiTest {
    private static final City MUMBAI = City.cityNamed("Mumbai");

    private static void check(String date, String day, int shake) {
        Panchang p = Panchang.at(LocalDate.parse(date), MUMBAI);
        MonthSpan span = MonthSpan.of(p.sunrise, MUMBAI, Marathi.REGION);
        assertEquals(date, day, Marathi.day(span, p.tithi));
        assertEquals(date, shake, Marathi.REGION.year(span));
    }

    @Test public void knownDays() {
        check("2025-07-06", "आषाढ शुक्ल एकादशी", 1947);   // Ashadhi Ekadashi
        check("2025-10-02", "आश्विन शुक्ल दशमी", 1947);    // Dasara
        check("2025-10-21", "आश्विन अमावस्या", 1947);      // Diwali
        check("2025-02-26", "माघ कृष्ण त्रयोदशी", 1946);   // Mahashivratri: Magh here, Phalgun in the north
    }

    @Test public void adhikMonth2026() {
        Panchang p = Panchang.at(LocalDate.of(2026, 5, 25), MUMBAI);
        assertEquals("अधिक ज्येष्ठ", Marathi.month(MonthSpan.of(p.sunrise, MUMBAI, Marathi.REGION)));
    }

    @Test public void everyNameHasAMarathiOne() {
        assertEquals(Panchang.TITHI.length, Marathi.TITHI.length);
        assertEquals(Panchang.NAKSHATRA.length, Marathi.NAKSHATRA.length);
        assertEquals(Panchang.YOGA.length, Marathi.YOGA.length);
        assertEquals(Panchang.KARANA.length, Marathi.KARANA.length);
        assertEquals(City.ALL.length, Marathi.CITY.length);
        assertEquals("पुणे", Marathi.city(City.cityNamed("Pune")));
    }

    @Test public void datesAndTimes() {
        ZonedDateTime t = ZonedDateTime.of(2026, 12, 31, 17, 5, 0, 0, MUMBAI.zone);
        assertEquals("गुरुवार, ३१ डिसेंबर २०२६", Marathi.longDate(t.toLocalDate()));
        assertEquals("सायं. ५:०५", Marathi.clock(t, false));
        assertEquals("१७:०५", Marathi.clock(t, true));
        long at = t.toInstant().toEpochMilli();
        assertEquals("५:३५", Marathi.range(at, at + 1_800_000, MUMBAI, false)[1]);
    }
}

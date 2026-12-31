package io.github.abhaymhatre.marathipanchang;

import static org.junit.Assert.*;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import org.junit.Test;

/** The real festival file, and what the screen says on particular days. */
public class SceneTest {
    private static final City MUMBAI = City.cityNamed("Mumbai");
    private static String file() {
        try { return new String(Files.readAllBytes(Paths.get("src/main/assets/marathi.txt")), StandardCharsets.UTF_8); }
        catch (java.io.IOException e) { throw new AssertionError(e); }
    }
    /** Fixed notice levels, so the owner's choices never break the tests. */
    private static final Holidays H = Holidays.parse(file().replaceAll("\\| (week|day|off) \\|", "| day |")
            .replace("गुढीपाडवा | day", "गुढीपाडवा | week").replaceAll("(?m)^(notice \\| \\w+) \\| \\w+$", "$1 | day"));
    private static Scene at(String when) {
        return Scene.at(LocalDateTime.parse(when).atZone(MUMBAI.zone), MUMBAI, H, false);
    }

    @Test public void ordinaryDayListsWhatComesNext() {
        Scene s = at("2026-12-31T17:00");
        assertFalse(s.night);
        assertNull(s.big);
        assertEquals("मार्गशीर्ष कृष्ण अष्टमी", s.tithi);
        assertEquals("सायंकाळ", s.part);
        assertEquals("५:००", s.time);
        assertEquals("सूर्यास्त ६:११", s.right);
        assertEquals(.892f, s.path, .003f);
        assertFalse(s.moonWaxing);
        assertEquals(.43f, s.moonLit, .02f);
        assertEquals("नववर्ष", s.upcoming.get(0)[0]);
        assertEquals("एकादशी", s.upcoming.get(1)[0]);
        assertArrayEquals(new String[]{"प्रजासत्ताक दिन", "मंगळवार, २६ जानेवारी", "1"}, s.upcoming.get(2));
    }

    @Test public void sankashtiNight() {
        Scene s = at("2027-01-25T21:45");
        assertTrue(s.night);
        assertTrue(s.modak);
        assertEquals("संकष्टी चतुर्थी", s.big);
        assertEquals("चंद्रोदय रात्री ९:३६", s.sub);
        assertEquals("सूर्योदय ७:१४", s.right);
    }

    @Test public void countdownThenTheDay() {
        assertNotEquals("गुढीपाडवा ८ दिवसांनी", at("2027-03-30T12:00").big);
        Scene week = at("2027-03-31T17:30");
        assertEquals("गुढीपाडवा ७ दिवसांनी", week.big);
        assertEquals("बुधवार, ७ एप्रिल", week.sub);
        assertTrue(week.bankToday);
        assertEquals("उद्या गुढीपाडवा", at("2027-04-06T12:00").big);
        Scene day = at("2027-04-07T08:30");
        assertEquals("गुढीपाडवा", day.big);
        assertTrue(day.gudi && day.bankToday);
        assertEquals("शालिवाहन शके १९४९", day.shake);
    }

    @Test public void severalFestivalsCountDownTogether() {
        Holidays all = Holidays.parse(file().replaceAll("\\| (week|day|off) \\|", "| week |"));
        Scene s = Scene.at(LocalDateTime.parse("2027-10-23T18:00").atZone(MUMBAI.zone), MUMBAI, all, false);
        assertEquals(4, s.upcoming.size());
        assertArrayEquals(new String[]{"वसुबारस", "३ दिवसांनी", ""}, s.upcoming.get(0));
        assertArrayEquals(new String[]{"दिवाळी (लक्ष्मीपूजन)", "६ दिवसांनी", "1"}, s.upcoming.get(3));
    }

    @Test public void nightPathRunsAcrossMidnight() {
        float before = at("2027-01-10T23:59").path, after = at("2027-01-11T00:01").path;
        assertTrue(at("2027-01-11T00:01").night);
        assertEquals(before, after, .005f);
        assertTrue(after > before);
    }

    @Test public void everyDayOfTheFileDrawsSomething() {
        for (java.time.LocalDate d = java.time.LocalDate.of(2027, 1, 1); d.getYear() < 2032; d = d.plusDays(1)) {
            Scene s = Scene.at(d.atTime(20, 0).atZone(MUMBAI.zone), MUMBAI, H, false);
            assertTrue(d.toString(), s.big != null || !s.upcoming.isEmpty() || d.isAfter(java.time.LocalDate.of(2031, 12, 27)));
        }
        assertNotNull(at("2035-06-01T12:00").tithi);
    }

    @Test public void damagedFilesAreRefused() {
        for (String bad : new String[]{"", "<html>404</html>", file().substring(0, 600), file().replace("2027-04-07", "2027-14-07")}) {
            try { Holidays.parse(bad); fail("accepted " + bad.length()); } catch (IllegalArgumentException expected) { }
        }
    }
}

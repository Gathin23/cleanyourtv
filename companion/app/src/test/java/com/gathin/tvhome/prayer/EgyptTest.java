package com.gathin.tvhome.prayer;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;

/** Against the table published by Dar al-Ifta (December 2026) and by newspapers in summer time (July 2026). */
public class EgyptTest {
    private static Times cairo(LocalDate d) {
        return Times.of(d, 30.0626, 31.2497, "EG", "auto", false, new int[5]);
    }

    @Test
    public void withinAMinuteOfTheOfficialTable() throws Exception {
        int days = 0, exact = 0;
        try (BufferedReader r = new BufferedReader(new InputStreamReader(getClass().getResourceAsStream("/official-cairo.csv")))) {
            r.readLine();
            for (String l; (l = r.readLine()) != null; days++) {
                String[] f = l.split(",");
                LocalDate d = LocalDate.parse(f[0]);
                Times t = cairo(d);
                Instant[] ours = {t.at[0], t.sunrise, t.at[1], t.at[2], t.at[3], t.at[4]};
                for (int i = 0; i < 6; i++) {
                    int official = LocalTime.parse(f[i + 1]).toSecondOfDay() / 60;
                    int got = (int) ((ours[i].getEpochSecond() + Zones.cairo(ours[i]).getTotalSeconds()) / 60 - d.toEpochDay() * 1440);
                    assertTrue(l + " column " + i + " got " + got / 60 + ":" + got % 60, Math.abs(got - official) <= 1);
                    if (got == official) exact++;
                }
            }
        }
        assertEquals(42, days);
        assertTrue("exact " + exact, exact > 215);
    }

    /** Java's own rules know the present Egyptian law. */
    @Test
    public void egyptianSummerTime() {
        ZoneId java = ZoneId.of("Africa/Cairo");
        for (Instant t = Instant.parse("2023-01-01T00:00:00Z"); t.isBefore(Instant.parse("2037-01-01T00:00:00Z")); t = t.plusSeconds(3600))
            assertEquals(t.toString(), java.getRules().getOffset(t), Zones.cairo(t));
        assertEquals(ZoneOffset.ofHours(2), Zones.cairo(Instant.parse("2022-07-01T00:00:00Z")));
    }

    @Test
    public void everyEventOfAYearComesOnceAndInOrder() {
        boolean[] on = {true, true, true, true, true};
        Instant at = Instant.parse("2027-01-01T00:00:00Z"), end = Instant.parse("2028-01-01T00:00:00Z");
        int n = 0;
        while (true) {
            Plan p = Plan.next(at, at.atOffset(Zones.cairo(at)).toLocalDate(), EgyptTest::cairo, on, true);
            assertTrue(p.at.isAfter(at));
            assertTrue("gap at " + at, p.at.getEpochSecond() - at.getEpochSecond() < 11 * 3600);
            at = p.at;
            if (!at.isBefore(end)) break;
            n++;
        }
        assertEquals(365 * 10, n);
    }

    @Test
    public void switchedOffPrayersAreSkipped() {
        Instant now = Instant.parse("2026-12-26T00:00:00Z");
        Plan p = Plan.next(now, LocalDate.of(2026, 12, 26), EgyptTest::cairo, new boolean[]{false, true, false, false, false}, false);
        assertEquals(1, p.prayer);
        assertEquals("2026-12-26T09:56:00Z", p.at.toString());
        assertEquals(null, Plan.next(now, LocalDate.of(2026, 12, 26), EgyptTest::cairo, new boolean[5], true));
    }

    @Test
    public void adjustmentsHanafiAndRamadanInMakkah() {
        LocalDate d = LocalDate.of(2026, 12, 26);
        Times plain = cairo(d), moved = Times.of(d, 30.0626, 31.2497, "EG", "egypt", true, new int[]{2, 0, 0, -3, 0});
        assertEquals(120, moved.at[0].getEpochSecond() - plain.at[0].getEpochSecond());
        assertEquals(-180, moved.at[3].getEpochSecond() - plain.at[3].getEpochSecond());
        assertTrue(moved.at[2].getEpochSecond() - plain.at[2].getEpochSecond() > 30 * 60);
        Times ramadan = Times.of(LocalDate.of(2027, 2, 15), 21.42, 39.83, "SA", "auto", false, new int[5]);
        Times before = Times.of(LocalDate.of(2027, 1, 15), 21.42, 39.83, "SA", "auto", false, new int[5]);
        assertEquals(120 * 60, ramadan.at[4].getEpochSecond() - ramadan.at[3].getEpochSecond(), 60);
        assertEquals(90 * 60, before.at[4].getEpochSecond() - before.at[3].getEpochSecond(), 60);
    }

    /** Every city in the list has five times in order, in midsummer and midwinter. */
    @Test
    public void everyCityHasFiveTimes() throws Exception {
        for (String l : java.nio.file.Files.readAllLines(java.nio.file.Path.of("src/main/assets/cities.tsv"))) {
            String[] f = l.split("\t");
            ZoneId.of(f[4]);
            for (LocalDate d : new LocalDate[]{LocalDate.of(2027, 6, 21), LocalDate.of(2027, 12, 21)}) {
                Times t = Times.of(d, Double.parseDouble(f[2]), Double.parseDouble(f[3]), f[0], "auto", false, new int[5]);
                for (int i = 1; i < 5; i++) assertTrue(l + " " + d, t.at[i].isAfter(t.at[i - 1]));
            }
        }
    }
}

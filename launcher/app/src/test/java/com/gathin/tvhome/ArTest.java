package com.gathin.tvhome;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.time.LocalDate;

public class ArTest {
    @Test
    public void timesAndCountdowns() {
        assertEquals("٥:٠٥", Ar.time(5 * 60 + 5));
        assertEquals("١٢:٠٠", Ar.time(12 * 60));
        assertEquals("١٢:٣٠", Ar.time(30));
        assertEquals("٦:٢٥", Ar.time(18 * 60 + 25));
        assertEquals("بعد ساعتين و١٥ دقيقة", Ar.remaining(135));
        assertEquals("بعد ٧ ساعات و٣ دقائق", Ar.remaining(423));
        assertEquals("بعد ساعة", Ar.remaining(60));
        assertEquals("بعد دقيقتين", Ar.remaining(2));
        assertEquals("بعد ١١ ساعة ودقيقة", Ar.remaining(661));
    }

    @Test
    public void hijriDateAndCorrection() {
        LocalDate day = LocalDate.of(2026, 12, 26);
        assertEquals("١٧ رجب ١٤٤٨ هـ", Ar.hijri(day, 0));
        assertEquals("١٨ رجب ١٤٤٨ هـ", Ar.hijri(day, 1));
        assertEquals(44, Ar.daysToRamadan(day, 0));
        assertEquals(45, Ar.daysToRamadan(day, -1));
    }

    @Test
    public void ramadanCountsDownThenCountsItsDaysThenStartsAgain() {
        LocalDate first = LocalDate.of(2026, 12, 26).plusDays(44);
        assertEquals(1, Ar.daysToRamadan(first.minusDays(1), 0));
        assertEquals(0, Ar.daysToRamadan(first, 0));
        assertEquals(-28, Ar.daysToRamadan(first.plusDays(28), 0));
        int after = Ar.daysToRamadan(first.plusDays(31), 0);
        assertEquals(true, after > 300 && after < 330);
        assertEquals("يومًا", Ar.dayWord(44));
        assertEquals("أيام", Ar.dayWord(3));
        assertEquals("يومان", Ar.dayWord(2));
        assertEquals("يوم", Ar.dayWord(100));
        assertEquals("أيام", Ar.dayWord(310));
    }

    @Test
    public void nextPrayerAndPeriods() {
        Prayer p = Prayer.sample();
        assertEquals(0, p.next(0));
        assertEquals(1, p.next(p.at[0]));
        assertEquals(4, p.next(17 * 60 + 40));
        assertEquals(45, p.minutesToNext(17 * 60 + 40));
        assertEquals(0, p.next(23 * 60));
        assertEquals(6 * 60 + 15, p.minutesToNext(23 * 60));
        assertEquals("night", p.period(60));
        assertEquals("fajr", p.period(6 * 60));
        assertEquals("day", p.period(12 * 60));
        assertEquals("maghrib", p.period(17 * 60));
        assertEquals("night", p.period(18 * 60 + 25));
    }
}

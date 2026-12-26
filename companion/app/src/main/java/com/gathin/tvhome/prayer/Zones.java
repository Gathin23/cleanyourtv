package com.gathin.tvhome.prayer;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.temporal.TemporalAdjusters;

/**
 * The TV's own time zone, with Egypt's summer time put back. Egypt brought it back in 2023 (last Friday of April to the
 * last Thursday of October) and a TV whose zone data is older, like this one (tzdata 2022a), stays an hour behind.
 */
final class Zones {
    private Zones() {
    }

    static ZoneOffset offset(Instant at) {
        ZoneId zone = ZoneId.systemDefault();
        return egyptWithoutSummer(zone) ? cairo(at) : zone.getRules().getOffset(at);
    }

    static boolean egyptWithoutSummer(ZoneId zone) {
        return zone.getId().equals("Africa/Cairo")
                && zone.getRules().getOffset(Instant.parse("2027-07-15T00:00:00Z")).getTotalSeconds() == 2 * 3600;
    }

    static ZoneOffset cairo(Instant at) {
        int year = at.atOffset(ZoneOffset.ofHours(2)).getYear();
        Instant start = LocalDate.of(year, 4, 1).with(TemporalAdjusters.lastInMonth(DayOfWeek.FRIDAY))
                .atStartOfDay().toInstant(ZoneOffset.ofHours(2));
        Instant end = LocalDate.of(year, 10, 1).with(TemporalAdjusters.lastInMonth(DayOfWeek.THURSDAY))
                .plusDays(1).atStartOfDay().toInstant(ZoneOffset.ofHours(3));
        return ZoneOffset.ofHours(year >= 2023 && !at.isBefore(start) && at.isBefore(end) ? 3 : 2);
    }

    static LocalDate today(Instant now) {
        return now.atOffset(offset(now)).toLocalDate();
    }

    /** Minutes from the start of that day to this moment on the wall clock; over 1440 when Isha falls after midnight. */
    static int minutes(Instant at, LocalDate day) {
        java.time.LocalDateTime t = at.atOffset(offset(at)).toLocalDateTime();
        return (int) (t.toLocalDate().toEpochDay() - day.toEpochDay()) * 1440 + t.getHour() * 60 + t.getMinute();
    }
}

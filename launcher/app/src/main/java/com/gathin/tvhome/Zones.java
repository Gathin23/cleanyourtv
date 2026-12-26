package com.gathin.tvhome;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.temporal.TemporalAdjusters;
import java.util.TimeZone;

/**
 * Egypt brought summer time back in 2023, and a TV with older zone data stays an hour behind from April to October.
 * While that hour is missing, this app's own clock runs on UTC+3. The prayer companion has the same rule.
 */
final class Zones {
    private Zones() {
    }

    /** Called at every minute's redraw: the zone a TextClock should use, or null for the TV's own. */
    static String apply() {
        TimeZone.setDefault(null);   // the TV's setting again, in case it changed
        if (!missingHour(ZoneId.systemDefault(), Instant.now())) return null;
        TimeZone.setDefault(TimeZone.getTimeZone("Etc/GMT-3"));   // POSIX sign: UTC+3
        return "Etc/GMT-3";
    }

    static boolean missingHour(ZoneId zone, Instant now) {
        if (!zone.getId().equals("Africa/Cairo") || zone.getRules().getOffset(now).getTotalSeconds() != 2 * 3600) return false;
        int year = now.atOffset(ZoneOffset.ofHours(2)).getYear();
        Instant start = LocalDate.of(year, 4, 1).with(TemporalAdjusters.lastInMonth(DayOfWeek.FRIDAY))
                .atStartOfDay().toInstant(ZoneOffset.ofHours(2));
        Instant end = LocalDate.of(year, 10, 1).with(TemporalAdjusters.lastInMonth(DayOfWeek.THURSDAY))
                .plusDays(1).atStartOfDay().toInstant(ZoneOffset.ofHours(3));
        return year >= 2023 && !now.isBefore(start) && now.isBefore(end);
    }
}

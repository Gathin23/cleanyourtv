package com.gathin.tvhome.prayer;

import java.time.Instant;
import java.time.LocalDate;
import java.util.function.Function;

/** The next thing to show: a strip ten minutes before a prayer, or its adhan. */
final class Plan {
    static final int STRIP_MINUTES = 10;
    final boolean strip;
    final int prayer;
    /** When to act, and the prayer's own time. */
    final Instant at, time;

    private Plan(boolean strip, int prayer, Instant at, Instant time) {
        this.strip = strip;
        this.prayer = prayer;
        this.at = at;
        this.time = time;
    }

    /** The first event strictly after this moment, looking from the day before (an Isha past midnight) two days on. */
    static Plan next(Instant after, LocalDate today, Function<LocalDate, Times> times, boolean[] on, boolean strips) {
        Plan best = null;
        for (int d = -1; d <= 2; d++) {
            Times t = times.apply(today.plusDays(d));
            for (int i = 0; i < 5; i++) {
                if (!on[i]) continue;
                if (strips) best = earlier(best, new Plan(true, i, t.at[i].minusSeconds(STRIP_MINUTES * 60L), t.at[i]), after);
                best = earlier(best, new Plan(false, i, t.at[i], t.at[i]), after);
            }
        }
        return best;
    }

    private static Plan earlier(Plan best, Plan p, Instant after) {
        return p.at.isAfter(after) && (best == null || p.at.isBefore(best.at)) ? p : best;
    }
}

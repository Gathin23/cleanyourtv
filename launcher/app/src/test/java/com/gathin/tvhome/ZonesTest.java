package com.gathin.tvhome;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

import org.junit.Test;

import java.time.Instant;
import java.time.ZoneId;

public class ZonesTest {
    /** Java's zone data knows Egypt's summer time, so nothing is missing here; another UTC+2 zone is left alone. */
    @Test
    public void correctZoneDataIsLeftAlone() {
        for (Instant t = Instant.parse("2023-01-01T00:00:00Z"); t.isBefore(Instant.parse("2032-01-01T00:00:00Z")); t = t.plusSeconds(1800)) {
            assertFalse(t.toString(), Zones.missingHour(ZoneId.of("Africa/Cairo"), t));
            assertFalse(Zones.missingHour(ZoneId.of("Africa/Johannesburg"), t));
        }
    }

    @Test
    public void afterIshaTheNextPrayerIsTomorrowsFajr() {
        Prayer p = new Prayer(new int[]{316, 716, 883, 1022, 1105}, 409, 317, "", 0, false);
        assertEquals(316, p.shown(0, 1000));
        assertEquals(317, p.shown(0, 1105));
        assertEquals(317 + 1440 - 1110, p.minutesToNext(1110));
        assertEquals(6, p.minutesToNext(310));
    }
}

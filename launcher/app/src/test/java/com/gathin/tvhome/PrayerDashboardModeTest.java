package com.gathin.tvhome;

import static org.junit.Assert.assertEquals;
import org.junit.Test;

/** Theme input is deliberately narrow so a typo cannot hide the dashboard. */
public class PrayerDashboardModeTest {
    @Test public void acceptsCompactAndPill() {
        assertEquals("compact", Config.prayerDashboardMode("compact"));
        assertEquals("pill", Config.prayerDashboardMode(" PILL "));
    }

    @Test public void invalidInputKeepsFullDashboard() {
        assertEquals("full", Config.prayerDashboardMode(null));
        assertEquals("full", Config.prayerDashboardMode("hidden"));
    }

    @Test public void prayerCalcMethodValidation() {
        assertEquals("mwl", Config.prayerCalcMethod(null));
        assertEquals("mwl", Config.prayerCalcMethod("unknown"));
        assertEquals("isna", Config.prayerCalcMethod("ISNA"));
        assertEquals("egypt", Config.prayerCalcMethod("egypt"));
        assertEquals("makkah", Config.prayerCalcMethod("makkah"));
        assertEquals("karachi", Config.prayerCalcMethod("karachi"));
        assertEquals("tehran", Config.prayerCalcMethod("tehran"));
        assertEquals("uk", Config.prayerCalcMethod("uk"));
        assertEquals("uk14", Config.prayerCalcMethod("uk14"));
        assertEquals("uk14", Config.prayerCalcMethod("unified"));
    }

    @Test public void prayerMadhhabValidation() {
        assertEquals("shafi", Config.prayerMadhhab(null));
        assertEquals("shafi", Config.prayerMadhhab("maliki"));
        assertEquals("hanafi", Config.prayerMadhhab("HANAFI"));
        assertEquals("shafi", Config.prayerMadhhab("shafi"));
    }
}

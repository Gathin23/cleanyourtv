package com.gathin.tvhome;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.time.LocalDateTime;
import java.time.ZoneId;
import org.junit.Test;

public class AutoLaunchScheduleTest {

    private static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final String MYTV = "vn.mytvnet.b2cott";
    private static final String LAUNCHER = "com.gathin.tvhome";
    private static final String YOUTUBE = "com.google.android.youtube.tv";

    @Test
    public void isDueNowFiresWithinFiveMinuteCatchUpOncePerDay() {
        String dec14 = "2026-12-14";
        String dec15 = "2026-12-15";
        int target20h = 20 * 60;

        // Before target or after 5-minute window -> false
        assertFalse(AutoLaunchSchedule.isDueNow(true, MYTV, target20h - 1, target20h, dec14, null));
        assertTrue(AutoLaunchSchedule.isDueNow(true, MYTV, target20h, target20h, dec14, null));
        assertTrue(AutoLaunchSchedule.isDueNow(true, MYTV, target20h + 4, target20h, dec14, null));
        assertFalse(AutoLaunchSchedule.isDueNow(true, MYTV, target20h + 5, target20h, dec14, null));

        // Disabled, blank pkg, or already handled today -> false
        assertFalse(AutoLaunchSchedule.isDueNow(false, MYTV, target20h, target20h, dec14, null));
        assertFalse(AutoLaunchSchedule.isDueNow(true, "", target20h, target20h, dec14, null));
        assertFalse(AutoLaunchSchedule.isDueNow(true, null, target20h, target20h, dec14, null));
        assertFalse(AutoLaunchSchedule.isDueNow(true, MYTV, target20h + 1, target20h, dec14, dec14));

        // Fires again on the next day
        assertTrue(AutoLaunchSchedule.isDueNow(true, MYTV, target20h, target20h, dec15, dec14));

        // Clamped at midnight day rollover (does not spill into next date's todayKey)
        int lateTarget = 23 * 60 + 58; // 1438
        assertTrue(AutoLaunchSchedule.isDueNow(true, MYTV, 1439, lateTarget, dec14, null));
        assertFalse(AutoLaunchSchedule.isDueNow(true, MYTV, 1, lateTarget, dec15, dec14));
        assertFalse(AutoLaunchSchedule.isDueNow(true, MYTV, -1, 0, dec14, null));
    }

    @Test
    public void decideSelectsSkipLaunchOrCountdownBasedOnForeground() {
        assertEquals(
                AutoLaunchSchedule.Action.SKIP_ALREADY_ACTIVE,
                AutoLaunchSchedule.decide(MYTV, LAUNCHER, MYTV));

        assertEquals(
                AutoLaunchSchedule.Action.LAUNCH_IMMEDIATELY,
                AutoLaunchSchedule.decide(LAUNCHER, LAUNCHER, MYTV));
        assertEquals(
                AutoLaunchSchedule.Action.LAUNCH_IMMEDIATELY,
                AutoLaunchSchedule.decide("", LAUNCHER, MYTV));
        assertEquals(
                AutoLaunchSchedule.Action.LAUNCH_IMMEDIATELY,
                AutoLaunchSchedule.decide(null, LAUNCHER, MYTV));

        assertEquals(
                AutoLaunchSchedule.Action.SHOW_COUNTDOWN,
                AutoLaunchSchedule.decide(YOUTUBE, LAUNCHER, MYTV));
        assertEquals(
                AutoLaunchSchedule.Action.SHOW_COUNTDOWN,
                AutoLaunchSchedule.decide("com.tcl.browser", LAUNCHER, MYTV));
    }

    @Test
    public void nextTriggerEpochMsUsesTodayBeforeTargetAndTomorrowAtOrAfter() {
        int target20h = 20 * 60;

        LocalDateTime before = LocalDateTime.of(2026, 12, 14, 19, 59);
        long expectedToday = LocalDateTime.of(2026, 12, 14, 20, 0)
                .atZone(VN_ZONE).toInstant().toEpochMilli();
        assertEquals(expectedToday, AutoLaunchSchedule.nextTriggerEpochMs(before, target20h, VN_ZONE));

        LocalDateTime exact = LocalDateTime.of(2026, 12, 14, 20, 0);
        long expectedTomorrow = LocalDateTime.of(2026, 12, 15, 20, 0)
                .atZone(VN_ZONE).toInstant().toEpochMilli();
        assertEquals(expectedTomorrow, AutoLaunchSchedule.nextTriggerEpochMs(exact, target20h, VN_ZONE));

        LocalDateTime after = LocalDateTime.of(2026, 12, 14, 21, 15);
        assertEquals(expectedTomorrow, AutoLaunchSchedule.nextTriggerEpochMs(after, target20h, VN_ZONE));
    }
}

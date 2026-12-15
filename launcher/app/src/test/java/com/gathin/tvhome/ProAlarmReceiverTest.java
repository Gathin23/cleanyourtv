package com.gathin.tvhome;

import static org.junit.Assert.assertEquals;

import java.time.LocalDateTime;
import java.time.ZoneId;
import org.junit.Test;

public class ProAlarmReceiverTest {

    private static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    @Test
    public void earliestFutureMsPicksSmallestPositiveTimestampAfterNow() {
        long now = 1_000_000L;
        assertEquals(-1L, ProAlarmReceiver.earliestFutureMs(now));
        assertEquals(-1L, ProAlarmReceiver.earliestFutureMs(now, -1L, 0L, now, now - 500L));
        assertEquals(now + 200L, ProAlarmReceiver.earliestFutureMs(now, -1L, now + 500L, now + 200L, now));
    }

    @Test
    public void computeNextScheduleMsReturnsPinTransitionOnlyWhenEnabled() {
        LocalDateTime before = LocalDateTime.of(2026, 12, 15, 15, 45);
        long expected = LocalDateTime.of(2026, 12, 15, 16, 0)
                .atZone(VN_ZONE).toInstant().toEpochMilli();

        assertEquals(-1L, ProAlarmReceiver.computeNextScheduleMs(false, 960, 1020, before, VN_ZONE));
        assertEquals(expected, ProAlarmReceiver.computeNextScheduleMs(true, 960, 1020, before, VN_ZONE));
        assertEquals(-1L, ProAlarmReceiver.computeNextScheduleMs(true, 960, 960, before, VN_ZONE));
        assertEquals(-1L, ProAlarmReceiver.computeNextScheduleMs(true, 960, 1020, null, VN_ZONE));
    }

    @Test
    public void computeNextScheduleMsPicksEarliestOfPinAutoLaunchAndSleepTimer() {
        LocalDateTime now = LocalDateTime.of(2026, 12, 15, 19, 30);
        long nowMs = now.atZone(VN_ZONE).toInstant().toEpochMilli();
        long autoLaunch20hMs = LocalDateTime.of(2026, 12, 15, 20, 0)
                .atZone(VN_ZONE).toInstant().toEpochMilli();
        long pin21hMs = LocalDateTime.of(2026, 12, 15, 21, 0)
                .atZone(VN_ZONE).toInstant().toEpochMilli();
        long sleep15mMs = nowMs + 15 * 60_000L;

        // Auto-launch disabled or blank package is ignored
        assertEquals(-1L, ProAlarmReceiver.computeNextScheduleMs(
                false, 1260, 1320, false, 1200, "vn.mytvnet.b2cott", 0L, now, VN_ZONE));
        assertEquals(-1L, ProAlarmReceiver.computeNextScheduleMs(
                false, 1260, 1320, true, 1200, "   ", 0L, now, VN_ZONE));

        // Auto-launch enabled beats later PIN window
        assertEquals(autoLaunch20hMs, ProAlarmReceiver.computeNextScheduleMs(
                true, 1260, 1320, true, 1200, "vn.mytvnet.b2cott", 0L, now, VN_ZONE));

        // Active sleep timer earlier than 20:00 wins; expired sleep timer is ignored
        assertEquals(sleep15mMs, ProAlarmReceiver.computeNextScheduleMs(
                true, 1260, 1320, true, 1200, "vn.mytvnet.b2cott", sleep15mMs, now, VN_ZONE));
        assertEquals(autoLaunch20hMs, ProAlarmReceiver.computeNextScheduleMs(
                true, 1260, 1320, true, 1200, "vn.mytvnet.b2cott", nowMs, now, VN_ZONE));

        // Earlier PIN transition beats later auto-launch
        assertEquals(pin21hMs, ProAlarmReceiver.computeNextScheduleMs(
                true, 1260, 1320, true, 22 * 60, "vn.mytvnet.b2cott", 0L, now, VN_ZONE));
    }
}

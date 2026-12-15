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
}

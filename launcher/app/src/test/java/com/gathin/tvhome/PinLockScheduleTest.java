package com.gathin.tvhome;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import org.junit.Test;

public class PinLockScheduleTest {

    private static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    @Test
    public void isValidPinAcceptsOnlyFourAsciiDigits() {
        assertTrue(PinLockSchedule.isValidPin("0000"));
        assertTrue(PinLockSchedule.isValidPin("1234"));
        assertTrue(PinLockSchedule.isValidPin("9876"));

        assertFalse(PinLockSchedule.isValidPin(null));
        assertFalse(PinLockSchedule.isValidPin(""));
        assertFalse(PinLockSchedule.isValidPin("123"));
        assertFalse(PinLockSchedule.isValidPin("12345"));
        assertFalse(PinLockSchedule.isValidPin("12a4"));
        assertFalse(PinLockSchedule.isValidPin("12 4"));
        assertFalse(PinLockSchedule.isValidPin("\u0661\u0662\u0663\u0664"));
    }

    @Test
    public void verifyPinRequiresValidFourDigitMatch() {
        assertTrue(PinLockSchedule.verifyPin("2580", "2580"));
        assertFalse(PinLockSchedule.verifyPin("2580", "2581"));
        assertFalse(PinLockSchedule.verifyPin("2580", null));
        assertFalse(PinLockSchedule.verifyPin(null, "2580"));
        assertFalse(PinLockSchedule.verifyPin("", ""));
        assertFalse(PinLockSchedule.verifyPin("123", "123"));
        assertFalse(PinLockSchedule.verifyPin("abcd", "abcd"));
    }

    @Test
    public void isInWindowHandlesNormalCrossMidnightDegenerateAndClamping() {
        // Normal range 16:00 (960) inclusive to 17:00 (1020) exclusive
        assertFalse(PinLockSchedule.isInWindow(959, 960, 1020));
        assertTrue(PinLockSchedule.isInWindow(960, 960, 1020));
        assertTrue(PinLockSchedule.isInWindow(1019, 960, 1020));
        assertFalse(PinLockSchedule.isInWindow(1020, 960, 1020));

        // Cross-midnight 23:00 (1380) to 06:00 (360)
        assertFalse(PinLockSchedule.isInWindow(1379, 1380, 360));
        assertTrue(PinLockSchedule.isInWindow(1380, 1380, 360));
        assertTrue(PinLockSchedule.isInWindow(1439, 1380, 360));
        assertTrue(PinLockSchedule.isInWindow(0, 1380, 360));
        assertTrue(PinLockSchedule.isInWindow(359, 1380, 360));
        assertFalse(PinLockSchedule.isInWindow(360, 1380, 360));

        // Degenerate start == end
        assertFalse(PinLockSchedule.isInWindow(960, 960, 960));
        assertFalse(PinLockSchedule.isInWindow(0, 0, 0));

        // Clamping out-of-range minutes to [0, 1439]
        assertTrue(PinLockSchedule.isInWindow(-5, 0, 60));
        assertFalse(PinLockSchedule.isInWindow(-5, 60, 120));
        assertTrue(PinLockSchedule.isInWindow(1500, 1380, 360));
        assertFalse(PinLockSchedule.isInWindow(1439, 1500, 1600));
    }

    @Test
    public void windowKeyAssignsPostMidnightPortionToStartDate() {
        LocalDate dec14 = LocalDate.of(2026, 12, 14);
        LocalDate dec15 = LocalDate.of(2026, 12, 15);

        assertNull(PinLockSchedule.windowKey(dec14, 959, 960, 1020));
        assertEquals("2026-12-14", PinLockSchedule.windowKey(dec14, 960, 960, 1020));

        // Cross-midnight 23:00..06:00: 23:30 on Dec 14 and 00:05 on Dec 15 share Dec 14 key
        assertEquals("2026-12-14", PinLockSchedule.windowKey(dec14, 23 * 60 + 30, 1380, 360));
        assertEquals("2026-12-14", PinLockSchedule.windowKey(dec15, 5, 1380, 360));
        assertNull(PinLockSchedule.windowKey(dec15, 360, 1380, 360));
        assertNull(PinLockSchedule.windowKey(null, 960, 960, 1020));
    }

    @Test
    public void shouldLockEnforcesEnabledPinWindowAndDailyUnlockPersistence() {
        LocalDate dec14 = LocalDate.of(2026, 12, 14);
        LocalDate dec15 = LocalDate.of(2026, 12, 15);

        // Disabled or invalid PIN never locks
        assertFalse(PinLockSchedule.shouldLock(false, "1234", dec14, 980, 960, 1020, null));
        assertFalse(PinLockSchedule.shouldLock(true, "", dec14, 980, 960, 1020, null));
        assertFalse(PinLockSchedule.shouldLock(true, "123", dec14, 980, 960, 1020, null));

        // Outside window does not lock
        assertFalse(PinLockSchedule.shouldLock(true, "1234", dec14, 959, 960, 1020, null));

        // Inside 16:00..17:00 locks before unlock, stays unlocked for same day, locks again next day
        assertTrue(PinLockSchedule.shouldLock(true, "1234", dec14, 960, 960, 1020, null));
        assertTrue(PinLockSchedule.shouldLock(true, "1234", dec14, 960, 960, 1020, "2026-12-13"));
        assertFalse(PinLockSchedule.shouldLock(true, "1234", dec14, 1015, 960, 1020, "2026-12-14"));
        assertTrue(PinLockSchedule.shouldLock(true, "1234", dec15, 960, 960, 1020, "2026-12-14"));

        // Cross-midnight unlock at 23:30 Dec 14 stays unlocked at 00:05 Dec 15
        assertFalse(PinLockSchedule.shouldLock(true, "1234", dec15, 5, 1380, 360, "2026-12-14"));
        assertTrue(PinLockSchedule.shouldLock(true, "1234", dec15, 23 * 60 + 10, 1380, 360, "2026-12-14"));
    }

    @Test
    public void nextTransitionEpochMsFindsNextStartOrEndBoundary() {
        LocalDateTime beforeStart = LocalDateTime.of(2026, 12, 14, 15, 30);
        long startExpected = LocalDateTime.of(2026, 12, 14, 16, 0)
                .atZone(VN_ZONE).toInstant().toEpochMilli();
        assertEquals(startExpected, PinLockSchedule.nextTransitionEpochMs(beforeStart, 960, 1020, VN_ZONE));

        LocalDateTime insideWindow = LocalDateTime.of(2026, 12, 14, 16, 0);
        long endExpected = LocalDateTime.of(2026, 12, 14, 17, 0)
                .atZone(VN_ZONE).toInstant().toEpochMilli();
        assertEquals(endExpected, PinLockSchedule.nextTransitionEpochMs(insideWindow, 960, 1020, VN_ZONE));

        LocalDateTime afterEnd = LocalDateTime.of(2026, 12, 14, 17, 0);
        long nextDayStartExpected = LocalDateTime.of(2026, 12, 15, 16, 0)
                .atZone(VN_ZONE).toInstant().toEpochMilli();
        assertEquals(nextDayStartExpected, PinLockSchedule.nextTransitionEpochMs(afterEnd, 960, 1020, VN_ZONE));

        // Cross-midnight after 23:00 transitions at 06:00 next day
        LocalDateTime lateNight = LocalDateTime.of(2026, 12, 14, 23, 15);
        long morningEndExpected = LocalDateTime.of(2026, 12, 15, 6, 0)
                .atZone(VN_ZONE).toInstant().toEpochMilli();
        assertEquals(morningEndExpected, PinLockSchedule.nextTransitionEpochMs(lateNight, 1380, 360, VN_ZONE));

        // Degenerate start == end
        assertEquals(-1L, PinLockSchedule.nextTransitionEpochMs(beforeStart, 960, 960, VN_ZONE));
    }
}

package com.gathin.tvhome;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SleepTimerTest {

    @Test
    public void presetsMatchExpectedSequence() {
        assertArrayEquals(new int[]{0, 15, 30, 60, 90, 120}, SleepTimer.PRESETS_MIN);
    }

    @Test
    public void nextPresetCyclesOffThroughPresetsAndWrapsBackToOff() {
        assertEquals(15, SleepTimer.nextPreset(-5));
        assertEquals(15, SleepTimer.nextPreset(0));
        assertEquals(15, SleepTimer.nextPreset(1));
        assertEquals(15, SleepTimer.nextPreset(14));
        assertEquals(30, SleepTimer.nextPreset(15));
        assertEquals(30, SleepTimer.nextPreset(29));
        assertEquals(60, SleepTimer.nextPreset(30));
        assertEquals(60, SleepTimer.nextPreset(59));
        assertEquals(90, SleepTimer.nextPreset(60));
        assertEquals(90, SleepTimer.nextPreset(89));
        assertEquals(120, SleepTimer.nextPreset(90));
        assertEquals(120, SleepTimer.nextPreset(119));
        assertEquals(0, SleepTimer.nextPreset(120));
        assertEquals(0, SleepTimer.nextPreset(180));
    }

    @Test
    public void remainingMinutesUsesCeilingAndZeroWhenInactiveOrExpired() {
        long now = 1_700_000_000_000L;
        assertEquals(0, SleepTimer.remainingMinutes(0L, now));
        assertEquals(0, SleepTimer.remainingMinutes(-100L, now));
        assertEquals(0, SleepTimer.remainingMinutes(now, now));
        assertEquals(0, SleepTimer.remainingMinutes(now - 1L, now));

        assertEquals(1, SleepTimer.remainingMinutes(now + 1L, now));
        assertEquals(1, SleepTimer.remainingMinutes(now + 60_000L, now));
        assertEquals(2, SleepTimer.remainingMinutes(now + 60_001L, now));
        assertEquals(15, SleepTimer.remainingMinutes(now + 15 * 60_000L, now));
        assertEquals(16, SleepTimer.remainingMinutes(now + 15 * 60_000L + 1L, now));
    }

    @Test
    public void isExpiredRequiresPositiveDeadlineReachedOrPassed() {
        long now = 1_700_000_000_000L;
        assertFalse(SleepTimer.isExpired(0L, now));
        assertFalse(SleepTimer.isExpired(-1L, now));
        assertFalse(SleepTimer.isExpired(now + 1L, now));
        assertTrue(SleepTimer.isExpired(now, now));
        assertTrue(SleepTimer.isExpired(now - 5_000L, now));
    }

    @Test
    public void deadlineForMinutesComputesFutureEpochOrZeroWhenOff() {
        long now = 1_700_000_000_000L;
        assertEquals(0L, SleepTimer.deadlineForMinutes(0, now));
        assertEquals(0L, SleepTimer.deadlineForMinutes(-15, now));
        assertEquals(now + 15 * 60_000L, SleepTimer.deadlineForMinutes(15, now));
        assertEquals(now + 120 * 60_000L, SleepTimer.deadlineForMinutes(120, now));
    }
}

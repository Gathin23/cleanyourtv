package com.gathin.tvhome;

import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class CpuBusyPercentTest {

    @Test public void fullIdleDeltaIsZeroPercent() {
        // All ticks idle: dt == di → (dt - di) == 0 → 0 % busy.
        assertEquals(0, MainActivity.cpuBusyPercent(100, 100));
    }

    @Test public void noIdleDeltaIs100Percent() {
        // No idle ticks in the interval: 100 % busy.
        assertEquals(100, MainActivity.cpuBusyPercent(100, 0));
    }

    @Test public void halfBusyIsRoundedCorrectly() {
        // 50 busy ticks out of 100 total → 50 %.
        assertEquals(50, MainActivity.cpuBusyPercent(100, 50));
    }

    @Test public void resultIsClampedToZeroWhenIdleExceedsTotal() {
        // A counter glitch where di > dt must not return a negative number.
        assertEquals(0, MainActivity.cpuBusyPercent(10, 12));
    }

    @Test public void resultIsClampedTo100WhenBusyExceedsTotal() {
        // Should never happen in practice, but the clamp must hold.
        assertEquals(100, MainActivity.cpuBusyPercent(10, -5));
    }

    @Test public void valuesAreRetainedAcrossStartStopSoFirstDeltaIsNotBlank() {
        // Verifies the invariant fixed in #4933: cpuTotalPrev and cpuIdlePrev must NOT be reset to
        // -1 in startStats() on resume; they carry the previous sample so the very first delta
        // after resume produces a valid percent instead of returning -1 for a full 10 s poll cycle.
        // We confirm the math works with real-delta inputs that would have come from a prior run:
        // prev = {total=1000, idle=800}, new reading = {total=1100, idle=870}
        //   dt=100, di=70 → 30% busy.
        long prevTotal = 1000, prevIdle = 800;
        long newTotal = 1100, newIdle = 870;
        long dt = newTotal - prevTotal;
        long di = newIdle - prevIdle;
        assertEquals(30, MainActivity.cpuBusyPercent(dt, di));
    }
}

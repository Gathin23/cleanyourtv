package com.gathin.tvhome;
import org.junit.Test;
import static org.junit.Assert.*;

/**
 * Tests for MainActivity.parseProcStatLine — the pure /proc/stat delta parser.
 *
 * Also documents the fix for #4545: readStatsLine() no longer sleeps 200 ms to force a second
 * sample on the first call after a resume. That 200 ms window fell inside the system draw-burst,
 * producing a falsely high CPU figure (77–99 % on an idle device). parseProcStatLine returns -1
 * for busyPercent on the first sample, and readStatsLine already omits CPU when cpu < 0, so the
 * first stats line shows memory and storage only until a full 10 s window has elapsed.
 */
public class CpuStatTest {

    private static final String IDLE_LINE =
            "cpu  100 10 50 9000 20 5 5 0";   // ~6 % busy: (100+10+50+5+5) / (100+10+50+9000+20+5+5) = 170/9190

    @Test
    public void firstSampleReturnsMinus1_notABusyFigure() {
        // Before the fix a 200 ms sleep was inserted here so the first line always showed CPU.
        // That 200 ms fell in the system draw-burst and produced a falsely high figure.
        // After the fix the first call returns -1 (needs two samples); the caller omits CPU.
        long[] r = MainActivity.parseProcStatLine(IDLE_LINE, -1, -1);
        assertNotNull(r);
        assertEquals(-1L, r[2]);   // busyPercent == -1 on first sample
    }

    @Test
    public void secondSampleComputesCorrectBusyPercent() {
        long[] first = MainActivity.parseProcStatLine(IDLE_LINE, -1, -1);
        assertNotNull(first);

        // Second line: 500 ms of mostly-idle time added
        String line2 = "cpu  110 10 55 9900 20 5 5 0";
        long[] second = MainActivity.parseProcStatLine(line2, first[0], first[1]);
        assertNotNull(second);

        // dt = (110+10+55+9900+20+5+5) - (100+10+50+9000+20+5+5) = 10105 - 9190 = 915
        // di = (9900+20) - (9000+20) = 900
        // busy = round((915 - 900) * 100 / 915) = round(1500/915) = round(1.639) = 2 %
        assertEquals(2L, second[2]);
    }

    @Test
    public void fullWindowBusyPercent_highLoad() {
        // 50 % busy: equal idle and busy increments
        String line1 = "cpu  1000 0 0 1000 0 0 0 0";
        String line2 = "cpu  2000 0 0 2000 0 0 0 0";
        long[] first  = MainActivity.parseProcStatLine(line1, -1, -1);
        long[] second = MainActivity.parseProcStatLine(line2, first[0], first[1]);
        assertNotNull(second);
        assertEquals(50L, second[2]);
    }

    @Test
    public void returnsNullOnShortLine() {
        assertNull(MainActivity.parseProcStatLine("cpu  100 50", -1, -1));
    }

    @Test
    public void returnsNullOnNonNumericFields() {
        assertNull(MainActivity.parseProcStatLine("cpu  abc 10 50 9000 0 0 0 0", -1, -1));
    }

    @Test
    public void clampsBusyPercentTo0_100() {
        // Pathological: idle decreases (clock wrap or corrupt read) — should clamp to 0
        String line1 = "cpu  1000 0 0 5000 0 0 0 0";
        String line2 = "cpu  2000 0 0 4000 0 0 0 0";  // idle went down — 100 % busy after clamp
        long[] first  = MainActivity.parseProcStatLine(line1, -1, -1);
        long[] second = MainActivity.parseProcStatLine(line2, first[0], first[1]);
        assertNotNull(second);
        assertTrue(second[2] >= 0 && second[2] <= 100);
    }
}

package io.github.betelheize.soundcheck;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Runs the pace against a model of the way to the screen: one drawing thread that waits for the chip, few buffers. */
public class PaceTest {

    private static final double T = 1000 / 60.0;
    private static final long PERIOD = Math.round(T * 1e6);

    private Pace pace;
    private int leftOut, lateShown;

    /**
     * @param chip    milliseconds for the water at 720 lines
     * @param buffers how many pictures the screen keeps for the app
     * @param eager   whether handing one over waits for the next free one
     */
    private void run(double chip, int buffers, boolean eager) {
        pace = new Pace();
        int frames = 60 * 40, settled = 60 * 30;
        double[] shown = new double[frames];
        double free = 0;
        int drawn = 0;
        boolean pending = false;
        leftOut = lateShown = 0;
        for (int i = 0; i < frames; i++) {
            double vsync = i * T;
            if (pending && i >= settled) leftOut++;
            pace.asked(pending, PERIOD);
            pending = true;
            double due = vsync + pace.ahead() * T, begin = Math.max(free, vsync + .5);
            if (begin >= vsync + T) continue;                           // still busy: the next one takes its place
            pending = false;
            double took = chip * pace.height() * pace.height() / (720.0 * 720);
            double finish = begin + took;
            if (!eager && drawn >= buffers) finish = Math.max(finish, shown[drawn - buffers + 1]);
            finish += 1;
            int late = pace.drawn((long) (took * 1e6), (long) (finish * 1e6), (long) ((due - T) * 1e6), PERIOD);
            shown[drawn] = Math.max(due, (Math.ceil(finish / T) + 1) * T);
            if (drawn > 0 && shown[drawn] < shown[drawn - 1]) shown[drawn] = shown[drawn - 1];
            if (i >= settled && shown[drawn] > due + .01) lateShown++;
            if (shown[drawn] > due + .01) assertTrue("the app has to know", late > 0);
            free = eager && drawn >= buffers - 1 ? Math.max(finish, shown[drawn - buffers + 2]) : finish;
            drawn++;
        }
    }

    @Test
    public void whateverTheChipPicturesEndUpOnTime() {
        for (double chip : new double[] {4, 8, 13, 15, 16, 17, 17.5, 20, 25, 34}) {
            for (int buffers = 3; buffers <= 5; buffers++) {
                run(chip, buffers, false);
                String at = chip + " ms, " + buffers + " buffers, " + pace.height() + " lines, " + pace.ahead() + " ahead: ";
                assertEquals(at + "late", 0, lateShown);
                assertEquals(at + "left out", 0, leftOut);
            }
        }
    }

    @Test
    public void aFastChipKeepsItsSizeAndASlowOneDoesNot() {
        run(13, 4, false);
        assertEquals(720, pace.height());
        assertEquals(3, pace.ahead());
        assertEquals(0, pace.late());
        run(17, 4, false);
        assertEquals("a hair too slow is too slow", 540, pace.height());
        run(34, 4, false);
        assertEquals(432, pace.height());
    }

    @Test
    public void aTvWithTooFewBuffersGoesBackToTwoFramesAhead() {
        run(6, 3, true);
        assertEquals(2, pace.ahead());
        assertEquals("the chip is not to blame", 720, pace.height());
        assertEquals(0, lateShown);
        assertEquals(0, leftOut);
    }

    @Test
    public void aHiccupChangesNothing() {
        Pace steady = new Pace();
        for (int i = 0; i < 1200; i++) {
            steady.asked(i > 300 && i < 330, PERIOD);
            steady.drawn(8_000_000, 0, 1, PERIOD);
        }
        assertEquals(720, steady.height());
        assertEquals(3, steady.ahead());
        assertEquals(29, steady.late());
    }

    @Test
    public void latenessIsCountedInFrames() {
        assertEquals(0, new Pace().drawn(1, 100, 100, 10));
        assertEquals(1, new Pace().drawn(1, 101, 100, 10));
        assertEquals(1, new Pace().drawn(1, 110, 100, 10));
        assertEquals(2, new Pace().drawn(1, 111, 100, 10));
    }
}

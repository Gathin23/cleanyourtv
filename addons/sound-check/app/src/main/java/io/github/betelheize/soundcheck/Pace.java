package io.github.betelheize.soundcheck;

/**
 * Whether pictures get to the screen in time, judged by when the graphics chip has finished them, and what to do if
 * not. Pictures are drawn three frames ahead, so that a slow one has a frame to spare. A TV that has no picture buffer
 * free for that goes back to two; one that draws too slowly gets smaller water.
 */
final class Pace {

    static final int[] HEIGHTS = {720, 540, 432};
    /** Judged every two seconds or so; more late pictures than this, twice running, are not just a hiccup. */
    static final int LOOK = 120, FEW = 3;

    private int size, ahead = 3, asked, lateHere, late, drawn, poor;
    private long work;

    synchronized int height() {
        return HEIGHTS[size];
    }

    /** How many frames before its moment a picture is begun. */
    synchronized int ahead() {
        return ahead;
    }

    /** All the pictures so far that were left out or finished too late. */
    synchronized int late() {
        return late;
    }

    /** A picture is asked for. Left out: the one before was not even begun. */
    synchronized void asked(boolean leftOut, long period) {
        if (leftOut) count();
        if (++asked < LOOK) return;
        poor = lateHere > FEW ? poor + 1 : 0;
        if (poor == 2) {
            poor = 0;
            boolean quick = drawn == 0 || work / drawn < period * 6 / 10;
            if (quick && ahead == 3) ahead = 2;                           // it waits for a buffer, not for the chip
            else if (size < HEIGHTS.length - 1) size++;
        }
        asked = lateHere = drawn = 0;
        work = 0;
    }

    /**
     * A picture is finished.
     *
     * @param took     how long the chip worked on the water
     * @param deadline when it had to be finished to be shown at its moment
     * @return by how many frames it is shown late
     */
    synchronized int drawn(long took, long finished, long deadline, long period) {
        work += took;
        drawn++;
        if (finished <= deadline) return 0;
        count();
        return (int) ((finished - deadline + period - 1) / period);
    }

    private void count() {
        late++;
        lateHere++;
    }
}

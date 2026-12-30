package io.github.betelheize.soundcheck;

/** One drop, fixed before it starts to fall: when it is seen to land and which frame of the stream rings. */
final class Strike {

    /** The least time between the plan and the picture of the strike. */
    static final long LEAD = 900 * AudioClock.MS;

    final long picture, audio, frame;
    final int shift;
    /** How well the moment of its ring is known, and whether the TV reported it elsewhere. */
    volatile Timing.Trust trust = Timing.Trust.STEADY;
    volatile boolean misplaced;
    /** When the screen first showed it landed, as far as the app can tell; 0 before, -1 if it falls unseen. */
    volatile long shown;

    private Strike(long picture, long audio, long frame, int shift) {
        this.picture = picture;
        this.audio = audio;
        this.frame = frame;
        this.shift = shift;
    }

    /**
     * @param wanted    the earliest moment the picture of the strike may show
     * @param now       the moment of planning
     * @param grid      a moment at which the screen shows a new frame, and the time between two of them
     * @param firstFree the first frame of the stream that can still be written
     */
    static Strike plan(long wanted, long now, int shift, long grid, long period, AudioClock clock, long firstFree) {
        long offset = shift * AudioClock.MS;
        long picture = snap(Math.max(wanted, now + LEAD), grid, period);
        long frame = clock.frameAt(picture + offset);
        if (frame < firstFree) {                    // too late for this sound: the whole drop falls later, picture too
            picture = snap(picture + clock.nanosOf(firstFree - frame), grid, period);
            frame = clock.frameAt(picture + offset);
        }
        return new Strike(picture, picture + offset, frame, shift);
    }

    /** The same drop with its ring at another shift. */
    Strike moved(int to, int rate) {
        Strike strike = new Strike(picture, picture + to * AudioClock.MS, frame + (long) (to - shift) * rate / 1000, to);
        strike.trust = trust;
        strike.shown = shown;
        return strike;
    }

    /** Whether both the picture and the sound of it have begun by now. */
    boolean over(long now) {
        return now >= Math.max(picture, audio);
    }

    /** The first moment at or after the wanted one that a frame is shown. */
    static long snap(long wanted, long grid, long period) {
        return grid - Math.floorDiv(grid - wanted, period) * period;
    }
}

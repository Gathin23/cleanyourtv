package io.github.betelheize.soundcheck;

/** How far one press of Left or Right moves the sound. */
final class Nudge {

    static final int LIMIT = 400;
    static final int STEP = 10;

    private Nudge() { }

    /** Milliseconds for the nth repeat of a held key; 0 is the press itself. */
    static int step(int repeat) {
        return repeat < 8 ? STEP : repeat < 20 ? 2 * STEP : 4 * STEP;
    }

    /** The new shift, never past the limit. Direction is -1 for earlier and +1 for later. */
    static int move(int shift, int direction, int repeat) {
        return Math.max(-LIMIT, Math.min(LIMIT, shift + direction * step(repeat)));
    }
}

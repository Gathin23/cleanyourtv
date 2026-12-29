package io.github.betelheize.soundcheck;

/**
 * What a shift means. The shift is how much later (+) or earlier (-) the app played the sound than the picture when
 * the two seemed together. A TV whose sound is late needs it played early, so the TV's own lateness is minus the shift.
 *
 * <p>The limits come from the average detectability thresholds of Recommendation ITU-R BT.1359-1 (1998): sound 45 ms
 * ahead of the picture, or 125 ms behind it. (It writes ahead as positive; here late is positive.) They are not evenly
 * spread: their middle is sound 40 ms late. So a viewer may well place the bell that much late on a faultless TV, which
 * then looks as if its sound were 40 ms early. "Early" is therefore said only for what is left after those 40 ms; on
 * the late side they can only hide some lateness, so there the plain threshold is the careful one.
 */
enum LipSync {
    TOGETHER, AS_USUAL, SLIGHTLY_LATE, SLIGHTLY_EARLY, LATE, EARLY;

    static final int NOTICED_EARLY = 45, NOTICED_LATE = 125;
    /** Where the middle of what goes unnoticed lies. */
    static final int USUAL = (NOTICED_LATE - NOTICED_EARLY) / 2;
    /** Two presses either way is as fine as anybody answers here. */
    static final int SAME = 20;

    static double lateness(double shift) {
        return shift == 0 ? 0 : -shift;
    }

    static LipSync of(double lateness) {
        if (Math.abs(lateness) <= SAME) return TOGETHER;
        if (lateness > 0) return lateness > NOTICED_LATE ? LATE : SLIGHTLY_LATE;
        return -lateness <= USUAL + SAME ? AS_USUAL : -lateness > USUAL + NOTICED_EARLY ? EARLY : SLIGHTLY_EARLY;
    }

    /** Nothing in this answer points at the TV. */
    static boolean fine(double lateness) {
        return lateness <= SAME && lateness >= -USUAL - SAME;
    }

    /** The size shown to the viewer, to the nearest press. */
    static int shown(double lateness) {
        return (int) Math.round(Math.abs(lateness) / Nudge.STEP) * Nudge.STEP;
    }
}

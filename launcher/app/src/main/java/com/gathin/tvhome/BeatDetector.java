package com.gathin.tvhome;

/**
 * Finds beats by their attack: the bass, and a little the treble, going up within a few hundredths of a second, as a
 * share of how loud this music gets. That catches hard, fast kicks whose bass hardly lets go in between, as in hardcore
 * and techno, where looking for loud moments finds nothing, and leaves the quiet of a breakdown alone. Tuned on
 * recordings of both. Fed with short looks at the sound, some ninety a second.
 */
final class BeatDetector {
    private static final float LOOK_BACK_S = 0.055f;
    private static final float GAP_S = 0.1f;
    /** How long an attack goes on getting stronger after it was noticed. */
    private static final float GROW_S = 0.05f;
    private static final float REMEMBER_S = 30f;
    private static final float TREBLE = 0.25f;
    private static final float LEAST = 0.2f;
    private static final float SHARE_OF_USUAL = 0.45f;
    private static final int PAST = 16;

    /** Above 1 fewer beats, below it more. */
    volatile float strictness = 1f;
    /** How hard the last beat hits, 0 to 1; grows for a moment after it. */
    volatile float strength;
    private final float[] pastLow = new float[PAST];
    private final float[] pastHigh = new float[PAST];
    private final float[] pastDt = new float[PAST];
    private int at;
    private int filled;
    private float lowPeak = 0.01f;
    private float highPeak = 0.02f;
    /** What the attacks of this music usually come to. */
    private float usual = 0.5f;
    private float best;
    private float since = 1f;
    private boolean armed = true;
    private boolean counted = true;

    /** low and high are the level of the bass and of the rest, 0 to 1, over a look of some twenty milliseconds. */
    boolean update(float low, float high, float dt) {
        float forget = (float) Math.exp(-dt / REMEMBER_S);
        lowPeak = Math.max(lowPeak * forget, Math.max(low, 0.01f));
        highPeak = Math.max(highPeak * forget, Math.max(high, 0.02f));
        float leastLow = low;
        float leastHigh = high;
        float back = dt;
        for (int k = 1; k <= filled && back <= LOOK_BACK_S; k++) {
            int i = Math.floorMod(at - k, PAST);
            leastLow = Math.min(leastLow, pastLow[i]);
            leastHigh = Math.min(leastHigh, pastHigh[i]);
            back += pastDt[i];
        }
        pastLow[at] = low;
        pastHigh[at] = high;
        pastDt[at] = dt;
        at = (at + 1) % PAST;
        filled = Math.min(PAST, filled + 1);

        float attack = (low - leastLow) / lowPeak + TREBLE * (high - leastHigh) / highPeak;
        usual = Math.max(0.2f, usual * (float) Math.exp(-dt / 12f));
        float need = strictness * Math.max(LEAST, SHARE_OF_USUAL * usual);
        since += dt;
        if (attack < need * 0.5f) armed = true;
        boolean beat = armed && attack > need && since > GAP_S;
        if (beat) {
            armed = false;
            counted = false;
            since = 0;
            best = 0;
            strength = 0;
        }
        if (since < GROW_S) {
            best = Math.max(best, attack);
            // Against the usual attack, and less where the music is quiet anyway.
            float loud = Math.min(1f, 1.3f * Math.max(low / lowPeak, 0.6f * high / highPeak));
            strength = Math.max(strength, Math.min(1f, best / (1.1f * usual)) * (0.35f + 0.65f * loud));
        } else if (!counted) {
            counted = true;
            usual += (best - usual) * 0.12f;
        }
        return beat;
    }
}

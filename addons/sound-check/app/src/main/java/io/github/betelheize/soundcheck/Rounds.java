package io.github.betelheize.soundcheck;

import java.util.Random;

/** The two rounds of "together": one starts with the sound clearly early, one clearly late, in random order. */
final class Rounds {

    static final int NEAREST = 200, FARTHEST = 320;
    static final int APART = 80;

    private final int[] start = new int[2];
    private final int[] answer = new int[2];
    private int round, shift;
    private Strike newest, older;                      // of this round only
    private Timing.Trust trust = Timing.Trust.STEADY;

    Rounds(Random random) {
        int sign = random.nextBoolean() ? 1 : -1;
        for (int i = 0; i < 2; i++) {
            int steps = (FARTHEST - NEAREST) / Nudge.STEP + 1;
            start[i] = sign * (NEAREST + Nudge.STEP * random.nextInt(steps));
            sign = -sign;
        }
        shift = start[0];
    }

    int shift() {
        return shift;
    }

    int round() {
        return round;
    }

    boolean over() {
        return round == 2;
    }

    void nudge(int direction, int repeat) {
        if (!over()) shift = Nudge.move(shift, direction, repeat);
    }

    void planned(Strike strike) {
        older = newest;
        newest = strike;
    }

    /** The newest drop now rings at another moment, or the one on its way has passed into this round. */
    void moved(Strike strike) {
        newest = strike;
    }

    /** The last drop of this round that has been both seen and heard by now, or null. */
    Strike heard(long now) {
        return newest != null && newest.over(now) ? newest : older != null && older.over(now) ? older : null;
    }

    /** An answer has to be about a drop that rang with the sound where it is now. */
    boolean canAccept(long now) {
        Strike heard = heard(now);
        return !over() && heard != null && heard.shift == shift;
    }

    /** The viewer says they land together, about a drop timed this well. */
    void accept(Timing.Trust how) {
        if (over()) return;
        if (how.compareTo(trust) > 0) trust = how;
        answer[round++] = shift;
        newest = older = null;
        if (!over()) shift = start[round];
    }

    /** How well the answers are timed: as the worse of the two. */
    Timing.Trust trust() {
        return trust;
    }

    /** Both answers are where their round began: perhaps nothing was heard at all. */
    boolean untouched() {
        return answer[0] == start[0] && answer[1] == start[1];
    }

    int answer(int which) {
        return answer[which];
    }

    int apart() {
        return Math.abs(answer[0] - answer[1]);
    }

    boolean sure() {
        return apart() <= APART;
    }

    double meanShift() {
        return (answer[0] + answer[1]) / 2.0;
    }

    /** An answer at the end of the range: the real place may be farther out. */
    boolean atEdge() {
        return Math.abs(answer[0]) == Nudge.LIMIT || Math.abs(answer[1]) == Nudge.LIMIT;
    }
}

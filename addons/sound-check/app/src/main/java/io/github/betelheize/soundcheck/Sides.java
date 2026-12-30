package io.github.betelheize.soundcheck;

import java.util.Random;

/** Eight unseen drops, what the viewer heard, and what the two together say. */
final class Sides {

    static final int LEFT = 0, MIDDLE = 1, RIGHT = 2, NOTHING = 3;

    enum Verdict { RIGHT_WAY, SWAPPED, SAME, LEFT_SILENT, RIGHT_SILENT, MIDDLE_SILENT, ALL_SILENT, UNCLEAR }

    private final int[] played = {LEFT, LEFT, LEFT, RIGHT, RIGHT, RIGHT, MIDDLE, MIDDLE};
    private final int[] heard = new int[played.length];
    private int count;

    Sides(Random random) {
        for (int i = played.length - 1; i > 0; i--) {
            int j = random.nextInt(i + 1);
            int swap = played[i];
            played[i] = played[j];
            played[j] = swap;
        }
    }

    int size() {
        return played.length;
    }

    /** How many are answered, which is also the index of the drop being played. */
    int count() {
        return count;
    }

    boolean over() {
        return count == played.length;
    }

    int played(int which) {
        return played[which];
    }

    void answer(int what) {
        if (!over()) heard[count++] = what;
    }

    Verdict verdict() {
        int[][] n = new int[3][4];
        for (int i = 0; i < count; i++) n[played[i]][heard[i]]++;
        return verdict(n);
    }

    /** n[where it was played][where it was heard]: 3 drops left, 2 in the middle, 3 right. */
    static Verdict verdict(int[][] n) {
        int silent = n[LEFT][NOTHING] + n[MIDDLE][NOTHING] + n[RIGHT][NOTHING];
        if (silent >= 7) return Verdict.ALL_SILENT;
        if (n[LEFT][LEFT] + n[RIGHT][RIGHT] >= 5) {
            // Each side alone is heard and both at once are not: they cancel each other out.
            return n[MIDDLE][NOTHING] == 2 ? Verdict.MIDDLE_SILENT : Verdict.RIGHT_WAY;
        }
        // Nobody is sent to swap cables on a slip: guessing gets five of six right once in nine, all six once in 64.
        if (n[LEFT][RIGHT] + n[RIGHT][LEFT] == 6) return n[MIDDLE][NOTHING] == 2 ? Verdict.UNCLEAR : Verdict.SWAPPED;
        if (n[LEFT][MIDDLE] + n[MIDDLE][MIDDLE] + n[RIGHT][MIDDLE] >= 7) return Verdict.SAME;
        // A side is called silent only if nothing at all seemed to come from there.
        if (n[LEFT][NOTHING] == 3 && n[RIGHT][NOTHING] <= 1 && n[MIDDLE][LEFT] + n[RIGHT][LEFT] == 0) return Verdict.LEFT_SILENT;
        if (n[RIGHT][NOTHING] == 3 && n[LEFT][NOTHING] <= 1 && n[MIDDLE][RIGHT] + n[LEFT][RIGHT] == 0) return Verdict.RIGHT_SILENT;
        return Verdict.UNCLEAR;
    }
}

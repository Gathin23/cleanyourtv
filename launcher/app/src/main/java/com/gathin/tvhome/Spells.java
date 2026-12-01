package com.gathin.tvhome;

import java.util.Random;

/** What makes the machine strange for a while: one or two of these at a time, in and out slowly, seldom none. No GL in here. */
final class Spells {
    static final int TWIST = 0;
    static final int CURL = 1;
    static final int MIRROR = 2;
    static final int ADRIFT = 3;
    static final int MELT = 4;
    static final int ECHO = 5;
    static final int EYE = 6;
    static final int HEADS = 7;
    static final int BACK = 8;
    static final int TUMBLE = 9;
    static final int COUNT = 10;
    private static final float FADE_S = 2.2f;

    /** How much there is of each, 0 to 1. */
    final float[] much = new float[COUNT];
    /** How many times it is mirrored round the middle; 1 is left and right. */
    int folds = 1;

    private final Random random;
    private final int[] on = {-1, -1};
    private final float[] left = new float[2];
    private int turn;

    Spells(Random random) {
        this.random = random;
        left[0] = 2f;
        left[1] = 9f;
    }

    void update(float dt, boolean hurry) {
        float by = hurry ? dt * 2.5f : dt;
        for (int k = 0; k < 2; k++) {
            left[k] -= by;
            if (left[k] > 0f) continue;
            if (on[k] >= 0 && random.nextInt(k == 0 ? 4 : 2) == 0 && !hurry) {
                on[k] = -1;
                left[k] = Scene.lasting(random, 6f);
                continue;
            }
            int next;
            if (hurry) {
                next = turn++ % COUNT;
                if (next == on[1 - k]) next = turn++ % COUNT;
            } else {
                do next = random.nextInt(COUNT); while (next == on[0] || next == on[1]);
            }
            on[k] = next;
            // Not while it can be seen to jump.
            if (next == MIRROR && much[MIRROR] < 0.02f) folds = random.nextInt(3) == 0 ? 1 : 2 + random.nextInt(3);
            left[k] = Scene.lasting(random, next == BACK ? 8f : 15f);
        }
        for (int s = 0; s < COUNT; s++) {
            float way = s == on[0] || s == on[1] ? by : -by;
            much[s] = Math.max(0f, Math.min(1f, much[s] + way / FADE_S));
        }
    }

    float of(int spell) {
        return Scene.ease(much[spell]);
    }
}

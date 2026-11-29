package com.gathin.tvhome;

import java.util.Random;

/**
 * When the numbers come and go: slowly in behind the main picture, then up to be the picture themselves for a good
 * while, back down behind it, and out. Now and then they stay in the background the whole time.
 */
final class NumberShow {
    /** How strongly they show while behind the main picture. */
    static final float BEHIND = 0.4f;
    private static final float FADE_S = 16f;
    private static final float RISE_S = 16f;
    private static final float MAIN_MIN_S = 60f;
    private static final float MAIN_MAX_S = 100f;
    private static final int ONLY_BEHIND_EVERY = 4;

    private final Random random;
    private final boolean always;
    /** 0 waiting, 1 fading in behind, 2 behind, 3 rising, 4 main, 5 sinking, 6 behind again, 7 fading out. */
    private int phase;
    private float left;
    private float length;
    private boolean onlyBehind;

    NumberShow(boolean always, Random random) {
        this.always = always;
        this.random = random;
        if (always) enter(4);
        else {
            phase = 0;
            length = left = 20f + random.nextFloat() * 25f;
        }
    }

    /** Returns true when a new show starts. */
    boolean update(float dt) {
        if (always) return false;
        left -= dt;
        if (left > 0) return false;
        if (phase == 0) onlyBehind = random.nextInt(ONLY_BEHIND_EVERY) == 0;
        enter(phase == 2 && onlyBehind ? 7 : (phase + 1) % 8);
        return phase == 1;
    }

    private void enter(int next) {
        phase = next;
        switch (next) {
            case 0: length = 50f + random.nextFloat() * 60f; break;
            case 2: length = onlyBehind ? 25f + random.nextFloat() * 25f : 8f + random.nextFloat() * 8f; break;
            case 3: case 5: length = RISE_S; break;
            case 4: length = MAIN_MIN_S + random.nextFloat() * (MAIN_MAX_S - MAIN_MIN_S); break;
            case 6: length = 6f + random.nextFloat() * 8f; break;
            default: length = FADE_S; break;
        }
        left = length;
    }

    boolean showing() {
        return phase != 0;
    }

    /** 0 to 1: how strongly the numbers show. */
    float numbers() {
        float t = through();
        switch (phase) {
            case 0: return 0f;
            case 1: return BEHIND * t;
            case 3: return BEHIND + (1 - BEHIND) * t;
            case 4: return 1f;
            case 5: return 1 - (1 - BEHIND) * t;
            case 7: return BEHIND * (1 - t);
            default: return BEHIND;
        }
    }

    /** 0 to 1: how strongly the main picture shows over them. */
    float picture() {
        float t = through();
        return phase == 3 ? 1 - t : phase == 4 ? 0f : phase == 5 ? t : 1f;
    }

    private float through() {
        float t = Math.max(0f, Math.min(1f, 1f - left / length));
        return t * t * (3f - 2f * t);
    }
}

package com.gathin.tvhome;

import java.util.Random;

/**
 * When the numbers and the fractals come and go, one at a time: slowly in, for a good while the picture themselves, and
 * slowly out. The numbers also spend some time behind the main picture, now and then all of it; the fractals are too
 * busy for that and go straight up.
 */
final class SceneShow {
    static final int NONE = 0;
    static final int NUMBERS = 1;
    static final int FRACTALS = 2;
    /** How strongly a scene shows while behind the main picture. */
    private static final float[] BEHIND = {0f, 0.4f, 0.1f};
    private static final float FADE_S = 16f;
    private static final float MAIN_MIN_S = 60f;
    private static final float MAIN_MAX_S = 100f;
    private static final int ONLY_BEHIND_EVERY = 4;
    private static final int[] WEIGHTS = {0, 1, 3, 8, 8};

    private final Random random;
    /** How often each comes up, as VisualizerOptions has it. */
    private final int numbers;
    private final int fractals;
    private final boolean always;
    private int scene = NONE;
    /** 0 waiting, 1 fading in behind, 2 behind, 3 rising, 4 main, 5 sinking, 6 behind again, 7 fading out. */
    private int phase;
    private float left;
    private float length;
    private boolean onlyBehind;

    /** A scene that is the only one stays up all the time, the numbers before the fractals. */
    SceneShow(int numbers, int fractals, Random random) {
        this.numbers = numbers;
        this.fractals = fractals;
        this.random = random;
        always = numbers == VisualizerOptions.ONLY || fractals == VisualizerOptions.ONLY;
        if (always) {
            scene = numbers == VisualizerOptions.ONLY ? NUMBERS : FRACTALS;
            enter(4);
        } else {
            length = left = (20f + random.nextFloat() * 25f) * pause();
        }
    }

    /** Returns true when a new show starts. */
    boolean update(float dt) {
        if (always) return false;
        left -= dt;
        if (left > 0) return false;
        if (phase == 0) {
            // With both, they take turns more often than not.
            if (numbers == 0 || fractals == 0) scene = numbers != 0 ? NUMBERS : FRACTALS;
            else if (numbers == fractals && scene != NONE && random.nextInt(4) != 0) scene = 3 - scene;
            else scene = random.nextInt(WEIGHTS[numbers] + WEIGHTS[fractals]) < WEIGHTS[numbers] ? NUMBERS : FRACTALS;
            onlyBehind = scene == NUMBERS && random.nextInt(ONLY_BEHIND_EVERY) == 0;
        }
        enter(phase == 2 && onlyBehind ? 7 : (phase + 1) % 8);
        return phase == 1;
    }

    private void enter(int next) {
        phase = next;
        boolean brief = scene == FRACTALS;
        switch (next) {
            case 0: length = (40f + random.nextFloat() * 50f) * pause(); break;
            case 2: length = onlyBehind ? 25f + random.nextFloat() * 25f : brief ? 0.1f : 8f + random.nextFloat() * 8f; break;
            case 4: length = MAIN_MIN_S + random.nextFloat() * (MAIN_MAX_S - MAIN_MIN_S); break;
            case 6: length = brief ? 0.1f : 6f + random.nextFloat() * 8f; break;
            default: length = brief && (next == 1 || next == 7) ? 5f : FADE_S; break;
        }
        left = length;
    }

    private float pause() {
        int most = Math.max(numbers, fractals);
        return most == VisualizerOptions.RARELY ? 3f : most == VisualizerOptions.OFTEN ? 0.35f : 1f;
    }

    int scene() {
        return scene;
    }

    boolean showing() {
        return phase != 0;
    }

    /** 0 to 1: how strongly the scene shows. */
    float strength() {
        float t = through();
        float behind = BEHIND[scene];
        switch (phase) {
            case 0: return 0f;
            case 1: return behind * t;
            case 3: return behind + (1 - behind) * t;
            case 4: return 1f;
            case 5: return 1 - (1 - behind) * t;
            case 7: return behind * (1 - t);
            default: return behind;
        }
    }

    /** 0 to 1: how strongly the main picture shows over it. */
    float picture() {
        float t = through();
        return phase == 3 ? 1 - t : phase == 4 ? 0f : phase == 5 ? t : 1f;
    }

    private float through() {
        float t = Math.max(0f, Math.min(1f, 1f - left / length));
        return t * t * (3f - 2f * t);
    }
}

package com.gathin.tvhome;

import java.util.Random;

/**
 * When the scenes come and go, one at a time and in turn: slowly in, for a good while the picture themselves, and slowly
 * out. Some also spend time behind the main picture, now and then all of it; the others go straight up.
 */
final class SceneShow {
    static final int NONE = 0;
    static final int NUMBERS = 1;
    static final int FRACTALS = 2;
    static final int WORMHOLE = 3;
    static final int WAVES = 4;
    static final int GALAXY = 5;
    static final int LASERS = 6;
    static final int COUNT = 7;
    /** The setting for how often a scene comes up. */
    static final int[] OPTION = {-1, VisualizerOptions.NUMBERS, VisualizerOptions.FRACTALS, VisualizerOptions.WORMHOLE,
            VisualizerOptions.WAVES, VisualizerOptions.GALAXY, VisualizerOptions.LASERS};
    /** How strongly a scene shows while behind the main picture; those under a fifth only pass by there. */
    private static final float[] BEHIND = {0f, 0.4f, 0.1f, 0.1f, 0.1f, 0.4f, 0.1f};
    private static final float LEAST_BEHIND = 0.2f;
    private static final float FADE_S = 16f;
    private static final float BRIEF_FADE_S = 5f;
    private static final float BRIEF_RISE_S = 8f;
    private static final float MAIN_MIN_S = 55f;
    private static final float MAIN_MAX_S = 90f;
    private static final int ONLY_BEHIND_EVERY = 4;
    private static final int[] WEIGHTS = {0, 1, 3, 8, 8};

    private final Random random;
    /** By scene, how often it comes up, as VisualizerOptions has it. */
    private final int[] often;
    private final boolean always;
    private final int most;
    private int scene = NONE;
    /** 0 waiting, 1 fading in behind, 2 behind, 3 rising, 4 main, 5 sinking, 6 behind again, 7 fading out. */
    private int phase;
    private float left;
    private float length;
    private boolean onlyBehind;

    /** often by scene. One that is the only one stays up all the time; several such share the time. */
    SceneShow(int[] often, Random random) {
        this.often = often.clone();
        this.random = random;
        int only = 0;
        int max = 0;
        for (int s = 1; s < COUNT; s++) {
            if (often[s] == VisualizerOptions.ONLY) only++;
            max = Math.max(max, often[s]);
        }
        most = max;
        if (only > 0) {
            for (int s = 1; s < COUNT; s++) if (often[s] != VisualizerOptions.ONLY) this.often[s] = 0;
        }
        always = only == 1;
        if (always) {
            for (int s = 1; s < COUNT; s++) if (often[s] == VisualizerOptions.ONLY) scene = s;
            enter(4);
        } else {
            length = left = (15f + random.nextFloat() * 25f) * pause();
        }
    }

    /** Returns true when a new show starts. */
    boolean update(float dt) {
        if (always) return false;
        left -= dt;
        if (left > 0) return false;
        if (phase == 0) {
            scene = pick();
            onlyBehind = BEHIND[scene] >= LEAST_BEHIND && most != VisualizerOptions.ONLY && random.nextInt(ONLY_BEHIND_EVERY) == 0;
        }
        enter(phase == 2 && onlyBehind ? 7 : (phase + 1) % 8);
        return phase == 1;
    }

    /** By how often each should come, and not the one that was just there while there are others. */
    private int pick() {
        int total = 0;
        for (int s = 1; s < COUNT; s++) if (s != scene) total += WEIGHTS[often[s]];
        if (total == 0) return scene;
        int n = random.nextInt(total);
        for (int s = 1; s < COUNT; s++) {
            if (s == scene) continue;
            n -= WEIGHTS[often[s]];
            if (n < 0) return s;
        }
        return scene;
    }

    private void enter(int next) {
        phase = next;
        boolean brief = BEHIND[scene] < LEAST_BEHIND;
        switch (next) {
            case 0: length = (40f + random.nextFloat() * 50f) * pause(); break;
            case 2: length = onlyBehind ? 25f + random.nextFloat() * 25f : brief ? 0.1f : 8f + random.nextFloat() * 8f; break;
            case 4: length = MAIN_MIN_S + random.nextFloat() * (MAIN_MAX_S - MAIN_MIN_S); break;
            case 6: length = brief ? 0.1f : 6f + random.nextFloat() * 8f; break;
            case 3: case 5: length = brief ? BRIEF_RISE_S : FADE_S; break;
            default: length = brief ? BRIEF_FADE_S : FADE_S; break;
        }
        left = length;
    }

    /** How long to wait between shows, by the one that comes most often. */
    private float pause() {
        return most == VisualizerOptions.RARELY ? 3f : most == VisualizerOptions.OFTEN ? 0.35f
                : most == VisualizerOptions.ONLY ? 0.02f : 1f;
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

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
    static final int INK = 7;
    static final int NETWORK = 8;
    static final int LAVA = 9;
    static final int MACHINE = 10;
    static final int COUNT = 11;
    /** The setting for how often a scene comes up. */
    static final int[] OPTION = {-1, VisualizerOptions.NUMBERS, VisualizerOptions.FRACTALS, VisualizerOptions.WORMHOLE,
            VisualizerOptions.WAVES, VisualizerOptions.GALAXY, VisualizerOptions.LASERS,
            VisualizerOptions.INK, VisualizerOptions.NETWORK, VisualizerOptions.LAVA, VisualizerOptions.MACHINE};
    /** How strongly a scene shows while behind the main picture; those under a fifth only pass by there. */
    private static final float[] BEHIND = {0f, 0.4f, 0.1f, 0.1f, 0.1f, 0.4f, 0.1f, 0.1f, 0.35f, 0.1f, 0.1f};
    private static final float LEAST_BEHIND = 0.2f;
    private static final float FADE_S = 16f;
    private static final float BRIEF_FADE_S = 5f;
    private static final float BRIEF_RISE_S = 8f;
    /** How long one is the picture itself, at least and at most, by STAY, and how the time between them goes along. */
    private static final float[][] STAYS = {{15f, 30f, 0.3f}, {30f, 55f, 0.6f}, {55f, 90f, 1f}, {90f, 150f, 1.5f}};
    private static final int USUAL = 2;
    /** Long, short, next to none. */
    private static final float[] FADES = {1f, 0.3f, 0.03f};
    private static final float CHAIN = 0.45f;
    private static final int ONLY_BEHIND_EVERY = 4;
    private static final int[] WEIGHTS = {0, 1, 3, 8, 8};

    private final Random random;
    /** By scene, how often it comes up, as VisualizerOptions has it. */
    private final int[] often;
    private final boolean together;
    /** The main picture never leaves, and there is always a scene under it. */
    private final boolean chaos;
    private final int fade;
    private final float[] stay;
    /** Scenes may follow each other, and the time between them differs more. */
    private final boolean mixed;
    private final boolean always;
    /** Only these scenes, but the main picture comes over them now and then. */
    private final boolean shapesJoin;
    private final boolean single;
    private final int most;
    private int scene = NONE;
    /** The last few, the latest first. */
    private final int[] recent = new int[3];
    /** 0 waiting, 1 fading in behind, 2 behind, 3 rising, 4 main, 5 sinking, 6 behind again, 7 fading out,
     *  8 going for another scene, 9 coming after one, 10 coming as another goes. */
    private int phase;
    private int from = NONE;
    private float left;
    private float length;
    private boolean onlyBehind;

    /**
     * often by scene; together lets scenes be behind and cross over with the main picture, without it one goes before the
     * other comes; fade is how long that takes, as VisualizerOptions has it. One that is the only one stays up all the time; several such share the time.
     */
    SceneShow(int[] often, int together, int fade, boolean mixed, Random random) {
        this(often, together, fade, mixed, USUAL, random);
    }

    SceneShow(int[] often, int together, int fade, boolean mixed, int stay, Random random) {
        this.stay = STAYS[stay];
        this.often = often.clone();
        this.together = together != VisualizerOptions.APART;
        chaos = together == VisualizerOptions.ALWAYS;
        this.fade = fade;
        this.mixed = mixed;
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
        shapesJoin = only > 0 && this.together && !chaos;
        single = only == 1;
        always = single && !shapesJoin;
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
        if (phase == 6 && shapesJoin && single) {
            // It was there all along.
            enter(3);
            return false;
        }
        if (phase == 4 && another()) {
            if (!chaos) {
                from = scene;
                scene = take();
                onlyBehind = false;
                enter(10);
                return true;
            }
            enter(8);
            return false;
        }
        // The only one there is stays.
        if (phase == 4 && chaos) {
            enter(4);
            return false;
        }
        if (phase == 8) {
            scene = take();
            onlyBehind = false;
            enter(9);
            return true;
        }
        if (phase >= 9) {
            enter(4);
            return false;
        }
        if (phase == 0) {
            scene = take();
            onlyBehind = behind() >= LEAST_BEHIND && most != VisualizerOptions.ONLY && !chaos && random.nextInt(ONLY_BEHIND_EVERY) == 0;
        }
        enter(phase == 2 && onlyBehind ? 7 : (phase + 1) % 8);
        return phase == 1;
    }

    /** Whether another scene comes straight after this one. */
    private boolean another() {
        return (chaos || (most == VisualizerOptions.ONLY && !shapesJoin) || (mixed || shapesJoin) && random.nextFloat() < CHAIN) && pick() != scene;
    }

    /** By how often each should come, and not one of the last few while there are others. */
    private int pick() {
        int on = 0;
        for (int s = 1; s < COUNT; s++) if (often[s] != 0) on++;
        // At least two to choose from, where there are that many.
        int avoid = Math.min(recent.length, Math.max(Math.min(1, on - 1), on - 2));
        int total = 0;
        for (int s = 1; s < COUNT; s++) if (!wasRecent(s, avoid)) total += WEIGHTS[often[s]];
        if (total == 0) return scene;
        int n = random.nextInt(total);
        for (int s = 1; s < COUNT; s++) {
            if (wasRecent(s, avoid)) continue;
            n -= WEIGHTS[often[s]];
            if (n < 0) return s;
        }
        return scene;
    }

    private boolean wasRecent(int s, int avoid) {
        for (int k = 0; k < avoid; k++) if (recent[k] == s) return true;
        return false;
    }

    /** The next scene, remembered. */
    private int take() {
        int s = pick();
        System.arraycopy(recent, 0, recent, 1, recent.length - 1);
        recent[0] = s;
        return s;
    }

    private void enter(int next) {
        phase = next;
        boolean brief = behind() < LEAST_BEHIND;
        if (next >= 8) {
            length = left = FADES[fade] * (next == 10 ? BRIEF_RISE_S : BRIEF_RISE_S / 2);
            return;
        }
        if (next == 3 || next == 5) {
            length = FADES[fade] * (brief ? BRIEF_RISE_S : FADE_S);
            left = length;
            return;
        }
        if (!together && next != 0 && next != 4) {
            // Straight from the one to the other.
            length = left = 0.01f;
            return;
        }
        switch (next) {
            case 0: length = (40f + random.nextFloat() * 50f) * pause(); break;
            case 2: length = onlyBehind ? 25f + random.nextFloat() * 25f : brief ? 0.1f : 8f + random.nextFloat() * 8f; break;
            case 4: length = stay[0] + random.nextFloat() * (stay[1] - stay[0]); break;
            case 6: length = shapesJoin ? 18f + random.nextFloat() * 25f : brief ? 0.1f : 6f + random.nextFloat() * 8f; break;
            default: length = FADES[fade] * (brief ? BRIEF_FADE_S : FADE_S); break;
        }
        left = length;
    }

    /** How long to wait between shows, by the one that comes most often. */
    private float pause() {
        if (chaos) return 0.03f;
        float differs = mixed ? 0.2f + 1.6f * random.nextFloat() : 1f;
        return stay[2] * differs * (most == VisualizerOptions.RARELY ? 3f : most == VisualizerOptions.OFTEN ? 0.35f
                : most == VisualizerOptions.ONLY ? 0.02f : 1f);
    }

    private float behind() {
        return !together ? 0f : shapesJoin ? Math.max(0.4f, BEHIND[scene]) : BEHIND[scene];
    }

    int scene() {
        return scene;
    }

    /** The scene that goes as this one comes, or NONE, and how strongly it still shows. */
    int leaving() {
        return phase == 10 ? from : NONE;
    }

    float leavingStrength() {
        return phase == 10 ? 1f - through() : 0f;
    }

    boolean showing() {
        return phase != 0;
    }

    /** 0 to 1: how strongly the scene shows. */
    float strength() {
        float t = through();
        if (phase == 8) return 1f - t;
        if (phase == 9 || phase == 10) return t;
        float behind = behind();
        // Apart, the scene has the second half of the way in and the first of the way out.
        if (!together) t = phase == 5 ? half(progress() * 2f) : half(progress() * 2f - 1f);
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
        if (chaos) return 1f;
        if (phase >= 8) return 0f;
        if (!together) t = phase == 5 ? half(progress() * 2f - 1f) : half(progress() * 2f);
        return phase == 3 ? 1 - t : phase == 4 ? 0f : phase == 5 ? t : 1f;
    }

    private float progress() {
        return Math.max(0f, Math.min(1f, 1f - left / length));
    }

    private float through() {
        return half(progress());
    }

    private static float half(float x) {
        float t = Math.max(0f, Math.min(1f, x));
        return t * t * (3f - 2f * t);
    }
}

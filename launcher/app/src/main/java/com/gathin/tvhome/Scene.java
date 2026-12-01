package com.gathin.tvhome;

/** An effect that takes the place of the ambience picture for a while. Everything runs on the GL thread. */
abstract class Scene {
    /** What the music is doing, and the colours of the moment. */
    static final class Music {
        float[] bands;
        float[] wave;
        float energy;
        float bass;
        float punch;
        boolean beat;
        float strength;
        /** How much faster than the clock update()'s dt goes. */
        float speed = 1f;
        /** On show in the settings: through all its versions, quickly and in order. */
        boolean hurry;
        /** Two colours that go together and stand out from each other, r, g, b. */
        final float[] color = new float[3];
        final float[] color2 = new float[3];

        /** The level at a place in the spectrum, 0 for the lowest to 1 for the highest. */
        float at(float place) {
            float x = Math.max(0f, Math.min(1f, place)) * (bands.length - 1);
            int i = Math.min(bands.length - 2, (int) x);
            float v = bands[i] + (bands[i + 1] - bands[i]) * (x - i);
            return v * v;
        }
    }

    /** How much faster than usual the versions change when there is a hurry, and how much faster they turn into each other. */
    static final float HURRY = 3.5f;
    static final float HURRY_MORPH = 2.2f;

    abstract void init(int width, int height);

    abstract void release();

    /** It comes up again. */
    void restart() {}

    abstract void update(Music m, float dt);

    /** Into the bound buffer, which holds the last frame dimmed by wipe(), or into one of its own, see texture(). */
    abstract void draw(Music m, int w, int h, boolean lite);

    /** How much of the last frame goes before the next: 1 all of it. 0 for a scene that sees to it itself. */
    float wipe() {
        return 0.5f;
    }

    /** The buffer of its own that it draws into, or 0. */
    int texture() {
        return 0;
    }

    /** Fewer pixels, for a GPU that cannot keep up. Returns false when there are none to spare. */
    boolean smaller() {
        return false;
    }

    /** How long a version is to last: mostly about as long as usual, now and then much shorter or longer. */
    static float lasting(java.util.Random random, float usual) {
        return usual * Math.max(0.4f, Math.min(2.4f, (float) Math.exp(0.55 * random.nextGaussian())));
    }

    static float mix(float a, float b, float t) {
        return a + (b - a) * t;
    }

    static float ease(float t) {
        float x = Math.max(0f, Math.min(1f, t));
        return x * x * (3f - 2f * x);
    }

    /** The share of the way to a target covered in dt, for a time constant in seconds. */
    static float rate(float dt, float seconds) {
        return 1f - (float) Math.exp(-dt / seconds);
    }
}

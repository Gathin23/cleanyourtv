package io.github.betelheize.soundcheck;

import java.util.Arrays;
import java.util.Random;

/**
 * Everything that glows, as a function of the moment a frame is shown and of nothing else: a frame that is dropped
 * or late cannot move a strike. {@link #at} fills the arrays the shader reads and allocates nothing.
 */
final class Light {

    static final float FOCAL = 1, DEPTH = 3.889f;     // as in water.frag
    static final float SIDE = 1.65f;                   // how far left and right of the middle the side drops land
    /** The time a drop is in sight. Shorter than {@link Strike#LEAD}: a drop never falls before its sound is planned. */
    static final long FALL = 850 * AudioClock.MS;
    static final int RINGS = 4, THREADS = 14, SWELLS = 5;

    static final float[] GOLD = {1f, .66f, .30f}, MOON = {.38f, .72f, 1f}, PALE = {1f, .86f, .66f};

    private static final float TOP = 3.0f;
    private static final float CROWN = .46f;
    private static final float[] SWELL_SPEED = {.42f, .61f, .83f, 1.1f, 1.37f};

    final float[] phase = new float[SWELLS];
    final float[] drop = new float[4];
    final float[] ring = new float[4 * RINGS];
    final float[] tint = new float[3 * RINGS];
    final float[] crown = new float[4 * THREADS];
    final float[] flash = new float[4];
    final float[] arrow = new float[4];
    final float[] pool = {0, DEPTH, 0};
    float night = 1;

    private final long[] ringAt = new long[RINGS];
    private final float[] ringX = new float[RINGS];
    private final float[] ringLight = new float[RINGS];
    private final float[] threadTurn = new float[THREADS];
    private final float[] threadTall = new float[THREADS];
    private final long[] glintAt = new long[4];
    private final float[] arrowGoal = new float[4];
    private final float[] arrowLight = new float[4];
    private int nextRing, dropRing;
    private long dropAt = Long.MAX_VALUE, dropGone, before, half;
    private float dropX, nightGoal = 1, poolGoal;
    private boolean calm;

    Light() {
        Random random = new Random(11);
        for (int i = 0; i < THREADS; i++) {
            threadTurn[i] = (float) (2 * Math.PI * (i + .55 * (random.nextFloat() - .5)) / THREADS);
            threadTall[i] = .55f + .45f * random.nextFloat();
        }
        for (int i = 0; i < SWELLS; i++) phase[i] = 1.3f * i;
        clear();
        Arrays.fill(glintAt, Long.MIN_VALUE / 2);
    }

    /** With the system's animations off the swell stands still; drops and rings are the test and go on. */
    void calm(boolean on) {
        calm = on;
    }

    /**
     * The time between two frames. A frame shows whatever is due nearest to it: the moment of a strike is worked out
     * long before, so the frame meant for it may come a hair early, and must not leave the landing to the next one.
     */
    void frames(long period) {
        half = period / 2;
    }

    void clear() {
        Arrays.fill(ringLight, 0);
        dropAt = Long.MAX_VALUE;
    }

    /** A drop that lands at this moment, and the ring it makes. */
    void fall(long strike, float x) {
        if (dropAt != Long.MAX_VALUE && !landed(dropAt, before)) ringLight[dropRing] = 0;   // it never got there
        dropAt = strike;
        dropGone = 0;
        dropX = x;
        dropRing = nextRing;
        ring(strike, x, 1, GOLD);
    }

    /** Takes back a drop that is still falling: it goes out in the air. */
    void forget() {
        if (dropAt == Long.MAX_VALUE || landed(dropAt, before)) return;
        ringLight[dropRing] = 0;
        dropGone = before;
    }

    private boolean landed(long at, long now) {
        return now >= at - half;
    }

    private float age(long at, long now) {
        return now < at && landed(at, now) ? 0 : (now - at) / 1e9f;
    }

    void ring(long at, float x, float strength, float[] colour) {
        int i = nextRing;
        nextRing = (nextRing + 1) % RINGS;
        ringAt[i] = at;
        ringX[i] = x;
        ringLight[i] = strength;
        System.arraycopy(colour, 0, tint, 3 * i, 3);
    }

    void night(float goal) {
        nightGoal = goal;
    }

    void pool(float x, float strength) {
        pool[0] = x;
        poolGoal = strength;
    }

    void arrows(float left, float right, float up, float down) {
        arrowGoal[0] = left;
        arrowGoal[1] = right;
        arrowGoal[2] = up;
        arrowGoal[3] = down;
    }

    void glint(int which, long now) {
        glintAt[which] = now;
    }

    /** The height of a drop so many seconds before it lands: at rest at the top, fastest at the water. */
    static float height(float toGo) {
        float u = 1 - toGo / (FALL / 1e9f);
        return u <= 0 ? TOP : u >= 1 ? 0 : TOP * (1 - u * u);
    }

    /** The moment the light is at. */
    long now() {
        return before;
    }

    void at(long now) {
        float dt = before == 0 ? 1 : Math.max(0, Math.min(1, (now - before) / 1e9f));
        before = now;
        float soon = 1 - (float) Math.exp(-dt * 5);
        night += (nightGoal - night) * soon;
        pool[2] += (poolGoal - pool[2]) * soon;
        if (!calm) {
            for (int i = 0; i < SWELLS; i++) phase[i] = (phase[i] + dt * SWELL_SPEED[i]) % (float) (2 * Math.PI);
        }
        for (int i = 0; i < 4; i++) {
            arrowLight[i] += (arrowGoal[i] - arrowLight[i]) * soon;
            arrow[i] = arrowLight[i] + glow(i, now);
        }
        for (int i = 0; i < RINGS; i++) {
            float age = age(ringAt[i], now);
            boolean on = ringLight[i] > 0 && age >= 0 && age < 3.4f;
            ring[4 * i] = ringX[i];
            ring[4 * i + 1] = DEPTH;
            ring[4 * i + 2] = on ? age : 0;
            ring[4 * i + 3] = on ? ringLight[i] : 0;
        }
        drop(dropAt == Long.MAX_VALUE ? -9 : age(dropAt, now));
        if (dropGone == 0) return;
        drop[3] *= Math.max(0, 1 - (now - dropGone) / 1.5e8f);
        flash[2] = flash[3] = 0;
    }

    private float glow(int i, long now) {
        float age = (now - glintAt[i]) / 1e9f;
        return age < 0 || age > 1 ? 0 : 1.5f * (float) Math.exp(-age * 7);
    }

    /** Age is the time since the drop landed, below zero while it falls. */
    private void drop(float age) {
        float fall = FALL / 1e9f;
        drop[0] = dropX;
        drop[1] = height(-age);
        boolean falling = age < 0 && age > -fall;
        float speed = falling ? 1 + age / fall : 0;
        drop[2] = .012f + .16f * speed * speed;
        drop[3] = falling ? Math.min(1, 6 * speed) : 0;
        flash[0] = dropX * FOCAL / DEPTH;
        flash[1] = -FOCAL / DEPTH;
        flash[2] = age < 0 || age > 1 ? 0 : 1.9f * (float) Math.exp(-age * 9);
        float u = age / CROWN;
        flash[3] = u < 0 || u > 1 ? 0 : (float) Math.sqrt(1 - u);
        if (flash[3] == 0) return;
        float up = 4 * u * (1 - u), foot = .10f + .42f * age, tip = foot + .07f + .62f * age;
        for (int i = 0; i < THREADS; i++) {
            float cos = (float) Math.cos(threadTurn[i]), sin = (float) Math.sin(threadTurn[i]);
            float scale = FOCAL / (DEPTH + foot * sin);
            crown[4 * i] = (dropX + foot * cos) * scale;
            crown[4 * i + 1] = -scale;
            scale = FOCAL / (DEPTH + tip * sin);
            crown[4 * i + 2] = (dropX + tip * cos) * scale;
            crown[4 * i + 3] = (.40f * up * threadTall[i] - 1) * scale;
        }
    }
}

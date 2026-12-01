package com.gathin.tvhome;

/**
 * visualizer_adapt: how large the visualizer draws, as a part of the size it shows at. Smaller as soon as frames come late, as
 * much as it takes, and larger again when one that is timed on its own shows that there is room. No GL in here.
 */
final class Resolution {
    private static final float[] STEPS = {1f, 0.9f, 0.8f, 0.7f, 0.6f, 0.5f};
    private static final float SOONEST_S = 3f;
    private static final float LATEST_S = 90f;
    /** What does not depend on the size. */
    private static final float FIXED = 0.25f;

    private float least = 1f;
    private int step;
    private float calm;
    private float wait = SOONEST_S;
    private int seen;
    private boolean raised;
    private boolean probe;

    /** The smallest it may be; 1 for always the full size. */
    void limit(float least) {
        this.least = least;
        while (step > 0 && STEPS[step] < least - 0.001f) step--;
    }

    float scale() {
        return STEPS[step];
    }

    /** Whether the next frame should be timed on its own. */
    boolean wantsProbe() {
        return probe;
    }

    /**
     * After some frames that took a certain time each. changes goes up whenever something else is on, which may well be
     * lighter. Returns true when they were late and it goes on smaller.
     */
    boolean frames(float tookMs, float frameMs, float seconds, int changes) {
        if (changes != seen) {
            seen = changes;
            wait = SOONEST_S;
        }
        if (tookMs > frameMs + 1.3f) {
            probe = false;
            calm = 0f;
            // Straight after going up: that was too much, and will be for a while.
            if (raised) wait = Math.min(LATEST_S, wait * 3f);
            raised = false;
            float needed = STEPS[step] * STEPS[step] * frameMs * 0.97f / tookMs;
            int to = step;
            while (to + 1 < STEPS.length && STEPS[to + 1] >= least - 0.001f && (to == step || STEPS[to] * STEPS[to] > needed)) to++;
            boolean smaller = to != step;
            step = to;
            return smaller;
        }
        calm += seconds;
        if (calm > SOONEST_S * 2f) raised = false;
        if (step > 0 && calm >= wait) probe = true;
        return false;
    }

    /** What the timed frame took in all, and for how long of that it was still being put together. */
    void probed(float allMs, float cpuMs, float frameMs) {
        probe = false;
        calm = 0f;
        if (step == 0) return;
        // The two of them overlap when it is not being timed.
        float gpu = Math.max(1f, allMs - 0.5f * cpuMs);
        float larger = STEPS[step - 1] / STEPS[step];
        if (gpu * (FIXED + (1f - FIXED) * larger * larger) < frameMs * 0.88f) {
            step--;
            raised = true;
        } else {
            wait = Math.min(LATEST_S, wait * 1.7f);
        }
    }
}

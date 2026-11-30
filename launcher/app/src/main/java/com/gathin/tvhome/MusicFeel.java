package com.gathin.tvhome;

/**
 * How hard the picture should take the music, 0 calm to 1 hard, for the Automatic feel: by how many beats there are, how
 * hard they hit and how busy it is, over the last ten seconds or so, so it changes with the song and not with the bar.
 */
final class MusicFeel {
    private static final float SLOW_S = 9f;
    private float beats;
    private float hits;
    private float busy = 0.4f;
    private float feel = 0.5f;

    void update(boolean beat, float strength, float energy, float dt) {
        float k = (float) Math.exp(-dt / SLOW_S);
        // Beats a second: a decaying sum of one over the time constant each.
        beats = beats * k + (beat ? 1f / SLOW_S : 0f);
        if (beat) hits += (strength - hits) * 0.1f;
        busy += (energy - busy) * (1 - k);
        float wanted = 0.5f * clamp((beats - 0.9f) / 2.1f) + 0.3f * hits * clamp(beats) + 0.2f * clamp(busy * 1.4f);
        feel += (clamp(wanted) - feel) * (1 - (float) Math.exp(-dt / 2f));
    }

    float feel() {
        return feel;
    }

    /** A factor for a feel: low at 0, 1 in the middle, high at 1. */
    static float factor(float feel, float low, float high) {
        return feel < 0.5f ? low + (1f - low) * feel * 2f : 1f + (high - 1f) * (feel - 0.5f) * 2f;
    }

    private static float clamp(float v) {
        return Math.max(0f, Math.min(1f, v));
    }
}

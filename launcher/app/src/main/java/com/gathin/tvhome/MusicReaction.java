package com.gathin.tvhome;

/**
 * visualizer_reaction "strong": bass, beats and energy measured against what this music has been doing lately.
 * The captured bands are log-scaled, so on loud, compressed music they all sit near the top and a fixed threshold
 * never fires; here they are made linear again and compared with their own running average and peak. Every rate
 * is in seconds, so Home's 30 fps and the screensaver's 60 react alike.
 */
final class MusicReaction {
    private static final double LOG_RANGE = Math.log1p(128);
    private static final float BEAT_ON = 0.5f;
    private static final float BEAT_REARM = 0.3f;
    private static final float BEAT_GAP_S = 0.18f;

    /** 0 to 1: how far the bass stands out of its own average right now. */
    float bass;
    /** 0 to 1: how loud and busy the moment is for this music. */
    float energy;
    /** True for the one update a beat starts in. */
    boolean beat;
    /** The strength of the last beat, 0 to 1. */
    float strength;

    private final float[] last = new float[AudioCapture.BANDS];
    private float average;
    private float swing;
    private float loudPeak;
    private float fluxPeak;
    private float flux;
    private float sinceBeat = 1f;
    private boolean armed = true;
    private boolean primed;

    private static final float GROWS_S = 0.07f;
    private float pump;
    private float sinceHeard = 1f;

    /** The beats come from a BeatDetector instead: whether there was one, and how hard the last one hits by now. */
    void updateTight(float[] bands, boolean capturing, float dt, boolean heard, float how) {
        update(bands, capturing, dt);
        beat = heard && capturing;
        sinceHeard = beat ? 0f : sinceHeard + dt;
        pump *= (float) Math.exp(-dt / 0.14f);
        if (growing()) {
            strength = how;
            pump = Math.max(pump, 0.15f + 0.85f * how);
        }
        // Every kick pumps, also where the bass itself never lets go.
        tightBass = Math.max(pump, 0.4f * bass);
    }

    /** True while the last beat may still get stronger. */
    boolean growing() {
        return sinceHeard < GROWS_S;
    }

    /** bass as updateTight() has it. */
    float tightBass;

    void update(float[] bands, boolean capturing, float dt) {
        float low = 0;
        float loud = 0;
        float rise = 0;
        for (int i = 0; i < bands.length; i++) {
            float v = capturing ? (float) (Math.expm1(bands[i] * LOG_RANGE) / 128) : 0f;
            if (i < 4) low += v / 4;
            loud += v / bands.length;
            rise += Math.max(0f, v - last[i]) / bands.length;
            last[i] = v;
        }
        if (!primed && low > 0) {
            average = low;
            primed = true;
        }
        average += (low - average) * rate(dt, 0.8f);
        swing = Math.max(swing * (1 - rate(dt, 4f)), low - average);
        // The floor keeps the ripple of a steady tone from counting as beats.
        float hit = clamp((low - average) / Math.max(swing, 0.02f + 0.15f * average));
        bass += (hit - bass) * rate(dt, hit > bass ? 0.02f : 0.16f);

        sinceBeat += dt;
        if (hit < BEAT_REARM) armed = true;
        beat = armed && hit > BEAT_ON && sinceBeat > BEAT_GAP_S;
        if (beat) {
            armed = false;
            sinceBeat = 0;
            strength = hit;
        }

        loudPeak = Math.max(loudPeak * (1 - rate(dt, 12f)), Math.max(loud, 0.005f));
        flux += (rise - flux) * rate(dt, 0.15f);
        fluxPeak = Math.max(fluxPeak * (1 - rate(dt, 12f)), Math.max(flux, 0.001f));
        float target = clamp(0.6f * loud / loudPeak + 0.4f * flux / fluxPeak);
        energy += (target - energy) * rate(dt, target > energy ? 0.1f : 0.4f);
    }

    /** The share of the way to a target covered in dt, for a time constant in seconds. */
    private static float rate(float dt, float seconds) {
        return (float) (1 - Math.exp(-dt / seconds));
    }

    private static float clamp(float v) {
        return Math.max(0f, Math.min(1f, v));
    }
}

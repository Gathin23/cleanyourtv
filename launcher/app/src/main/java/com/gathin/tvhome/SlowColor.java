package com.gathin.tvhome;

/** A colour that keeps still for a while and then goes round the colour circle to the next, so never by way of grey. */
final class SlowColor {
    final float[] rgb = new float[3];
    private final float[] now = new float[3];
    private final float[] to = new float[3];
    private boolean any;

    /** The colour to go to from here on. */
    void aim(float[] color) {
        hsv(color, to);
        if (!any) System.arraycopy(to, 0, now, 0, 3);
        any = true;
        rgb(now, rgb);
    }

    /** A share of the rest of the way, but no more than most of a turn. */
    void update(float share, float most) {
        float turn = to[0] - now[0];
        turn -= Math.round(turn);
        turn = Math.max(-most, Math.min(most, turn * share));
        now[0] += turn;
        now[0] -= (float) Math.floor(now[0]);
        now[1] += (to[1] - now[1]) * share;
        now[2] += (to[2] - now[2]) * share;
        rgb(now, rgb);
    }

    /** Hue, saturation and brightness, each 0 to 1. */
    private static void hsv(float[] c, float[] out) {
        float max = Math.max(c[0], Math.max(c[1], c[2]));
        float d = max - Math.min(c[0], Math.min(c[1], c[2]));
        float h = 0f;
        if (d > 1e-5f) {
            if (max == c[0]) h = (c[1] - c[2]) / d + 6f;
            else if (max == c[1]) h = (c[2] - c[0]) / d + 2f;
            else h = (c[0] - c[1]) / d + 4f;
        }
        out[0] = h / 6f - (float) Math.floor(h / 6f);
        out[1] = max > 1e-5f ? d / max : 0f;
        out[2] = max;
    }

    private static void rgb(float[] c, float[] out) {
        for (int k = 0; k < 3; k++) {
            float p = c[0] + (3 - k) % 3 / 3f;
            p = Math.abs((p - (float) Math.floor(p)) * 6f - 3f) - 1f;
            out[k] = c[2] * (1f + (Math.max(0f, Math.min(1f, p)) - 1f) * c[1]);
        }
    }
}

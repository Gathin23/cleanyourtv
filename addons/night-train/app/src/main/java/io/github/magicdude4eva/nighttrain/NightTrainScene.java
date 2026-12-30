package io.github.magicdude4eva.nighttrain;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;

import java.util.Calendar;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * The view from a sleeping car. Everything outside is a function of the clock: how far the train has come this hour,
 * the light, the season. On the hour it stands at one of 26 stops round Austria, whose clock shows the time.
 */
final class NightTrainScene extends TunnelScene {

    /** Pixels a second beside the track. */
    private static final double SPEED = 430;
    private static final int RAMP = 25, STAND_BEFORE = 10, STAND = 55;
    private static final double HOUR = SPEED * (3600 - STAND - RAMP);

    // The window opening.
    private static final float L = 190, T = 74, R = 1730, B = 842;

    // Five layers of land, far to near: speed relative to the track, height of the line, relief, bitmap top.
    private static final float[] RATE = {.012f, .035f, .09f, .26f, 1f};
    private static final float[] LINE = {470, 545, 622, 706, 806};
    private static final float[] RELIEF = {200, 130, 74, 40, 14};
    private static final float[] TOP = {180, 330, 470, 560, 500};
    private static final int CHUNK = 960;

    private static final float[] HOURS = {0, 4.6f, 5.8f, 6.6f, 8f, 12f, 16.6f, 18.4f, 19.3f, 20.6f, 22f, 24f};
    private static final int[] TOPS = {0xFF040817, 0xFF050A1C, 0xFF17254A, 0xFF33507F, 0xFF3F7EB0, 0xFF3F86BE, 0xFF447DAA,
            0xFF35305F, 0xFF1A1B42, 0xFF090F28, 0xFF040817, 0xFF040817};
    private static final int[] LOWS = {0xFF142647, 0xFF182C50, 0xFF9A6676, 0xFFF0A67C, 0xFFE4D6C4, 0xFFC4DFEA, 0xFFEFD2A2,
            0xFFF38B4C, 0xFFA8506A, 0xFF33406C, 0xFF142647, 0xFF142647};
    private static final int[] DAY = {0xFF8DA5C0, 0xFF6C8CA2, 0xFF557F6C, 0xFF35634C, 0xFF1F4334};
    private static final int[] NIGHT = {0xFF1D3055, 0xFF152645, 0xFF0E1C36, 0xFF091427, 0xFF050C19};

    private final Calendar cal = Calendar.getInstance();
    private final Map<Long, Bitmap[]> land = new HashMap<>();
    private final RectF box = new RectF();
    private final Path wire = new Path();
    private final Path window = new Path();
    private Bitmap cabin;
    private int skyKey;
    private Shader sky, mist, lamp, glow;

    private double at;
    /** What the open curtains leave to see of the window. */
    private static final float LEFT = 330, RIGHT = 1590;
    private final Strip[] strips = {new Strip(), new Strip(), new Strip()};
    private long minute;
    /** How cloudy the sky is, from 0 to 1. */
    private static final float CLOUDS = .25f;
    private int top;

    NightTrainScene() {
        window.addRoundRect(L, T, R, B, 46, 46, Path.Direction.CW);
    }

    @Override
    void resized() {
        land.clear();
        cabin = null;
    }

    @Override
    long skip(long now) {
        cal.setTimeInMillis(now);
        long s = cal.get(Calendar.MINUTE) * 60L + cal.get(Calendar.SECOND), arrival = 3600 - RAMP - STAND_BEFORE - 4;
        long hour = Math.floorDiv(now + cal.get(Calendar.ZONE_OFFSET) + cal.get(Calendar.DST_OFFSET), 3600000L);
        if (s >= arrival - 5) {                                          // it is coming in already: on from there
            s -= 3600;
            hour++;
        }
        long toTunnel = Math.round(.4 * HOUR / SPEED) + STAND + RAMP / 2 - STAND_BEFORE - 7 - s;
        boolean koralm = Math.floorMod(hour, (long) STOPS.length) == GRAZ && toTunnel > 5;
        return (koralm ? toTunnel : arrival - s) * 1000L;                // the next arrival, or the Koralm tunnel after Graz
    }

    // --- where and when -----------------------------------------------------------------------------------------

    /** How far the train has come, in pixels beside the track. It stands from 10 s before the hour to 45 s after. */
    static double distance(long localMs) {
        double sec = localMs / 1000.0 + STAND_BEFORE;
        double hour = Math.floor(sec / 3600), q = sec - hour * 3600;
        double p;
        if (q < STAND) p = 0;
        else if (q < STAND + RAMP) p = SPEED * (q - STAND) * (q - STAND) / (2.0 * RAMP);
        else if (q < 3600 - RAMP) p = SPEED * (RAMP / 2.0 + q - STAND - RAMP);
        else p = HOUR - SPEED * (3600 - q) * (3600 - q) / (2.0 * RAMP);
        return (hour % (STOPS.length * 200)) * HOUR + p;
    }

    /** The hour of the day as if the sun always rose at half past six and set at seven, for 47.5 degrees north. */
    static float sunHour(float hour, int dayOfYear, boolean summerTime) {
        double decl = Math.toRadians(-23.44) * Math.cos(2 * Math.PI * (dayOfYear + 10) / 365.25);
        float half = (float) (Math.toDegrees(Math.acos(-Math.tan(Math.toRadians(47.5)) * Math.tan(decl))) / 15) + .1f;
        float noon = summerTime ? 13 : 12, rise = noon - half, set = noon + half;
        if (hour < rise) return hour / rise * 6.5f;
        if (hour > set) return 19 + (hour - set) / (24 - set) * 5;
        return 6.5f + (hour - rise) / (set - rise) * 12.5f;
    }

    private static int at(int[] colours, float h) {
        for (int i = 1; i < HOURS.length; i++) {
            if (h <= HOURS[i]) return mix(colours[i - 1], colours[i], (h - HOURS[i - 1]) / (HOURS[i] - HOURS[i - 1]));
        }
        return colours[0];
    }

    /** The height of a layer's skyline above its base line, at its own x. */
    private static float ridge(int layer, double x) {
        float high = relief(x / RATE[layer] / HOUR);
        if (layer >= 2) high = .45f + .55f * Math.min(1, high);
        if (layer < 2) {
            float n = 0, a = 1, sum = 0;
            for (int o = 0; o < 5; o++) {
                float v = noise(x / (420.0 / (1 << o)), layer * 31 + o);
                n += (o < 2 ? 1 - Math.abs(2 * v - 1) : v) * a;
                sum += a;
                a *= .48f;
            }
            return n / sum * RELIEF[layer] * high;
        }
        return high * RELIEF[layer] * (.62f * noise(x / 620, layer * 31) + .28f * noise(x / 210, layer * 31 + 1) + .1f * noise(x / 60, layer * 31 + 2));
    }

    // --- the land -------------------------------------------------------------------------------------------------

    /** A layer in pieces of 960 px (and 2 more, so that no seam shows), as masks that take the colour of the hour when they are drawn: [land, snow]. */
    private Bitmap[] chunk(int layer, long n) {
        long key = n * 8 + layer;
        Bitmap[] b = land.get(key);
        if (b != null) return b;
        float h = 870 - TOP[layer];
        float s = Math.min(px, 1f);
        Bitmap mask = Bitmap.createBitmap(Math.round((CHUNK + 2) * s), Math.round(h * s), Bitmap.Config.ALPHA_8);
        Canvas c = new Canvas(mask);
        c.scale(s, s);
        c.translate(0, -TOP[layer]);
        double x0 = n * (double) CHUNK;
        Path path = new Path();
        path.moveTo(-8, 880);
        for (int x = -8; x <= CHUNK + 8; x += 8) path.lineTo(x, LINE[layer] - ridge(layer, x0 + x));
        path.lineTo(CHUNK + 8, 880);
        path.close();
        c.drawPath(path, fill(0xFF000000));
        Bitmap cap = null;
        if (layer == 0) {                                               // snow on the high peaks
            cap = Bitmap.createBitmap(mask.getWidth(), mask.getHeight(), Bitmap.Config.ALPHA_8);
            c = new Canvas(cap);
            c.scale(s, s);
            c.translate(0, -TOP[layer]);
            c.clipPath(path);
            Path edge = new Path();
            edge.moveTo(-8, 0);
            for (int x = -8; x <= CHUNK + 8; x += 8) {
                edge.lineTo(x, 366 + 46 * noise((x0 + x) / 34, 77) + 26 * noise((x0 + x) / 12, 78));
            }
            edge.lineTo(CHUNK + 8, 0);
            edge.close();
            c.drawPath(edge, fill(0xFF000000));
        } else if (layer >= 2) {
            trees(c, layer, x0);
            houses(c, layer, x0, CHUNK, false);
        }
        b = new Bitmap[] {mask, cap};
        land.put(key, b);
        return b;
    }

    private void trees(Canvas c, int layer, double x0) {
        float size = layer == 2 ? 20 : layer == 3 ? 62 : 190, step = size * (layer == 4 ? 1.15f : .42f);
        for (long i = (long) Math.floor((x0 - 120) / step); i * step < x0 + CHUNK + 120; i++) {
            double w = i * (double) step + (rnd(i, 200 + layer) - .5) * step;
            if (layer == 4 && Math.abs(w - W / 2 - Math.rint((w - W / 2) / HOUR) * HOUR) < 2300) continue;
            float wood = noise(w / (layer == 4 ? 2100 : 900), 210 + layer);
            if (wood < (layer == 4 ? .60f : .46f) || rnd(i, 220 + layer) < .12f) continue;
            float h = size * (.6f + .7f * rnd(i, 230 + layer)), x = (float) (w - x0), y = LINE[layer] - ridge(layer, w) + 5;
            if (rnd((long) Math.floor(w / 1500), 240 + layer) < .72f) {     // spruce
                for (int k = 0; k < 4; k++) {
                    float ww = h * .2f * (1 - k * .2f), yy = y - h * (.06f + k * .2f);
                    c.drawPath(poly(x - ww, yy, x, yy - h * .4f, x + ww, yy), p);
                }
                c.drawRect(x - h * .018f, y - h * .12f, x + h * .018f, y + 4, p);
            } else {                                                         // a round tree
                c.drawCircle(x, y - h * .55f, h * .25f, p);
                c.drawCircle(x - h * .14f, y - h * .4f, h * .18f, p);
                c.drawCircle(x + h * .15f, y - h * .42f, h * .19f, p);
                c.drawRect(x - h * .025f, y - h * .3f, x + h * .025f, y + 4, p);
            }
        }
    }

    /** Villages: the same places draw the dark houses into the mask and, every frame, their lit windows. */
    private void houses(Canvas c, int layer, double x0, float width, boolean lights) {
        if (layer == 4) return;
        float k = layer == 2 ? .42f : 1f, step = 74 * k;
        for (long i = (long) Math.floor((x0 - 90) / step); i * step < x0 + width + 90; i++) {
            double w = i * (double) step;
            if (noise(w / (1300 * k + 500), 300 + layer) < .63f || rnd(i, 310 + layer) < .25f) continue;
            float bw = (44 + 26 * rnd(i, 320)) * k, bh = (24 + 18 * rnd(i, 321)) * k, roof = (18 + 12 * rnd(i, 322)) * k;
            float x = (float) (w - x0), y = LINE[layer] - ridge(layer, w) + 7 * k;
            boolean church = rnd(i, 323) < .09f;
            if (!lights) {
                c.drawRect(x, y - bh, x + bw, y + 14, p);
                c.drawPath(poly(x - 6 * k, y - bh, x + bw * .22f, y - bh - roof, x + bw * .78f, y - bh - roof, x + bw + 6 * k, y - bh), p);
                if (church) {
                    c.drawRect(x - 16 * k, y - 84 * k, x + 4 * k, y + 8, p);
                    c.drawPath(poly(x - 19 * k, y - 84 * k, x - 6 * k, y - 134 * k, x + 7 * k, y - 84 * k), p);
                }
                continue;
            }
            for (int q = 0; q < 3; q++) {
                if (rnd(i * 3 + q, 330) > .55f) continue;
                float wx = x + bw * (.16f + q * .27f);
                c.drawRect(wx, y - bh * .72f, wx + 6.5f * k, y - bh * .72f + 9 * k, p);
            }
            if (church) c.drawCircle(x - 6 * k, y - 66 * k, 3.4f * k, p);
        }
    }

    private void layer(Canvas c, int i) {
        double x = at * RATE[i];
        int day = i >= 2 ? mix(DAY[i], 0xFFDCE6EE, snow * (i == 4 ? .72f : .62f)) : DAY[i];
        int dark = i >= 2 ? mix(NIGHT[i], 0xFF45608A, snow * .42f) : NIGHT[i];
        int colour = mix(mix(day, dark, night), low, .42f - i * .095f);
        float s = Math.min(px, 1f);
        for (int part = 0; part < (i == 0 ? 2 : 1); part++) {               // all of the land, then all of its snow
            int tint = part == 0 ? colour : mix(mix(0xFFF6F3EE, 0xFF5B75A6, night), low, .30f);
            for (long n = (long) Math.floor((x + L) / CHUNK); n * (double) CHUNK < x + R; n++) {
                Bitmap b = chunk(i, n)[part];
                float left = (float) (n * (double) CHUNK - x);
                box.set(left, TOP[i], left + b.getWidth() / s, TOP[i] + b.getHeight() / s);
                c.drawBitmap(b, null, box, fill(tint));
            }
        }
        float lit = smooth((night - .35f) * 2.2f);
        if ((i == 2 || i == 3) && lit > 0) {
            fill(alpha(0xFFFFCF7A, lit));
            houses(c, i, x, W, true);
        }
        if (i < 4) {
            c.save();
            c.translate(0, LINE[i] - 70);
            p.setShader(mist);
            p.setColor(0xFF000000 | 0xFFFFFF);
            p.setAlpha(Math.round(255 * (.32f - i * .05f) * (i == 3 ? .5f : 1)));
            c.drawRect(0, 0, W, 260, p);
            p.setShader(null);
            c.restore();
        }
    }

    // --- outside --------------------------------------------------------------------------------------------------

    private void light(long now) {
        cal.setTimeInMillis(now);
        float hour = cal.get(Calendar.HOUR_OF_DAY) + cal.get(Calendar.MINUTE) / 60f + cal.get(Calendar.SECOND) / 3600f;
        int day = cal.get(Calendar.DAY_OF_YEAR), month = cal.get(Calendar.MONTH);
        float h = sunHour(hour, day, cal.get(Calendar.DST_OFFSET) != 0);
        snow = month == Calendar.DECEMBER && day > 340 || month <= Calendar.FEBRUARY && day < 66 ? .85f : 0;
        night = h < 5.4f || h > 20.4f ? 1 : h < 7.4f ? 1 - smooth((h - 5.4f) / 2) : h > 18.2f ? smooth((h - 18.2f) / 2.2f) : 0;
        top = mix(at(TOPS, h), mix(0xFF9AA6B2, 0xFF10192C, night), CLOUDS * .6f);
        low = mix(at(LOWS, h), mix(0xFFC3CBD2, 0xFF1C2A44, night), CLOUDS * .55f);
        int key = top * 31 + low;
        if (key != skyKey || sky == null) {
            skyKey = key;
            sky = new LinearGradient(0, T, 0, 640, new int[] {top, mix(top, low, .45f), low}, new float[] {0, .55f, 1}, Shader.TileMode.CLAMP);
            mist = new LinearGradient(0, 0, 0, 260, new int[] {alpha(low, 0), alpha(low, 1), alpha(low, .15f)}, new float[] {0, .45f, 1}, Shader.TileMode.CLAMP);
            glow = new RadialGradient(0, 0, 340, new int[] {alpha(mix(low, 0xFFFFE9C4, .65f), .8f), alpha(low, 0)}, null, Shader.TileMode.CLAMP);
        }
        // sun and moon cross the window from left to right
        sunX = L + 120 + (h - 6.2f) / 13.2f * (R - L - 240);
        sunY = 590 - 480 * (float) Math.sin(Math.PI * clamp((h - 6.2f) / 13.2f));
        float mh = (h + 24 - 19.6f) % 24;
        moonX = L + 160 + mh / 10.6f * (R - L - 320);
        moonY = 420 - 260 * (float) Math.sin(Math.PI * clamp(mh / 10.6f));
        moonAge = (float) (((now / 86400000.0 - 10962.76) % 29.530588 + 29.530588) % 29.530588 / 29.530588);     // new moon of 6 January 2000
    }

    private float sunX, sunY, moonX, moonY, moonAge;

    private void sky(Canvas c, float t) {
        fill(0xFFFFFFFF).setShader(sky);
        c.drawRect(L - 4, T - 4, R + 4, B + 4, p);
        p.setShader(null);
        float clear = 1 - CLOUDS;
        if (night > .3f && clear > 0) {
            for (int i = 0; i < 170; i++) {
                float a = (night - .3f) * 1.4f * clear * (.35f + .65f * rnd(i, 402)) * (.8f + .2f * (float) Math.sin(t * (1 + rnd(i, 403) * 2) + i));
                float y = T + 470 * rnd(i, 401);
                c.drawCircle(L + (R - L) * rnd(i, 400), y, .9f + 1.3f * rnd(i, 404) * rnd(i, 405), fill(alpha(0xFFFFFFFF, a * (1 - (y - T) / 620))));
            }
        }
        if (night < .98f && sunX > L - 200 && sunX < R + 200 && sunY < 640) {
            c.save();
            c.translate(sunX, sunY);
            fill(alpha(0xFFFFFFFF, 1 - CLOUDS * .7f)).setShader(glow);
            c.drawCircle(0, 0, 340, p);
            c.restore();
            c.drawCircle(sunX, sunY, 34, fill(alpha(0xFFFFF0CF, clear * (1 - night))));
        }
        if (night > .2f && moonX < R && moonX > L) {
            float a = clamp((night - .2f) * 1.5f) * (1 - CLOUDS * .75f);
            c.drawCircle(moonX, moonY, 78, fill(alpha(0xFFDDE6FF, .05f * a)));
            c.drawCircle(moonX, moonY, 54, fill(alpha(0xFFDDE6FF, .07f * a)));
            c.drawCircle(moonX, moonY, 30, fill(alpha(mix(top, 0xFF7F8CAD, .25f), a)));
            moonShape(c, moonX, moonY, 30, moonAge, alpha(0xFFF4F0DC, a));
        }
        // long flat clouds
        for (int i = 0; i < 9; i++) {
            float len = 260 + 420 * rnd(i, 411), x = L - 700 + ((2900 * rnd(i, 410) - (float) (at * .006 % 2900)) % 2900 + 2900) % 2900;
            float y = T + 40 + 330 * rnd(i, 412), a = CLOUDS * (.18f + .2f * rnd(i, 413));
            fill(alpha(mix(low, top, .3f), a));
            c.drawRoundRect(x, y, x + len, y + 24, 12, 12, p);
            c.drawRoundRect(x + len * .2f, y - 16, x + len * .8f, y + 10, 12, 12, p);
            c.drawRoundRect(x - len * .15f, y + 15, x + len * .7f, y + 34, 10, 10, p);
        }
    }

    /** The lit part of the moon at an age from 0 (new) through .5 (full) to 1. */
    private void moonShape(Canvas c, float x, float y, float r, float age, int colour) {
        Path m = wire;
        m.reset();
        double k = Math.cos(2 * Math.PI * age);
        int side = age < .5f ? 1 : -1;
        for (int i = 0; i <= 24; i++) {
            double a = -Math.PI / 2 + Math.PI * i / 24;
            float px1 = (float) (x + side * r * Math.cos(a)), py = (float) (y + r * Math.sin(a));
            if (i == 0) m.moveTo(px1, py);
            else m.lineTo(px1, py);
        }
        for (int i = 24; i >= 0; i--) {
            double a = -Math.PI / 2 + Math.PI * i / 24;
            m.lineTo((float) (x + side * r * k * Math.cos(a)), (float) (y + r * Math.sin(a)));
        }
        m.close();
        c.drawPath(m, fill(colour));
    }

    /** What lies on a stretch of 60 000 px of line: 0 nothing, 1 a tunnel, 2 a viaduct; never near a station. */
    static int special(long block) {
        double from = block * 60000.0 + 20000, near = Math.abs(from - Math.rint(from / HOUR) * HOUR);
        double koralm = into(from, HOUR);
        if (near < 22000 || koralm > -12000 && koralm < LENGTH + 6000) return 0;
        float r = rnd(block, 500);
        return r < .34f && relief(from / HOUR) > .45f ? 1 : r < .72f ? 2 : 0;
    }

    private void lineside(Canvas c, float shake) {
        long block = (long) Math.floor((at + W / 2) / 60000);
        int what = special(block);
        double from = block * 60000.0 + 20000;
        float x0 = (float) Math.max(-9999, Math.min(9999, from - at)), len = what == 1 ? 4400 : 7000;
        float x1 = (float) Math.max(-9999, Math.min(9999, from + len - at));
        boolean viaduct = what == 2 && x0 < W && x1 > 0;
        int stone = mix(mix(0xFF9B9186, 0xFF141C2E, night), low, .12f);
        if (viaduct) {                                                   // the bank falls away, a parapet runs past
            c.save();
            if (x0 > 0) {
                c.save();
                c.clipRect(0, 0, x0, H);
                layer(c, 4);
                c.restore();
            }
            if (x1 < W) {
                c.save();
                c.clipRect(x1, 0, W, H);
                layer(c, 4);
                c.restore();
            }
            c.clipRect(Math.max(0, x0), 0, Math.min(W, x1), H);
            fill(stone);
            c.drawRect(0, 792, W, 880, p);
            fill(mix(stone, 0xFFFFFFFF, .14f * (1 - night) + .05f));
            c.drawRect(0, 786, W, 796, p);
            for (float x = -(float) (at % 210); x < W; x += 210) c.drawRect(x, 796, x + 5, 880, fill(mix(stone, 0xFF000000, .3f)));
            for (float x = -(float) (at % 420); x < W; x += 420) c.drawRect(x, 742, x + 9, 790, fill(stone));
            c.drawRect(0, 744, W, 750, fill(stone));
            c.drawRect(0, 764, W, 768, p);
            c.restore();
        } else {
            layer(c, 4);
        }
        poles(c);
        station(c);
        koralm(c, into(at, HOUR));
        if (what == 1 && x0 < W + 200 && x1 > -200) {
            c.drawRect(x0, 0, x1, H, fill(0xFF05060A));
            c.drawRect(x0 - 70, 0, x0, H, fill(stone));
            c.drawRect(x1, 0, x1 + 70, H, fill(stone));
            for (int i = 0; i < 12; i++) {                               // the edges of the portals, stone by stone
                fill(mix(stone, 0xFF000000, .25f));
                c.drawRect(x0 - 70, i * 90, x0, i * 90 + 4, p);
                c.drawRect(x1, i * 90, x1 + 70, i * 90 + 4, p);
            }
            c.drawRect(Math.max(L, x0), 700, Math.min(R, x1), 704, fill(0xFF14161E));
            c.drawRect(Math.max(L, x0), 716, Math.min(R, x1), 719, p);
            for (long i = (long) Math.floor(at / 900); i * 900.0 < at + W; i++) {
                float x = (float) (i * 900.0 - at);
                if (x < x0 + 80 || x > x1 - 80) continue;
                c.drawOval(x - 170, 330, x + 170, 480, fill(0x10FFC56A));
                c.drawOval(x - 90, 360, x + 90, 450, fill(0x1CFFC56A));
                c.drawRoundRect(x - 34, 398, x + 34, 410, 6, 6, fill(0xFFFFE2A8));
            }
        }
    }

    private void poles(Canvas c) {
        int ink = mix(mix(0xFF2C3238, 0xFF04070F, night), low, .06f);
        double gap = 1180;
        float sag = 46;
        double stop = Math.rint(at / HOUR) * HOUR, shift = ((stop + W / 2 - gap / 2) % gap);
        stroke(ink, 2.6f);
        for (int k = 0; k < 3; k++) {
            wire.reset();
            boolean first = true;
            for (long i = (long) Math.floor(at / gap) - 1; i * gap < at + W + gap; i++) {
                float x = (float) (i * gap - at + shift), y = 214 + k * 34;
                if (first) wire.moveTo(x, y);
                else wire.quadTo(x - (float) gap / 2, y + sag * 2, x, y);
                first = false;
            }
            c.drawPath(wire, p);
        }
        for (long i = (long) Math.floor(at / gap) - 1; i * gap < at + W + gap; i++) {
            float x = (float) (i * gap - at + shift);
            fill(ink);
            c.drawRect(x - 7, 180, x + 7, 880, p);
            for (int k = 0; k < 3; k++) {
                c.drawRect(x - 34 + k * 3, 212 + k * 34, x + 34 - k * 3, 218 + k * 34, p);
                c.drawRect(x - 3, 204 + k * 34, x + 3, 214 + k * 34, p);
            }
        }
    }

    private void station(Canvas c) {
        double stop = Math.rint(at / HOUR) * HOUR;
        float x = (float) (stop - at) + W / 2;
        if (Math.abs(stop - at) > 4200) return;
        float a = x - 1650, b = x + 1650, lit = smooth((night - .15f) * 2);
        int dark = mix(0xFF4B4038, 0xFF1B1826, night), ground = mix(mix(0xFF8D8A86, 0xFFE4EAF0, snow * .5f), 0xFF262B3A, night);
        c.drawRect(a, 770, b, 880, fill(ground));
        c.drawRect(a, 770, b, 780, fill(mix(ground, 0xFFFFFFFF, .25f)));
        c.drawRect(a, 806, b, 811, fill(mix(0xFFE8E4DA, ground, night * .5f)));
        for (int i = -2; i <= 2; i++) {                                 // lamps
            float lx = x + (i == 0 ? 9999 : i * 760 - Math.signum(i) * 178);
            if (lit > 0) {
                c.drawPath(poly(lx - 14, 500, lx + 14, 500, lx + 150, 772, lx - 150, 772), fill(alpha(0xFFFFD48A, .09f * lit)));
                c.drawCircle(lx, 500, 50, fill(alpha(0xFFFFD48A, .13f * lit)));
            }
            c.drawRect(lx - 4, 500, lx + 4, 774, fill(dark));
            c.drawPath(poly(lx - 28, 496, lx - 9, 478, lx + 9, 478, lx + 28, 496), p);
            c.drawCircle(lx, 500, 9, fill(mix(0xFFE9E4D8, 0xFFFFE9B8, lit)));
        }
        String name = STOPS[stopAt(stop)];
        float half = Math.max(110, name.length() * 9.4f + 18);
        x -= 22;
        c.drawRect(x - half * .78f, 690, x - half * .78f + 10, 774, fill(dark));
        c.drawRect(x + half * .78f - 10, 690, x + half * .78f, 774, p);
        c.drawRect(x - half, 680, x + half, 738, fill(0xFFF1EEE4));
        c.drawRect(x - half + 5, 685, x + half - 5, 733, fill(0xFF16366B));
        text(c, name, x, 720, 33, 0xFFFFFFFF, Paint.Align.CENTER, "sans-serif-medium", .02f);
        float cy = 612, k = .7f;
        c.drawRect(x - 5, cy, x + 5, 682, fill(dark));
        c.save();
        c.translate(x, cy);
        c.scale(k, k);
        c.drawCircle(0, 0, 74, fill(dark));
        c.drawCircle(0, 0, 66, fill(mix(0xFFFAF7EE, 0xFFFFF3D2, lit)));
        for (int i = 0; i < 12; i++) {
            c.save();
            c.rotate(i * 30, 0, 0);
            c.drawRect(-(i % 3 == 0 ? 3.5f : 2), -60, i % 3 == 0 ? 3.5f : 2, -46, fill(0xFF1B1D22));
            c.restore();
        }
        float m = cal.get(Calendar.MINUTE), s = cal.get(Calendar.SECOND);
        hand(c, 0, 0, (cal.get(Calendar.HOUR) + m / 60) * 30, 36, 8, 0xFF1B1D22);
        hand(c, 0, 0, m * 6, 53, 6, 0xFF1B1D22);
        hand(c, 0, 0, Math.min(360, s / 58.5f * 360), 46, 2.6f, 0xFFC8322B);
        c.drawCircle(0, 0, 6, fill(0xFFC8322B));
        c.restore();
    }

    /** Which of the 26 stops lies at this distance. */
    private static int stopAt(double distance) {
        return (int) Math.floorMod(Math.round(distance / HOUR), (long) STOPS.length);
    }

    /** Draws one depth of what stands at the nearest stop; it moves past at its own rate. */
    private void place(Canvas c, float rate, int depth) {
        double stop = Math.rint(at / HOUR) * HOUR;
        float x = (float) ((stop - at) * rate);
        if (Math.abs(x) > 2900) return;
        int which = stopAt(stop);
        long look = (minute * 32 + which) * 128 + Math.round(snow * 100);
        c.save();
        c.translate(x, 0);
        strips[depth].draw(c, look, LEFT - x, RIGHT - x, q -> draw(q, which, depth, false));
        if (depth > 0) draw(c, which, depth, true);
        c.restore();
    }

    private void hand(Canvas c, float x, float y, float deg, float len, float w, int colour) {
        c.save();
        c.rotate(deg, x, y);
        c.drawRoundRect(x - w / 2, y - len, x + w / 2, y + 12, w / 2, w / 2, fill(colour));
        c.restore();
    }

    // --- the compartment --------------------------------------------------------------------------------------------

    private void cabin(Canvas c) {
        Path wall = new Path();
        wall.setFillType(Path.FillType.EVEN_ODD);
        wall.addRect(-40, -40, W + 40, H + 40, Path.Direction.CW);
        wall.addRoundRect(L, T, R, B, 46, 46, Path.Direction.CW);
        fill(0xFFFFFFFF).setShader(new LinearGradient(0, 0, 0, H, new int[] {0xFF2A1812, 0xFF3C2319, 0xFF22130E}, new float[] {0, .5f, 1}, Shader.TileMode.CLAMP));
        c.drawPath(wall, p);
        c.save();
        c.clipPath(wall);
        for (int i = 0; i < 120; i++) {                                  // the grain of the panels
            float y = i * 9.5f;
            wire.reset();
            wire.moveTo(-20, y);
            for (int k = 1; k <= 8; k++) wire.lineTo(k * 250 - 20, y + 9 * (float) Math.sin(k * 1.3 + i * .21) + 4 * rnd(i * 9 + k, 700));
            c.drawPath(wire, stroke(rnd(i, 701) < .5f ? 0x14000000 : 0x0EFFC890, 1 + 2.4f * rnd(i, 702)));
        }
        c.restore();
        stroke(0xFF140A07, 20);
        c.drawRoundRect(L, T, R, B, 46, 46, p);
        stroke(0xFFB98A45, 6);
        c.drawRoundRect(L - 9, T - 9, R + 9, B + 9, 54, 54, p);
        stroke(0x66FFE2A6, 1.6f);
        c.drawRoundRect(L - 11, T - 11, R + 11, B + 11, 56, 56, p);
        for (int i = 0; i < 4; i++) {                                    // screws
            float x = i % 2 == 0 ? L - 36 : R + 36, y = i < 2 ? T - 30 : B + 26;
            c.drawCircle(x, y, 7, fill(0xFFB98A45));
            c.drawLine(x - 4, y - 3, x + 4, y + 3, stroke(0xFF5A3D1B, 2));
        }
        // the folding table
        c.drawRect(0, 930, W, 940, fill(0x55000000));
        fill(0xFFFFFFFF).setShader(new LinearGradient(0, 884, 0, 942, 0xFF7A4A2C, 0xFF4A2A1A, Shader.TileMode.CLAMP));
        c.drawRoundRect(250, 890, 1670, 934, 14, 14, p);
        c.drawRoundRect(250, 890, 1670, 896, 6, 6, fill(0x55FFD9A0));
        // the brass plate
        c.drawRoundRect(664, 962, 1256, 1050, 12, 12, fill(0xFF1A0E09));
        fill(0xFFFFFFFF).setShader(new LinearGradient(670, 966, 1250, 1046, new int[] {0xFF8D6A33, 0xFFD6AE66, 0xFF9A7439}, null, Shader.TileMode.CLAMP));
        c.drawRoundRect(669, 966, 1251, 1046, 10, 10, p);
        c.drawRoundRect(676, 973, 1244, 1039, 7, 7, stroke(0x55402A10, 2));
    }

    private void curtain(Canvas c, float x, int dir, float t) {
        for (int i = 0; i < 6; i++) {
            float sway = 5 * (float) Math.sin(t * .8f + i * .7f) + 2 * (float) Math.sin(t * 2.3f + i);
            float a = x + dir * i * 33, b = a + dir * 40, foot = a + sway * dir;
            c.drawPath(poly(a, 40, b, 40, b + sway * dir, 878, foot, 878), fill(i % 2 == 0 ? 0xFF6E1F24 : 0xFF581519));
            c.drawPath(poly(a + dir * 4, 40, a + dir * 11, 40, foot + dir * 11, 878, foot + dir * 4, 878), fill(0x22FFB08A));
        }
        c.drawRect(Math.min(x, x + dir * 205), 700, Math.max(x, x + dir * 205), 716, fill(0xFFB98A45));
    }

    @Override
    void draw(Canvas c, long now, float t) {
        light(now);
        seconds = t;
        minute = now / 60000;
        minuteHand = cal.get(Calendar.MINUTE) * 6;
        hourHand = (cal.get(Calendar.HOUR) + cal.get(Calendar.MINUTE) / 60f) * 30;
        at = distance(now + cal.get(Calendar.ZONE_OFFSET) + cal.get(Calendar.DST_OFFSET));
        float v = (float) ((distance(now + 500 + cal.get(Calendar.ZONE_OFFSET)) - distance(now - 500 + cal.get(Calendar.ZONE_OFFSET))) / SPEED);
        v = clamp(v);
        for (Iterator<Map.Entry<Long, Bitmap[]>> it = land.entrySet().iterator(); it.hasNext(); ) {
            long key = it.next().getKey();
            int i = (int) Math.floorMod(key, 8L);
            double gone = Math.floorDiv(key, 8L) * (double) CHUNK - at * RATE[i];
            if (gone < -CHUNK * 1.5 || gone > W + CHUNK * 2) it.remove();
        }

        float bob = v * (1.6f * (float) Math.sin(t * 7.1f) + 1.1f * (float) Math.sin(t * 11.3f));
        c.save();
        c.clipRect(L - 6, T - 6, R + 6, B + 6);
        c.save();
        c.translate(0, bob);
        boolean outside = !inside(into(at, HOUR));
        if (outside) sky(c, t);
        else koralm(c, into(at, HOUR));
        for (int i = 0; outside && i < 4; i++) {
            layer(c, i);
            if (i == 0) place(c, .07f, 0);
            if (i == 2) place(c, .16f, 1);
            if (i == 3) place(c, .26f, 2);
        }
        if (outside) lineside(c, bob);
        c.restore();
        // the lamp and the plate mirrored faintly in the pane, and a slant of light
        c.drawCircle(1470, 640, 60, fill(alpha(0xFFFFC56A, .05f + .10f * night)));
        c.drawCircle(1470, 640, 26, fill(alpha(0xFFFFE2A8, .06f + .16f * night)));
        c.drawPath(poly(520, T, 700, T, 420, B, 240, B), fill(0x07FFFFFF));
        c.drawPath(poly(740, T, 790, T, 510, B, 460, B), p);
        c.restore();

        if (cabin == null) cabin = still(W, H, this::cabin);
        put(c, cabin, 0, 0);
        curtain(c, 150, 1, t);
        curtain(c, 1770, -1, t + 2);

        // on the table: a glass of tea that trembles with the wheels, and a small lamp
        float jig = v * .9f * (float) Math.sin(t * 31) * (.5f + .5f * (float) Math.sin(t * 1.7f));
        c.save();
        c.translate(470 + jig, 890);
        c.drawOval(-62, -9, 62, 9, fill(0xFFD9D2C4));
        c.drawPath(poly(-32, -92, 32, -92, 27, -6, -27, -6), fill(0x44E8F0F8));
        c.drawPath(poly(-30, -70 + jig, 30, -70 - jig, 26, -8, -26, -8), fill(0xD0A8481C));
        c.drawPath(poly(-34, -44, 34, -44, 30, -4, -30, -4), fill(0xFFBFC3C8));
        for (int i = 0; i < 5; i++) c.drawCircle(-22 + i * 11, -24, 3.6f, fill(0xFF6B5148));
        c.drawArc(26, -48, 62, -10, -90, 180, false, stroke(0xFFBFC3C8, 6));
        c.drawLine(12, -20, 26, -122, stroke(0xFFD6DADE, 4));
        for (int i = 0; i < 3; i++) {                                    // steam
            float f = (t * .25f + i / 3f) % 1;
            c.drawCircle(-8 + 12 * (float) Math.sin(f * 5 + i * 2), -98 - f * 74, 5 + 15 * f, fill(alpha(0xFFFFFFFF, .10f * (1 - f) * Math.min(1, f * 6))));
        }
        c.restore();
        if (lamp == null) {
            lamp = new RadialGradient(1470, 800, 560, new int[] {0x66FFC56A, 0x22FFA84A, 0x00FFA84A}, new float[] {0, .4f, 1}, Shader.TileMode.CLAMP);
        }
        fill(0xFFFFFFFF).setShader(lamp);
        p.setAlpha(Math.round(255 * (.35f + .65f * night)));
        c.drawRect(910, 240, W, H, p);
        p.setShader(null);
        c.drawOval(1428, 880, 1512, 898, fill(0xFF8D6A33));
        c.drawRect(1465, 800, 1475, 886, fill(0xFFC79B52));
        c.drawPath(poly(1436, 748, 1504, 748, 1536, 822, 1404, 822), fill(mix(0xFFB9553A, 0xFFFFB765, .35f + .5f * night)));
        c.drawPath(poly(1404, 816, 1536, 816, 1538, 824, 1402, 824), fill(0xFF7E3524));

        String time = two(cal.get(Calendar.HOUR_OF_DAY)) + ":" + two(cal.get(Calendar.MINUTE));
        text(c, time, 700, 1024, 50, 0xFF2A180C, Paint.Align.LEFT, "serif", .02f);
        boolean standing = v < .001f;
        long n = Math.round(Math.floor(at / HOUR + 1e-9)) + (standing ? 0 : 1);
        int due = (cal.get(Calendar.HOUR_OF_DAY) + (cal.get(Calendar.MINUTE) > 0 || !standing ? 1 : 0)) % 24;
        int stop = stopAt(standing ? at : n * HOUR);
        double into = into(at, HOUR);
        String where = local("Koralm Tunnel", "Koralmtunnel", "Túnel Koralm") + "  ·  km " + Math.round(KILOMETRES * clamp((float) (into / LENGTH))) + " / 33";
        text(c, into > 0 && into < LENGTH ? where : (standing ? local("Arrived", "Ankunft", "Chegada") : local("Next stop", "Nächster Halt", "Próxima parada") + "  " + two(due) + ":00") + "  ·  " + province(stop), 1222, 999, 18, 0xFF5A3D1B, Paint.Align.RIGHT, "sans-serif", .04f);
        text(c, STOPS[stop], 1222, 1030, 29, 0xFF2A180C, Paint.Align.RIGHT, "serif", .02f);
    }

    private static String two(int n) {
        return n < 10 ? "0" + n : "" + n;
    }
}

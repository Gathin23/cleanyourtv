package io.github.magicdude4eva.marbleclock;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;

import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;

/**
 * A rolling-ball clock. The wheel turns once a minute and lets one marble go at the top. Four wait on the upper rail;
 * the fifth tips them out and rolls on to the rail of fives; the twelfth of those rolls on to the hours.
 * Everything is worked out from the time, so it is right from the first frame.
 */
final class MarbleClockScene extends Scene {

    private static final float R = 25, STEP = 56, SPEED = 330;
    private static final float WX = 330, WY = 560, WR = 316;             // the wheel
    private static final int BRASS = 0xFFC79B52, BRIGHT = 0xFFF3D592, WOOD = 0xFF9C6238, WOOD2 = 0xFF6E4024;
    private static final int[] GLASS = {0xFFD8483C, 0xFFF0A02E, 0xFFF2D04C, 0xFF5DAE62, 0xFF35A3B5, 0xFF3F72C9, 0xFF8B5BC0, 0xFFE07FA0, 0xFFE9EEF2};

    // the gates: slot 0 of each rail
    private static final float MX = 1400, FX = 820, HX = 1480;

    private final Calendar cal = Calendar.getInstance();
    private final Route route = new Route(), toy = new Route();
    private final float atMinutes, atFives, atHours;
    private final Shader[] shade = new Shader[GLASS.length];
    private Bitmap wall, rails, wheel;

    /** A line to roll along, measured. */
    private static final class Route {
        final ArrayList<float[]> pts = new ArrayList<>();
        float length;
        float x, y;

        Route to(float x, float y) {
            if (!pts.isEmpty()) {
                float[] a = pts.get(pts.size() - 1);
                length += (float) Math.hypot(x - a[0], y - a[1]);
            }
            pts.add(new float[] {x, y, length});
            return this;
        }

        /** A rounded way through control points. */
        Route curve(float ax, float ay, float bx, float by, float x, float y) {
            float[] o = pts.get(pts.size() - 1);
            for (int i = 1; i <= 24; i++) {
                float t = i / 24f, u = 1 - t;
                to(u * u * u * o[0] + 3 * u * u * t * ax + 3 * u * t * t * bx + t * t * t * x,
                        u * u * u * o[1] + 3 * u * u * t * ay + 3 * u * t * t * by + t * t * t * y);
            }
            return this;
        }

        void at(float s) {
            s = Math.max(0, Math.min(length, s));
            int lo = 0, hi = pts.size() - 1;
            while (hi - lo > 1) {
                int m = (lo + hi) / 2;
                if (pts.get(m)[2] <= s) lo = m;
                else hi = m;
            }
            float[] a = pts.get(lo), b = pts.get(hi);
            float f = b[2] == a[2] ? 0 : (s - a[2]) / (b[2] - a[2]);
            x = a[0] + (b[0] - a[0]) * f;
            y = a[1] + (b[1] - a[1]) * f;
        }

        Path path(float drop) {
            Path p = new Path();
            for (int i = 0; i < pts.size(); i++) {
                if (i == 0) p.moveTo(pts.get(i)[0], pts.get(i)[1] + drop);
                else p.lineTo(pts.get(i)[0], pts.get(i)[1] + drop);
            }
            return p;
        }
    }

    MarbleClockScene(Context context) {
        // Marble centres. From the wheel, through the loop, to the minutes.
        route.to(WX, WY - WR + 4).curve(420, 250, 520, 300, 640, 330).curve(680, 340, 700, 343, 730, 343);
        for (int i = 1; i <= 40; i++) {
            double a = Math.PI / 2 - Math.PI * 2 * i / 40;
            route.to(730 + 20f * i / 40 + 54 * (float) Math.cos(a), 289 + 54 * (float) Math.sin(a));
        }
        route.curve(900, 352, 1000, 366, 1100, 375).to(MX, 389);
        atMinutes = route.length;
        route.curve(1500, 392, 1640, 420, 1640, 480).curve(1640, 540, 1580, 552, 1490, 556).to(FX, 588);
        atFives = route.length;
        route.curve(740, 592, 640, 620, 640, 672).curve(640, 722, 700, 738, 780, 741).to(HX, 772);
        atHours = route.length;
        toy.to(1852, 236).to(1700, 262);
        for (int i = 0; i < 4; i++) {
            float y = 286 + i * 130;
            boolean right = i % 2 == 0;
            toy.to(right ? 1800 : 1690, y + 24).curve(right ? 1826 : 1664, y + 34, right ? 1826 : 1664, y + 100, right ? 1800 : 1690, y + 130);
        }
        toy.to(1852, 846);
    }

    @Override
    void resized() {
        wall = rails = wheel = null;
    }

    @Override
    long skip(long now) {                                                // just before the next five minutes, then the hour
        cal.setTimeInMillis(now);
        long s = cal.get(Calendar.MINUTE) * 60L + cal.get(Calendar.SECOND);
        long next = s < 3300 && s % 300 < 270 ? s / 300 * 300 + 297 : 3597;
        return (next <= s ? next + 3600 - s : next - s) * 1000;
    }

    private static float slotX(int rail, int i) {
        return rail == 0 ? MX - i * STEP : rail == 1 ? FX + i * STEP : HX - i * STEP;
    }

    private static float slotY(int rail, float x) {
        return rail == 0 ? 375 + (x - 1100) * 14 / 300 : rail == 1 ? 556 + (1490 - x) * 32 / 670 : 741 + (x - 780) * 31 / 700;
    }

    private static float trough(float x) {
        return 884 + (1640 - x) * .035f;
    }

    /** Seconds after its release at which a marble has rolled this far: slow at the wheel, then steady. */
    private static float when(float s) {
        return .6f + s / SPEED;
    }

    private static float rolled(float t) {
        return t < 1.2f ? SPEED * t * t / 2.4f : SPEED * (t - .6f);
    }

    /** The colour of the marble let go in a given minute, the same wherever it lies. */
    private static int glass(long minute) {
        return (int) (rnd(minute, 9) * GLASS.length) % GLASS.length;
    }

    @Override
    void draw(Canvas c, long now, float t) {
        if (wall == null) wall = still(W, H, this::wall);
        if (rails == null) rails = still(W, H, this::rails);
        if (wheel == null) wheel = still(720, 720, this::wheel);
        put(c, wall, 0, 0);

        cal.setTimeInMillis(now);
        int hour = cal.get(Calendar.HOUR), m = cal.get(Calendar.MINUTE);
        float s = cal.get(Calendar.SECOND) + cal.get(Calendar.MILLISECOND) / 1000f;
        long id = Math.floorDiv(now, 60000L);
        int hours = hour == 0 ? 12 : hour, before = hours == 1 ? 12 : hours - 1;

        // a rail empties just before the marble that tips it gets there
        float tMin = when(atMinutes) - 1.7f, tFive = when(atFives) - 3.5f, tHour = when(atHours - 12 * STEP) - 1.7f;
        boolean five = m % 5 == 0, full = m == 0;
        // where the marble of this minute ends
        int rail = full ? 2 : five ? 1 : 0, slot = full ? (hours == 1 ? 0 : hours - 1) : five ? m / 5 - 1 : m % 5 - 1;
        float stop = (full ? atHours : five ? atFives : atMinutes) - slot * STEP, tStop = when(stop);
        boolean rolling = s < tStop;

        // the wheel
        c.save();
        c.translate(WX, WY);
        c.rotate(s * 6);
        put(c, wheel, -360, -360);
        c.restore();
        if (s > 31) {
            double a = Math.toRadians(s * 6 - 90);
            marble(c, WX + (WR - 4) * (float) Math.cos(a), WY + (WR - 4) * (float) Math.sin(a), glass(id + 1), t * 20);
        }

        // Those tipped out fall behind the rails and roll home.
        if (five) for (int i = 0; i < 4; i++) falling(c, 0, i, s - tMin - i * .12f, glass(id - 1 - (3 - i)));
        if (full) {
            for (int i = 0; i < 11; i++) falling(c, 1, i, s - tFive - i * .12f, glass(id - 5 * (11 - i)));
            if (hours == 1) for (int i = 0; i < 12; i++) falling(c, 2, i, s - tHour - i * .12f, glass(id - 60 * (12 - i)));
        }
        put(c, rails, 0, 0);

        // Those that wait.
        int minutes = five ? (s < tMin ? 4 : 0) : m % 5 - (rolling ? 1 : 0);
        for (int i = 0; i < minutes; i++) rest(c, 0, i, glass(five ? id - 4 + i : id - m % 5 + 1 + i));
        int fives = full ? (s < tFive ? 11 : 0) : m / 5 - (five && rolling ? 1 : 0);
        long top = id - m;
        for (int i = 0; i < fives; i++) rest(c, 1, i, glass(full ? id - 60 + 5 * (i + 1) : top + 5 * (i + 1)));
        int stack = full && rolling ? before : hours;
        if (full && hours == 1 && s > tHour && rolling) stack = 0;
        for (int i = 0; i < stack; i++) rest(c, 2, i, glass((full && rolling ? id - 60 : top) - 60L * (stack - 1 - i)));

        // The gates dip while their rail empties.
        gate(c, 0, five ? tip(s - tMin) : 0);
        gate(c, 1, full ? tip(s - tFive) : 0);
        gate(c, 2, full && hours == 1 ? tip(s - tHour) : 0);

        if (rolling) {
            float d = Math.min(stop, rolled(s));
            route.at(d);
            marble(c, route.x, route.y, glass(id), d / R * 57.3f);
        }

        // A little run that never stops.
        for (int i = 0; i < 4; i++) {
            float q = (t / 13 + i / 4f) % 1;
            if (q < .62f) {
                toy.at(toy.length * q / .62f);
                small(c, toy.x, toy.y, i);
            } else {
                small(c, 1852, 846 - (846 - 236) * (q - .62f) / .38f, i);
            }
        }
        for (int i = 0; i < 24; i++) {                                   // its chain
            float y = 236 + (i * 26 - t * 123.5f % 26 + 26);
            if (y < 852) c.drawCircle(1870, y, 3.4f, fill(BRASS));
        }

        String time = (cal.get(Calendar.HOUR_OF_DAY) < 10 ? "0" : "") + cal.get(Calendar.HOUR_OF_DAY) + (m < 10 ? ":0" : ":") + m;
        text(c, time, 960, 178, 84, 0xFFF1E3C4, Paint.Align.CENTER, "sans-serif-light", .02f);
        text(c, DateFormat.getDateInstance(DateFormat.FULL).format(new Date(now)), 960, 222, 26, 0xFF9DB0AC, Paint.Align.CENTER, "sans-serif", .04f);
    }

    private static float tip(float t) {
        return t < -.3f || t > 2 ? 0 : smooth((t + .3f) * 4) * (1 - smooth((t - 1.3f) * 2));
    }

    private void rest(Canvas c, int rail, int i, int colour) {
        float x = slotX(rail, i);
        marble(c, x, slotY(rail, x), colour, 40 + i * 77);
    }

    private void falling(Canvas c, int rail, int i, float t, int colour) {
        float x = slotX(rail, i), y = slotY(rail, x);
        if (t < 0) {
            rest(c, rail, i, colour);
            return;
        }
        float ground = trough(x), drop = (float) Math.sqrt(2 * (ground - y) / 1900);
        if (t < drop) {
            marble(c, x, y + 950 * t * t, colour, 40 + i * 77 + t * 200);
            return;
        }
        t -= drop;
        float q = x - 90 * t - 130 * t * t, hop = 30 * (float) Math.abs(Math.sin(t * 7)) * Math.max(0, 1 - t * 1.6f);
        if (q > 452) marble(c, q, trough(q) - hop, colour, -(x - q) / R * 57.3f);
    }

    private void gate(Canvas c, int rail, float open) {
        float x = slotX(rail, 0) + (rail == 1 ? -30 : 30), y = slotY(rail, slotX(rail, 0)) + R;
        c.save();
        c.rotate((rail == 1 ? -1 : 1) * 62 * open, x, y + 4);
        c.drawRoundRect(rail == 1 ? x - 4 : x - 26, y - 1, rail == 1 ? x + 26 : x + 4, y + 7, 4, 4, fill(BRIGHT));
        c.restore();
        c.drawCircle(x, y + 4, 8, fill(BRASS));
        c.drawCircle(x, y + 4, 3, fill(0xFF5A3D1B));
    }

    private void marble(Canvas c, float x, float y, int colour, float turn) {
        if (shade[colour] == null) {
            int k = GLASS[colour];
            shade[colour] = new RadialGradient(-.32f, -.38f, 1.5f, new int[] {mix(k, 0xFFFFFFFF, .55f), k, mix(k, 0xFF050A10, .72f)}, new float[] {0, .45f, 1}, Shader.TileMode.CLAMP);
        }
        c.save();
        c.translate(x, y);
        c.drawOval(-R * .8f, R * .78f, R * .9f, R * 1.12f, fill(0x44000000));
        c.save();
        c.scale(R, R);
        fill(0xFFFFFFFF).setShader(shade[colour]);
        c.drawCircle(0, 0, 1, p);
        p.setShader(null);
        c.restore();
        c.rotate(turn % 360);                                            // the twist inside the glass turns with it
        c.drawArc(-R * .62f, -R * .3f, R * .62f, R * .3f, 200, 150, false, stroke(0x99FFFFFF, 4));
        c.drawArc(-R * .55f, -R * .26f, R * .55f, R * .38f, 20, 140, false, stroke(alpha(mix(GLASS[colour], 0xFF101820, .5f), .7f), 4));
        c.restore();
        c.drawOval(x - R * .58f, y - R * .68f, x - R * .08f, y - R * .34f, fill(0xAAFFFFFF));
    }

    private void small(Canvas c, float x, float y, int i) {
        c.drawCircle(x, y, 11, fill(mix(GLASS[(i * 2 + 1) % GLASS.length], 0xFF050A10, .3f)));
        c.drawCircle(x - 1.5f, y - 2, 8.5f, fill(GLASS[(i * 2 + 1) % GLASS.length]));
        c.drawCircle(x - 4, y - 5, 2.6f, fill(0xCCFFFFFF));
    }

    // --- what stands still ------------------------------------------------------------------------------------------

    private void wall(Canvas c) {
        fill(0xFFFFFFFF).setShader(new RadialGradient(960, 420, 1250, new int[] {0xFF2A4A50, 0xFF182F36, 0xFF0A171C}, new float[] {0, .5f, 1}, Shader.TileMode.CLAMP));
        c.drawRect(-40, -40, W + 40, H + 40, p);
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 28; x++) {
                c.drawCircle(30 + x * 69, 26 + y * 69, 4, fill(0x33000000));
                c.drawCircle(30 + x * 69, 27.4f + y * 69, 3, fill(0x18FFFFFF));
            }
        }
        // the shelf it stands on
        fill(0xFFFFFFFF).setShader(new LinearGradient(0, 968, 0, 1080, 0xFF8A5530, 0xFF3A2114, Shader.TileMode.CLAMP));
        c.drawRect(-40, 968, W + 40, H + 40, p);
        c.drawRect(-40, 968, W + 40, 974, fill(0x66FFD9A0));
        for (int i = 0; i < 16; i++) c.drawLine(-20, 984 + i * 7, W + 20, 981 + i * 7 + 8 * rnd(i, 3), stroke(0x1A000000, 1 + 2 * rnd(i, 4)));
    }

    private void wheel(Canvas c) {
        c.translate(360, 360);
        Path rim = new Path();
        rim.setFillType(Path.FillType.EVEN_ODD);
        rim.addCircle(0, 0, 286, Path.Direction.CW);
        rim.addCircle(0, 0, 246, Path.Direction.CW);
        for (int i = 0; i < 6; i++) {
            c.save();
            c.rotate(i * 30);
            c.drawRect(-11, -250, 11, 250, fill(WOOD2));
            c.drawRect(-11, -250, -4, 250, fill(WOOD));
            c.restore();
        }
        c.drawPath(rim, fill(WOOD));
        c.drawCircle(0, 0, 286, stroke(WOOD2, 5));
        c.drawCircle(0, 0, 246, p);
        for (int i = 0; i < 60; i++) {
            c.save();
            c.rotate(i * 6);
            c.drawRect(-1.5f, -262, 1.5f, i % 5 == 0 ? -248 : -254, fill(0xAA3A2114));
            c.restore();
        }
        for (int i = 0; i < 12; i++) {                                   // the cups; the brass one carries the marble
            c.save();
            c.rotate(i * 30);
            boolean gold = i == 0;
            c.drawArc(-31, -345, 31, -283, 8, 164, false, stroke(gold ? BRIGHT : 0xFF7A8A8A, gold ? 9 : 6));
            c.drawRect(-5, -288, 5, -270, fill(gold ? BRIGHT : 0xFF7A8A8A));
            c.restore();
        }
        c.drawCircle(0, 0, 52, fill(BRASS));
        c.drawCircle(0, 0, 52, stroke(BRIGHT, 3));
        c.drawCircle(0, 0, 18, fill(0xFF5A3D1B));
    }

    private void track(Canvas c, Path path, float width) {
        c.drawPath(path, stroke(0x55000000, width + 5));
        c.drawPath(path, stroke(0xFF7E5A28, width));
        c.drawPath(path, stroke(BRIGHT, width * .3f));
    }

    private void post(Canvas c, float x, float y0) {
        c.drawRect(x - 9, y0, x + 9, 968, fill(WOOD2));
        c.drawRect(x - 9, y0, x - 2, 968, fill(WOOD));
        c.drawRect(x - 22, 954, x + 22, 970, fill(WOOD2));
    }

    private void rails(Canvas c) {
        // the wheel's stand
        c.drawPath(poly(WX - 16, WY, WX + 16, WY, WX + 150, 970, WX + 104, 970), fill(WOOD2));
        c.drawPath(poly(WX - 16, WY, WX + 16, WY, WX - 104, 970, WX - 150, 970), fill(WOOD));
        c.drawCircle(WX, WY, 26, fill(BRIGHT));
        c.drawCircle(WX, WY, 11, fill(0xFF5A3D1B));
        post(c, 610, 350);
        post(c, 1060, 396);
        post(c, 1560, 404);
        post(c, 1600, 740);
        // the trough home, into the hopper
        Path t = new Path();
        t.moveTo(1640, trough(1640) + R + 5);
        t.lineTo(440, trough(440) + R + 5);
        track(c, t, 11);
        c.drawPath(poly(352, 880, 478, 880, 452, 968, 372, 968), fill(WOOD));
        c.drawPath(poly(430, 880, 478, 880, 452, 968, 420, 968), fill(WOOD2));
        c.drawRect(346, 872, 484, 884, fill(BRASS));
        track(c, route.path(R + 5), 10);
        track(c, toy.path(13), 5);
        c.drawRect(1864, 226, 1876, 968, fill(WOOD2));
        for (int rail = 0; rail < 3; rail++) {
            int n = rail == 0 ? 4 : rail == 1 ? 11 : 12;
            for (int i = 0; i < n; i++) {
                float x = slotX(rail, i), y = slotY(rail, x) + R + 38;
                text(c, "" + (rail == 1 ? (i + 1) * 5 : i + 1), x, y + 8, 25, 0xFFE8D2A0, Paint.Align.CENTER, "serif", 0);
            }
        }
        sign(c, local("MINUTES", "MINUTEN", "MINUTOS"), 1232, 306);
        sign(c, local("FIVES", "FÜNFER", "CINCOS"), 1230, 506);
        sign(c, local("HOURS", "STUNDEN", "HORAS"), 1172, 690);
    }

    private void sign(Canvas c, String s, float x, float y) {
        c.drawRoundRect(x - 92, y - 21, x + 92, y + 15, 8, 8, fill(0xFF5A3D1B));
        c.drawRoundRect(x - 90, y - 19, x + 90, y + 13, 7, 7, fill(BRASS));
        text(c, s, x, y + 5, 20, 0xFF3A2610, Paint.Align.CENTER, "serif", .16f);
    }
}

package io.github.magicdude4eva.cuckooclock;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;

import java.util.Calendar;
import java.util.Locale;

/**
 * A chalet cuckoo clock on a parlour wall. On the hour the door opens, the bird calls the hours and the dancers turn;
 * at half past it calls once. The weights sink from midnight to midnight.
 */
final class CuckooClockScene extends Scene {

    private static final float CX = 960, DIAL = 508;
    /** Seconds from one call to the next. */
    private static final float CALL = 1.5f, LEAD = .7f, DANCE = 26;
    private static final int W1 = 0xFFA9683A, W2 = 0xFF8A4F2A, W3 = 0xFF5E331C, W4 = 0xFF3C2013, CREAM = 0xFFF4E8CF, GOLD = 0xFFD9AE5C, RED = 0xFFC0392B,
            GREEN = 0xFF4C7A45, DEEP = 0xFF2C5234;

    private final Context context;
    private final Calendar cal = Calendar.getInstance();
    private Bitmap wall, house, front;
    private boolean stillWinter;
    private int called = -1;
    private Shader glow;

    CuckooClockScene(Context context) {
        this.context = context;
    }

    @Override
    void resized() {
        wall = house = front = null;
    }

    @Override
    void stopped() {
        Sound.stop();
    }

    @Override
    long skip(long now) {
        cal.setTimeInMillis(now);
        long s = cal.get(Calendar.MINUTE) * 60L + cal.get(Calendar.SECOND), next = 3597 - s;
        return (next <= 0 ? next + 3600 : next) * 1000;
    }

    /** How many times it calls in this minute: the hours on the hour, once at half past, else none. */
    static int calls(int hour24, int minute) {
        return minute == 0 ? (hour24 % 12 == 0 ? 12 : hour24 % 12) : minute == 30 ? 1 : 0;
    }

    @Override
    void draw(Canvas c, long now, float t) {
        cal.setTimeInMillis(now);
        int hour = cal.get(Calendar.HOUR_OF_DAY), m = cal.get(Calendar.MINUTE), month = cal.get(Calendar.MONTH);
        float s = cal.get(Calendar.SECOND) + cal.get(Calendar.MILLISECOND) / 1000f, h = hour + m / 60f;
        boolean winter = month == Calendar.DECEMBER || month <= Calendar.FEBRUARY;
        if (wall == null || winter != stillWinter) {
            stillWinter = winter;
            wall = still(W, H, this::wall);
            house = still(W, H, this::house);
            front = still(W, H, this::front);
        }
        put(c, wall, 0, 0);
        calendar(c, 1530, 330);

        int n = calls(hour, m);
        float since = m % 30 == 0 ? s : -1, end = LEAD + n * CALL;
        float open = n == 0 || s > end + .8f ? 0 : smooth(s / .35f) * (1 - smooth((s - end) / .5f));
        int k = n > 0 && s >= LEAD && s < end ? (int) ((s - LEAD) / CALL) : -1;
        float beat = k < 0 ? 0 : (s - LEAD) / CALL - k;
        if (k >= 0 && k != called) Sound.call(context);
        called = k;

        // weights and pendulum hang behind the house
        float day = (h + s / 3600) / 24, swing = 11 * (float) Math.sin(t * Math.PI / .8);
        weight(c, 858, 730 + 200 * day, 1);
        weight(c, 1062, 752 + 150 * day, 1);
        chain(c, 884, 690, 800);
        chain(c, 1036, 690, 800);
        pendulum(c, swing);

        put(c, house, 0, 0);
        float night = h < 6 || h > 19 ? 1 : h < 8 ? (8 - h) / 2 : h > 17 ? (h - 17) / 2 : 0;
        lights(c, night, t);
        smoke(c, t);
        waterwheel(c, 716, 606, t);
        door(c, open, beat, k >= 0);
        dial(c, hour, m, s);
        put(c, front, 0, 0);
        dancers(c, m == 0 && s < DANCE ? s : -1, t);
        woodcutter(c, 1222, 652, t);
        if (winter) flakes(c, t);

        if (glow == null) {
            glow = new RadialGradient(960, 420, 1000, new int[] {0x30FFC87A, 0x10FFB060, 0x66000000}, new float[] {0, .5f, 1}, Shader.TileMode.CLAMP);
        }
        fill(0xFFFFFFFF).setShader(glow);
        c.drawRect(-40, -40, W + 40, H + 40, p);
        p.setShader(null);
    }

    // --- the parlour ------------------------------------------------------------------------------------------------

    private void wall(Canvas c) {
        c.drawRect(-40, -40, W + 40, H + 40, fill(0xFF35504A));
        for (int i = 0; i < 34; i++) c.drawRect(-40 + i * 60, -40, -10 + i * 60, 900, fill(0x12000000));
        for (int y = 0; y < 9; y++) {
            for (int x = 0; x < 17; x++) {                               // a small flower, printed over and over
                float a = 20 + x * 120 + (y % 2) * 60, b = 50 + y * 104;
                for (int q = 0; q < 5; q++) {
                    double r = q * 1.2566 - 1.57;
                    c.drawCircle(a + 8 * (float) Math.cos(r), b + 8 * (float) Math.sin(r), 4.6f, fill(0x2EE8D9A8));
                }
                c.drawCircle(a, b, 3.4f, fill(0x44D9AE5C));
                c.drawLine(a, b + 14, a, b + 34, stroke(0x24CFE0B0, 2.4f));
                c.drawOval(a, b + 18, a + 13, b + 25, fill(0x24CFE0B0));
            }
        }
        fill(0xFFFFFFFF).setShader(new LinearGradient(0, 884, 0, 1100, 0xFF6E4024, 0xFF3A2114, Shader.TileMode.CLAMP));
        c.drawRect(-40, 884, W + 40, H + 40, p);
        c.drawRect(-40, 872, W + 40, 892, fill(W2));
        c.drawRect(-40, 872, W + 40, 877, fill(0x55FFD9A0));
        for (int i = 0; i < 15; i++) {
            c.drawRect(-20 + i * 138, 916, 92 + i * 138, H + 40, fill(0x28000000));
            c.drawRect(-14 + i * 138, 922, 92 + i * 138, H + 40, fill(0xFF5E3820));
        }
        // a picture of home
        c.drawRect(222, 262, 562, 498, fill(0x44000000));
        c.drawRect(210, 246, 550, 482, fill(W3));
        c.drawRect(218, 254, 542, 474, fill(GOLD));
        c.drawRect(228, 264, 532, 464, fill(0xFFF0C59A));
        c.save();
        c.clipRect(228, 264, 532, 464);
        c.drawCircle(440, 330, 24, fill(0xFFFFF0CF));
        c.drawPath(poly(200, 470, 330, 300, 430, 470), fill(0xFF8C93B0));
        c.drawPath(poly(330, 300, 362, 352, 340, 344, 322, 362, 300, 340), fill(0xFFFFFFFF));
        c.drawPath(poly(360, 470, 480, 340, 580, 470), fill(0xFF6F7A9C));
        c.drawPath(poly(480, 340, 508, 374, 486, 368, 466, 380, 452, 370), fill(0xFFFFFFFF));
        c.drawPath(poly(200, 420, 400, 404, 560, 430, 560, 480, 200, 480), fill(0xFF5C8557));
        c.drawRect(290, 398, 330, 424, fill(CREAM));
        c.drawPath(poly(284, 400, 310, 380, 336, 400), fill(RED));
        c.drawRect(334, 384, 344, 424, fill(CREAM));
        c.drawPath(poly(332, 386, 339, 362, 346, 386), fill(RED));
        c.restore();
        c.drawLine(380, 200, 330, 247, stroke(0x88000000, 2));
        c.drawLine(380, 200, 430, 247, p);
        c.drawCircle(380, 199, 5, fill(GOLD));
        // the shadow of the clock
        c.drawPath(poly(990, 98, 1300, 360, 1300, 400, 1240, 380, 1240, 760, 740, 760, 740, 380, 680, 400), fill(0x33000000));
    }

    private void calendar(Canvas c, float x, float y) {
        c.drawRect(x + 9, y + 12, x + 199, y + 242, fill(0x44000000));
        c.drawRect(x, y, x + 190, y + 230, fill(0xFFD8CBB0));
        c.drawRect(x + 2, y, x + 188, y + 226, fill(0xFFFAF4E4));
        c.drawRect(x, y - 8, x + 190, y + 46, fill(RED));
        for (int i = 0; i < 2; i++) c.drawRect(x + 50 + i * 82, y - 20, x + 58 + i * 82, y + 8, fill(0xFF3A2114));
        Locale l = Locale.getDefault();
        text(c, String.valueOf(cal.getDisplayName(Calendar.MONTH, Calendar.LONG, l)).toUpperCase(l), x + 95, y + 34, 23, 0xFFFFF6E0, Paint.Align.CENTER, "sans-serif-medium", .06f);
        text(c, "" + cal.get(Calendar.DAY_OF_MONTH), x + 95, y + 162, 118, 0xFF3A2114, Paint.Align.CENTER, "serif", 0);
        text(c, String.valueOf(cal.getDisplayName(Calendar.DAY_OF_WEEK, Calendar.LONG, l)), x + 95, y + 206, 25, RED, Paint.Align.CENTER, "serif", .02f);
    }

    // --- the clock --------------------------------------------------------------------------------------------------

    private void planks(Canvas c, float x0, float y0, float x1, float y1) {
        for (float y = y0 + 26; y < y1; y += 26) {
            c.drawRect(x0, y, x1, y + 2.4f, fill(0x44200E06));
            c.drawRect(x0, y + 2.4f, x1, y + 4, fill(0x18FFE0B0));
        }
    }

    private void house(Canvas c) {
        c.drawPath(poly(784, 330, 960, 150, 1136, 330, 1136, 700, 784, 700), fill(W1));
        c.save();
        c.clipPath(poly(784, 330, 960, 150, 1136, 330, 1136, 700, 784, 700));
        planks(c, 784, 180, 1136, 700);
        c.drawRect(1080, 150, 1136, 700, fill(0x2A200E06));
        c.restore();
        for (int side = -1; side <= 1; side += 2) {                      // corner logs
            for (int i = 0; i < 13; i++) c.drawCircle(CX + side * 176, 346 + i * 28, 12, fill(i % 2 == 0 ? W2 : W3));
        }
        // the chimney
        c.drawRect(1066, 146, 1108, 260, fill(0xFF9A8F86));
        c.drawRect(1090, 146, 1108, 260, fill(0xFF6F655E));
        c.drawRect(1060, 138, 1114, 152, fill(0xFF7E746C));
        // the door's frame, carved
        c.drawRoundRect(906, 268, 1014, 392, 14, 14, fill(W4));
        c.drawRect(914, 276, 1006, 386, fill(0xFF1C0E08));
        // little windows either side, with shutters
        for (int side = -1; side <= 1; side += 2) {
            float x = CX + side * 108;
            c.drawRect(x - 23, 322, x + 23, 378, fill(CREAM));
            for (int q = -1; q <= 1; q += 2) {
                c.drawRect(x + q * 34 - 9, 320, x + q * 34 + 9, 380, fill(GREEN));
                c.drawLine(x + q * 34 - 5, 336, x + q * 34 + 5, 336, stroke(DEEP, 2));
                c.drawLine(x + q * 34 - 5, 362, x + q * 34 + 5, 362, p);
            }
        }
        // the dial
        c.drawCircle(CX + 3, DIAL + 6, 124, fill(0x55200E06));
        c.drawCircle(CX, DIAL, 122, fill(W3));
        c.drawCircle(CX, DIAL, 114, fill(W4));
        c.drawCircle(CX, DIAL, 118, stroke(GOLD, 2.4f));
        String[] roman = {"XII", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X", "XI"};
        for (int i = 0; i < 12; i++) {
            c.save();
            c.rotate(i * 30, CX, DIAL);
            text(c, roman[i], CX, DIAL - 80, 27, CREAM, Paint.Align.CENTER, "serif", -.02f);
            c.restore();
        }
        for (int i = 0; i < 60; i++) {
            c.save();
            c.rotate(i * 6, CX, DIAL);
            c.drawCircle(CX, DIAL - 109, i % 5 == 0 ? 2.6f : 1.3f, fill(GOLD));
            c.restore();
        }
        c.drawCircle(CX, DIAL, 40, stroke(0x66D9AE5C, 1.6f));
    }

    /** What hides the works: the roof, the balcony, the trees and flowers. */
    private void front(Canvas c) {
        // the ground plate
        c.drawRoundRect(624, 690, 1296, 724, 10, 10, fill(W3));
        c.drawRoundRect(624, 690, 1296, 702, 6, 6, fill(stillWinter ? 0xFFF4F7FA : GREEN));
        // two slopes of shingles
        for (int side = -1; side <= 1; side += 2) {
            c.drawPath(poly(CX, 74, CX + side * 268, 344, CX + side * 238, 372, CX, 134), fill(side < 0 ? W2 : W3));
            for (int i = 0; i < 13; i++) {
                float f = i / 13f, x = CX + side * (10 + f * 252), y = 96 + f * 254;
                c.drawPath(poly(x, y - 8, x + side * 20, y + 12, x + side * 6, y + 27, x - side * 13, y + 7), fill((i & 1) == 0 ? 0x30FFD9A0 : 0x30200E06));
            }
            c.drawPath(poly(CX, 134, CX + side * 238, 372, CX + side * 228, 380, CX, 150), fill(W4));
            if (stillWinter) {                                           // snow, with a soft lower edge
                Path snow = new Path();
                snow.moveTo(CX, 58);
                snow.lineTo(CX + side * 272, 330);
                snow.quadTo(CX + side * 284, 352, CX + side * 258, 350);
                for (int i = 0; i < 8; i++) {
                    float f = 1 - (i + 1) / 8f, x = CX + side * 250 * f, y = 98 + 250 * f;
                    snow.quadTo(x + side * 22, y + 30 + (i % 3) * 6, x, y);
                }
                snow.close();
                c.drawPath(snow, fill(side < 0 ? 0xFFF7FAFC : 0xFFD5DFEA));
            }
        }
        c.drawCircle(CX, 68, 12, fill(GOLD));
        // a carved heart and leaves under the gable
        for (int side = -1; side <= 1; side += 2) {
            c.drawCircle(CX + side * 8, 206, 10, fill(RED));
            for (int i = 0; i < 3; i++) {
                c.save();
                c.rotate(side * (62 + i * 24), CX, 216);
                c.drawOval(CX - 7, 158 + i * 6, CX + 7, 196 + i * 3, fill(i % 2 == 0 ? GREEN : DEEP));
                c.restore();
            }
        }
        c.drawPath(poly(CX - 17, 210, CX + 17, 210, CX, 232), fill(RED));
        // the balcony under the bird
        c.drawRect(806, 392, 1114, 402, fill(W3));
        // window boxes
        for (int side = -1; side <= 1; side += 2) {
            float x = CX + side * 108;
            c.drawRect(x - 34, 384, x + 34, 398, fill(W4));
            for (int i = 0; i < 9; i++) c.drawCircle(x - 30 + i * 7.5f, 382 - (i % 2) * 5, 5.4f, fill(stillWinter ? (i % 3 == 0 ? RED : DEEP) : i % 3 == 0 ? GREEN : i % 3 == 1 ? RED : 0xFFE87A8C));
        }
        // the dancers' arch
        c.drawRect(842, 648, 1078, 656, fill(W4));
        c.drawOval(846, 674, 1074, 704, fill(W2));
        c.drawOval(846, 670, 1074, 698, fill(W1));
        c.drawOval(862, 674, 1058, 694, stroke(0x55200E06, 2));
        tree(c, 802, 694, 118);
        tree(c, 638, 694, 96);
        tree(c, 1284, 694, 134);
        tree(c, 1128, 694, 104);
        // a fence
        for (int i = 0; i < 5; i++) c.drawRect(1146 + i * 13, 672, 1152 + i * 13, 696, fill(W1));
        c.drawRect(1142, 680, 1208, 684, fill(W2));
        // the carved base, tapering
        c.drawPath(poly(668, 724, 1252, 724, 1150, 762, 1040, 752, 960, 782, 880, 752, 770, 762), fill(W2));
        c.drawPath(poly(960, 724, 1252, 724, 1150, 762, 1040, 752, 960, 782), fill(W3));
        for (int i = -4; i <= 4; i++) {
            if (i == 0) continue;
            c.save();
            c.rotate(i * 13, CX + i * 54, 738);
            c.drawOval(CX + i * 54 - 24, 728, CX + i * 54 + 24, 748, fill((i & 1) == 0 ? GREEN : DEEP));
            c.drawLine(CX + i * 54 - 20, 738, CX + i * 54 + 20, 738, stroke(0x55FFFFFF, 1.4f));
            c.restore();
        }
        c.drawCircle(CX, 742, 15, fill(RED));
    }

    private void tree(Canvas c, float x, float y, float h) {
        c.drawRect(x - 5, y - h * .14f, x + 5, y, fill(W4));
        for (int i = 0; i < 4; i++) {
            float w = h * .28f * (1 - i * .2f), yy = y - h * (.1f + i * .2f);
            c.drawPath(poly(x - w, yy, x, yy - h * .36f, x + w, yy), fill(GREEN));
            c.drawPath(poly(x, yy, x, yy - h * .36f, x + w, yy), fill(DEEP));
            if (stillWinter) c.drawPath(poly(x - w * .5f, yy - h * .18f, x, yy - h * .36f, x + w * .5f, yy - h * .18f, x + w * .15f, yy - h * .22f, x - w * .1f, yy - h * .16f), fill(0xFFF4F7FA));
        }
    }

    private void lights(Canvas c, float night, float t) {
        for (int side = -1; side <= 1; side += 2) {
            float x = CX + side * 108, f = .92f + .08f * (float) Math.sin(t * 3 + side);
            c.drawRect(x - 18, 327, x + 18, 373, fill(mix(0xFF5B7F92, 0xFFFFCF70, night * f)));
            c.drawRect(x - 1.6f, 327, x + 1.6f, 373, fill(CREAM));
            c.drawRect(x - 18, 348, x + 18, 351, p);
            if (night > 0) c.drawCircle(x, 350, 58, fill(alpha(0xFFFFC56A, .10f * night)));
        }
    }

    private void smoke(Canvas c, float t) {
        for (int i = 0; i < 6; i++) {
            float f = (t * .11f + i / 6f) % 1;
            c.drawCircle(1087 + 26 * (float) Math.sin(f * 4 + i) * f + f * 34, 134 - f * 130, 7 + f * 24, fill(alpha(0xFFE9EDF0, .26f * (1 - f) * Math.min(1, f * 7))));
        }
    }

    private void door(Canvas c, float open, float beat, boolean calling) {
        if (open > 0) {
            fill(0xFFFFFFFF).setShader(new RadialGradient(CX, 340, 80, 0xFF8A5326, 0xFF1C0E08, Shader.TileMode.CLAMP));
            c.drawRect(914, 276, 1006, 386, p);
            p.setShader(null);
            // the bird leans out and bows at each of its two notes
            float first = calling ? pulse(beat, .02f, .22f) : 0, second = calling ? pulse(beat, .24f, .56f) : 0, bow = Math.max(first, second);
            bird(c, CX, 386 - 4 * open, .62f + .40f * open + .06f * bow, bow, calling && beat < .56f);
        }
        for (int side = -1; side <= 1; side += 2) {                      // two wings of the door swing outwards
            float w = 46 * (1 - open) + 13 * open, x = CX + side * 46;
            float in = x - side * w * (open > .5f ? -1 : 1), lift = 9 * open;
            c.drawPath(poly(x, 276, in, 276 - lift, in, 386 + lift, x, 386), fill(open > .5f ? W2 : W1));
            c.drawPath(poly(x, 276, in, 276 - lift, in, 386 + lift, x, 386), stroke(W4, 2.5f));
            if (open < .5f) {
                c.drawCircle((x + in) / 2, 331, 9 * (1 - open), fill(RED));
                c.drawCircle(in + side * 6, 344, 3, fill(GOLD));
            }
        }
    }

    private static float pulse(float v, float a, float b) {
        return v < a || v > b ? 0 : (float) Math.sin(Math.PI * (v - a) / (b - a));
    }

    private void bird(Canvas c, float x, float y, float k, float bow, boolean beak) {
        c.save();
        c.translate(x, y + bow * 4);
        c.scale(k * 1.35f, k * 1.35f);
        c.rotate(bow * 9);
        float flap = bow * 24;
        for (int side = -1; side <= 1; side += 2) {
            c.save();
            c.rotate(side * -flap, side * 14, -44);
            c.drawPath(poly(side * 12, -50, side * 34, -30, side * 28, -8, side * 14, -14), fill(0xFF4E6B86));
            c.drawLine(side * 17, -36, side * 27, -20, stroke(0xFF36506A, 2.4f));
            c.restore();
        }
        c.drawOval(-20, -60, 20, -2, fill(0xFF6D8CA8));
        c.drawOval(-14, -46, 14, -2, fill(0xFFF3EDE0));
        for (int i = 0; i < 4; i++) c.drawLine(-9 + i % 2, -36 + i * 8, 9 - i % 2, -36 + i * 8, stroke(0xFF7A8792, 2));
        c.drawCircle(0, -66, 18, fill(0xFF6D8CA8));
        c.drawCircle(-8, -70, 4.6f, fill(0xFFFFF2C0));
        c.drawCircle(8, -70, 4.6f, p);
        c.drawCircle(-7.6f, -69.4f, 2.5f, fill(0xFF14100C));
        c.drawCircle(8.4f, -69.4f, 2.5f, p);
        float gape = beak ? 3 + 6 * bow : 0;
        c.drawPath(poly(-7, -63, 7, -63, 0, -52 - gape * .3f), fill(0xFFF0A02E));
        if (gape > 0) c.drawPath(poly(-6, -60, 6, -60, 0, -49 + gape), fill(0xFFC8641E));
        c.drawPath(poly(-7, -63, 7, -63, 0, -55), fill(0xFFF0A02E));
        c.restore();
    }

    private void dial(Canvas c, int hour, int m, float s) {
        hand(c, (hour % 12 + m / 60f) * 30, 62, 15);
        hand(c, (m + s / 60) * 6, 92, 11);
        c.drawCircle(CX, DIAL, 8, fill(GOLD));
    }

    /** A carved hand: a stem, a pierced leaf and a point. */
    private void hand(Canvas c, float deg, float len, float leaf) {
        c.save();
        c.rotate(deg, CX, DIAL);
        c.drawLine(CX, DIAL + 12, CX, DIAL - len + 8, stroke(CREAM, 5));
        c.drawPath(poly(CX, DIAL - len, CX + leaf * .8f, DIAL - len + 22, CX, DIAL - len + 34, CX - leaf * .8f, DIAL - len + 22), fill(CREAM));
        c.drawCircle(CX - leaf * .5f, DIAL - len + 34, leaf * .42f, p);
        c.drawCircle(CX + leaf * .5f, DIAL - len + 34, leaf * .42f, p);
        c.restore();
    }

    private void chain(Canvas c, float x, float y0, float y1) {
        for (float y = y0; y < y1; y += 11) c.drawOval(x - 3.6f, y, x + 3.6f, y + 12, stroke(0xFFB08A45, 2.2f));
    }

    private void weight(Canvas c, float x, float y, float k) {           // a pine cone of iron
        chain(c, x, 690, y);
        c.save();
        c.translate(x, y);
        c.scale(k, k);
        c.drawRect(-4, -4, 4, 10, fill(GOLD));
        c.drawPath(poly(-12, 6, 12, 6, 25, 34, 23, 74, 9, 112, 0, 120, -9, 112, -23, 74, -25, 34), fill(0xFF6B4A2E));
        for (int r = 0; r < 8; r++) {
            float w = r < 2 ? 14 + r * 8 : 25 - Math.max(0, r - 4) * 5.4f;
            for (int i = 0; i < 4; i++) {
                float q = -w + (i + (r % 2) * .5f) * w * .58f, yy = 10 + r * 13;
                c.drawPath(poly(q - 7, yy, q + 7, yy, q, yy + 14), fill(i < 2 ? 0xFF8A6440 : 0xFF543820));
            }
        }
        c.restore();
    }

    private void pendulum(Canvas c, float deg) {
        c.save();
        c.rotate(deg, CX, 560);
        c.drawRect(CX - 3.5f, 560, CX + 3.5f, 890, fill(W2));
        c.translate(CX, 892);
        for (int i = 0; i < 5; i++) {                                    // a carved leaf
            c.save();
            c.rotate((i - 2) * 38);
            c.drawPath(poly(0, 8, 17, -22, 9, -30, 0, -60, -9, -30, -17, -22), fill(i % 2 == 0 ? W1 : W2));
            c.drawLine(0, 0, 0, -48, stroke(W3, 2));
            c.restore();
        }
        c.drawCircle(0, 4, 25, fill(GOLD));
        c.drawCircle(0, 4, 25, stroke(W3, 3));
        c.drawArc(-17, -13, 17, 21, 190, 80, false, stroke(0x99FFF4D0, 4));
        c.restore();
    }

    private void waterwheel(Canvas c, float x, float y, float t) {
        c.drawRect(x, y - 62, x + 72, y - 54, fill(W3));
        c.drawRect(x, y - 67, x + 72, y - 62, fill(0xFF6FB3D0));
        c.save();
        c.translate(x, y + 26);
        c.rotate(-t * 40 % 360);
        for (int i = 0; i < 10; i++) {
            c.save();
            c.rotate(i * 36);
            c.drawRect(-3, -60, 3, 0, fill(W2));
            c.drawRect(-13, -64, 13, -55, fill(W1));
            c.restore();
        }
        c.drawCircle(0, 0, 53, stroke(W3, 8));
        c.drawCircle(0, 0, 53, stroke(W1, 3));
        c.drawCircle(0, 0, 10, fill(W4));
        c.restore();
        // the water: off the channel on to the top paddle, down the outside with the wheel, into the pond
        float cy = y + 26, r = 67;
        c.drawPath(poly(x - 5, y - 67, x + 1, y - 67, x + 1, y - 60, x - 1, cy - 62, x - 9, cy - 62), fill(0xFF8CC6DE));
        c.drawArc(x - r, cy - r, x + r, cy + r, 152, 113, false, stroke(0xFF8CC6DE, 7));
        c.drawPath(poly(x - 63, cy + 28, x - 56, cy + 31, x - 52, y + 84, x - 61, y + 84), fill(0xFF8CC6DE));
        for (int i = 0; i < 12; i++) {
            float f = (t * .36f + i / 12f) % 1;
            c.drawArc(x - r, cy - r, x + r, cy + r, 262 - 106 * f, 4, false, stroke(alpha(0xFFFFFFFF, .75f), 2.4f));
        }
        for (int i = 0; i < 4; i++) {
            float f = (t * 1.6f + i / 4f) % 1;
            c.drawCircle(x - 57 + (i - 1.5f) * 9 * f, y + 80 - 22 * f * (1 - f) * 2, 2.6f * (1 - f) + .8f, fill(alpha(0xFFFFFFFF, .8f * (1 - f))));
        }
        c.drawOval(x - 72, y + 76, x + 62, y + 92, fill(0xFF6FB3D0));
        float ripple = t * .8f % 1;
        c.drawOval(x - 40 - 22 * ripple, y + 84 - 5 * ripple, x - 32 + 22 * ripple, y + 84 + 5 * ripple, stroke(alpha(0xFFFFFFFF, .6f * (1 - ripple)), 1.6f));
    }

    private void dancers(Canvas c, float since, float t) {
        // They turn after the calls on the hour, and end where they began.
        float f = since < 0 ? 0 : since / DANCE, turn = 360 * 4 * smooth(f);
        int[] skirt = {RED, 0xFF3E6FA8, 0xFFD98E2B, GREEN};
        for (int pass = 0; pass < 2; pass++) {
            for (int i = 0; i < 4; i++) {
                double a = Math.toRadians(turn + i * 90 + 45);
                boolean behind = Math.sin(a) < 0;
                if (behind != (pass == 0)) continue;
                float x = CX + 84 * (float) Math.cos(a), y = 684 + 9 * (float) Math.sin(a), k = behind ? .86f : 1;
                float hop = since < 0 ? 0 : 3 * (float) Math.abs(Math.sin(since * 6 + i));
                couple(c, x, y - hop, k, skirt[i], (float) Math.sin(a * 2) * 3);
            }
        }
    }

    private void couple(Canvas c, float x, float y, float k, int colour, float lean) {
        c.save();
        c.translate(x, y);
        c.scale(k, k);
        c.rotate(lean);
        c.drawRect(-11, -16, -8, 0, fill(0xFFF0E8D8));                    // he: leather breeches, green hat
        c.drawRect(-6, -16, -3, 0, p);
        c.drawRect(-13, -24, -1, -13, fill(0xFF7A5230));
        c.drawRect(-13, -36, -1, -22, fill(0xFFF7F2E6));
        c.drawLine(-10, -36, -10, -22, stroke(DEEP, 2));
        c.drawLine(-4, -36, -4, -22, p);
        c.drawCircle(-7, -42, 5.4f, fill(0xFFF0C8A0));
        c.drawRect(-14, -47, 0, -45, fill(DEEP));
        c.drawPath(poly(-12, -46, -10, -53, -4, -53, -2, -46), p);
        c.drawPath(poly(8, -28, 19, 0, -1, 0), fill(colour));             // she: a dirndl and plaits
        c.drawPath(poly(8, -24, 13, -2, 4, -2), fill(0xFFF7F2E6));
        c.drawRect(4, -36, 12, -24, fill(mix(colour, 0xFF000000, .35f)));
        c.drawCircle(8, -42, 5.4f, fill(0xFFF0C8A0));
        c.drawArc(2, -49, 14, -37, 180, 180, true, fill(0xFFD9A441));
        c.drawLine(13, -42, 15, -32, stroke(0xFFD9A441, 2.6f));
        c.drawLine(-3, -32, 5, -32, stroke(0xFFF0C8A0, 2.6f));
        c.restore();
    }

    private void woodcutter(Canvas c, float x, float y, float t) {
        float f = t / 2.4f % 1, axe = f < .55f ? 115 * smooth(f / .55f) : f < .66f ? 115 * (1 - (f - .55f) / .11f) : 0;
        c.drawRect(x - 42, y + 18, x - 14, y + 42, fill(W2));            // the block, and a log that splits
        c.drawOval(x - 42, y + 13, x - 14, y + 23, fill(W1));
        float split = f > .64f && f < .95f ? smooth((f - .64f) * 6) * 8 : 0;
        c.drawRect(x - 33 - split, y + 1, x - 28 - split, y + 17, fill(0xFFD9B27A));
        c.drawRect(x - 28 + split, y + 1, x - 23 + split, y + 17, fill(0xFFC79A60));
        c.drawRect(x - 3, y + 22, x + 2, y + 42, fill(0xFF4A3524));
        c.drawRect(x + 6, y + 22, x + 11, y + 42, p);
        c.drawRect(x - 5, y - 4, x + 13, y + 26, fill(RED));
        c.drawLine(x, y - 4, x, y + 22, stroke(0xFF3A2114, 2.4f));
        c.drawLine(x + 8, y - 4, x + 8, y + 22, p);
        c.drawCircle(x + 4, y - 12, 8, fill(0xFFF0C8A0));
        c.drawArc(x - 4, y - 18, x + 12, y - 2, 0, 180, true, fill(0xFF8A5A30));
        c.drawPath(poly(x - 6, y - 15, x + 4, y - 32, x + 14, y - 15), fill(DEEP));
        c.save();
        c.rotate(axe, x + 2, y + 4);
        c.drawLine(x + 2, y + 4, x - 28, y + 1, stroke(W1, 4));
        c.drawPath(poly(x - 31, y - 4, x - 23, y - 3, x - 22, y + 11, x - 32, y + 13), fill(0xFFB9C2C8));
        c.drawLine(x + 4, y + 4, x - 12, y + 3, stroke(RED, 6));
        c.restore();
    }

    /** Snow falls only within the little scene, as in a toy. */
    private void flakes(Canvas c, float t) {
        for (int i = 0; i < 46; i++) {
            float f = (t * (.05f + .04f * rnd(i, 3)) + rnd(i, 1)) % 1;
            boolean left = i % 2 == 0;
            float x = (left ? 640 : 1130) + 150 * rnd(i, 2) + 9 * (float) Math.sin(t + i), y = 400 + 290 * f;
            c.drawCircle(x, y, 1.6f + 1.6f * rnd(i, 4), fill(alpha(0xFFFFFFFF, .75f * Math.min(1, Math.min(f, 1 - f) * 8))));
        }
    }
}

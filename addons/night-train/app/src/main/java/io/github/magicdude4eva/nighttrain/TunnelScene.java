package io.github.magicdude4eva.nighttrain;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

/** The Koralm tunnel between Graz and Carinthia, 32.9 km long, and what lives in it. */
abstract class TunnelScene extends PlacesScene {
    static final float KILOMETRES = 32.9f;
    /** Four minutes at full speed; it starts well after Graz. */
    static final float LENGTH = 430 * 240f;
    private static final float FACE = 620, FIRST = 5600, APART = 6900;
    private static final int WALL = 0xFF0B0C12, ROCK_DARK = 0xFF1D1917, ROCK_LIGHT = 0xFF3A322D, BONE = 0xFFD9CFB4;

    /** How far into the tunnel the middle of the window is, in pixels of track: negative before it, more than LENGTH after it. */
    static double into(double at, double hour) {
        double lap = hour * STOPS.length;
        return at + 960 - (Math.floor(at / lap) * lap + (GRAZ + .4) * hour);
    }

    /** Nothing but tunnel in the window: the country outside need not be drawn. */
    static boolean inside(double into) {
        return into > 700 && into < LENGTH - 700;
    }

    void koralm(Canvas c, double into) {
        if (into < -2600 || into > LENGTH + 2600) return;
        draw(c);
        float x0 = (float) (960 - into), x1 = x0 + LENGTH;
        portal(c, x0 - FACE, x0, true);
        portal(c, x1, x1 + FACE, false);
        c.save();
        c.clipRect(Math.max(0, x0), 0, Math.min(1920, x1), 1080);
        c.drawRect(0, 0, 1920, 1080, fill(WALL));
        float from = x0 + (float) Math.floor(-x0 / 360) * 360;
        for (float x = from; x < 1920; x += 360) box(0xFF12141C, x, 0, x + 5, 745);                 // the rings of the lining
        box(0xFF171922, 0, 236, 1920, 241);                                                          // cables
        box(0xFF171922, 0, 252, 1920, 255);
        box(0xFF14161E, 0, 745, 1920, 1080);                                                         // the walkway
        box(0xFF20232D, 0, 745, 1920, 750);
        int first = Math.round((-x0 - FIRST) / APART);
        for (int i = Math.max(0, first - 1); i <= Math.min(13, first + 1); i++) {
            float x = x0 + FIRST + i * APART;
            if (x < -900 || x > 2800) continue;
            c.save();
            c.translate(x, 0);
            thing(c, i);
            c.restore();
        }
        for (float x = x0 + (float) Math.floor(-x0 / 1150) * 1150 - 575; x < 2200; x += 1150) {        // lamps
            glow(c, x, 150, 260, 120, 0xFFFFC56A, .20f);
            c.drawRoundRect(x - 40, 143, x + 40, 156, 6, 6, fill(0xFFFFE2A8));
        }
        box(0xFF262A35, 0, 676, 1920, 681);                                                          // the handrail
        for (float x = from; x < 1920; x += 180) box(0xFF262A35, x + 90, 676, x + 95, 746);
        bats(c, (float) (into - FIRST + 700) / 9000);
        bats(c, (float) (into - FIRST - 11 * APART + 700) / 9000);
        c.restore();
    }

    private void portal(Canvas c, float a, float b, boolean entry) {
        if (b < 0 || a > 1920) return;
        int wall = near(0xFFB9B2A6), dark = near(0xFF948D82);
        box(wall, a, 0, b, 1080);
        for (int i = 0; i < 9; i++) box(dark, a, i * 128, b, i * 128 + 4);
        box(near(0xFF7C766C), entry ? b - 46 : a, 0, entry ? b : a + 46, 1080);
        if (!entry) return;
        float x = (a + b) / 2 - 20;
        c.drawRoundRect(x - 262, 300, x + 262, 470, 14, 14, fill(near(0xFFF4F1E8)));
        c.drawRoundRect(x - 254, 308, x + 254, 462, 10, 10, fill(near(0xFF17376E)));
        text(c, "KORALMTUNNEL", x, 380, 56, near(0xFFFFFFFF), Paint.Align.CENTER, "sans-serif-medium", .02f);
        text(c, local("32.9 km", "32,9 km", "32,9 km"), x, 436, 38, near(0xFFFFD98A), Paint.Align.CENTER, "sans-serif", .04f);
    }

    private void thing(Canvas c, int i) {
        switch (i) {
            case 1: eyes(c); break;
            case 2: miner(c); break;
            case 3: painting(c); break;
            case 4: exit(c); break;
            case 5: skeleton(c); break;
            case 6: border(c); break;
            case 7: ghost(c); break;
            case 8: crystals(c); break;
            case 9: shrine(c); break;
            case 10: mole(c); break;
            case 12: cuckoo(c); break;
            case 13: krampus(c); break;
            default:                                                     // 0 and 11: a roost, its bats are on the wing
                cavern(c, 330, 190, 5);
                for (int q = 0; q < 6; q++) hanging(c, -220 + q * 88, 330 + 26 * rnd(q, 801), .9f + .3f * rnd(q, 802));
        }
    }

    private static final int[] FALLOFF = {100, 76, 54, 34};

    void glow(Canvas c, float x, float y, float rx, float ry, int colour, float strength) {
        for (int k : FALLOFF) c.drawOval(x - rx * k / 100, y - ry * k / 100, x + rx * k / 100, y + ry * k / 100, fill(alpha(colour, strength * .4f)));
    }

    /** A hole in the lining with bare rock behind it. */
    private void cavern(Canvas c, float w, float h, int seed) {
        for (int k = 0; k < 2; k++) {
            Path hole = new Path();
            for (int i = 0; i < 22; i++) {
                double a = i * Math.PI * 2 / 22;
                float r = (.90f + .16f * rnd(i, 810 + seed)) * (k == 0 ? 1.06f : 1);
                float x = w * r * (float) Math.cos(a), y = 480 + h * r * (float) Math.sin(a);
                if (i == 0) hole.moveTo(x, y);
                else hole.lineTo(x, y);
            }
            hole.close();
            c.drawPath(hole, fill(k == 0 ? ROCK_LIGHT : ROCK_DARK));
        }
        for (int i = 0; i < 9; i++) {
            float x = w * 1.3f * (rnd(i, 830 + seed) - .5f), y = 480 + h * 1.2f * (rnd(i, 840 + seed) - .5f);
            shape(0xFF282220, x, y, x + 40, y - 22, x + 74, y + 4, x + 30, y + 20);
        }
    }

    // --- bats ---------------------------------------------------------------------------------------------------

    /** A colony that keeps up with the train for a while: f runs from 0 to 1. */
    private void bats(Canvas c, float f) {
        if (f < 0 || f > 1) return;
        for (int i = 0; i < 9; i++) {
            float late = .22f * rnd(i, 851), q = (f - late) / .78f;
            if (q < 0) continue;
            float x = 1750 - 1650 * q + 90 * (float) Math.sin(seconds * (1.1f + rnd(i, 852)) + i);
            float y = 440 + 210 * (rnd(i, 853) - .5f) + 60 * (float) Math.sin(seconds * (1.9f + rnd(i, 854)) + i * 2);
            bat(x, y, 1.1f + 1.2f * rnd(i, 855), (float) Math.sin(seconds * (15 + 5 * rnd(i, 856)) + i));
        }
    }

    private void bat(float x, float y, float k, float flap) {
        int fur = 0xFF6A6078, skin = 0xFF4A4258;
        for (int d = -1; d <= 1; d += 2) {
            float up = -34 * k * flap;
            shape(skin, x, y - 6 * k, x + d * 30 * k, y - 12 * k + up * .6f, x + d * 66 * k, y + up, x + d * 52 * k, y + 12 * k + up * .7f,
                    x + d * 38 * k, y + 6 * k + up * .5f, x + d * 24 * k, y + 16 * k + up * .3f, x + d * 12 * k, y + 8 * k);
            line(fur, 2.4f * k, x, y - 4 * k, x + d * 30 * k, y - 12 * k + up * .6f);
            line(fur, 2.4f * k, x + d * 30 * k, y - 12 * k + up * .6f, x + d * 66 * k, y + up);
            shape(fur, x + d * 2 * k, y - 14 * k, x + d * 8 * k, y - 28 * k, x + d * 10 * k, y - 12 * k);
        }
        g().drawOval(x - 9 * k, y - 10 * k, x + 9 * k, y + 16 * k, fill(fur));
        disc(fur, x, y - 12 * k, 9 * k);
        disc(0xFFFFD76A, x - 3.6f * k, y - 13 * k, 2.2f * k);
        disc(0xFFFFD76A, x + 3.6f * k, y - 13 * k, 2.2f * k);
    }

    private void hanging(Canvas c, float x, float y, float k) {
        float sway = 5 * (float) Math.sin(seconds * 1.3f + x);
        line(0xFF6A6078, 3 * k, x, y - 14 * k, x + sway * .3f, y + 6 * k);
        shape(0xFF4A4258, x - 6 * k, y, x + 6 * k, y, x + 21 * k + sway, y + 42 * k, x + 8 * k + sway, y + 82 * k, x - 8 * k + sway, y + 82 * k, x - 21 * k + sway, y + 42 * k);
        line(0xFF342D40, 2 * k, x, y + 6 * k, x + sway, y + 78 * k);
        disc(0xFF6A6078, x + sway, y + 88 * k, 11 * k);
        shape(0xFF6A6078, x + sway - 9 * k, y + 92 * k, x + sway - 11 * k, y + 110 * k, x + sway - 1 * k, y + 98 * k);
        shape(0xFF6A6078, x + sway + 9 * k, y + 92 * k, x + sway + 11 * k, y + 110 * k, x + sway + 1 * k, y + 98 * k);
        if ((seconds + x * .01f) % 3.1f > .3f) {
            disc(0xFFFFD76A, x + sway - 4 * k, y + 88 * k, 2.4f * k);
            disc(0xFFFFD76A, x + sway + 4 * k, y + 88 * k, 2.4f * k);
        }
    }

    // --- the others ---------------------------------------------------------------------------------------------

    private void eyes(Canvas c) {
        cavern(c, 420, 220, 1);
        int[] colours = {0xFFFFE066, 0xFF9CF27A, 0xFFFF7A55, 0xFF8FE3FF};
        for (int i = 0; i < 11; i++) {
            float x = -330 + 660 * rnd(i, 861), y = 350 + 250 * rnd(i, 862), k = 8 + 13 * rnd(i, 863);
            float shut = (seconds * (.8f + .5f * rnd(i, 864)) + i) % 3.4f < .22f ? .12f : 1;
            for (int d = -1; d <= 1; d += 2) {
                g().drawOval(x + d * k * 1.3f - k, y - k * shut, x + d * k * 1.3f + k, y + k * shut, fill(colours[i % 4]));
                if (shut == 1) g().drawOval(x + d * k * 1.3f - k * .26f - k * .2f, y - k * .8f, x + d * k * 1.3f + k * .26f - k * .2f, y + k * .8f, fill(0xFF14100E));
            }
        }
    }

    private void miner(Canvas c) {
        cavern(c, 330, 250, 2);
        float wave = (float) Math.sin(seconds * 5);
        glow(c, 150, 600, 270, 220, 0xFFFFB347, .5f);
        shape(0xFF6B5138, -230, 730, -200, 640, -60, 640, -40, 730);                                // a cart full of ore
        for (int i = 0; i < 6; i++) disc(i % 2 == 0 ? 0xFFE0B23C : 0xFF8E8478, -190 + i * 25, 634 - 10 * (i % 3), 18);
        disc(0xFF2C2A2E, -190, 736, 17);
        disc(0xFF2C2A2E, -80, 736, 17);
        box(0xFF2F4B7A, -8, 640, 14, 738);
        box(0xFF2F4B7A, 26, 640, 48, 738);
        box(0xFF1E1A1A, -14, 728, 16, 744);
        box(0xFF1E1A1A, 24, 728, 54, 744);
        g().drawRoundRect(-22, 520, 62, 660, 22, 22, fill(0xFFE5732B));
        box(0xFFFFE27A, -22, 580, 62, 594);
        line(0xFFE5732B, 24, 52, 545, 128, 590);                                                     // the lantern
        disc(0xFFEBC19C, 134, 592, 14);
        line(0xFF2C2A2E, 4, 134, 600, 134, 622);
        g().drawRoundRect(112, 620, 156, 676, 8, 8, fill(0xFF4A3B2A));
        g().drawRoundRect(118, 628, 150, 668, 6, 6, fill(0xFFFFE08A));
        line(0xFFE5732B, 24, -12, 545, -72 + 14 * wave, 470);                                        // hello
        line(0xFFE5732B, 22, -72 + 14 * wave, 470, -70 + 46 * wave, 412);
        disc(0xFFEBC19C, -70 + 50 * wave, 398, 17);
        disc(0xFFEBC19C, 20, 482, 38);
        shape(0xFFE8E1D2, -14, 494, 54, 494, 44, 540, 20, 556, -4, 540);
        disc(0xFF2C2A2E, 6, 478, 4.5f);
        disc(0xFF2C2A2E, 34, 478, 4.5f);
        disc(0xFFDE9C7C, 20, 490, 8);
        g().drawArc(-24, 424, 64, 512, 180, 180, true, fill(0xFFF2C531));
        box(0xFFF2C531, -34, 464, 74, 472);
        disc(0xFFFFFFFF, 20, 442, 11);
        glow(c, 20, 442, 60, 50, 0xFFFFFFFF, .4f);
    }

    /** Someone was here before the engineers, and had seen a train. */
    private void painting(Canvas c) {
        cavern(c, 460, 230, 3);
        glow(c, 0, 480, 430, 210, 0xFFFFB347, .3f);
        int ochre = 0xFFB5562B;
        for (int i = 0; i < 3; i++) {
            float x = -330 + i * 150, y = 420 + 26 * (i % 2), leap = 8 * (float) Math.sin(seconds * 6 + i);
            shape(ochre, x, y, x + 78, y - 8, x + 92, y + 22, x + 74, y + 32, x + 4, y + 30);
            shape(ochre, x + 74, y, x + 98, y - 32, x + 116, y - 22, x + 92, y + 14);
            c.drawArc(x + 54, y - 74, x + 108, y - 20, 180, 130, false, stroke(ochre, 6));
            line(ochre, 7, x + 10, y + 28, x + 2 - leap, y + 74);
            line(ochre, 7, x + 24, y + 28, x + 30 + leap, y + 74);
            line(ochre, 7, x + 66, y + 28, x + 58 - leap, y + 74);
            line(ochre, 7, x + 80, y + 28, x + 90 + leap, y + 74);
        }
        for (int i = 0; i < 3; i++) {                                    // hunters
            float x = -300 + i * 92, y = 590;
            disc(ochre, x, y - 46, 9);
            line(ochre, 6, x, y - 38, x + 4, y);
            line(ochre, 5, x + 4, y, x - 12, y + 30);
            line(ochre, 5, x + 4, y, x + 20, y + 30);
            line(ochre, 4, x - 14, y - 6, x + 44, y - 46);
        }
        box(ochre, 128, 470, 330, 520);                                  // the train
        box(ROCK_DARK, 146, 480, 180, 498);
        box(ROCK_DARK, 196, 480, 230, 498);
        box(ROCK_DARK, 246, 480, 280, 498);
        shape(ochre, 330, 470, 372, 500, 372, 520, 330, 520);
        for (int i = 0; i < 5; i++) c.drawCircle(152 + i * 46, 530, 12, stroke(ochre, 6));
        for (int k = 0; k < 2; k++) {                                    // a hand
            float x = 200 + k * 110, y = 610;
            disc(ochre, x, y, 19);
            for (int i = 0; i < 5; i++) line(ochre, 8, x, y, x + 40 * (float) Math.sin(-1.1f + i * .5f), y - 42 * (float) Math.cos(-1.1f + i * .5f));
        }
    }

    /** The emergency exit; the man on the sign takes it seriously. */
    private void exit(Canvas c) {
        glow(c, 0, 340, 420, 260, 0xFF35D07A, .36f);
        box(0xFF2A2F38, -110, 440, 110, 746);
        box(0xFF1C2028, -98, 452, 98, 746);
        box(0xFF3D8F5F, -84, 466, 84, 740);
        box(0xFFB9D9C4, -60, 490, 60, 560);
        box(0xFFD8DDE0, 50, 610, 74, 620);
        c.drawRoundRect(-210, 286, 210, 406, 10, 10, fill(0xFF12B25A));
        float run = seconds * 9, x = -150 + (seconds * 70) % 250, s = (float) Math.sin(run), k = (float) Math.cos(run);
        int white = 0xFFF4FFF8;
        c.save();
        c.clipRect(-204, 290, 204, 402);
        box(white, 118, 304, 184, 398);
        box(0xFF0C8A45, 126, 312, 176, 398);
        disc(white, x + 12, 312, 10);
        line(white, 13, x + 6, 328, x - 4, 356);
        line(white, 8, x + 5, 330, x + 5 + 24 * s, 346);
        line(white, 8, x + 5, 330, x + 5 - 24 * s, 344);
        line(white, 9, x - 4, 356, x - 4 + 22 * s, 374);
        line(white, 9, x - 4 + 22 * s, 374, x - 14 + 24 * s + 8 * k, 396);
        line(white, 9, x - 4, 356, x - 4 - 22 * s, 374);
        line(white, 9, x - 4 - 22 * s, 374, x - 14 - 24 * s - 8 * k, 396);
        c.restore();
    }

    private void skeleton(Canvas c) {
        cavern(c, 520, 240, 4);
        glow(c, 0, 480, 480, 220, 0xFFFFD9A0, .26f);
        Path spine = new Path();
        spine.moveTo(-440, 560);
        spine.cubicTo(-300, 540, -230, 430, -60, 420);
        spine.cubicTo(80, 412, 130, 460, 210, 400);
        c.drawPath(spine, stroke(BONE, 13));
        for (int i = 0; i < 9; i++) {
            float x = -120 + i * 27, y = 424 + 1.5f * i;
            c.drawArc(x - 22, y - 10, x + 30, y + 116 - 7 * Math.abs(i - 4), -80, 190, false, stroke(BONE, 7));
        }
        for (int d = 0; d < 2; d++) {
            float x = -130 + d * 34;
            line(BONE, 14, x, 440, x + 52, 540);
            line(BONE, 11, x + 52, 540, x + 6, 610);
            line(BONE, 11, x + 6, 610, x + 26, 664);
            for (int q = 0; q < 3; q++) line(BONE, 7, x + 26, 664, x + 44 + q * 10, 676 - q * 9);
        }
        line(BONE, 8, 128, 460, 160, 500);
        line(BONE, 7, 160, 500, 196, 488);
        float jaw = 10 + 10 * (float) Math.sin(seconds * 2.4f);          // it has been dead for a while, mostly
        shape(BONE, 196, 400, 214, 350, 270, 328, 340, 344, 392, 372, 390, 396, 300, 402, 236, 420);
        shape(BONE, 214, 420, 300, 412 + jaw, 378, 408 + jaw, 376, 426 + jaw, 290, 440 + jaw, 220, 436);
        for (int i = 0; i < 7; i++) {
            shape(0xFFFFFFFF, 276 + i * 15, 398, 290 + i * 15, 397, 283 + i * 15, 414);
            shape(0xFFFFFFFF, 278 + i * 14, 414 + jaw, 290 + i * 14, 412 + jaw, 284 + i * 14, 400 + jaw);
        }
        disc(ROCK_DARK, 270, 362, 15);
        disc(ROCK_DARK, 352, 366, 6);
        disc(0xFFFF7A3A, 272, 362, 4 + 2 * (float) Math.sin(seconds * 3));
    }

    /** Where Styria ends and Carinthia begins. */
    private void border(Canvas c) {
        glow(c, 0, 440, 560, 300, 0xFFFFF0D0, .3f);
        for (int i = 0; i < 12; i++) box(i % 2 == 0 ? 0xFFD9362C : 0xFFF4F1E8, -6, 180 + i * 47, 6, 227 + i * 47);
        for (int d = -1; d <= 1; d += 2) {
            float x = d * 220;
            c.drawRoundRect(x - 190, 370, x + 190, 520, 12, 12, fill(0xFFF4F1E8));
            c.drawRoundRect(x - 183, 377, x + 183, 513, 9, 9, fill(d < 0 ? 0xFF1E7A3C : 0xFFB9261F));
            text(c, d < 0 ? local("Styria", "Steiermark", "Estíria") : local("Carinthia", "Kärnten", "Caríntia"), x, 450, 50, 0xFFFFFFFF, Paint.Align.CENTER, "sans-serif-medium", .01f);
            text(c, d < 0 ? "Pfiat di!" : "Griaß di!", x, 494, 28, 0xFFFFE9B8, Paint.Align.CENTER, "serif", .02f);
        }
    }

    /** The conductor of a train that never arrived. */
    private void ghost(Canvas c) {
        float y = 18 * (float) Math.sin(seconds * 1.6f), x = 26 * (float) Math.sin(seconds * .9f);
        c.save();
        c.translate(x, y);
        glow(c, 0, 470, 330, 290, 0xFF9FD8FF, .34f);
        Path body = new Path();
        body.moveTo(-105, 650);
        body.cubicTo(-125, 520, -112, 330, 0, 330);
        body.cubicTo(112, 330, 125, 520, 105, 650);
        for (int i = 0; i < 6; i++) body.lineTo(105 - 35 * (i + .5f), 650 + (i % 2 == 0 ? 34 : -4) + 8 * (float) Math.sin(seconds * 4 + i));
        body.close();
        c.drawPath(body, fill(0xCCE6F4FF));
        line(0xCCE6F4FF, 30, 92, 500, 164, 440 + 12 * (float) Math.sin(seconds * 3));
        line(0xFF8A6B4C, 6, 168, 470, 168, 380);                         // the signalling disc
        disc(0xFFF4F1E8, 168, 366, 38);
        disc(0xFF2FA35A, 168, 366, 28);
        g().drawOval(-48, 412, -16, 458, fill(0xFF1B2230));
        g().drawOval(16, 412, 48, 458, fill(0xFF1B2230));
        disc(0xFFFFFFFF, -28, 426, 6);
        disc(0xFFFFFFFF, 36, 426, 6);
        g().drawOval(-20, 480, 20, 520 + 8 * (float) Math.sin(seconds * 2), fill(0xFF1B2230));
        shape(0xFFB9261F, -74, 352, -66, 300, 66, 300, 74, 352);
        box(0xFF1E1A1A, -76, 344, 76, 358);
        shape(0xFF1E1A1A, -70, 358, 70, 358, 52, 374, -52, 374);
        disc(0xFFE8B93C, 0, 324, 12);
        c.restore();
    }

    private void crystals(Canvas c) {
        cavern(c, 440, 230, 6);
        int[] colours = {0xFFB07CFF, 0xFF6FD6FF, 0xFFFF86C8, 0xFF8CF5C4};
        glow(c, 0, 560, 420, 230, 0xFFB07CFF, .4f);
        for (int i = 0; i < 15; i++) {
            float x = -350 + i * 50, h = 90 + 170 * rnd(i, 871) * (1 - Math.abs(i - 7) / 11f), w = 17 + 13 * rnd(i, 872), lean = (i - 7) * 7;
            float base = 676 - Math.abs(i - 7) * 11, top = base - h;
            int colour = colours[(int) (rnd(i, 873) * 4)];
            shape(mix(colour, 0xFF14101E, .35f), x - w, base, x - w * .8f + lean, top + 26, x + lean, top, x, base);
            shape(mix(colour, 0xFFFFFFFF, .12f), x, base, x + lean, top, x + w * .8f + lean, top + 26, x + w, base);
            float spark = (seconds * .7f + rnd(i, 874) * 3) % 3;
            if (spark < .5f) {
                float s = 22 * (float) Math.sin(spark * Math.PI * 2);
                line(0xFFFFFFFF, 3, x + lean - s, top + 14, x + lean + s, top + 14);
                line(0xFFFFFFFF, 3, x + lean, top + 14 - s, x + lean, top + 14 + s);
            }
        }
    }

    /** Saint Barbara, who looks after everyone who works underground. */
    private void shrine(Canvas c) {
        float flicker = .5f + .06f * (float) Math.sin(seconds * 13) + .05f * (float) Math.sin(seconds * 7.3f);
        glow(c, 0, 540, 330, 270, 0xFFFFB347, flicker);
        Path niche = new Path();
        niche.moveTo(-125, 690);
        niche.lineTo(-125, 430);
        niche.quadTo(-120, 310, 0, 270);
        niche.quadTo(120, 310, 125, 430);
        niche.lineTo(125, 690);
        niche.close();
        c.drawPath(niche, fill(0xFF6D5A44));
        c.save();
        c.translate(0, 34);
        c.scale(.88f, .93f);
        c.drawPath(niche, fill(0xFF20406B));
        c.restore();
        for (int i = 0; i < 12; i++) line(0xFFE8B93C, 4, 0, 420, 72 * (float) Math.cos(i * .5236f), 420 + 72 * (float) Math.sin(i * .5236f));
        shape(0xFFA8322B, -62, 670, -34, 480, 34, 480, 62, 670);
        shape(0xFFF0E6D2, -20, 670, -14, 486, 14, 486, 20, 670);
        disc(0xFF6B4226, 0, 432, 36);
        disc(0xFFEBC19C, 0, 440, 26);
        shape(0xFFE8B93C, -28, 412, -30, 384, -14, 400, 0, 378, 14, 400, 30, 384, 28, 412);
        disc(0xFF2C2A2E, -9, 440, 3);
        disc(0xFF2C2A2E, 9, 440, 3);
        line(0xFFA8322B, 20, 28, 500, 62, 560);
        box(0xFFC9BCA4, 46, 500, 84, 590);                               // her tower, with its three windows
        battlements(48, 82, 500);
        for (int i = 0; i < 3; i++) box(0xFF2C2A2E, 51 + i * 11, 528, 57 + i * 11, 544);
        box(0xFF8A7254, -150, 690, 150, 712);
        for (int i = 0; i < 6; i++) {
            float x = -125 + i * 50, h = 22 + 22 * rnd(i, 881), f = 3 * (float) Math.sin(seconds * 11 + i * 2);
            box(0xFFF4EEDC, x - 7, 690 - h, x + 7, 690);
            shape(0xFFFFC04A, x - 6, 690 - h, x + f, 664 - h, x + 6, 690 - h);
            shape(0xFFFFF3B8, x - 3, 690 - h, x + f * .6f, 676 - h, x + 3, 690 - h);
        }
    }

    private void battlements(float a, float b, float y) {
        for (float x = a; x < b; x += 13) box(0xFFC9BCA4, x, y - 10, x + 7, y + 1);
    }

    private void mole(Canvas c) {
        cavern(c, 300, 220, 7);
        glow(c, 30, 520, 280, 210, 0xFFFFE9A0, .4f);
        float dig = (float) Math.sin(seconds * 8), up = 12 * (float) Math.sin(seconds * 2);
        shape(0xFF5A4030, -240, 740, -150, 660, -40, 632, 60, 632, 170, 668, 240, 740);
        g().drawOval(-90, 440 + up, 90, 700, fill(0xFF4B4350));
        shape(0xFF6B4A36, -200, 742, -110, 676, 0, 656, 120, 680, 210, 742);
        disc(0xFF4B4350, 0, 480 + up, 72);
        g().drawOval(-28, 490 + up, 28, 532 + up, fill(0xFFE79AA0));
        disc(0xFF3A2A30, -8, 508 + up, 4);
        disc(0xFF3A2A30, 8, 508 + up, 4);
        for (int d = -1; d <= 1; d += 2) {
            c.drawCircle(d * 28, 470 + up, 21, fill(0xFFDFF1F8));
            c.drawCircle(d * 28, 470 + up, 21, stroke(0xFF2C2A2E, 5));
            disc(0xFF2C2A2E, d * 28 + 5, 472 + up, 6);
            g().drawOval(d * 98 - 30, 600 + d * dig * 18, d * 98 + 30, 640 + d * dig * 18, fill(0xFFE79AA0));
            for (int q = 0; q < 4; q++) line(0xFFF4EEDC, 6, d * 98 - 18 + q * 12, 632 + d * dig * 18, d * 98 - 20 + q * 13, 652 + d * dig * 18);
        }
        line(0xFF2C2A2E, 5, -7, 470 + up, 7, 470 + up);
        c.drawArc(-66, 384 + up, 66, 516 + up, 180, 180, true, fill(0xFFF2C531));
        box(0xFFF2C531, -80, 444 + up, 80, 454 + up);
        disc(0xFFFFFFFF, 0, 412 + up, 14);
        for (int i = 0; i < 8; i++) {                                    // earth flies
            float f = (seconds * 1.4f + i / 8f) % 1, s = i % 2 == 0 ? 1 : -1;
            disc(0xFF6B4A36, s * (110 + 120 * f), 630 - 240 * f + 330 * f * f, 8 - 4 * f);
        }
    }

    /** It keeps the right time down here too. */
    private void cuckoo(Canvas c) {
        glow(c, 0, 470, 330, 280, 0xFFFFD28A, .4f);
        float swing = 24 * (float) Math.sin(seconds * 3.1f);
        line(0xFFC79B52, 5, 0, 560, swing, 690);
        disc(0xFFE8B93C, swing, 694, 20);
        line(0xFFC79B52, 3, -50, 560, -50, 660);
        line(0xFFC79B52, 3, 50, 560, 50, 636);
        g().drawOval(-60, 656, -40, 706, fill(0xFF6B4A36));
        g().drawOval(40, 632, 60, 682, fill(0xFF6B4A36));
        box(0xFF8A5330, -100, 390, 100, 576);
        box(0xFF74431F, -100, 562, 100, 576);
        shape(0xFF5A3318, -146, 408, 0, 268, 146, 408, 120, 422, 0, 308, -120, 422);
        shape(0xFF8A5330, -100, 400, 0, 308, 100, 400);
        float out = (float) Math.max(0, Math.sin(seconds * 2.2f));
        box(0xFF2A1A10, -26, 344, 26, 392);
        disc(0xFF6F9BC4, 14 * out, 370, 10 + 7 * out);
        shape(0xFFF2A531, 14 * out + 8 * out, 366, 14 * out + 34 * out, 373, 14 * out + 8 * out, 378);
        disc(0xFF1E1A1A, 14 * out + 3, 366, 2.6f);
        disc(0xFFF4EAD0, 0, 486, 58);
        c.drawCircle(0, 486, 58, stroke(0xFF5A3318, 7));
        for (int i = 0; i < 12; i++) disc(0xFF5A3318, 46 * (float) Math.cos(i * .5236f), 486 + 46 * (float) Math.sin(i * .5236f), 3.4f);
        for (int k = 0; k < 2; k++) {
            double a = Math.toRadians((k == 0 ? hourHand : minuteHand) - 90);
            float l = k == 0 ? 28 : 42;
            line(0xFF2C1A0E, k == 0 ? 7 : 5, 0, 486, l * (float) Math.cos(a), 486 + l * (float) Math.sin(a));
        }
    }

    /** He is only looking. */
    private void krampus(Canvas c) {
        cavern(c, 340, 240, 8);
        glow(c, 0, 500, 320, 230, 0xFFE0402A, .42f);
        float look = 8 * (float) Math.sin(seconds * 1.4f), y = 10 * (float) Math.sin(seconds * 2.1f);
        int fur = 0xFF3A2C28, horn = 0xFFCDBB92;
        shape(fur, -190, 740, -150, 590, -70, 540, 70, 540, 150, 590, 190, 740);
        c.save();
        c.translate(0, y);
        for (int d = -1; d <= 1; d += 2) {
            Path h = new Path();
            h.moveTo(d * 30, 420);
            h.cubicTo(d * 60, 330, d * 160, 350, d * 150, 260);
            h.cubicTo(d * 190, 370, d * 110, 410, d * 74, 446);
            h.close();
            c.drawPath(h, fill(horn));
            shape(fur, d * 72, 470, d * 136, 440, d * 88, 506);
        }
        for (int i = 0; i < 14; i++) {
            double a = i * Math.PI * 2 / 14;
            shape(fur, 70 * (float) Math.cos(a - .3), 490 + 78 * (float) Math.sin(a - .3), 108 * (float) Math.cos(a), 490 + 116 * (float) Math.sin(a), 70 * (float) Math.cos(a + .3), 490 + 78 * (float) Math.sin(a + .3));
        }
        g().drawOval(-80, 402, 80, 580, fill(0xFF7E2F22));
        for (int d = -1; d <= 1; d += 2) {
            shape(0xFFFFE066, d * 14, 478, d * 58, 456, d * 52, 490);
            disc(0xFF14100E, d * 36 + look * .5f, 474, 6);
            shape(fur, d * 8, 466, d * 64, 432, d * 66, 450, d * 12, 478);
        }
        shape(0xFF5E2118, -14, 510, 0, 476, 14, 510);
        shape(0xFF1E0E0C, -46, 526, 46, 526, 30, 556, -30, 556);
        for (int i = 0; i < 5; i++) shape(0xFFF4EEDC, -40 + i * 17, 526, -26 + i * 17, 526, -33 + i * 17, 540);
        shape(0xFFD9362C, -15, 548, 15, 548, 13 + look, 618, look, 634, -11 + look, 618);
        c.restore();
        for (int i = 0; i < 6; i++) c.drawOval(120 + 4 * (i % 2), 560 + i * 25, 138 + 4 * (i % 2), 590 + i * 25, stroke(0xFF9AA4AA, 5));
        g().drawOval(104, 700, 154, 740, fill(0xFFC79B52));
    }
}

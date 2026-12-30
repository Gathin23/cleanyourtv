package io.github.magicdude4eva.orrery;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;

import java.io.BufferedReader;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.text.DateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/**
 * A brass orrery that winds itself up to today, and then the sky above this place tonight. Two minutes each.
 */
final class OrreryScene extends Scene {

    private static final float TURN = 120, WIND = 34, FADE = 3;
    private static final float CX = 960, CY = 590, TILT = .47f;
    private static final float[] ORBIT = {104, 160, 232, 304, 400, 500, 594, 678};
    private static final float[] SIZE = {9, 14, 15, 12, 34, 28, 20, 19};
    private static final int[] COLOUR = {0xFFB5A08A, 0xFFE8CF9A, 0xFF4E8FC7, 0xFFC8603A, 0xFFD9B48A, 0xFFE0C98E, 0xFF9FD3D6, 0xFF5B7FD0};
    private static final String[] NAME = {"Mercury", "Venus", "Earth", "Mars", "Jupiter", "Saturn", "Uranus", "Neptune"};
    private static final String[] NAME_DE = {"Merkur", "Venus", "Erde", "Mars", "Jupiter", "Saturn", "Uranus", "Neptun"};
    private static final String[] NAME_PT = {"Mercúrio", "Vênus", "Terra", "Marte", "Júpiter", "Saturno", "Urano", "Netuno"};
    private static final int BRASS = 0xFFC79B52, BRIGHT = 0xFFF3D592, DARK = 0xFF5A3D1B;

    private final double lat, lon;
    private final String place;
    private final Calendar cal = Calendar.getInstance();
    private final Path path = new Path();
    private final Shader[] ball = new Shader[9];
    private final Path[] gear = {gear(46, 20), gear(30, 13), gear(22, 10)};
    private Bitmap desk, night, hills;
    private Shader sun;

    // the stars, ready to be turned
    private final double[][] star;
    private final String[] starName;
    private final int[][] line;
    private final String[] figure;
    private final int[] figureOf;
    private final float[] sx, sy;
    private final boolean[] up;

    OrreryScene(Context context) {
        String zone = TimeZone.getDefault().getID();
        double[] at = {48.2, 16.3};
        String name = "";
        try (BufferedReader r = new BufferedReader(new InputStreamReader(open(context), "UTF-8"))) {
            for (String s; (s = r.readLine()) != null; ) {
                String[] f = s.split(" ");
                if (!f[0].equals(zone)) continue;
                at = new double[] {Double.parseDouble(f[1]), Double.parseDouble(f[2])};
                name = zone.substring(zone.lastIndexOf('/') + 1).replace('_', ' ');
            }
        } catch (IOException | RuntimeException e) {
            // An unknown zone keeps Vienna's sky, without a name.
        }
        lat = Math.toRadians(at[0]);
        lon = at[1];
        place = "Vienna".equals(name) ? local("Vienna", "Wien", "Viena") : name;

        int n = 0, l = 0;
        for (String s : Stars.SKY) {
            String[] f = s.split("\\|", -1);
            n += f[3].split(",").length;
            if (!f[2].isEmpty()) l += f[2].split(" ").length;
        }
        star = new double[n][];
        starName = new String[n];
        figureOf = new int[n];
        line = new int[l][];
        figure = new String[Stars.SKY.length];
        sx = new float[n];
        sy = new float[n];
        up = new boolean[n];
        n = l = 0;
        for (int i = 0; i < Stars.SKY.length; i++) {
            String[] f = Stars.SKY[i].split("\\|", -1);
            figure[i] = local(f[0], f[1], Stars.portuguese(f[0]));
            if (!f[2].isEmpty()) for (String q : f[2].split(" ")) line[l++] = new int[] {n + q.charAt(0) - '0', n + q.charAt(1) - '0'};
            for (String q : f[3].split(",")) {
                String[] v = q.split(" ", 4);
                star[n] = new double[] {Math.toRadians(Double.parseDouble(v[0]) * 15), Math.toRadians(Double.parseDouble(v[1])), Double.parseDouble(v[2])};
                starName[n] = v.length > 3 ? v[3] : null;
                figureOf[n++] = i;
            }
        }
    }

    private static InputStream open(Context context) throws IOException {
        return context == null ? new FileInputStream(System.getProperty("preview.assets") + "/zones.txt") : context.getAssets().open("zones.txt");
    }

    @Override
    void resized() {
        desk = night = hills = null;
    }

    private long jump;

    @Override
    long skip(long now) {
        jump += (long) (TURN * 1000);                                    // the other view, at the same time of day
        return 0;
    }

    @Override
    void draw(Canvas c, long now, float t) {
        t += jump / 1000f;
        float in = t % TURN;
        boolean stars = (int) (t / TURN) % 2 == 1;
        if (stars) sky(c, now, in);
        else orrery(c, now, in);
        float dark = Math.max(1 - in / FADE, 1 - (TURN - in) / FADE);
        if (dark > 0) c.drawRect(-40, -40, W + 40, H + 40, fill(alpha(0xFF000000, smooth(dark))));
    }

    // --- the orrery -----------------------------------------------------------------------------------------------

    private static Path gear(float r, int teeth) {
        Path g = new Path();
        g.setFillType(Path.FillType.EVEN_ODD);
        for (int i = 0; i < teeth * 4; i++) {
            double a = Math.PI * 2 * (i + .5) / (teeth * 4);
            float q = i % 4 < 2 ? r : r * .86f, x = (float) (q * Math.cos(a)), y = (float) (q * Math.sin(a));
            if (i == 0) g.moveTo(x, y);
            else g.lineTo(x, y);
        }
        g.close();
        for (int i = 0; i < 5; i++) {
            double a = Math.PI * 2 * i / 5;
            g.addCircle((float) (r * .5 * Math.cos(a)), (float) (r * .5 * Math.sin(a)), r * .17f, Path.Direction.CW);
        }
        return g;
    }

    private void desk(Canvas c) {
        fill(0xFFFFFFFF).setShader(new RadialGradient(CX, CY, 1250, new int[] {0xFF1B2740, 0xFF0D1424, 0xFF05070E}, new float[] {0, .5f, 1}, Shader.TileMode.CLAMP));
        c.drawRect(-40, -40, W + 40, H + 40, p);
        for (int i = 0; i < 260; i++) {
            c.drawCircle(W * rnd(i, 1), H * rnd(i, 2), .7f + 1.2f * rnd(i, 3) * rnd(i, 4), fill(alpha(0xFFFFFFFF, .06f + .16f * rnd(i, 5))));
        }
        c.save();
        c.translate(CX, CY);
        c.scale(1, TILT);
        // the ring of the months, engraved
        c.drawCircle(0, 34, 826, fill(0x66000000));
        fill(0xFFFFFFFF).setShader(new LinearGradient(-800, -500, 800, 500, new int[] {0xFF6E4E22, 0xFFD3A95F, 0xFF8A6430, 0xFFE4C07A, 0xFF6E4E22},
                new float[] {0, .3f, .5f, .72f, 1}, Shader.TileMode.CLAMP));
        Path ring = new Path();
        ring.setFillType(Path.FillType.EVEN_ODD);
        ring.addCircle(0, 0, 812, Path.Direction.CW);
        ring.addCircle(0, 0, 726, Path.Direction.CW);
        c.drawPath(ring, p);
        c.drawCircle(0, 0, 806, stroke(0x88402A10, 3));
        c.drawCircle(0, 0, 732, stroke(0x88402A10, 3));
        c.restore();
        int year = Calendar.getInstance().get(Calendar.YEAR);
        String[] months = java.text.DateFormatSymbols.getInstance().getShortMonths();
        for (int d = 0; d < 365; d++) {
            Calendar k = Calendar.getInstance();
            k.clear();
            k.set(year, 0, 1, 12, 0);
            k.add(Calendar.DAY_OF_YEAR, d);
            double a = Kepler.longitude(Kepler.EARTH, Kepler.days(k.getTimeInMillis()));
            int day = k.get(Calendar.DAY_OF_MONTH);
            boolean first = day == 1;
            if (first || day % 5 == 0 && day < 30) tick(c, a, first ? 728 : 734, first ? 810 : 746, first ? 4 : 2);
            if (day == 16) {
                float x = CX + 773 * (float) Math.cos(a), y = CY - 773 * TILT * (float) Math.sin(a);
                c.save();
                c.translate(x, y);
                c.scale(1, .62f);
                text(c, months[k.get(Calendar.MONTH)].replace(".", "").toUpperCase(Locale.getDefault()), 0, 11, 34 - 12 * smooth((Math.abs((float) Math.cos(a)) - .7f) * 5), 0xFF3A2610, Paint.Align.CENTER, "serif", .08f);
                c.restore();
            }
        }
        c.save();
        c.translate(CX, CY);
        c.scale(1, TILT);
        for (float r : ORBIT) {
            c.drawCircle(0, 8, r, stroke(0x55000000, 7));
            c.drawCircle(0, 0, r, stroke(0xFF8A6430, 5));
            c.drawCircle(0, -2, r, stroke(0x99F3D592, 1.6f));
        }
        c.restore();
    }

    private void tick(Canvas c, double a, float r0, float r1, float w) {
        float x = (float) Math.cos(a), y = -(float) Math.sin(a) * TILT;
        c.drawLine(CX + r0 * x, CY + r0 * y, CX + r1 * x, CY + r1 * y, stroke(0xAA402A10, w));
    }

    private void ball(Canvas c, float x, float y, float r, int colour, int slot) {
        if (ball[slot] == null) {
            ball[slot] = new RadialGradient(-.35f, -.4f, 1.45f, new int[] {mix(colour, 0xFFFFFFFF, .65f), colour, mix(colour, 0xFF05070E, .78f)}, new float[] {0, .42f, 1}, Shader.TileMode.CLAMP);
        }
        c.save();
        c.translate(x, y);
        c.scale(r, r);
        fill(0xFFFFFFFF).setShader(ball[slot]);
        c.drawCircle(0, 0, 1, p);
        p.setShader(null);
        c.restore();
    }

    private void orrery(Canvas c, long now, float t) {
        if (desk == null) desk = still(W, H, this::desk);
        put(c, desk, 0, 0);
        // Wound up from five years ago to this minute.
        float k = clamp((t - 2) / WIND);
        double back = Math.pow(1 - k, 3) * 5 * 365.25, d = Kepler.days(now) - back;

        c.save();
        c.translate(CX, CY + 6);
        c.scale(1, TILT);
        double[] turn = {d * .9, -d * 1.38, d * 1.9};
        float[][] spot = {{0, 0}, {66, 34}, {-58, 40}};
        for (int i = 2; i >= 0; i--) {
            c.save();
            c.translate(spot[i][0], spot[i][1] + 5);
            c.rotate((float) ((turn[i] * 4 + t * 5 * (i == 1 ? -1 : 1)) % 360));
            c.drawPath(gear[i], fill(0xFF3A2610));
            c.restore();
            c.save();
            c.translate(spot[i][0], spot[i][1]);
            c.rotate((float) ((turn[i] * 4 + t * 5 * (i == 1 ? -1 : 1)) % 360));
            c.drawPath(gear[i], fill(i == 1 ? 0xFFB07A3C : BRASS));
            c.drawPath(gear[i], stroke(0x88F3D592, 1.4f));
            c.restore();
        }
        c.restore();

        float[] x = new float[8], y = new float[8];
        double[] l = new double[8];
        for (int i = 0; i < 8; i++) {
            l[i] = Kepler.longitude(i, d);
            x[i] = CX + ORBIT[i] * (float) Math.cos(l[i]);
            y[i] = CY - ORBIT[i] * TILT * (float) Math.sin(l[i]);
        }
        boolean sunDone = false;
        boolean[] done = new boolean[8];
        for (int n = 0; n < 8; n++) {                                    // the far ones first
            int i = -1;
            for (int q = 0; q < 8; q++) if (!done[q] && (i < 0 || y[q] < y[i])) i = q;
            done[i] = true;
            if (!sunDone && y[i] > CY) {
                sun(c, t);
                sunDone = true;
            }
            planet(c, i, x[i], y[i], d, k);
        }
        if (!sunDone) sun(c, t);

        // the pointer of the Earth on the ring of the months
        float ex = (float) Math.cos(l[2]), ey = -(float) Math.sin(l[2]) * TILT;
        c.drawLine(CX + 700 * ex, CY + 700 * ey, CX + 752 * ex, CY + 752 * ey, stroke(0xFFC8402F, 7));
        c.drawCircle(CX + 700 * ex, CY + 700 * ey, 8, fill(0xFFC8402F));

        Date shown = new Date(now - (long) (back * 86400000.0));
        text(c, time(now), 120, 150, 92, 0xFFF1E3C4, Paint.Align.LEFT, "sans-serif-light", .01f);
        text(c, DateFormat.getDateInstance(DateFormat.LONG).format(shown), 124, 204, 31, k < 1 ? BRIGHT : 0xFFB9A581, Paint.Align.LEFT, "serif", .03f);
        moonPlate(c, 1690, 160, Kepler.phase(d));
    }

    private void sun(Canvas c, float t) {
        if (sun == null) sun = new RadialGradient(0, 0, 1, new int[] {0x88FFC860, 0x33FFA840, 0x00FF9030}, new float[] {0, .4f, 1}, Shader.TileMode.CLAMP);
        float y = CY - 62, r = 190 + 5 * (float) Math.sin(t * 1.1f);
        c.drawRect(CX - 5, y, CX + 5, CY + 4, fill(BRASS));
        c.drawRect(CX - 5, y, CX - 2, CY + 4, fill(BRIGHT));
        c.save();
        c.translate(CX, y);
        c.scale(r, r);
        fill(0xFFFFFFFF).setShader(sun);
        c.drawCircle(0, 0, 1, p);
        p.setShader(null);
        c.restore();
        ball(c, CX, y, 42, 0xFFFFC24A, 8);
    }

    private void planet(Canvas c, int i, float x, float y, double d, float k) {
        float r = SIZE[i], post = 30 + r, by = y - post;
        c.drawOval(x - r, y - r * .3f + 7, x + r, y + r * .3f + 7, fill(0x55000000));
        c.drawOval(x - 9, y - 5, x + 9, y + 5, fill(BRASS));
        c.drawRect(x - 2.6f, by, x + 2.6f, y, p);
        c.drawRect(x - 2.6f, by, x - 1, y, fill(BRIGHT));
        if (i == Kepler.SATURN) ringHalf(c, x, by, r, 180);
        ball(c, x, by, r, COLOUR[i], i);
        if (i == Kepler.JUPITER) {
            c.drawOval(x - r * .97f, by - r * .30f, x + r * .97f, by - r * .12f, fill(0x44793F1E));
            c.drawOval(x - r * .97f, by + r * .10f, x + r * .97f, by + r * .26f, p);
            c.drawOval(x + r * .2f, by + r * .26f, x + r * .56f, by + r * .46f, fill(0x99B4502E));
        }
        if (i == Kepler.EARTH) {
            c.drawOval(x - 9, by - 9, x + 2, by, fill(0xAA5FA86A));
            c.drawOval(x + 1, by, x + 9, by + 8, p);
            double a = Kepler.moon(d)[0];
            float mx = x + 32 * (float) Math.cos(a), my = by - 32 * TILT * (float) Math.sin(a);
            c.drawOval(x - 32, by - 32 * TILT, x + 32, by + 32 * TILT, stroke(0x77F3D592, 1.3f));
            c.drawCircle(mx, my, 5, fill(0xFFE6E2D6));
        }
        if (i == Kepler.SATURN) ringHalf(c, x, by, r, 0);
        text(c, local(NAME[i], NAME_DE[i], NAME_PT[i]), x, by - r - 14, 21, alpha(0xFFE9D9B4, .35f + .55f * k), Paint.Align.CENTER, "sans-serif", .05f);
    }

    private void ringHalf(Canvas c, float x, float y, float r, float from) {
        c.save();
        c.rotate(-14, x, y);
        stroke(0xFFCBB07A, 7).setStrokeCap(Paint.Cap.BUTT);
        c.drawArc(x - r * 1.9f, y - r * .5f, x + r * 1.9f, y + r * .5f, from, 180, false, p);
        stroke(0xFF8F7A50, 2.4f).setStrokeCap(Paint.Cap.BUTT);
        c.drawArc(x - r * 1.55f, y - r * .4f, x + r * 1.55f, y + r * .4f, from, 180, false, p);
        c.restore();
    }

    private void moonPlate(Canvas c, float x, float y, double phase) {
        c.drawCircle(x, y, 76, fill(BRASS));
        c.drawCircle(x, y, 70, fill(0xFF101A30));
        c.drawCircle(x, y, 73, stroke(BRIGHT, 1.6f));
        moon(c, x, y, 50, phase, 0xFFF2ECD6, 0xFF24314D);
        double a = phase / (2 * Math.PI) * 8;
        String[] en = {"New Moon", "Waxing crescent", "First quarter", "Waxing gibbous", "Full Moon", "Waning gibbous", "Last quarter", "Waning crescent"};
        String[] de = {"Neumond", "Zunehmende Sichel", "Erstes Viertel", "Zunehmender Mond", "Vollmond", "Abnehmender Mond", "Letztes Viertel", "Abnehmende Sichel"};
        String[] pt = {"Lua nova", "Crescente", "Quarto crescente", "Gibosa crescente", "Lua cheia", "Gibosa minguante", "Quarto minguante", "Minguante"};
        int i = (int) Math.floorMod(Math.round(a), 8L);
        text(c, local(en[i], de[i], pt[i]), x, y + 112, 24, 0xFFB9A581, Paint.Align.CENTER, "serif", .03f);
    }

    /** The Moon at a phase from 0 (new) through pi (full); north up, as seen from the northern half of the Earth. */
    private void moon(Canvas c, float x, float y, float r, double phase, int light, int dark) {
        c.drawCircle(x, y, r, fill(dark));
        path.reset();
        double k = Math.cos(phase);
        int side = phase < Math.PI ? 1 : -1;
        if (lat < 0) side = -side;
        for (int i = 0; i <= 40; i++) {
            double a = -Math.PI / 2 + Math.PI * i / 40;
            float px1 = (float) (x + side * r * Math.cos(a)), py = (float) (y + r * Math.sin(a));
            if (i == 0) path.moveTo(px1, py);
            else path.lineTo(px1, py);
        }
        for (int i = 40; i >= 0; i--) {
            double a = -Math.PI / 2 + Math.PI * i / 40;
            path.lineTo((float) (x + side * r * k * Math.cos(a)), (float) (y + r * Math.sin(a)));
        }
        path.close();
        c.drawPath(path, fill(light));
        if (r < 14) return;
        c.save();
        c.clipPath(path);
        float[][] seas = {{-.35f, -.35f, .26f}, {-.45f, .02f, .30f}, {.18f, -.42f, .18f}, {.34f, -.16f, .2f}, {.55f, .06f, .15f}, {-.1f, .3f, .17f}};
        for (float[] s : seas) c.drawCircle(x + s[0] * r, y + s[1] * r, s[2] * r, fill(0x22405070));
        c.restore();
    }

    // --- the sky --------------------------------------------------------------------------------------------------

    private void night(Canvas c) {
        fill(0xFFFFFFFF).setShader(new LinearGradient(0, 0, 0, 960, new int[] {0xFF03050F, 0xFF081226, 0xFF15294A, 0xFF2A4568}, new float[] {0, .45f, .82f, 1}, Shader.TileMode.CLAMP));
        c.drawRect(-40, -40, W + 40, H + 40, p);
    }

    private void hills(Canvas c) {
        int[] col = {0xFF101C32, 0xFF0A1322, 0xFF050A13};
        for (int k = 0; k < 3; k++) {
            Path m = new Path();
            m.moveTo(-40, 260);
            for (int x = -40; x <= W + 40; x += 10) {
                double v = Math.sin(x / (270.0 - k * 60) + k * 2.1) * 30 + Math.sin(x / 97.0 + k * 4) * 15 + Math.sin(x / 41.0 + k) * 6;
                m.lineTo(x, (float) (76 + k * 42 - v * (1 - k * .3)));
            }
            m.lineTo(W + 40, 260);
            m.close();
            c.drawPath(m, fill(col[k]));
        }
        for (int i = 0; i < 90; i++) {
            float x = W * rnd(i, 21), h = 26 + 34 * rnd(i, 22);
            if (rnd((long) (x / 170), 23) < .4f) continue;
            c.drawPath(poly(x - h * .22f, 182, x, 182 - h, x + h * .22f, 182), fill(0xFF050A13));
        }
    }

    private float outX, outY;

    /** Stereographic view of a direction, looking towards `centre`; false below the horizon or behind. */
    private boolean project(double az, double alt, double centre) {
        double a0 = Math.toRadians(36), da = az - centre;
        double k = 1 + Math.sin(a0) * Math.sin(alt) + Math.cos(a0) * Math.cos(alt) * Math.cos(da);
        if (alt < -.06 || k < .35) return false;
        outX = (float) (CX + 1240 / k * Math.cos(alt) * Math.sin(da));
        outY = (float) (560 - 1240 / k * (Math.cos(a0) * Math.sin(alt) - Math.sin(a0) * Math.cos(alt) * Math.cos(da)));
        return true;
    }

    private void sky(Canvas c, long now, float t) {
        if (night == null) night = still(W, H, this::night);
        if (hills == null) hills = still(W, 260, this::hills);
        put(c, night, 0, 0);
        // By day it shows the sky as it will be this evening.
        long when = now;
        double[] s = Kepler.equatorial(Kepler.sun(Kepler.days(now)));
        double d = Kepler.days(now), lst = Kepler.sidereal(d, lon);
        boolean later = Kepler.horizon(s[0], s[1], lst, lat)[1] > Math.toRadians(-8);
        if (later) {
            cal.setTimeInMillis(now);
            cal.set(Calendar.HOUR_OF_DAY, 22);
            cal.set(Calendar.MINUTE, 0);
            when = cal.getTimeInMillis();
            d = Kepler.days(when);
            lst = Kepler.sidereal(d, lon);
        }
        double centre = (lat < 0 ? 0 : Math.PI) + Math.toRadians(52) * Math.sin((t - TURN / 2) / TURN * Math.PI);

        for (int i = 0; i < 620; i++) {                                  // faint stars, only for depth, denser on the Milky Way
            double ra = 2 * Math.PI * rnd(i, 31), dec = Math.asin(2 * rnd(i, 32) - 1);
            if (i % 2 == 0) {
                double g = 2 * Math.PI * rnd(i, 31), b = Math.toRadians(16) * (rnd(i, 32) + rnd(i, 33) - 1);
                double z = Math.sin(b) * Math.sin(Math.toRadians(27.13)) + Math.cos(b) * Math.cos(Math.toRadians(27.13)) * Math.sin(g);
                ra = Math.toRadians(192.86) + Math.atan2(Math.cos(b) * Math.cos(g),
                        Math.sin(b) * Math.cos(Math.toRadians(27.13)) - Math.cos(b) * Math.sin(Math.toRadians(27.13)) * Math.sin(g));
                dec = Math.asin(z);
            }
            double[] h = Kepler.horizon(ra, dec, lst, lat);
            if (project(h[0], h[1], centre)) c.drawCircle(outX, outY, .8f + .5f * rnd(i, 34), fill(alpha(0xFFCFDCFF, .16f + .22f * rnd(i, 35))));
        }
        float draw = smooth((t - 6) / 8);
        for (int i = 0; i < star.length; i++) {
            double[] h = Kepler.horizon(star[i][0], star[i][1], lst, lat);
            up[i] = project(h[0], h[1], centre);
            sx[i] = outX;
            sy[i] = outY;
        }
        stroke(alpha(0xFF8FB4E8, .36f * draw), 1.7f);
        for (int[] q : line) if (up[q[0]] && up[q[1]]) c.drawLine(sx[q[0]], sy[q[0]], sx[q[1]], sy[q[1]], p);
        for (int i = 0; i < star.length; i++) {
            if (!up[i]) continue;
            float m = (float) star[i][2], r = Math.max(1.5f, 5.4f - 1.05f * m), tw = .86f + .14f * (float) Math.sin(t * (2 + rnd(i, 41) * 3) + i * 7);
            int col = i % 7 == 0 ? 0xFFFFE3C2 : 0xFFEAF1FF;
            if ("Betelgeuse".equals(starName[i]) || "Antares".equals(starName[i]) || "Aldebaran".equals(starName[i]) || "Arcturus".equals(starName[i])) col = 0xFFFFC08A;
            if (m < 2) c.drawCircle(sx[i], sy[i], r * 3.2f, fill(alpha(col, .10f * tw)));
            c.drawCircle(sx[i], sy[i], r, fill(alpha(col, tw)));
            if (starName[i] != null && m < 2.3f) text(c, starName[i], sx[i] + r + 9, sy[i] + 6, 17, alpha(0xFFB9CBEA, .62f * draw), Paint.Align.LEFT, "sans-serif", .03f);
        }
        for (int f = 0; f < figure.length; f++) {
            float x = 0, y = 0;
            int n = 0, all = 0;
            for (int i = 0; i < star.length; i++) {
                if (figureOf[i] != f) continue;
                all++;
                if (!up[i]) continue;
                x += sx[i];
                y += sy[i];
                n++;
            }
            if (figure[f].isEmpty() || n < all) continue;
            text(c, figure[f].toUpperCase(Locale.getDefault()), x / n, y / n + 56, 18, alpha(0xFF7F9CCB, .55f * draw), Paint.Align.CENTER, "sans-serif-medium", .2f);
        }
        int[] seen = {Kepler.MERCURY, Kepler.VENUS, Kepler.MARS, Kepler.JUPITER, Kepler.SATURN};
        int above = 0;
        for (int i : seen) {
            double[] q = Kepler.equatorial(Kepler.geo(i, d)), h = Kepler.horizon(q[0], q[1], lst, lat);
            if (h[1] > .03) above++;
            if (!project(h[0], h[1], centre)) continue;
            float r = i == Kepler.VENUS ? 8 : i == Kepler.JUPITER ? 7 : 5;
            c.drawCircle(outX, outY, r * 3.4f, fill(alpha(COLOUR[i], .16f)));
            c.drawCircle(outX, outY, r, fill(mix(COLOUR[i], 0xFFFFFFFF, .4f)));
            text(c, local(NAME[i], NAME_DE[i], NAME_PT[i]), outX + r + 12, outY + 8, 23, 0xFFFFE2A8, Paint.Align.LEFT, "sans-serif-medium", .03f);
        }
        double[] q = Kepler.equatorial(Kepler.moon(d)), h = Kepler.horizon(q[0], q[1], lst, lat);
        if (project(h[0], h[1], centre)) {
            c.drawCircle(outX, outY, 74, fill(0x0EDDE6FF));
            c.drawCircle(outX, outY, 52, fill(0x14DDE6FF));
            moon(c, outX, outY, 28, Kepler.phase(d), 0xFFF5F0DE, 0xFF1C2A47);
        }
        put(c, hills, 0, 830);
        String[] way = local("N NE E SE S SW W NW", "N NO O SO S SW W NW", "N NE L SE S SO O NO").split(" ");
        for (int i = 0; i < 8; i++) {
            if (project(i * Math.PI / 4, 0, centre) && outX > 60 && outX < W - 60) text(c, way[i], outX, 990, i % 2 == 0 ? 34 : 24, 0xFF8CA6CF, Paint.Align.CENTER, "serif", .05f);
        }
        text(c, time(now), 120, 1040, 58, 0xFFE8EEFB, Paint.Align.LEFT, "sans-serif-light", .01f);
        String title = local("The sky", "Der Himmel", "O céu") + (place.isEmpty() ? "" : local(" over ", " über ", " sobre ") + place)
                + (later ? local(" tonight at ", " heute um ", " hoje à noite, às ") + time(when) : local(" now", " jetzt", " agora"));
        text(c, title, 1800, 1036, 27, 0xFF9DB3D8, Paint.Align.RIGHT, "serif", .03f);
    }

    private String time(long ms) {
        cal.setTimeInMillis(ms);
        int h = cal.get(Calendar.HOUR_OF_DAY), m = cal.get(Calendar.MINUTE);
        return (h < 10 ? "0" : "") + h + (m < 10 ? ":0" : ":") + m;
    }
}

package io.github.magicdude4eva.nighttrain;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

/**
 * The 26 stops on a loop round Austria and what stands beside each of them. Everything is drawn in the coordinates of
 * the window as it looks when the train has stopped; the glass shows x 355 to 1565 and the platform begins at y 770.
 */
abstract class PlacesScene extends Scene {

    static final int WIEN = 0, NEUSIEDL = 1, EISENSTADT = 2, FORCHTENSTEIN = 3, SEMMERING = 4, RIEGERSBURG = 5, GRAZ = 6, HOCHOSTERWITZ = 7,
            KLAGENFURT = 8, MARIA_WOERTH = 9, HEILIGENBLUT = 10, LIENZ = 11, ST_JOHANN = 12, KRIMML = 13, INNSBRUCK = 14, ST_ANTON = 15,
            FELDKIRCH = 16, BREGENZ = 17, REUTTE = 18, KUFSTEIN = 19, SALZBURG = 20, HALLSTATT = 21, LINZ = 22, MELK = 23, DUERNSTEIN = 24, ST_POELTEN = 25;

    static final String[] STOPS = {"Wien", "Neusiedl am See", "Eisenstadt", "Forchtenstein", "Semmering", "Riegersburg", "Graz", "Hochosterwitz",
            "Klagenfurt", "Maria Wörth", "Heiligenblut", "Lienz", "St. Johann im Pongau", "Krimml", "Innsbruck", "St. Anton am Arlberg",
            "Feldkirch", "Bregenz", "Reutte", "Kufstein", "Salzburg", "Hallstatt", "Linz", "Melk", "Dürnstein", "St. Pölten"};

    private static final String[][] LANDS = {{"Vienna", "Wien", "Viena"}, {"Burgenland", "Burgenland", "Burgenland"}, {"Lower Austria", "Niederösterreich", "Baixa Áustria"}, {"Styria", "Steiermark", "Estíria"},
            {"Carinthia", "Kärnten", "Caríntia"}, {"Tyrol", "Tirol", "Tirol"}, {"Salzburg", "Salzburg", "Salzburgo"}, {"Vorarlberg", "Vorarlberg", "Vorarlberg"}, {"Upper Austria", "Oberösterreich", "Alta Áustria"}};
    private static final int[] LAND = {0, 1, 1, 1, 2, 3, 3, 4, 4, 4, 4, 5, 6, 6, 5, 5, 7, 7, 5, 5, 6, 8, 8, 2, 2, 2};

    /** How mountainous the country is around each stop, from flat (0) to the high Alps (1). */
    private static final float[] HIGH = {.22f, .05f, .10f, .30f, .80f, .28f, .40f, .55f, .70f, .70f, 1.05f, 1.1f, 1, 1.1f, 1.1f, 1.1f, .85f, .5f, 1, 1,
            .7f, 1, .28f, .28f, .4f, .2f};

    static String province(int stop) {
        return local(LANDS[LAND[stop]][0], LANDS[LAND[stop]][1], LANDS[LAND[stop]][2]);
    }

    /** The relief at a point of the line, counted in stops. */
    static float relief(double stops) {
        double i = Math.floor(stops);
        float f = smooth((float) (stops - i));
        int a = (int) Math.floorMod((long) i, (long) HIGH.length);
        return HIGH[a] * (1 - f) + HIGH[(a + 1) % HIGH.length] * f;
    }

    static final int WHITE = 0xFFF5F8FB, ROOF = 0xFF9A4F3B, SLATE = 0xFF4B505B, COPPER = 0xFF6FA08E, GRASS = 0xFF7FA857, WOOD = 0xFF2F5A45, WOOD2 = 0xFF3B6B4B,
            ROCK = 0xFF8C94A6, CREAM = 0xFFF1E7D0, GOLD = 0xFFD9AE5C, WATER = 0xFF5C93AE, TIMBER = 0xFF7A5236;
    private static final int[] WALLS = {0xFFE9D7B0, 0xFFF1EBDD, 0xFFDDB48E, 0xFFE6DCC8, 0xFFD9C08C, 0xFFC9D2C0, 0xFFE2A98C};

    /** The light outside, set for every frame. */
    /** Swallows what the present pass does not draw. */
    private static final Canvas NOTHING = new Canvas();
    private Canvas canvas;
    private boolean moving;
    float night, snow, seconds, hourHand, minuteHand;
    int low;
    private Canvas g;

    // --- colours -----------------------------------------------------------------------------------------------------

    /** A colour of the day as it looks now: darker at night, paler with distance. */
    int hue(int day, float haze) {
        return mix(mix(day, mix(day, 0xFF0A1530, .80f), night), low, haze);
    }

    int near(int day) {
        return hue(day, .04f);
    }

    /** Stone that is lit from below after dark. */
    private int lit(int day) {
        return mix(near(day), mix(day, 0xFFE9A650, .45f), night * .58f);
    }

    private int white(int day, float much) {
        return near(mix(day, WHITE, snow * much));
    }

    private int lamp(int glass, boolean on) {
        return mix(near(glass), 0xFFFFCF7A, on ? night * .95f : 0);
    }

    // --- shapes ------------------------------------------------------------------------------------------------------

    void shape(int colour, float... xy) {
        if (g == NOTHING) return;
        g.drawPath(poly(xy), fill(colour));
    }

    void box(int colour, float x0, float y0, float x1, float y1) {
        if (g == NOTHING) return;
        g.drawRect(x0, y0, x1, y1, fill(colour));
    }

    void disc(int colour, float x, float y, float r) {
        if (g == NOTHING) return;
        g.drawCircle(x, y, r, fill(colour));
    }

    void line(int colour, float w, float x0, float y0, float x1, float y1) {
        if (g == NOTHING) return;
        g.drawLine(x0, y0, x1, y1, stroke(colour, w));
    }

    /** Smooth ground through the given points, down to the platform. */
    private Path land(float... q) {
        Path h = new Path();
        int n = q.length;
        h.moveTo(q[0], 830);
        h.lineTo(q[0], q[1]);
        for (int i = 2; i < n - 2; i += 2) h.quadTo(q[i], q[i + 1], (q[i] + q[i + 2]) / 2, (q[i + 1] + q[i + 3]) / 2);
        h.lineTo(q[n - 2], q[n - 1]);
        h.lineTo(q[n - 2], 830);
        h.close();
        return h;
    }

    private void hill(int colour, float... q) {
        if (g == NOTHING) return;
        g.drawPath(land(q), fill(colour));
    }

    private void ground(int day) {
        if (g == NOTHING) return;
        shape(white(day, .9f), -1500, 806, -500, 732, 2500, 732, 3400, 806);
    }

    /** Mountains: buttresses in the rock, snow on top that reaches lower in winter. */
    private void peaks(int rock, float snowline, int seed, float... q) {
        if (g == NOTHING) return;
        Path m = poly(q);
        float x0 = q[0], x1 = q[q.length - 2];
        g.drawPath(m, fill(hue(rock, .30f)));
        g.save();
        g.clipPath(m);
        int shade = alpha(hue(mix(rock, 0xFF39466A, .38f), .28f), .72f), cap = mix(mix(0xFFFBF8F2, 0xFF7288B8, night), low, .16f);
        for (int i = 0; i * 78 < x1 - x0; i++) {
            float a = x0 + i * 78 + 40 * rnd(i, seed), y = top(q, a) + 30 + 60 * rnd(i, seed + 1), w = 26 + 44 * rnd(i, seed + 2);
            shape(shade, a, y, a + w * .4f, y + 90, a + w, 660, a - w * .5f, 660, a - 6, y + 120);
        }
        Path w = new Path();
        w.moveTo(x0, 60);
        w.lineTo(x1, 60);
        for (float a = x1; a > x0; a -= 14) {
            float gully = noise(a / 58, seed + 3);
            w.lineTo(a, snowline + 84 * gully * gully + 26 * noise(a / 17, seed + 4) + 74 * snow);
        }
        w.close();
        g.drawPath(w, fill(cap));
        for (int i = 0; i * 84 < x1 - x0; i++) {                        // snow that stays in the gullies
            float a = x0 + i * 84 + 34 * rnd(i, seed + 5), y = snowline + 50 + 60 * rnd(i, seed + 6), d = 46 + 80 * rnd(i, seed + 7) + 50 * snow;
            shape(cap, a, y, a + 10, y + d * .3f, a + 4, y + d * .6f, a + 12, y + d, a - 5, y + d * .65f, a - 7, y + d * .3f);
        }
        g.restore();
    }

    /** The height of a skyline at x. */
    private static float top(float[] q, float x) {
        for (int i = 2; i < q.length; i += 2) {
            if (x <= q[i]) return q[i - 1] + (q[i + 1] - q[i - 1]) * clamp((x - q[i - 2]) / Math.max(1, q[i] - q[i - 2]));
        }
        return q[q.length - 1];
    }

    static float noise(double x, int salt) {
        long i = (long) Math.floor(x);
        float f = (float) (x - i);
        f = f * f * (3 - 2 * f);
        return rnd(i, salt) * (1 - f) + rnd(i + 1, salt) * f;
    }

    /** Firs in a line from one point to another. */
    private void firs(int day, float x0, float y0, float x1, float y1, float h, int seed) {
        if (g == NOTHING) return;
        int n = Math.max(1, Math.round(Math.abs(x1 - x0) / (h * .42f)));
        Path all = new Path();
        for (int i = 0; i <= n; i++) {
            float f = i / (float) n, x = x0 + (x1 - x0) * f, y = y0 + (y1 - y0) * f + 5 * rnd(i, seed), k = h * (.7f + .5f * rnd(i, seed + 1));
            all.moveTo(x - k * .24f, y);
            all.lineTo(x, y - k);
            all.lineTo(x + k * .24f, y);
            all.close();
        }
        g.drawPath(all, fill(white(day, .35f)));
    }

    private void trees(int day, float x0, float x1, float y, float r, int seed) {
        if (g == NOTHING) return;
        fill(white(day, .3f));
        for (int i = 0; x0 + i * r * 1.5f < x1; i++) g.drawCircle(x0 + i * r * 1.5f, y - r * .7f - 8 * rnd(i, seed), r * (.8f + .4f * rnd(i, seed + 1)), p);
    }

    private void vines(float... q) {
        if (g == NOTHING) return;
        g.save();
        g.clipPath(land(q));
        int row = near(mix(0xFF5C8A3E, 0xFF8A7A66, snow));
        float x0 = q[0], x1 = q[q.length - 2];
        for (float a = x0 - 200; a < x1 + 200; a += 26) {
            g.drawLine(a, 830, a + 150, 380, stroke(row, 7));
        }
        g.restore();
    }

    // --- buildings ---------------------------------------------------------------------------------------------------

    private void window(float x, float y, float w, float h, int seed) {
        box(lamp(0xFF4C5864, rnd(seed, 950) < .55f), x, y, x + w, y + h);
    }

    private void windows(float x, float y, int nx, int ny, float dx, float dy, float w, float h, int seed) {
        if (g == NOTHING) return;
        for (int r = 0; r < ny; r++) for (int q = 0; q < nx; q++) window(x + q * dx, y + r * dy, w, h, seed + r * 31 + q);
    }

    /** A hipped or gabled roof: in is how far the ridge is set in from each side. */
    private void roof(int day, float x0, float x1, float y, float h, float in) {
        shape(white(day, .85f), x0 - 7, y + 2, x0 + in, y - h, x1 - in, y - h, x1 + 7, y + 2);
    }

    private void gable(int wall, float x, float y, float w, float h, int seed) {
        box(near(wall), x, y - h, x + w, y + 20);
        shape(near(wall), x, y - h, x + w / 2, y - h - w * .42f, x + w, y - h);
        int r = white(ROOF, .9f);
        shape(r, x - 9, y - h + 6, x + w / 2, y - h - w * .5f, x + w + 9, y - h + 6, x + w + 2, y - h + 8, x + w / 2, y - h - w * .37f, x - 2, y - h + 8);
        int nx = Math.max(2, (int) (w / 28));
        windows(x + w / (nx * 2f) - 5, y - h + 12, nx, Math.max(1, (int) (h / 27)), w / nx, 26, 10, 14, seed);
    }

    /** Town houses side by side. */
    private void row(float x0, float x1, float y, float h, int seed) {
        if (g == NOTHING) return;
        float x = x0;
        for (int i = 0; x < x1; i++) {
            float w = 58 + 30 * rnd(i, seed), k = h * (.8f + .45f * rnd(i, seed + 1));
            int wall = WALLS[(int) (rnd(i, seed + 2) * WALLS.length)];
            box(near(wall), x, y - k, x + w, y + 20);
            if (rnd(i, seed + 3) < .5f) roof(ROOF, x + 4, x + w - 4, y - k, 24, w * .5f - 5);
            else roof(ROOF, x + 4, x + w - 4, y - k, 20, 10);
            windows(x + 9, y - k + 12, 3, Math.max(1, (int) ((k - 8) / 26)), (w - 10) / 3, 26, 9, 14, seed * 7 + i * 100);
            x += w + 2;
        }
    }

    private void chalet(float x, float y, float w, float h, int seed) {
        box(near(CREAM), x, y - h * .45f, x + w, y + 10);
        box(near(TIMBER), x, y - h, x + w, y - h * .45f);
        shape(near(TIMBER), x, y - h, x + w / 2, y - h - w * .27f, x + w, y - h);
        shape(white(0xFF5D4334, 1), x - 20, y - h + 8, x + w / 2, y - h - w * .34f, x + w + 20, y - h + 8, x + w + 14, y - h + 14, x + w / 2, y - h - w * .24f, x - 14, y - h + 14);
        box(near(0xFF4E3322), x - 6, y - h * .5f, x + w + 6, y - h * .42f);
        for (int i = 0; i < w / 9; i++) disc(near(snow > 0 ? 0xFF8A3A34 : 0xFFD04A46), x + 4 + i * 9, y - h * .52f, 3.4f);
        int n = Math.max(2, (int) (w / 34));
        windows(x + w / n / 2 - 7, y - h * .88f, n, 1, w / n, 1, 14, h * .24f, seed);
        windows(x + w / n / 2 - 7, y - h * .34f, n, 1, w / n, 1, 14, h * .22f, seed + 50);
    }

    /** The shaft of a tower: its right third lies in shadow. */
    private void shaft(int day, float x, float y0, float y1, float w) {
        box(lit(day), x - w / 2, y0, x + w / 2, y1);
        box(lit(mix(day, 0xFF4A3F3A, .26f)), x + w * .18f, y0, x + w / 2, y1);
    }

    private void spire(int day, float x, float y, float w, float h) {
        shape(near(day), x - w / 2, y, x, y - h, x + w / 2, y);
        shape(near(mix(day, 0xFF101018, .28f)), x + w * .08f, y, x, y - h, x + w / 2, y);
        if (h > 100) cross(x, y - h);                                   // churches have a cross, castles a ball
        else disc(near(GOLD), x, y - h, 3);
    }

    private void cross(float x, float y) {
        box(near(GOLD), x - 1.4f, y - 20, x + 1.4f, y + 4);
        box(near(GOLD), x - 6, y - 14, x + 6, y - 11.4f);
    }

    private void onion(int day, float x, float y, float w, float h) {
        for (int k = 0; k < 2; k++) {                                   // the second time only the side in shadow
            Path o = new Path();
            float l = k == 0 ? -1 : .15f;
            o.moveTo(x + w * .5f * l, y);
            o.cubicTo(x + w * .78f * l, y - h * .30f, x + w * .30f * l, y - h * .46f, x + w * .12f * l, y - h * .58f);
            o.lineTo(x + w * .12f * l, y - h * .70f);
            o.cubicTo(x + w * .24f * l, y - h * .78f, x + w * .06f * l, y - h * .86f, x, y - h);
            o.cubicTo(x + w * .06f, y - h * .86f, x + w * .24f, y - h * .78f, x + w * .12f, y - h * .70f);
            o.lineTo(x + w * .12f, y - h * .58f);
            o.cubicTo(x + w * .30f, y - h * .46f, x + w * .78f, y - h * .30f, x + w * .5f, y);
            o.close();
            g.drawPath(o, fill(near(k == 0 ? day : mix(day, 0xFF101018, .22f))));
        }
        cross(x, y - h);
    }

    private void dome(int day, float x, float y, float w, float h) {
        g.drawArc(x - w / 2, y - h, x + w / 2, y + h, 180, 180, true, fill(near(day)));
        g.drawArc(x - w * .05f, y - h, x + w / 2, y + h, 270, 90, true, fill(near(mix(day, 0xFF101018, .18f))));
        box(lit(CREAM), x - w * .07f, y - h - w * .16f, x + w * .07f, y - h + 3);
        g.drawArc(x - w * .09f, y - h - w * .26f, x + w * .09f, y - h - w * .06f, 180, 180, true, fill(near(day)));
        cross(x, y - h - w * .26f);
    }

    private void lancet(float x, float y, float w, float h) {
        shape(lamp(0xFF3A3B42, true), x - w / 2, y + h, x - w / 2, y + w * .7f, x - w * .3f, y + w * .25f, x, y, x + w * .3f, y + w * .25f, x + w / 2, y + w * .7f, x + w / 2, y + h);
    }

    /** A round-headed bay of a bridge, open between its piers. */
    private void arch(int colour, float x, float y0, float w, float y1, float pier) {
        Path a = new Path();
        float r = (w - pier) / 2, mx = x + w / 2, ya = y0 + 10 + r;
        a.moveTo(x, y0);
        a.lineTo(x + w, y0);
        a.lineTo(x + w, y1);
        a.lineTo(mx + r, y1);
        for (int i = 0; i <= 14; i++) a.lineTo(mx + r * (float) Math.cos(Math.PI * i / 14), ya - r * (float) Math.sin(Math.PI * i / 14));
        a.lineTo(mx - r, y1);
        a.lineTo(x, y1);
        a.close();
        g.drawPath(a, fill(colour));
    }

    private void battlements(int day, float x0, float x1, float y) {
        fill(lit(day));
        for (float a = x0; a < x1 - 4; a += 15) g.drawRect(a, y - 8, Math.min(x1, a + 9), y + 1, p);
    }

    private void clock(float x, float y, float r, boolean swapped) {
        disc(near(0xFF2C2A2A), x, y, r * 1.12f);
        disc(mix(near(0xFFF6F0E0), 0xFFFFE9B8, night * .8f), x, y, r);
        for (int i = 0; i < 2; i++) {
            boolean hour = i == 0;
            g.save();
            g.rotate(hour ? hourHand : minuteHand, x, y);
            line(0xFF2A2320, r * .11f, x, y, x, y - r * (hour != swapped ? .5f : .85f));
            g.restore();
        }
    }

    // --- water -------------------------------------------------------------------------------------------------------

    private void lake(float x0, float x1, float y) {
        if (g == NOTHING) return;
        shape(mix(near(WATER), low, .22f), x0, 830, x0 + 260, y + 16, x0 + 520, y, x1 - 520, y, x1 - 260, y + 16, x1, 830);
        int glint = alpha(mix(low, 0xFFFFFFFF, .4f), .5f - .2f * night);
        for (int i = 0; i < 46; i++) {
            float a = x0 + 520 + (x1 - x0 - 1040) * rnd(i, 960), b = y + 8 + (764 - y) * rnd(i, 961), w = 14 + 46 * rnd(i, 962);
            g.drawRect(a, b, a + w, b + 2.4f, fill(glint));
        }
    }

    private void sail(float x, float y, float k, int colour) {
        if (snow > .5f) return;                                         // laid up for the winter
        live();
        y += 2 * (float) Math.sin(seconds * .9f + x);
        x += 10 * (float) Math.sin(seconds * .06f + x);
        shape(near(colour), x + 3 * k, y - 78 * k, x + 34 * k, y - 10 * k, x + 3 * k, y - 10 * k);
        shape(near(0xFFF7F3EA), x - 3 * k, y - 70 * k, x - 25 * k, y - 10 * k, x - 3 * k, y - 10 * k);
        line(near(TIMBER), 2.4f * k, x, y - 84 * k, x, y - 4 * k);
        shape(near(0xFFF7F3EA), x - 32 * k, y - 6 * k, x + 38 * k, y - 6 * k, x + 24 * k, y + 6 * k, x - 22 * k, y + 6 * k);
        still();
    }

    private void steamer(float x, float y) {
        live();
        x += 60 * (float) Math.sin(seconds * .05f);
        shape(near(0xFFF7F3EA), x - 100, y - 14, x + 104, y - 14, x + 84, y + 8, x - 88, y + 8);
        box(near(0xFFB23A35), x - 96, y - 3, x + 95, y);
        box(near(0xFFFBF8F0), x - 74, y - 34, x + 64, y - 14);
        windows(x - 66, y - 29, 9, 1, 14.5f, 1, 9, 9, 71);
        box(near(0xFFFBF8F0), x - 30, y - 48, x + 26, y - 34);
        box(near(0xFFB23A35), x - 8, y - 68, x + 8, y - 48);
        still();
    }

    /** A cable from one point to another with cabins on it. */
    private void cable(float x0, float y0, float x1, float y1, int cabins, int day) {
        live();
        line(near(0xFF3A4048), 2, x0, y0, x1, y1);
        for (int i = 0; i < cabins; i++) {
            float f = (seconds * .012f + i / (float) cabins) % 1, x = x0 + (x1 - x0) * f, y = y0 + (y1 - y0) * f;
            line(near(0xFF3A4048), 2, x, y, x, y + 10);
            g.drawRoundRect(x - 13, y + 10, x + 13, y + 30, 5, 5, fill(near(day)));
            box(lamp(0xFFBFD6E0, true), x - 9, y + 14, x + 9, y + 21);
        }
        still();
    }

    // --- the places: far behind, up the slopes, and close by -----------------------------------------------------------

    /**
     * Two passes: what stands still goes into strips that are kept (see Strip), what moves is drawn every frame on top.
     * still() and live() say which of the two the following lines belong to.
     */
    private void still() {
        g = moving ? NOTHING : canvas;
    }

    private void live() {
        g = moving ? canvas : NOTHING;
    }

    /** For what is not a place and has only one pass. */
    void draw(Canvas c) {
        g = c;
    }

    Canvas g() {
        return g;
    }

    /** depth 0: far behind, 1: up the slopes, 2: close by. */
    void draw(Canvas c, int stop, int depth, boolean moving) {
        canvas = c;
        this.moving = moving;
        still();
        if (depth == 0) far(g, stop);
        else if (depth == 1) middle(g, stop);
        else near(g, stop);
    }

    private void far(Canvas c, int stop) {
        switch (stop) {
            case SEMMERING:                                              // the Rax
                peaks(0xFF949BAA, 330, 20, -100, 640, 150, 420, 330, 372, 520, 352, 760, 344, 980, 350, 1180, 338, 1360, 366, 1560, 410, 1800, 470, 2050, 640);
                break;
            case KLAGENFURT:
            case MARIA_WOERTH:                                           // the Karawanken
                peaks(0xFF93A0B2, 300, 30, -200, 640, 60, 430, 220, 370, 350, 392, 470, 322, 560, 372, 700, 300, 800, 350, 930, 318, 1040, 372, 1180, 296, 1290, 356, 1420, 322, 1560, 400, 1800, 440, 2100, 640);
                break;
            case HEILIGENBLUT:                                           // the Grossglockner and its glacier
                peaks(0xFF7E879B, 262, 40, -200, 640, 100, 420, 330, 330, 520, 352, 690, 300, 810, 322, 930, 238, 985, 176, 1012, 196, 1040, 158, 1100, 232, 1210, 300, 1330, 286, 1500, 350, 1750, 420, 2050, 640);
                shape(mix(mix(0xFFEAF2F8, 0xFF7288B8, night), low, .2f), 930, 290, 1000, 316, 1070, 300, 1108, 350, 1084, 392, 1116, 440, 1096, 486, 1112, 530, 1084, 556, 1068, 506, 1040, 470, 1046, 420, 1004, 390, 976, 340);
                break;
            case LIENZ:                                                  // the Dolomites of Lienz
                peaks(0xFFB3A79C, 222, 50, -200, 640, 80, 430, 200, 330, 238, 372, 300, 262, 340, 330, 392, 236, 430, 312, 500, 210, 548, 300, 610, 226, 660, 306, 742, 196, 790, 290, 850, 232, 905, 312, 980, 188, 1030, 284,
                        1090, 224, 1150, 316, 1230, 210, 1280, 306, 1350, 246, 1410, 330, 1480, 268, 1560, 372, 1800, 440, 2100, 640);
                break;
            case ST_JOHANN:
                massif(c);
                break;
            case KRIMML:
                peaks(0xFF858EA2, 290, 60, -200, 640, 200, 400, 420, 300, 560, 340, 760, 240, 900, 300, 1060, 226, 1180, 296, 1340, 250, 1520, 340, 1800, 420, 2050, 640);
                break;
            case INNSBRUCK:                                              // the Nordkette
                peaks(0xFF9AA2B2, 276, 70, -200, 640, 40, 400, 180, 300, 330, 262, 420, 300, 520, 232, 640, 270, 760, 206, 860, 256, 960, 216, 1080, 270, 1190, 212, 1300, 262, 1420, 226, 1560, 300, 1760, 380, 2100, 640);
                break;
            case ST_ANTON:                                               // Valluga
                peaks(0xFF8A93A6, 280, 80, -200, 640, 120, 380, 330, 296, 520, 330, 700, 244, 800, 280, 900, 196, 1010, 270, 1200, 240, 1380, 312, 1600, 330, 1850, 420, 2100, 640);
                break;
            case FELDKIRCH:                                              // Drei Schwestern
                peaks(0xFF949DAE, 296, 90, 200, 640, 500, 470, 760, 400, 930, 352, 1000, 300, 1040, 340, 1090, 286, 1130, 334, 1190, 296, 1260, 370, 1450, 420, 1700, 470, 1950, 640);
                break;
            case REUTTE:
                peaks(0xFF959CAB, 256, 100, -200, 640, 150, 420, 340, 330, 460, 370, 620, 270, 740, 330, 900, 232, 1000, 300, 1130, 250, 1260, 330, 1420, 280, 1600, 370, 1850, 440, 2100, 640);
                break;
            case KUFSTEIN:                                               // the Wilder Kaiser
                peaks(0xFFA8A9AE, 222, 110, 200, 640, 520, 470, 760, 400, 850, 330, 900, 352, 960, 262, 1000, 300, 1050, 216, 1100, 280, 1160, 206, 1215, 282, 1280, 222, 1340, 306, 1400, 262, 1480, 350, 1650, 420, 1950, 640);
                break;
            case SALZBURG:                                               // the Untersberg
                peaks(0xFF949EB2, 316, 120, 300, 640, 700, 500, 880, 400, 980, 330, 1110, 306, 1260, 316, 1400, 300, 1520, 340, 1660, 430, 1900, 520, 2150, 640);
                break;
            case HALLSTATT:
                peaks(0xFF8F97A8, 300, 130, 300, 640, 760, 470, 920, 370, 1050, 330, 1160, 270, 1290, 310, 1400, 256, 1540, 330, 1750, 400, 2050, 640);
                break;
            default:
        }
    }

    private void middle(Canvas c, int stop) {
        int wood = hue(mix(WOOD, 0xFF7D93A0, snow * .45f), .20f), wood2 = hue(mix(WOOD2, 0xFF8FA5AE, snow * .45f), .16f), grass = hue(mix(GRASS, 0xFFF1F5F8, snow), .16f), pale = hue(mix(0xFF9DB07A, 0xFFE6ECF1, snow), .30f);
        switch (stop) {
            case WIEN:                                                   // the Wienerwald
                hill(hue(mix(WOOD2, WHITE, snow * .3f), .38f), -900, 800, -200, 640, 300, 590, 700, 560, 1050, 584, 1400, 540, 1800, 580, 2300, 650, 3000, 800);
                break;
            case EISENSTADT:                                             // the Leitha hills
            case NEUSIEDL:
                hill(pale, -900, 800, -100, 660, 500, 626, 1000, 640, 1500, 620, 2200, 660, 3000, 800);
                break;
            case RIEGERSBURG:
            case FORCHTENSTEIN:
                hill(pale, -900, 800, 0, 600, 500, 560, 900, 610, 1300, 540, 1700, 580, 2300, 640, 3000, 800);
                hill(grass, -700, 800, 300, 690, 800, 650, 1200, 600, 1600, 640, 2300, 700, 2900, 800);
                break;
            case GRAZ:
            case ST_POELTEN:
            case LINZ:
                hill(hue(mix(WOOD2, WHITE, snow * .4f), .34f), -900, 800, 0, 640, 500, 600, 1000, 580, 1400, 540, 1800, 580, 2400, 660, 3000, 800);
                break;
            case SEMMERING:
                hill(wood, -900, 800, -100, 520, 260, 440, 520, 500, 800, 570, 1080, 520, 1400, 430, 1800, 480, 2300, 620, 3000, 800);
                shape(hue(0xFFB9B4AA, .2f), 1290, 470, 1330, 420, 1370, 440, 1420, 400, 1470, 452, 1500, 540, 1440, 580, 1380, 540, 1320, 566);
                break;
            case HOCHOSTERWITZ:
                hill(wood, -900, 800, -100, 560, 300, 520, 800, 580, 1200, 500, 1600, 470, 2100, 560, 2900, 800);
                hill(grass, -700, 800, 200, 680, 900, 640, 1500, 610, 2100, 680, 2800, 800);
                break;
            case MARIA_WOERTH:                                           // the Pyramidenkogel with its tower
                hill(wood, -900, 800, -200, 620, 300, 600, 700, 590, 1050, 540, 1330, 430, 1600, 500, 2100, 600, 2900, 800);
                line(hue(TIMBER, .12f), 5, 1318, 448, 1334, 300);
                line(hue(TIMBER, .12f), 5, 1362, 448, 1346, 300);
                for (int i = 0; i < 7; i++) line(hue(TIMBER, .12f), 2.6f, 1320 + i * 2.2f, 440 - i * 20, 1360 - i * 2.2f, 426 - i * 20);
                box(hue(0xFF8FA3AE, .1f), 1326, 288, 1354, 306);
                box(hue(0xFFC9D2D6, .1f), 1339, 262, 1341, 288);
                break;
            case KLAGENFURT:
                hill(wood, -900, 800, 0, 600, 500, 560, 1000, 580, 1500, 540, 2100, 610, 2900, 800);
                break;
            case BREGENZ:                                                // the Pfaender and its cable car
                hill(wood, 100, 800, 600, 640, 900, 520, 1150, 400, 1400, 352, 1700, 360, 2200, 440, 3000, 800);
                shape(grass, 1180, 470, 1300, 420, 1380, 450, 1320, 540, 1200, 540);
                box(hue(CREAM, .1f), 1398, 338, 1442, 362);
                cable(1010, 640, 1420, 350, 2, 0xFFC23B33);
                break;
            case FELDKIRCH:
                hill(wood, -900, 800, -100, 480, 300, 440, 700, 540, 1000, 600, 1300, 520, 1700, 450, 2200, 560, 2900, 800);
                break;
            case ST_ANTON:                                               // pistes through the wood
                hill(wood, -900, 800, -100, 440, 300, 400, 700, 470, 1000, 540, 1300, 440, 1700, 380, 2200, 520, 2900, 800);
                shape(grass, 300, 404, 380, 412, 470, 520, 640, 650, 720, 740, 480, 740, 400, 560);
                shape(grass, 1420, 420, 1500, 408, 1400, 540, 1330, 640, 1290, 740, 1130, 740, 1270, 580);
                cable(1090, 690, 1490, 414, 3, 0xFFE4B53C);
                break;
            case SALZBURG:
                hill(hue(mix(WOOD2, WHITE, snow * .4f), .3f), -900, 800, 0, 600, 500, 570, 1000, 600, 1500, 560, 2100, 620, 2900, 800);
                break;
            case HALLSTATT:                                              // the wall of rock and wood above the village
                hill(wood, -900, 800, -300, 240, 100, 150, 420, 210, 650, 330, 860, 480, 1060, 610, 1300, 660, 1500, 560, 1800, 480, 2300, 600, 2900, 800);
                shape(hue(0xFFA9A79F, .16f), 380, 250, 470, 240, 540, 330, 620, 390, 590, 450, 500, 420, 430, 360);
                shape(hue(0xFFA9A79F, .16f), 640, 380, 720, 420, 760, 500, 700, 500);
                break;
            case MELK:
            case DUERNSTEIN:                                             // the Wachau
                hill(wood, -900, 800, 0, 560, 400, 540, 800, 600, 1100, 560, 1400, 500, 1800, 540, 2300, 640, 2900, 800);
                break;
            case ST_JOHANN:
                if (!moving) slopes(c);
                break;
            default:                                                     // a high valley: wood to the left and right, meadows below
                hill(wood, -900, 800, -200, 440, 200, 400, 500, 480, 800, 580, 1050, 570, 1300, 470, 1700, 400, 2200, 480, 3000, 800);
                hill(wood2, -900, 800, 0, 620, 400, 590, 900, 640, 1300, 590, 1800, 610, 2800, 800);
                shape(grass, 420, 560, 560, 540, 640, 600, 560, 650, 440, 630);
                shape(grass, 1250, 560, 1420, 500, 1510, 540, 1440, 620, 1290, 640);
                farm(c, 520, 590);
                farm(c, 1400, 556);
        }
    }

    private void near(Canvas c, int stop) {
        switch (stop) {
            case WIEN: wien(); break;
            case NEUSIEDL: neusiedl(); break;
            case EISENSTADT: eisenstadt(); break;
            case FORCHTENSTEIN: forchtenstein(); break;
            case SEMMERING: semmering(); break;
            case RIEGERSBURG: riegersburg(); break;
            case GRAZ: graz(); break;
            case HOCHOSTERWITZ: hochosterwitz(); break;
            case KLAGENFURT: klagenfurt(); break;
            case MARIA_WOERTH: mariaWoerth(); break;
            case HEILIGENBLUT: heiligenblut(); break;
            case LIENZ: lienz(); break;
            case ST_JOHANN: if (!moving) town(c); break;
            case KRIMML: krimml(); break;
            case INNSBRUCK: innsbruck(); break;
            case ST_ANTON: stAnton(); break;
            case FELDKIRCH: feldkirch(); break;
            case BREGENZ: bregenz(); break;
            case REUTTE: reutte(); break;
            case KUFSTEIN: kufstein(); break;
            case SALZBURG: salzburg(); break;
            case HALLSTATT: hallstatt(); break;
            case LINZ: linz(); break;
            case MELK: melk(); break;
            case DUERNSTEIN: duernstein(); break;
            default: stPoelten();
        }
    }

    /** Stephansdom, Karlskirche and the Riesenrad, which turns. */
    private void wien() {
        int stone = 0xFFD6CBB2, iron = near(0xFF6B4A48);
        ground(0xFFA9AE8C);
        row(-420, 420, 738, 92, 11);
        row(880, 2300, 738, 78, 12);
        // the wheel
        float x = 1352, y = 498, r = 186;
        line(iron, 9, x, y, x - 96, 742);
        line(iron, 9, x, y, x + 96, 742);
        g.drawCircle(x, y, r, stroke(iron, 5));
        g.drawCircle(x, y, r - 14, stroke(iron, 2));
        live();
        for (int i = 0; i < 15; i++) {
            double a = seconds * .035 + i * Math.PI * 2 / 15;
            float cx = x + r * (float) Math.cos(a), cy = y + r * (float) Math.sin(a);
            line(iron, 1.4f, x, y, cx, cy);
            box(near(0xFFB9342C), cx - 15, cy + 2, cx + 15, cy + 22);
            box(lamp(0xFFE8DCC0, true), cx - 11, cy + 6, cx + 11, cy + 14);
            box(near(0xFF7F2420), cx - 17, cy - 1, cx + 17, cy + 3);
        }
        disc(iron, x, y, 12);
        still();
        trees(WOOD2, 1130, 1640, 746, 20, 14);
        // Karlskirche
        box(lit(CREAM), 1010, 650, 1116, 750);
        dome(COPPER, 1063, 622, 74, 48);
        box(lit(CREAM), 1030, 618, 1096, 654);
        for (int d = -1; d <= 1; d += 2) {
            box(lit(0xFFE8E0CC), 1063 + d * 62 - 8, 590, 1063 + d * 62 + 8, 750);
            dome(COPPER, 1063 + d * 62, 590, 20, 12);
        }
        shape(lit(CREAM), 1034, 676, 1063, 660, 1092, 676);
        // Stephansdom: the nave with its patterned roof
        box(lit(stone), 516, 610, 838, 750);
        Path tiles = poly(504, 614, 540, 486, 806, 486, 846, 614);
        g.drawPath(tiles, fill(near(0xFF3E4A4C)));
        g.save();
        g.clipPath(tiles);
        for (int i = 0; i < 5; i++) {
            Path z = new Path();
            for (int k = 0; k <= 26; k++) {
                float a = 490 + k * 14, b = 492 + i * 27 + (k % 2) * 15;
                if (k == 0) z.moveTo(a, b);
                else z.lineTo(a, b);
            }
            g.drawPath(z, stroke(near(i % 2 == 0 ? 0xFFE4B844 : 0xFFF0EBDD), 6));
        }
        if (snow > 0) box(alpha(near(WHITE), snow), 480, 480, 860, 506);
        g.restore();
        for (int i = 0; i < 5; i++) {
            float a = 552 + i * 62;
            shape(lit(stone), a - 24, 614, a, 560, a + 24, 614);
            lancet(a, 636, 22, 88);
        }
        shaft(stone, 836, 540, 750, 44);
        dome(COPPER, 836, 540, 36, 20);
        // the south tower
        shaft(stone, 470, 566, 750, 84);
        shaft(stone, 470, 442, 566, 62);
        for (int d = -1; d <= 1; d += 2) {
            shape(lit(stone), 470 + d * 40 - 9, 566, 470 + d * 40, 510, 470 + d * 40 + 9, 566);
            shape(lit(stone), 470 + d * 29 - 8, 442, 470 + d * 29, 386, 470 + d * 29 + 8, 442);
        }
        shape(lit(0xFFBDB29B), 441, 446, 470, 196, 499, 446);
        shape(lit(0xFF978D7B), 474, 446, 470, 196, 499, 446);
        cross(470, 198);
        lancet(470, 470, 24, 80);
        lancet(470, 592, 28, 92);
    }

    /** The lake, reeds, huts on stilts, a windmill and a stork. */
    private void neusiedl() {
        lake(-1000, 2900, 646);
        firs(0xFF7C9072, 200, 650, 1700, 648, 15, 21);
        for (int i = 0; i < 2; i++) {
            float x = 440 + i * 210, y = 700 - i * 16, k = 1 - i * .24f;
            for (int q = 0; q < 5; q++) box(near(0xFF5C4636), x + q * 34 * k, y, x + q * 34 * k + 5, y + 44 * k);
            box(near(0xFF8A6B4C), x - 14, y - 4, x + 156 * k, y + 5);
            box(near(0xFFEFE6D2), x, y - 58 * k, x + 140 * k, y - 4);
            shape(white(0xFFB39A62, .8f), x - 22, y - 52 * k, x + 24 * k, y - 124 * k, x + 116 * k, y - 124 * k, x + 162 * k, y - 52 * k);
            shape(white(0xFF9A8250, .8f), x + 72 * k, y - 52 * k, x + 72 * k, y - 124 * k, x + 116 * k, y - 124 * k, x + 162 * k, y - 52 * k);
            windows(x + 16 * k, y - 42 * k, 3, 1, 42 * k, 1, 18 * k, 20 * k, 31 + i);
        }
        // the stork on its chimney; it spends the winter in Africa
        if (snow < .5f) stork();
        else box(near(0xFFB98A6A), 494, 560, 516, 590);
        // the windmill of Podersdorf
        hill(white(0xFF8FA668, .9f), 1180, 800, 1290, 700, 1400, 676, 1520, 684, 1900, 700, 2500, 800);
        shape(near(0xFFF4EEDF), 1362, 690, 1376, 556, 1444, 556, 1458, 690);
        shape(near(0xFFD9CFBB), 1420, 690, 1420, 556, 1444, 556, 1458, 690);
        shape(near(0xFF6D4A36), 1366, 560, 1410, 508, 1454, 560);
        window(1398, 596, 18, 22, 5);
        live();
        g.save();
        g.rotate(seconds * 9 % 360, 1410, 548);
        for (int i = 0; i < 4; i++) {
            g.rotate(90, 1410, 548);
            line(near(0xFF5C4636), 4, 1410, 548, 1410, 448);
            for (int q = 0; q < 6; q++) line(near(0xFF8A6B4C), 2, 1410, 530 - q * 15, 1430, 530 - q * 15);
            line(near(0xFF8A6B4C), 2, 1430, 530, 1430, 452);
        }
        g.restore();
        still();
        sail(980, 676, .8f, 0xFFC9473B);
        sail(1120, 662, .55f, 0xFFE7B23F);
        sail(790, 662, .45f, 0xFFF7F3EA);
        reeds(330, 640, 41);
        reeds(1160, 1660, 42);
    }

    private void stork() {
        live();
        float s = (float) Math.sin(seconds * .5f) * 4;
        box(near(0xFFB98A6A), 494, 560, 516, 590);
        shape(near(0xFF6B5138), 480, 562, 530, 562, 522, 550, 488, 550);
        line(near(0xFFC4473A), 2.4f, 503, 552, 503, 530);
        line(near(0xFFC4473A), 2.4f, 509, 552, 509, 530);
        g.drawOval(486, 508, 528, 534, fill(near(0xFFF6F4EE)));
        shape(near(0xFF24262C), 484, 514, 506, 520, 498, 534, 480, 528);
        line(near(0xFFF6F4EE), 7, 522, 514, 528, 488 + s);
        disc(near(0xFFF6F4EE), 529, 486 + s, 6);
        shape(near(0xFFC4473A), 533, 483 + s, 556, 492 + s, 533, 489 + s);
        still();
    }

    private void reeds(float x0, float x1, int seed) {
        live();
        int stem = near(mix(0xFF8C8A48, 0xFFC0B48A, snow)), tip = near(0xFF6A4A30);
        for (int i = 0; x0 + i * 7 < x1; i++) {
            float x = x0 + i * 7, h = 50 + 56 * rnd(i, seed), a = x + 5 * (float) Math.sin(seconds * .8f + i * .35f) + 8 * (rnd(i, seed + 1) - .5f);
            g.drawLine(x, 786, a, 786 - h, stroke(stem, 2.6f));
            if (rnd(i, seed + 2) < .35f) g.drawLine(a, 786 - h, a, 786 - h + 17, stroke(tip, 6));
        }
        still();
    }

    /** Schloss Esterhazy, and the Bergkirche on its little hill. */
    private void eisenstadt() {
        int wall = 0xFFE9C278, trim = 0xFFF6EBD2;
        ground(GRASS);
        trees(WOOD2, 300, 1100, 640, 34, 51);
        box(lit(wall), 400, 560, 1080, 750);
        roof(0xFF8E5444, 400, 1080, 560, 44, 40);
        box(lit(trim), 396, 556, 1084, 564);
        box(lit(trim), 400, 648, 1080, 653);
        for (int i = 0; i < 18; i++) box(lit(trim), 402 + i * 39.4f, 564, 407 + i * 39.4f, 750);
        windows(414, 580, 17, 3, 39.4f, 58, 18, 34, 61);
        for (int d = 0; d < 2; d++) {
            float x = 420 + d * 640;
            shaft(wall, x, 476, 750, 92);
            box(lit(trim), x - 50, 472, x + 50, 480);
            box(lit(trim), x - 48, 556, x + 48, 564);
            windows(x - 32, 496, 2, 4, 42, 62, 20, 36, 81 + d);
            onion(0xFF55685F, x, 474, 88, 150);
        }
        box(lit(wall), 672, 528, 808, 750);
        shape(lit(trim), 660, 530, 740, 486, 820, 530);
        clock(740, 550, 16, false);
        box(lamp(0xFF5A4030, true), 716, 690, 764, 750);
        hill(white(0xFF6D8F55, .9f), 1080, 810, 1180, 720, 1300, 668, 1420, 660, 1560, 690, 1900, 810);
        shape(near(0xFFB9AE9A), 1290, 680, 1330, 600, 1440, 600, 1486, 684);
        box(lit(CREAM), 1330, 590, 1440, 660);
        roof(ROOF, 1330, 1440, 590, 40, 40);
        shaft(CREAM, 1385, 500, 600, 44);
        onion(COPPER, 1385, 500, 44, 76);
        windows(1346, 612, 4, 1, 24, 1, 12, 24, 91);
        trees(WOOD, 1180, 1300, 742, 24, 52);
        row(1470, 2300, 744, 60, 53);
    }

    /** Burg Forchtenstein above cherry orchards. */
    private void forchtenstein() {
        ground(GRASS);
        hill(white(WOOD2, .35f), -300, 812, 200, 660, 420, 540, 620, 486, 860, 520, 1040, 640, 1240, 760, 1500, 812);
        firs(WOOD, 300, 620, 440, 552, 52, 101);
        int wall = 0xFFF0E6D0;
        shape(lit(0xFFC9BCA4), 404, 590, 420, 500, 900, 500, 940, 600, 700, 570);
        box(lit(wall), 440, 420, 610, 530);
        roof(ROOF, 440, 610, 420, 44, 22);
        windows(456, 438, 6, 3, 26, 28, 10, 14, 111);
        box(lit(wall), 690, 440, 890, 530);
        roof(ROOF, 690, 890, 440, 40, 26);
        windows(706, 456, 7, 2, 26, 32, 10, 14, 121);
        // the old keep, shaped like a ship's bow
        shaft(0xFFD8CBB0, 650, 310, 536, 92);
        box(lit(0xFFB4A78E), 598, 306, 702, 318);
        roof(ROOF, 602, 698, 306, 46, 40);
        windows(630, 340, 2, 3, 30, 46, 9, 18, 131);
        shaft(wall, 846, 380, 470, 40);
        onion(COPPER, 846, 380, 40, 72);
        firs(WOOD, 420, 640, 960, 640, 66, 102);
        firs(WOOD2, 240, 730, 1080, 742, 70, 103);
        for (int i = 0; i < 14; i++) {                                  // cherries: white in April, then green
            float x = 1080 + i * 58 + 20 * rnd(i, 141), y = 742 - 34 * rnd(i, 142);
            box(near(TIMBER), x - 3, y - 20, x + 3, y);
            disc(white(i % 3 == 0 ? 0xFF6F9A4F : 0xFF83AB5A, .6f), x, y - 34, 22);
        }
        gable(CREAM, 1230, 736, 84, 40, 151);
        gable(0xFFE6CFA0, 1380, 738, 90, 44, 152);
        gable(CREAM, 1500, 736, 80, 40, 153);
    }

    /** The viaduct over the Kalte Rinne: two tiers of arches, and a train on its way up. */
    private void semmering() {
        int stone = lit(0xFFC2AE92), shade = lit(0xFFA08C74);
        ground(0xFF6E9152);
        firs(WOOD, 300, 700, 1300, 700, 90, 161);
        hill(white(0xFF4F7A50, .5f), -900, 800, -200, 560, 200, 500, 400, 540, 520, 690, 700, 780);
        hill(white(0xFF4F7A50, .5f), 1000, 780, 1160, 690, 1260, 540, 1480, 480, 1900, 520, 2600, 800);
        shape(near(0xFFB9B4AA), 1300, 600, 1360, 500, 1410, 530, 1470, 470, 1530, 560, 1560, 700, 1440, 740, 1340, 720);
        for (int i = 0; i < 9; i++) arch(shade, 432 + i * 92, 604, 92, 760, 26);
        for (int i = 0; i < 10; i++) arch(stone, 386 + i * 92, 486, 92, 606, 20);
        box(near(0xFFD6C4A8), 330, 478, 1360, 490);
        box(near(0xFFD6C4A8), 420, 600, 1270, 607);
        float x = 250 + (seconds * 26 + 420) % 1500;                     // it leaves behind the wood on one side
        live();
        g.save();
        g.clipRect(340, 380, 1340, 490);
        box(near(0xFFB8322C), x, 450, x + 74, 476);
        box(lamp(0xFFD9E2E6, true), x + 6, 456, x + 18, 465);
        box(lamp(0xFFD9E2E6, true), x + 56, 456, x + 68, 465);
        for (int i = 0; i < 4; i++) {
            float a = x - 88 * (i + 1);
            box(near(i % 2 == 0 ? 0xFFEDE5D2 : 0xFF9C2A28), a, 450, a + 84, 476);
            for (int q = 0; q < 6; q++) box(lamp(0xFF52606C, true), a + 7 + q * 13, 456, a + 15 + q * 13, 465);
        }
        g.restore();
        still();
        firs(WOOD, 250, 560, 420, 610, 84, 162);
        firs(WOOD, 1260, 640, 1660, 560, 86, 163);
        firs(WOOD2, 300, 768, 640, 768, 74, 164);
        firs(WOOD2, 1180, 768, 1640, 768, 78, 165);
    }

    /** The castle that was never taken, on its basalt rock. */
    private void riegersburg() {
        ground(GRASS);
        hill(white(0xFF7F9F58, .85f), -500, 812, 100, 700, 400, 640, 700, 620, 1000, 660, 1240, 740, 1500, 812);
        shape(near(0xFF6E6660), 410, 690, 440, 560, 470, 540, 486, 470, 560, 440, 900, 430, 960, 470, 980, 560, 1020, 600, 1050, 690, 760, 720);
        for (int i = 0; i < 15; i++) {
            float x = 450 + i * 39, y = 470 + 70 * rnd(i, 171);
            shape(near(i % 2 == 0 ? 0xFF857B72 : 0xFF544D49), x, y, x + 20, y - 14, x + 28, 690 - 30 * rnd(i, 172), x + 4, 700);
        }
        int wall = 0xFFEDE2CB;
        box(lit(0xFFCDBFA6), 486, 410, 950, 456);
        battlements(0xFFCDBFA6, 486, 950, 410);
        box(lit(wall), 540, 346, 720, 420);
        roof(ROOF, 540, 720, 346, 42, 26);
        windows(556, 360, 6, 2, 28, 28, 11, 15, 181);
        box(lit(wall), 760, 360, 900, 420);
        roof(ROOF, 760, 900, 360, 38, 24);
        windows(774, 374, 5, 1, 26, 1, 11, 18, 191);
        shaft(wall, 740, 296, 420, 46);
        spire(ROOF, 740, 298, 58, 60);
        shaft(0xFFD8CBB0, 500, 372, 440, 40);
        spire(ROOF, 500, 374, 52, 42);
        trees(WOOD2, 340, 1080, 740, 26, 173);
        // wine and pumpkins
        hill(white(0xFF93B25F, .9f), 1020, 812, 1180, 700, 1340, 620, 1520, 600, 1760, 660, 2300, 812);
        vines(1020, 812, 1180, 712, 1340, 634, 1520, 616, 1760, 676, 2300, 812);
        gable(CREAM, 1400, 636, 76, 34, 192);
        line(near(TIMBER), 4, 1350, 640, 1350, 560);                     // a klapotetz, the rattle against starlings
        live();
        g.save();
        g.rotate(seconds * 60 % 360, 1350, 560);
        for (int i = 0; i < 4; i++) {
            g.rotate(45, 1350, 560);
            box(near(0xFFA97B4E), 1347, 532, 1353, 588);
        }
        g.restore();
        still();
        for (int i = 0; i < 9; i++) if (snow < .5f) g.drawOval(1160 + i * 46, 744, 1184 + i * 46, 762, fill(near(0xFFE08A2C)));
    }

    /** The Uhrturm, whose long hand shows the hours, and the Kunsthaus. */
    private void graz() {
        ground(0xFF9CA67E);
        hill(white(WOOD2, .35f), -400, 812, 100, 640, 330, 520, 560, 470, 760, 520, 940, 660, 1120, 812);
        trees(WOOD, 300, 470, 580, 26, 201);
        trees(WOOD, 690, 900, 640, 28, 202);
        int wall = 0xFFF0E6D2;
        box(lit(0xFFC3B59C), 440, 476, 700, 520);
        shaft(wall, 570, 330, 500, 124);
        box(near(TIMBER), 494, 316, 646, 340);
        for (int i = 0; i < 11; i++) box(near(0xFF4E3322), 498 + i * 13.6f, 318, 502 + i * 13.6f, 340);
        box(lit(wall), 512, 286, 628, 316);
        roof(0xFF7A4436, 500, 640, 290, 74, 46);
        shaft(wall, 570, 196, 222, 20);
        spire(0xFF7A4436, 570, 198, 28, 24);
        clock(570, 408, 46, true);
        windows(538, 472, 3, 1, 27, 1, 10, 16, 211);
        row(-500, 1160, 744, 74, 203);
        row(1480, 2300, 744, 80, 204);
        // the friendly alien
        Path k = new Path();
        k.moveTo(1130, 716);
        k.cubicTo(1100, 610, 1200, 560, 1320, 566);
        k.cubicTo(1450, 556, 1560, 600, 1540, 690);
        k.cubicTo(1530, 730, 1160, 746, 1130, 716);
        g.drawPath(k, fill(near(0xFF2F5F8E)));
        g.save();
        g.clipPath(k);
        g.drawOval(1150, 560, 1500, 640, fill(near(0xFF4B80AE)));
        g.restore();
        if (night > .02f) live();                                       // by day they are off
        g.save();
        g.clipPath(k);
        for (int r = 0; r < 5; r++) {                                   // its skin of round lamps
            for (int q = 0; q < 19; q++) {
                float on = .5f + .5f * (float) Math.sin(seconds * 1.3f + q * .5f + r);
                g.drawCircle(1140 + q * 22, 640 + r * 19, 5, fill(mix(near(0xFF3F71A0), 0xFFBFE6FF, night * on)));
            }
        }
        g.restore();
        still();
        for (int i = 0; i < 7; i++) {
            float x = 1200 + i * 48, y = 588 - 22 * (float) Math.sin((i + .6f) * .42f);
            shape(near(0xFF254E77), x - 15, y + 14, x - 4, y - 28, x + 13, y - 22, x + 17, y + 14);
            g.drawOval(x - 5, y - 33, x + 15, y - 19, fill(lamp(0xFF9FC4DC, true)));
        }
        box(lamp(0xFF7D98A8, true), 1160, 722, 1510, 752);
    }

    /** The castle on its cone of rock, and the road up through fourteen gates. */
    private void hochosterwitz() {
        ground(GRASS);
        hill(white(WOOD2, .35f), -200, 812, 260, 720, 430, 600, 560, 440, 690, 384, 830, 440, 960, 600, 1120, 720, 1400, 812);
        shape(near(0xFFB4A998), 560, 470, 620, 410, 780, 404, 850, 480, 800, 500, 740, 470, 660, 500, 610, 480);
        float[] way = {960, 700, 470, 654, 930, 600, 530, 552, 860, 506, 590, 462, 760, 424};
        for (int i = 0; i < way.length - 2; i += 2) {
            line(lit(0xFFD9CBB0), 11, way[i], way[i + 1], way[i + 2], way[i + 3]);
            line(near(0xFF9C8E78), 2.4f, way[i], way[i + 1] + 6, way[i + 2], way[i + 3] + 6);
        }
        for (int i = 0; i < 13; i++) {
            float f = i / 13f * 6, x, y;
            int a = (int) f * 2;
            x = way[a] + (way[a + 2] - way[a]) * (f - (int) f);
            y = way[a + 1] + (way[a + 3] - way[a + 1]) * (f - (int) f);
            box(lit(CREAM), x - 11, y - 26, x + 11, y + 6);
            shape(white(ROOF, .8f), x - 15, y - 25, x, y - 44, x + 15, y - 25);
            box(near(0xFF4A3A30), x - 4, y - 10, x + 4, y + 6);
        }
        firs(WOOD, 330, 716, 540, 716, 60, 221);
        firs(WOOD, 860, 720, 1090, 730, 60, 222);
        box(lit(CREAM), 610, 330, 780, 420);
        roof(ROOF, 610, 780, 330, 40, 22);
        windows(622, 344, 6, 2, 27, 30, 11, 15, 231);
        shaft(CREAM, 796, 306, 430, 48);
        spire(ROOF, 796, 308, 60, 50);
        shaft(CREAM, 600, 316, 424, 44);
        spire(ROOF, 600, 318, 56, 50);
        shaft(CREAM, 690, 268, 330, 28);
        onion(COPPER, 690, 268, 30, 54);
        gable(CREAM, 1240, 740, 86, 44, 241);
        gable(0xFFE6CFA0, 1360, 738, 96, 48, 242);
        trees(WOOD2, 1130, 1240, 748, 22, 243);
        trees(WOOD2, 1470, 1640, 748, 24, 244);
    }

    /** The Lindwurm on his plinth, spitting water, and the two towers of the Landhaus. */
    private void klagenfurt() {
        ground(0xFFB5AD9C);
        row(-500, 2300, 742, 84, 251);
        int wall = 0xFFF0E2C0;
        box(lit(wall), 1190, 610, 1500, 750);
        roof(ROOF, 1190, 1500, 610, 44, 20);
        for (int i = 0; i < 9; i++) lancet(1214 + i * 33, 692, 22, 58);
        windows(1206, 630, 9, 1, 33, 1, 14, 26, 252);
        for (int d = 0; d < 2; d++) {
            float x = 1210 + d * 270;
            shaft(wall, x, 470, 750, 62);
            box(lit(0xFFFAF2DC), x - 35, 540, x + 35, 546);
            clock(x, 510, 18, false);
            window(x - 8, 560, 16, 28, 253 + d);
            onion(COPPER, x, 470, 66, 140);
        }
        // the dragon
        int body = lit(0xFF7C8B7A), dark = lit(0xFF566456), belly = lit(0xFF9DAA96);
        box(lit(0xFFA9A79F), 420, 700, 800, 752);
        box(lit(0xFFC2BFB6), 408, 690, 812, 704);
        g.drawArc(690, 560, 800, 690, 250, 230, false, stroke(body, 24));        // the tail curls up
        g.drawArc(716, 520, 790, 600, 120, 200, false, stroke(body, 13));
        shape(body, 742, 536, 786, 520, 768, 552);
        shape(dark, 560, 600, 610, 440, 640, 500, 690, 430, 690, 510, 740, 480, 700, 610);     // wings
        for (int i = 0; i < 3; i++) line(body, 4, 590, 596, 612 + i * 40, 446 + i * 10);
        g.drawOval(510, 566, 720, 690, fill(body));
        g.drawOval(516, 610, 620, 690, fill(belly));
        Path neck = new Path();
        neck.moveTo(520, 650);
        neck.cubicTo(430, 600, 470, 520, 520, 480);
        neck.lineTo(556, 508);
        neck.cubicTo(530, 540, 540, 570, 610, 580);
        neck.close();
        g.drawPath(neck, fill(body));
        shape(body, 556, 512, 552, 468, 520, 446, 470, 462, 434, 480, 440, 494, 484, 496, 446, 510, 452, 520, 500, 520);
        shape(dark, 548, 470, 584, 440, 536, 452);
        disc(lamp(0xFFE8D9A0, true), 512, 468, 5);
        for (int i = 0; i < 6; i++) shape(dark, 556 + i * 25, 578 + i * i, 570 + i * 25, 550 + i * i, 582 + i * 25, 582 + i * i);
        for (int i = 0; i < 2; i++) {
            box(body, 540 + i * 118, 650, 568 + i * 118, 692);
            g.drawOval(522 + i * 118, 676, 572 + i * 118, 696, fill(body));
        }
        live();
        for (int i = 0; i < 12; i++) {                                  // water from his mouth
            float f = (seconds * .8f + i / 12f) % 1;
            disc(alpha(near(0xFFDDF0F8), .85f), 438 - 66 * f, 500 + 230 * f * f, 3.6f);
        }
        still();
        g.drawOval(330, 734, 430, 754, fill(near(WATER)));
    }

    /** The church on its peninsula in the Woerthersee. */
    private void mariaWoerth() {
        lake(-1000, 2900, 640);
        firs(WOOD2, -400, 652, 2300, 650, 26, 261);
        hill(white(0xFF6F9A55, .8f), 230, 812, 340, 716, 480, 640, 660, 606, 820, 640, 920, 704, 1010, 780);
        trees(WOOD, 360, 520, 690, 30, 262);
        shape(near(0xFFA39E94), 470, 700, 500, 660, 800, 652, 850, 700);
        box(lit(0xFFF4EEE0), 560, 520, 780, 676);
        roof(0xFF7D6A5A, 560, 780, 522, 100, 18);
        for (int i = 0; i < 4; i++) lancet(620 + i * 42, 556, 16, 62);
        shaft(0xFFF4EEE0, 560, 430, 676, 74);
        shape(near(0xFF6E5C4E), 516, 434, 560, 236, 604, 434);
        shape(near(0xFF55463B), 566, 434, 560, 236, 604, 434);
        cross(560, 238);
        windows(544, 452, 2, 1, 20, 1, 11, 26, 263);
        clock(560, 512, 17, false);
        shaft(0xFFF4EEE0, 838, 600, 690, 70);                            // the round charnel house
        spire(0xFF6E5C4E, 838, 602, 88, 74);
        trees(WOOD2, 640, 900, 742, 24, 264);
        box(near(TIMBER), 860, 742, 1010, 748);
        for (int i = 0; i < 5; i++) box(near(TIMBER), 868 + i * 32, 742, 872 + i * 32, 764);
        steamer(1240, 712);
        sail(1420, 690, .8f, 0xFFF7F3EA);
        sail(1130, 676, .5f, 0xFF3F77B0);
    }

    /** The slender church in front of the Grossglockner. */
    private void heiligenblut() {
        ground(GRASS);
        hill(white(0xFF7BA556, .95f), -700, 812, -100, 620, 300, 600, 620, 650, 900, 700, 1200, 690, 1500, 620, 1900, 600, 2600, 812);
        firs(WOOD, 240, 620, 460, 650, 74, 271);
        firs(WOOD, 1440, 640, 1760, 612, 78, 272);
        int wall = 0xFFF2EBDB;
        box(lit(0xFFC9C2B4), 480, 716, 870, 750);
        box(lit(wall), 580, 590, 800, 724);
        roof(0xFF6B5A4E, 580, 800, 592, 118, 20);
        for (int i = 0; i < 4; i++) {
            lancet(630 + i * 44, 616, 17, 74);
            shape(lit(0xFFD8CDB8), 644 + i * 44, 724, 646 + i * 44, 606, 658 + i * 44, 724);
        }
        shaft(wall, 560, 430, 724, 62);
        for (int d = -1; d <= 1; d++) shape(lit(wall), 560 + d * 21 - 11, 432, 560 + d * 21, 396, 560 + d * 21 + 11, 432);
        spire(0xFF77604E, 560, 428, 54, 216);
        lancet(560, 456, 18, 48);
        lancet(560, 546, 14, 36);
        clock(560, 524, 13, false);
        chalet(1180, 738, 150, 88, 281);
        chalet(1390, 742, 160, 96, 282);
        chalet(900, 742, 120, 70, 283);
        firs(WOOD2, 350, 764, 520, 766, 60, 273);
    }

    /** Schloss Bruck and the Liebburg with its two onion towers. */
    private void lienz() {
        ground(0xFFA9B08A);
        hill(white(WOOD2, .4f), -500, 812, 0, 640, 300, 560, 520, 540, 700, 610, 860, 730, 1060, 812);
        firs(WOOD, 330, 580, 440, 560, 56, 291);
        box(lit(0xFFDCD0B6), 440, 500, 660, 580);
        battlements(0xFFDCD0B6, 440, 660, 500);
        shaft(0xFFE3D8C0, 540, 380, 570, 84);
        roof(0xFF6B4A3C, 494, 586, 382, 50, 40);
        windows(522, 404, 2, 3, 26, 44, 9, 18, 301);
        box(lit(0xFFE3D8C0), 590, 460, 680, 570);
        roof(ROOF, 590, 680, 460, 40, 42);
        firs(WOOD, 480, 640, 800, 700, 60, 292);
        row(-500, 1190, 744, 72, 293);
        row(1500, 2300, 744, 76, 294);
        int wall = 0xFFE9B96A;
        box(lit(wall), 1230, 580, 1480, 750);
        roof(ROOF, 1230, 1480, 580, 46, 30);
        windows(1250, 600, 8, 3, 28, 46, 13, 24, 311);
        for (int d = 0; d < 2; d++) {
            float x = 1222 + d * 266;
            shaft(wall, x, 500, 750, 58);
            windows(x - 7, 520, 1, 4, 1, 50, 14, 26, 321 + d);
            onion(COPPER, x, 500, 62, 124);
        }
    }

    /** The highest waterfalls in the country, in three steps. */
    private void krimml() {
        ground(GRASS);
        Path cliff = land(-700, 780, -300, 420, 100, 250, 420, 196, 640, 214, 820, 330, 960, 500, 1080, 640, 1240, 760);
        g.drawPath(cliff, fill(white(0xFF365C49, .35f)));
        g.save();
        g.clipPath(cliff);
        for (int i = 0; i < 9; i++) firs(i % 2 == 0 ? WOOD : 0xFF41705A, -640, 260 + i * 56, 1200, 330 + i * 56, 62, 331 + i);
        int rock = near(0xFF7C7F86);
        shape(rock, 520, 200, 690, 214, 720, 330, 690, 372, 740, 400, 770, 520, 740, 560, 800, 590, 850, 780, 500, 780, 560, 590, 600, 540, 540, 400, 560, 340);
        g.restore();
        fall(596, 206, 46, 160, 351);
        fall(632, 376, 54, 180, 352);
        fall(662, 566, 74, 186, 353);
        live();
        for (int i = 0; i < 9; i++) {                                   // spray
            float f = (seconds * .16f + i / 9f) % 1, y = i % 3 == 0 ? 372 : i % 3 == 1 ? 560 : 744;
            disc(alpha(mix(0xFFFFFFFF, 0xFF8FA6CC, night), .20f * (1 - f)), 650 + (i % 3) * 26 + 60 * (rnd(i, 354) - .5f) + 20 * f, y - 40 * f, 18 + 34 * f);
        }
        still();
        firs(WOOD, 360, 764, 580, 766, 86, 341);
        firs(WOOD, 800, 764, 1100, 768, 80, 342);
        chalet(1160, 740, 150, 92, 361);
        chalet(1360, 744, 170, 104, 362);
        firs(WOOD2, 1300, 760, 1370, 760, 60, 343);
        shape(mix(near(0xFFBFDDE8), low, .1f), 640, 752, 760, 752, 1100, 800, 560, 800);
    }

    private void fall(float x, float y, float w, float h, int seed) {
        shape(mix(near(0xFFEAF4F8), 0xFF9DB6DA, night * .5f), x, y, x + w * .8f, y, x + w, y + h * .5f, x + w * 1.16f, y + h, x - w * .16f, y + h, x + w * .02f, y + h * .4f);
        live();
        int streak = alpha(near(0xFFA9C9DA), .8f);
        for (int i = 0; i < 9; i++) {
            float f = (seconds * .9f + rnd(i, seed)) % 1, a = x + w * (.08f + .1f * i), b = y + (h - 34) * f;
            g.drawLine(a, b, a + 1, b + 30, stroke(streak, 3));
        }
        still();
    }

    /** Goldenes Dachl, the Stadtturm, and the ski jump on the Bergisel. */
    private void innsbruck() {
        ground(0xFFA9B08A);
        hill(white(WOOD2, .4f), 900, 812, 1080, 720, 1240, 610, 1420, 560, 1640, 590, 2000, 680, 2600, 812);
        shape(near(0xFFD5DADD), 1404, 566, 1410, 380, 1434, 380, 1440, 566);        // the jump
        g.drawRoundRect(1388, 342, 1458, 372, 8, 8, fill(lamp(0xFF7F9AA8, true)));
        box(near(0xFFE8ECEE), 1384, 370, 1462, 380);
        box(near(0xFFE8ECEE), 1396, 334, 1450, 343);
        Path jump = new Path();
        jump.moveTo(1392, 384);
        jump.quadTo(1330, 520, 1210, 556);
        jump.lineTo(1206, 572);
        jump.quadTo(1340, 540, 1410, 400);
        jump.close();
        g.drawPath(jump, fill(near(0xFFE8ECEE)));
        for (int i = 0; i < 3; i++) line(near(0xFF9AA4AA), 5, 1250 + i * 44, 552 - i * i * 12, 1250 + i * 44, 640);
        firs(WOOD, 1080, 740, 1640, 700, 58, 371);
        int[] fronts = {0xFFE7A25E, 0xFFEAD9A4, 0xFF9FBFA8, 0xFFE58F7E, 0xFFF0E8D6, 0xFFBFD0DC, 0xFFEBC46C, 0xFFDDA0A8, 0xFFE9D7B0};
        float x = 340;
        for (int i = 0; i < 9; i++) {
            float w = 82, h = 178 + 46 * rnd(i, 381);
            if (i == 2 || i == 3) {
                x += w;
                continue;
            }
            box(near(fronts[i]), x, 746 - h, x + w - 2, 756);
            box(near(mix(fronts[i], WHITE, .5f)), x, 746 - h, x + w - 2, 754 - h);
            roof(0xFF7C4A3C, x + 4, x + w - 6, 746 - h, 26, 14);
            windows(x + 10, 764 - h, 3, 5, 24, 36, 13, 21, 390 + i * 40);
            x += w;
        }
        // the house with the golden roof
        box(lit(0xFFF5EFE0), 504, 516, 668, 756);
        shape(white(0xFF6B4A3C, .85f), 496, 518, 586, 420, 676, 518);
        windows(518, 536, 2, 1, 118, 1, 15, 24, 401);
        windows(518, 590, 2, 2, 118, 46, 15, 24, 402);
        box(lit(0xFFE4D8C0), 542, 600, 630, 706);
        box(near(0xFF8A5A3C), 538, 648, 634, 656);
        for (int i = 0; i < 4; i++) {
            box(near(0xFF7C4A3C), 546 + i * 22, 612, 560 + i * 22, 646);
            box(lamp(0xFF4C5864, true), 546 + i * 22, 662, 560 + i * 22, 690);
        }
        shape(mix(near(0xFFE9B93C), 0xFFFFC850, night * .6f), 530, 606, 548, 536, 624, 536, 642, 606);
        for (int r = 0; r < 5; r++) for (int q = 0; q < 8; q++) box(near(0xFFB98A22), 540 + r * -1.5f + q * 12.6f, 546 + r * 13, 542 + r * -1.5f + q * 12.6f, 556 + r * 13);
        lancet(586, 712, 52, 44);
        // Stadtturm
        shaft(0xFFE3D6BC, 846, 420, 756, 74);
        box(near(0xFF8D8272), 802, 412, 890, 424);
        shaft(0xFFE3D6BC, 846, 366, 414, 54);
        onion(COPPER, 846, 366, 62, 128);
        clock(846, 468, 22, false);
        windows(838, 520, 1, 4, 1, 52, 15, 26, 411);
    }

    /** Chalets under the Valluga, and a cable car over the pistes. */
    private void stAnton() {
        ground(GRASS);
        firs(WOOD, 260, 700, 1660, 700, 62, 421);
        int wall = 0xFFF3EBDA;
        box(lit(wall), 640, 616, 810, 750);
        roof(0xFF6B5A4E, 640, 810, 618, 76, 16);
        for (int i = 0; i < 3; i++) lancet(700 + i * 40, 648, 16, 60);
        shaft(wall, 620, 476, 750, 64);
        onion(0xFF7C4A3C, 620, 476, 70, 138);
        clock(620, 516, 17, false);
        windows(612, 552, 1, 2, 1, 60, 15, 26, 431);
        chalet(370, 744, 190, 128, 441);
        chalet(1170, 742, 150, 104, 442);
        chalet(1350, 746, 200, 138, 443);
        firs(WOOD2, 550, 766, 600, 766, 64, 422);
        firs(WOOD2, 1310, 766, 1360, 766, 58, 423);
        if (snow > 0) {                                                 // skiers
        live();
            for (int i = 0; i < 3; i++) {
                float f = (seconds * .05f + i / 3f) % 1, x = 1290 - 150 * f + 26 * (float) Math.sin(f * 22), y = 560 + 100 * f;
                box(near(i == 0 ? 0xFFC8322B : i == 1 ? 0xFF2F6FB0 : 0xFFE4A62E), x - 3, y - 13, x + 3, y - 3);
                disc(near(0xFF2C2A2A), x, y - 16, 3);
                line(near(0xFF2C2A2A), 1.8f, x - 9, y - 4, x + 7, y);
            }
        still();
        }
    }

    /** The Schattenburg over the old town, and the Katzenturm. */
    private void feldkirch() {
        ground(0xFFA9B08A);
        hill(white(WOOD2, .4f), -500, 812, 0, 640, 300, 550, 560, 508, 780, 560, 940, 680, 1140, 812);
        firs(WOOD, 300, 590, 430, 550, 60, 451);
        int wall = 0xFFD9CCB2;
        box(lit(wall), 440, 450, 790, 560);
        battlements(wall, 440, 520, 450);
        box(lit(0xFFEDE3CE), 640, 410, 780, 560);
        roof(ROOF, 640, 780, 412, 58, 30);
        windows(656, 430, 5, 3, 25, 34, 10, 16, 461);
        shaft(wall, 576, 316, 560, 104);
        box(near(TIMBER), 518, 316, 634, 346);
        roof(ROOF, 514, 638, 318, 62, 44);
        windows(552, 368, 2, 3, 34, 50, 10, 20, 462);
        trees(WOOD, 440, 860, 640, 28, 452);
        row(-500, 1230, 744, 82, 453);
        row(1440, 2300, 744, 84, 454);
        shaft(0xFFF1EBDD, 1340, 470, 756, 116);
        box(lit(0xFFD8CDB8), 1274, 462, 1406, 476);
        battlements(0xFFD8CDB8, 1276, 1406, 462);
        shaft(0xFFF1EBDD, 1340, 410, 462, 82);
        dome(0xFF6B4A3C, 1340, 412, 92, 40);
        clock(1340, 520, 24, false);
        windows(1332, 566, 1, 3, 1, 56, 16, 28, 463);
    }

    /** The Martinsturm with its great onion, the lake and the Pfaender. */
    private void bregenz() {
        lake(300, 3000, 650);
        shape(white(0xFF9FAE7C, .9f), -1500, 810, -500, 700, 700, 690, 900, 742, 1040, 812);
        row(-500, 470, 720, 84, 471);
        row(690, 880, 738, 74, 472);
        int wall = 0xFFE9DFC9;
        shaft(wall, 580, 456, 752, 134);
        box(lit(0xFFF6EEDC), 506, 448, 654, 462);
        for (int i = 0; i < 4; i++) lancet(532 + i * 32, 476, 20, 44);
        box(lit(0xFFF6EEDC), 506, 534, 654, 540);
        clock(580, 578, 24, false);
        windows(572, 622, 1, 2, 1, 56, 16, 28, 481);
        onion(0xFF5A4A44, 580, 450, 150, 232);
        trees(WOOD2, 420, 520, 756, 22, 473);
        trees(WOOD2, 650, 960, 764, 20, 474);
        steamer(1330, 736);
        sail(1130, 690, .8f, 0xFFC9473B);
        sail(1240, 672, .5f, 0xFFF7F3EA);
        sail(1480, 680, .65f, 0xFF3F77B0);
        sail(1010, 670, .45f, 0xFFE7B23F);
    }

    /** Ehrenberg castle and the footbridge across the valley, 406 m long. */
    private void reutte() {
        ground(GRASS);
        hill(white(0xFF3B6B4B, .4f), -700, 812, -200, 520, 200, 440, 460, 420, 600, 500, 720, 660, 860, 812);
        hill(white(0xFF3B6B4B, .4f), 1060, 812, 1180, 660, 1290, 500, 1440, 440, 1700, 460, 2100, 600, 2600, 812);
        firs(WOOD, 280, 640, 700, 740, 74, 491);
        firs(WOOD, 1190, 740, 1640, 640, 74, 492);
        firs(WOOD, 230, 520, 420, 470, 58, 493);
        int wall = 0xFFC9BCA4;
        shape(lit(wall), 400, 470, 400, 380, 420, 372, 430, 340, 470, 336, 476, 366, 500, 372, 510, 350, 540, 356, 544, 400, 580, 410, 590, 480);
        shape(lit(0xFFA99C86), 476, 366, 500, 372, 510, 350, 540, 356, 544, 400, 580, 410, 590, 480, 500, 476);
        for (int i = 0; i < 4; i++) box(near(0xFF5B5A58), 420 + i * 36, 400 + (i % 2) * 12, 430 + i * 36, 424 + (i % 2) * 12);
        box(lit(wall), 1420, 384, 1480, 452);
        battlements(wall, 1420, 1480, 384);
        // highline179
        Path deck = new Path(), rope = new Path();
        deck.moveTo(560, 474);
        deck.quadTo(960, 556, 1330, 484);
        rope.moveTo(560, 446);
        rope.quadTo(960, 532, 1330, 456);
        g.drawPath(rope, stroke(near(0xFF4A4F55), 3));
        for (int i = 0; i <= 40; i++) {
            float f = i / 40f, x = (1 - f) * (1 - f) * 560 + 2 * f * (1 - f) * 960 + f * f * 1330, y = (1 - f) * (1 - f) * 474 + 2 * f * (1 - f) * 556 + f * f * 484;
            g.drawLine(x, y, x, y - 26, stroke(near(0xFF6B7178), 1.6f));
        }
        g.drawPath(deck, stroke(near(0xFF3A3E44), 6));
        live();
        for (int i = 0; i < 6; i++) {                                   // people on their way over
            float f = (seconds * .006f * (i % 2 == 0 ? 1 : -1) + 10 + rnd(i, 501)) % 1;
            float x = (1 - f) * (1 - f) * 560 + 2 * f * (1 - f) * 960 + f * f * 1330, y = (1 - f) * (1 - f) * 474 + 2 * f * (1 - f) * 556 + f * f * 484;
            box(near(i % 3 == 0 ? 0xFFC8322B : i % 3 == 1 ? 0xFF2F6FB0 : 0xFFE4A62E), x - 4, y - 19, x + 4, y - 4);
            disc(near(0xFFE9C2A0), x, y - 23, 4);
        }
        still();
        // the Klause below, on the old salt road
        box(lit(CREAM), 1010, 660, 1170, 750);
        roof(ROOF, 1010, 1170, 660, 40, 24);
        windows(1026, 676, 6, 2, 25, 32, 11, 16, 511);
        box(lit(CREAM), 700, 672, 800, 750);
        roof(ROOF, 700, 800, 672, 40, 22);
        windows(714, 688, 4, 2, 23, 30, 11, 16, 521);
    }

    /** The fortress on its rock above the Inn. */
    private void kufstein() {
        ground(0xFF9CA67E);
        shape(near(0xFF9B968C), 380, 760, 400, 640, 430, 560, 490, 520, 540, 486, 820, 480, 880, 530, 930, 600, 960, 690, 990, 760);
        for (int i = 0; i < 13; i++) {
            float x = 420 + i * 42, y = 540 + 60 * rnd(i, 531);
            shape(near(i % 2 == 0 ? 0xFFB4AEA2 : 0xFF7D786F), x, y, x + 24, y - 10, x + 30, 720, x + 8, 740);
        }
        trees(WOOD2, 400, 560, 640, 22, 532);
        trees(WOOD2, 800, 960, 690, 24, 533);
        int wall = 0xFFE9DFC9;
        box(lit(0xFFCFC2AA), 470, 450, 860, 520);
        battlements(0xFFCFC2AA, 470, 860, 450);
        box(lit(wall), 520, 400, 640, 500);
        roof(ROOF, 520, 640, 402, 42, 24);
        windows(534, 418, 4, 2, 27, 34, 11, 16, 541);
        shaft(wall, 730, 330, 512, 128);                                 // the Kaiserturm
        box(lit(0xFFD0C3AA), 660, 322, 800, 336);
        for (int i = 0; i < 6; i++) window(676 + i * 20, 350, 9, 16, 551 + i);
        for (int i = 0; i < 4; i++) window(682 + i * 28, 400, 9, 20, 561 + i);
        roof(0xFF7A4436, 662, 798, 324, 60, 62);
        shaft(wall, 480, 420, 520, 48);
        spire(ROOF, 480, 422, 60, 46);
        row(990, 2300, 742, 86, 534);
        shaft(CREAM, 1270, 520, 750, 54);
        onion(COPPER, 1270, 520, 58, 110);
        clock(1270, 556, 15, false);
        shape(mix(near(0xFF7FA9A6), low, .15f), -1300, 806, -700, 748, 2700, 748, 3300, 806);
    }

    /** Hohensalzburg above the domes of the old town. */
    private void salzburg() {
        ground(0xFF9CA67E);
        hill(white(WOOD2, .35f), -600, 812, -100, 620, 200, 520, 420, 440, 640, 420, 860, 450, 1000, 560, 1120, 700, 1240, 812);
        shape(near(0xFFA8A294), 400, 520, 440, 440, 850, 440, 930, 540, 860, 560, 780, 520, 660, 560, 560, 520, 470, 560);
        int wall = 0xFFF1EBDD;
        box(lit(0xFFDDD3C0), 420, 396, 880, 460);
        battlements(0xFFDDD3C0, 420, 880, 396);
        for (int i = 0; i < 4; i++) {
            float x = 440 + i * 138;
            shaft(0xFFE6DDCA, x, 380, 470, 40);
            shape(white(SLATE, .7f), x - 25, 382, x, 350, x + 25, 382);
        }
        box(lit(wall), 530, 306, 780, 400);
        roof(0xFF6B5B55, 530, 780, 308, 34, 20);
        windows(546, 322, 8, 3, 29, 26, 11, 14, 571);
        shaft(wall, 520, 280, 400, 46);
        shaft(wall, 790, 286, 400, 46);
        shaft(wall, 660, 254, 310, 60);
        for (int d = 0; d < 3; d++) spire(SLATE, 520 + d * 135, d == 0 ? 282 : d == 1 ? 256 : 288, d == 1 ? 70 : 56, 36);
        trees(WOOD, 320, 1060, 650, 30, 572);
        row(-500, 2300, 734, 74, 573);
        // the cathedral
        box(lit(0xFFEDE4D0), 1190, 600, 1440, 748);
        roof(COPPER, 1190, 1440, 602, 34, 16);
        box(lit(CREAM), 1310, 540, 1420, 604);
        windows(1320, 556, 4, 1, 26, 1, 13, 28, 581);
        dome(COPPER, 1365, 542, 122, 66);
        for (int d = 0; d < 2; d++) {
            float x = 1186 + d * 84;
            shaft(0xFFF6EFDF, x, 500, 748, 54);
            box(lit(0xFFD8CDB8), x - 30, 578, x + 30, 584);
            box(lit(0xFFD8CDB8), x - 30, 498, x + 30, 504);
            window(x - 8, 526, 16, 30, 591 + d);
            window(x - 8, 610, 16, 34, 593 + d);
            dome(COPPER, x, 498, 50, 34);
        }
        shape(mix(near(0xFF7FA9A6), low, .15f), -1300, 806, -700, 744, 2700, 744, 3300, 806);     // the Salzach
    }

    /** The village between the mountain and the lake. */
    private void hallstatt() {
        lake(-1000, 2900, 690);
        shape(white(0xFF4F7A50, .5f), -900, 800, -300, 600, 380, 560, 700, 600, 940, 690, 1010, 716, 380, 722);
        for (int r = 0; r < 4; r++) {                                   // houses climbing the slope
            for (int i = 0; i < 8 - r; i++) {
                float w = 62 + 14 * rnd(i, 601 + r), x = 330 + i * 74 + r * 16, y = 616 + r * 32 + i * (3 - r) * 4;
                if (x > 960) continue;
                int wall = WALLS[(int) (rnd(i, 605 + r) * WALLS.length)];
                gable(r % 2 == 0 ? wall : mix(wall, TIMBER, .35f), x, y, w, 40 + 12 * rnd(i, 609 + r), 610 + r * 40 + i * 7);
            }
        }
        // the Catholic church up on the rock
        box(lit(0xFFE9E1D0), 410, 500, 500, 566);
        roof(0xFF6B5A4E, 410, 500, 502, 40, 12);
        shaft(0xFFE9E1D0, 400, 456, 566, 36);
        shape(near(0xFF5A4A40), 376, 460, 400, 400, 424, 460);
        // the slim spire everyone knows
        box(lit(0xFFF1EADB), 740, 632, 840, 716);
        roof(0xFF6B5A4E, 740, 840, 634, 46, 14);
        for (int i = 0; i < 2; i++) lancet(782 + i * 32, 652, 13, 44);
        shaft(0xFFF1EADB, 720, 512, 716, 50);
        for (int d = -1; d <= 1; d += 2) shape(lit(0xFFF1EADB), 720 + d * 13 - 12, 514, 720 + d * 13, 484, 720 + d * 13 + 12, 514);
        spire(0xFF55606A, 720, 510, 40, 196);
        clock(720, 552, 14, false);
        lancet(720, 584, 14, 40);
        for (int i = 0; i < 4; i++) {                                   // boat houses
            float x = 400 + i * 78;
            box(near(0xFF6B4C36), x, 706, x + 56, 736);
            shape(white(0xFF5A4234, .9f), x - 6, 708, x + 28, 682, x + 62, 708);
            box(near(0xFF2E2A2A), x + 10, 716, x + 46, 738);
        }
        steamer(1290, 736);
        live();
        float a = 1080 + 26 * (float) Math.sin(seconds * .08f);         // two swans
        for (int i = 0; i < 2; i++) {
            g.drawOval(a + i * 44, 738, a + 28 + i * 44, 750, fill(near(0xFFFBF8F0)));
            line(near(0xFFFBF8F0), 4, a + 3 + i * 44, 742, a - 1 + i * 44, 728);
            disc(near(0xFFFBF8F0), a - 3 + i * 44, 727, 4);
        }
        still();
    }

    /** The Poestlingberg, the Danube, and the Ars Electronica Center, which changes colour at night. */
    private void linz() {
        ground(0xFF9CA67E);
        hill(white(0xFF5F8A50, .7f), -700, 812, -100, 640, 260, 540, 560, 490, 800, 540, 1000, 650, 1240, 812);
        trees(WOOD, 300, 470, 590, 26, 621);
        trees(WOOD, 700, 900, 640, 28, 622);
        int wall = 0xFFF3E3B4;
        box(lit(wall), 520, 420, 690, 516);
        roof(0xFF6B5B55, 520, 690, 422, 36, 20);
        shape(lit(0xFFFAF2DC), 556, 426, 604, 388, 652, 426);
        windows(576, 440, 2, 1, 40, 1, 14, 30, 631);
        box(near(0xFF5A3B28), 594, 484, 614, 516);
        for (int d = 0; d < 2; d++) {
            float x = 524 + d * 160;
            shaft(wall, x, 340, 516, 50);
            window(x - 7, 362, 14, 30, 641 + d);
            window(x - 7, 430, 14, 30, 643 + d);
            box(lit(0xFFFAF2DC), x - 29, 336, x + 29, 343);
            onion(0xFF55685F, x, 337, 54, 96);
        }
        row(-500, 1160, 738, 74, 623);
        row(1530, 2300, 738, 70, 624);
        // the glass ship of the AEC
        int[] show = {0xFF4F5BE0, 0xFFB03FD0, 0xFFE0418A, 0xFFE8743A, 0xFF35B9A8, 0xFF3F8FE8};
        live();
        for (int q = 0; q < 14; q++) {
            float f = (seconds * .12f + q * .16f) % 6;
            int colour = mix(show[(int) f], show[((int) f + 1) % 6], f - (int) f), glass = near(q % 2 == 0 ? 0xFF93B2BE : 0xFFA6C2CC);
            float x = 1190 + q * 24, y = 590 + (q < 5 ? (5 - q) * 13 : 0) - (q > 8 ? (q - 8) * 7 : 0);
            box(mix(glass, colour, night * .9f), x, y, x + 22, 744);
            for (int r = 1; r < 5; r++) box(near(0xFFDCE6EA), x, y + r * (744 - y) / 5, x + 22, y + r * (744 - y) / 5 + 1.6f);
        }
        still();
        shape(mix(near(0xFF6E98A8), low, .15f), -1300, 806, -700, 742, 2700, 742, 3300, 806);
        steamer(700, 752);
    }

    /** The great yellow abbey on its rock above the Danube. */
    private void melk() {
        ground(GRASS);
        shape(near(0xFFA29A88), 330, 760, 360, 690, 400, 660, 440, 610, 1080, 610, 1150, 660, 1190, 760);
        trees(WOOD2, 340, 760, 742, 26, 651);
        trees(WOOD2, 1000, 1220, 744, 28, 652);
        int wall = 0xFFF0C560, trim = 0xFFFAF0D8;
        box(lit(wall), 640, 500, 1110, 640);                             // the long wing
        roof(0xFF9C5340, 640, 1110, 502, 40, 14);
        for (int i = 0; i < 17; i++) box(lit(trim), 650 + i * 27.4f, 502, 653 + i * 27.4f, 640);
        windows(659, 516, 16, 3, 27.4f, 42, 12, 24, 661);
        box(lit(wall), 470, 470, 650, 640);                              // the church
        roof(0xFF9C5340, 470, 650, 472, 46, 14);
        box(lit(trim), 540, 400, 640, 474);
        windows(552, 416, 4, 1, 23, 1, 11, 34, 671);
        dome(COPPER, 590, 402, 112, 72);
        for (int d = 0; d < 2; d++) {
            float x = 432 + d * 84;
            shaft(wall, x, 420, 640, 58);
            box(lit(trim), x - 33, 500, x + 33, 506);
            box(lit(trim), x - 33, 416, x + 33, 423);
            window(x - 8, 440, 16, 36, 681 + d);
            window(x - 8, 530, 16, 40, 683 + d);
            onion(COPPER, x, 417, 60, 128);
            if (d == 0) clock(x, 490, 13, false);
        }
        box(lit(trim), 380, 600, 560, 646);                              // the terrace with its arch
        lancet(470, 606, 34, 40);
        row(1200, 2300, 738, 62, 653);
        shape(mix(near(0xFF6E98A8), low, .15f), -1300, 806, -700, 744, 2700, 744, 3300, 806);
        steamer(1350, 754);
    }

    /** The blue tower, the ruin where Richard the Lionheart was held, and the vines of the Wachau. */
    private void duernstein() {
        ground(GRASS);
        Path crag = land(-500, 812, 0, 600, 300, 430, 440, 330, 560, 310, 700, 380, 860, 520, 1000, 660, 1200, 790);
        g.drawPath(crag, fill(white(0xFF5F7F55, .4f)));
        g.save();
        g.clipPath(crag);
        for (int i = 0; i < 17; i++) {
            float x = 330 + 36 * i, y = 340 + 200 * rnd(i, 691) + Math.max(0, i - 8) * 22;
            shape(near(i % 2 == 0 ? 0xFFA59C8E : 0xFF847C70), x, y, x + 20, y - 36, x + 44, y - 8, x + 50, y + 60, x + 6, y + 70);
        }
        g.restore();
        int ruin = 0xFFC2B49A;
        shape(lit(ruin), 440, 340, 440, 270, 456, 262, 470, 282, 500, 278, 506, 236, 548, 232, 552, 280, 590, 284, 600, 306, 640, 312, 650, 356, 560, 340);
        for (int i = 0; i < 3; i++) box(near(0xFF5B5A58), 464 + i * 46, 296, 473 + i * 46, 314);
        firs(WOOD, 330, 640, 560, 660, 48, 692);
        row(380, 1030, 740, 66, 693);
        // the tower of the abbey
        int blue = 0xFF7FB2D6, trim = 0xFFF8F6F0;
        box(lit(0xFFF1E3C0), 730, 620, 880, 748);
        roof(ROOF, 730, 880, 622, 52, 16);
        windows(746, 640, 5, 2, 27, 44, 12, 26, 701);
        shaft(blue, 700, 520, 748, 74);
        shaft(blue, 700, 440, 520, 58);
        for (int i = 0; i < 4; i++) box(lit(trim), 660 + (i > 1 ? 7 : 0), new float[] {742, 598, 516, 438}[i], 740 - (i > 1 ? 7 : 0), new float[] {748, 606, 524, 445}[i]);
        for (int d = -1; d <= 1; d += 2) box(lit(trim), 700 + d * 33 - 3, 524, 700 + d * 33 + 3, 742);
        lancet(700, 458, 20, 48);
        lancet(700, 622, 24, 60);
        clock(700, 562, 20, false);
        shape(lit(blue), 676, 440, 684, 392, 716, 392, 724, 440);
        box(lit(trim), 680, 388, 720, 394);
        dome(COPPER, 700, 390, 34, 22);
        // terraces of vines
        for (int i = 4; i >= 0; i--) {
            float y = 740 - i * 42, x = 1090 + i * 58;
            shape(white(i % 2 == 0 ? 0xFF8FB05C : 0xFF7FA24F, .9f), x, y, x + 40, y - 40, 2300, y - 40 - i * 4, 2700, y + 6);
            for (int q = 0; q < 26; q++) line(near(mix(0xFF55803A, 0xFF8A7A66, snow)), 5, x + 50 + q * 26, y - 8, x + 56 + q * 26, y - 32);
            line(near(0xFFC7B895), 5, x, y, 2400, y);
        }
        gable(CREAM, 1410, 566, 62, 30, 711);
        shape(mix(near(0xFF6E98A8), low, .15f), -1300, 806, -700, 746, 2700, 746, 3300, 806);
        steamer(1240, 756);
    }

    /** The cathedral, the baroque town, and the Klangturm among the glass of the Landhaus. */
    private void stPoelten() {
        ground(0xFFA9AE8C);
        row(-500, 1080, 742, 86, 721);
        int wall = 0xFFE9CB8C, trim = 0xFFF8F0DC;
        box(lit(wall), 610, 600, 830, 750);
        roof(ROOF, 610, 830, 602, 62, 22);
        for (int i = 0; i < 5; i++) lancet(644 + i * 40, 630, 18, 70);
        shaft(wall, 560, 430, 750, 92);
        for (int i = 0; i < 3; i++) box(lit(trim), 508, 426 + i * 106, 612, 434 + i * 106);
        lancet(560, 456, 28, 66);
        clock(560, 566, 22, false);
        lancet(560, 660, 22, 62);
        shape(near(0xFF55685F), 508, 430, 530, 380, 590, 380, 612, 430);
        box(lit(trim), 536, 340, 584, 382);
        onion(0xFF55685F, 560, 342, 58, 130);
        // glass offices along the Traisen
        for (int i = 0; i < 4; i++) {
            float x = 1110 + i * 128 + (i > 1 ? 40 : 0), y = 640 - (i % 2) * 36;
            box(near(0xFFCBD3D6), x, y, x + 118, 750);
            windows(x + 7, y + 10, 6, 4, 18.5f, 26 + (i % 2) * 9, 14, 17 + (i % 2) * 8, 731 + i * 40);
            box(near(0xFF8E989C), x - 5, y - 6, x + 123, y);
        }
        float x = 1372;
        box(near(0xFFB9C3C8), x - 26, 330, x - 20, 750);
        box(near(0xFFB9C3C8), x + 20, 330, x + 26, 750);
        live();
        for (int i = 0; i < 14; i++) {
            float on = .55f + .45f * (float) Math.sin(seconds * .8f - i * .5f);
            box(mix(near(0xFFA5C4D0), 0xFF7FD0FF, night * on), x - 20, 336 + i * 29, x + 20, 361 + i * 29);
        }
        for (int i = 0; i < 3; i++) g.drawOval(x - 38, 420 + i * 86, x + 38, 436 + i * 86, fill(near(0xFFDDE4E7)));
        still();
        box(near(0xFFDDE4E7), x - 32, 322, x + 32, 332);
        line(near(0xFF8E989C), 3, x, 322, x, 250);
        disc(mix(near(0xFFD8574A), 0xFFFF5A4A, night), x, 250, 5);
        trees(WOOD2, 1080, 1650, 764, 20, 722);
    }

    // --- St. Johann im Pongau ----------------------------------------------------------------------------------------

    /** The Hochkoenig: a long wall of limestone with the snowfield on top. */
    private void massif(Canvas c) {
        float x = 0;
        float[] q = {200, 470, 300, 408, 372, 396, 440, 340, 486, 350, 540, 292, 590, 300, 640, 246, 690, 258, 742, 214, 790, 226, 850, 196, 905, 206, 960, 188, 1010, 200,
                1075, 192, 1130, 212, 1180, 204, 1232, 246, 1290, 240, 1330, 286, 1392, 296, 1440, 350, 1500, 362, 1570, 420, 1680, 470};
        Path m = new Path(), w = new Path();
        m.moveTo(x + 160, 640);
        w.moveTo(x + 372, 396);
        for (int i = 0; i < q.length; i += 2) m.lineTo(x + q[i], q[i + 1]);
        m.lineTo(x + 1740, 640);
        m.close();
        c.drawPath(m, fill(hue(0xFF8C94A6, .30f)));
        c.save();
        c.clipPath(m);
        int shade = hue(0xFF6C7690, .30f), white = mix(mix(0xFFFBF8F2, 0xFF7288B8, night), low, .16f);
        for (int i = 0; i < 17; i++) {                                  // buttresses, each with a side in shadow
            float a = x + 330 + i * 74 + 40 * rnd(i, 901), y = 250 + 90 * rnd(i, 902) + Math.abs(i - 8) * 12, wide = 26 + 40 * rnd(i, 903);
            c.drawPath(poly(a, y, a + wide * .4f, y + 90, a + wide, 660, a - wide * .5f, 660, a - 6, y + 120), fill(alpha(shade, .75f)));
        }
        w.lineTo(x + 372, 100);
        w.lineTo(x + 1700, 100);
        w.lineTo(x + 1700, 420);
        for (float a = 1690; a > 200; a -= 13) {                        // the edge of the snow: ragged, lower in winter, lower in gullies
            float mid = Math.abs(a - 960) / 700, gully = noise(a / 58, 905);
            w.lineTo(x + a, 226 + 170 * mid * mid + 78 * gully * gully + 24 * noise(a / 17, 906) + 74 * snow);
        }
        w.close();
        c.drawPath(w, fill(white));
        for (int i = 0; i < 15; i++) {                                  // snow that stays in the gullies, and folds in the snowfield
            float a = x + 420 + i * 78 + 34 * rnd(i, 907), y = 300 + 60 * rnd(i, 908) + Math.abs(i - 7) * 12, d = 50 + 80 * rnd(i, 909) + 50 * snow;
            c.drawPath(poly(a, y, a + 10, y + d * .3f, a + 4, y + d * .6f, a + 12, y + d, a - 5, y + d * .65f, a - 7, y + d * .3f), fill(white));
            c.drawPath(poly(a + 20, 226 + 20 * rnd(i, 911) + Math.abs(i - 7) * 9, a + 62, y - 14, a + 34, y - 20), fill(alpha(shade, .22f)));
        }
        c.restore();
    }

    /** The steep side of the valley: woods, mown slopes and farms high up. */
    private void slopes(Canvas c) {
        float x = 0;
        int wood = hue(mix(0xFF2F5A45, 0xFF7D93A0, snow * .45f), .20f), wood2 = hue(mix(0xFF3B6B4B, 0xFF8FA5AE, snow * .45f), .16f), grass = hue(mix(0xFF7FA857, 0xFFF1F5F8, snow), .14f);
        Path h = new Path();
        h.moveTo(x - 1100, 800);
        h.quadTo(x - 700, 460, x - 300, 420);
        h.cubicTo(x + 60, 330, x + 260, 400, x + 480, 486);
        h.cubicTo(x + 640, 548, x + 760, 600, x + 960, 596);
        h.cubicTo(x + 1150, 590, x + 1270, 480, x + 1500, 430);
        h.cubicTo(x + 1700, 390, x + 1900, 400, x + 2200, 460);
        h.quadTo(x + 2600, 560, x + 3000, 800);
        h.close();
        c.drawPath(h, fill(wood));
        for (int i = 0; i < 90; i++) {                                  // the edge of the wood against the sky
            float q = -290 + i * 27.6f, y = q < 480 ? 408 + Math.max(0, q - 150) * .23f + (q < 150 ? (150 - q) * -.02f : 0) : 0;
            if (y == 0) continue;
            c.drawPath(poly(x + q - 9, y + 26, x + q, y - 22 - 14 * rnd(i, 910), x + q + 9, y + 26), p);
        }
        c.save();
        c.clipPath(h);
        c.drawPath(poly(x - 300, 640, x + 300, 520, x + 700, 620, x + 1000, 640, x + 1400, 560, x + 2200, 600, x + 2900, 800, x - 1000, 800), fill(wood2));
        c.drawPath(poly(x + 330, 520, x + 470, 508, x + 560, 560, x + 520, 610, x + 390, 590), fill(grass));
        c.drawPath(poly(x + 180, 600, x + 330, 570, x + 420, 640, x + 640, 640, x + 760, 700, x + 100, 700), p);
        c.drawPath(poly(x + 1240, 520, x + 1400, 470, x + 1520, 500, x + 1470, 566, x + 1300, 590), p);
        c.drawPath(poly(x + 1050, 640, x + 1230, 610, x + 1420, 620, x + 1600, 700, x + 1000, 700), p);
        c.drawPath(poly(x + 1330, 480, x + 1352, 474, x + 1300, 640, x + 1250, 640), p);
        c.restore();
        farm(c, x + 440, 556);
        farm(c, x + 1390, 528);
        farm(c, x + 1290, 566);
    }

    private void farm(Canvas c, float x, float y) {
        c.drawRect(x - 17, y - 15, x + 17, y + 3, fill(hue(0xFFF0E8D8, .12f)));
        c.drawRect(x - 17, y - 21, x + 17, y - 9, fill(hue(0xFF6E4A33, .12f)));
        c.drawPath(poly(x - 25, y - 18, x, y - 34, x + 25, y - 18), fill(hue(mix(0xFF7A5240, 0xFFF4F7FA, snow), .10f)));
        if (night > .4f) c.drawRect(x - 9, y - 9, x - 3, y - 3, fill(alpha(0xFFFFCF7A, night)));
    }

    private void town(Canvas c) {
        float x = 0;
        int[] walls = {0xFFE9D7B0, 0xFFF1EBDD, 0xFFDDB48E, 0xFFE6DCC8, 0xFFD9C08C};
        int roof = hue(mix(0xFF8A4B3A, 0xFFF2F5F8, snow), .06f);
        c.drawPath(poly(x - 1500, 806, x - 500, 728, x + 2500, 728, x + 3400, 806), fill(hue(mix(0xFF6E9152, 0xFFE8EEF3, snow), .06f)));
        for (int i = 0; i < 27; i++) {                                  // the town, up the slope behind the church
            float w = 62 + 26 * rnd(i, 920), a = x - 60 + i * 74 + 20 * rnd(i, 921), b = 700 - 26 * rnd(i, 922) - (i > 8 && i < 14 ? 0 : 10), h = 46 + 26 * rnd(i, 923);
            house(c, a, b, w, h, hue(walls[i % 5], .10f), roof, i);
        }
        church(c, x + 548);
        house(c, x + 372, 744, 84, 62, hue(0xFFF1EBDD, .03f), roof, 41);
        house(c, x + 846, 744, 92, 58, hue(0xFFE9D7B0, .03f), roof, 42);
        house(c, x + 1026, 744, 74, 66, hue(0xFFDDB48E, .03f), roof, 43);
        offices(c, x + 1196);
    }

    private void house(Canvas c, float x, float y, float w, float h, int wall, int roof, int seed) {
        c.drawRect(x, y - h, x + w, y + 40, fill(wall));
        c.drawPath(poly(x - 8, y - h + 3, x + w * .5f, y - h - w * .36f, x + w + 8, y - h + 3), fill(roof));
        for (int r = 0; r < 2; r++) {
            for (int q = 0; q < 3; q++) {
                boolean on = rnd(seed * 7 + r * 3 + q, 930) < .5f;
                c.drawRect(x + w * (.16f + q * .27f), y - h + 14 + r * 24, x + w * (.16f + q * .27f) + 9, y - h + 27 + r * 24, fill(mix(hue(0xFF52606C, .05f), 0xFFFFCF7A, on ? night : 0)));
            }
        }
    }

    /** The Pongauer Dom: two slender spires, a gable between them, and the long nave. */
    private void church(Canvas c, float x) {
        float flood = night * .62f;                                     // lit from below after dark
        int stone = mix(hue(0xFFCDBE9F, .03f), 0xFFE9B873, flood), side = mix(hue(0xFFA39579, .03f), 0xFFB07C48, flood), slate = hue(0xFF474C57, .04f), slate2 = hue(0xFF343944, .04f);
        int trim = mix(hue(0xFFE7DCC4, .02f), 0xFFFFDDA0, flood), hole = mix(hue(0xFF3A3B42, .02f), 0xFFFFC765, night * .85f);
        // the nave
        c.drawRect(x + 60, 590, x + 316, 760, fill(side));
        c.drawPath(poly(x + 40, 592, x + 40, 500, x + 292, 500, x + 328, 592), fill(slate));
        if (snow > 0) c.drawPath(poly(x + 40, 560, x + 40, 498, x + 292, 498, x + 316, 560, x + 270, 550, x + 200, 566, x + 120, 552), fill(alpha(hue(0xFFF4F7FA, .03f), snow)));
        for (int i = 0; i < 5; i++) {
            float a = x + 100 + i * 46;
            lancet(c, a, 622, 17, 88, hole);
            c.drawPath(poly(a + 25, 760, a + 25, 612, a + 31, 602, a + 37, 612, a + 39, 760), fill(stone));
        }
        // the front between the towers
        c.drawPath(poly(x - 50, 760, x - 50, 566, x, 486, x + 50, 566, x + 50, 760), fill(stone));
        c.drawPath(poly(x - 50, 566, x, 486, x + 50, 566, x + 50, 556, x, 474, x - 50, 556), fill(trim));
        c.drawCircle(x, 574, 19, fill(trim));
        c.drawCircle(x, 574, 14.5f, fill(hole));
        for (int i = 0; i < 4; i++) {
            c.save();
            c.rotate(i * 45, x, 574);
            c.drawRect(x - 1.2f, 559, x + 1.2f, 589, fill(trim));
            c.restore();
        }
        lancet(c, x, 612, 26, 62, hole);
        c.drawPath(poly(x - 30, 760, x - 30, 712, x, 678, x + 30, 712, x + 30, 760), fill(trim));
        c.drawPath(poly(x - 19, 760, x - 19, 716, x, 694, x + 19, 716, x + 19, 760), fill(hue(0xFF5A3B28, .02f)));
        for (int d = -1; d <= 1; d += 2) {
            float a = x + d * 80;
            c.drawRect(a - 33, 480, a + 33, 760, fill(stone));
            c.drawRect(a + 9, 480, a + 33, 760, fill(side));
            for (int y = 0; y < 3; y++) c.drawRect(a - 37, 476 + y * 82, a + 37, 483 + y * 82, fill(trim));
            lancet(c, a - 11, 498, 12, 54, hole);
            lancet(c, a + 11, 498, 12, 54, hole);
            lancet(c, a, 584, 13, 50, hole);
            lancet(c, a, 668, 13, 48, hole);
            // four little gables, then the spire
            c.drawPath(poly(a - 25, 452, a, 224, a + 25, 452), fill(slate));
            c.drawPath(poly(a + 3, 452, a, 224, a + 25, 452), fill(slate2));
            c.drawPath(poly(a - 35, 478, a - 18, 430, a, 478), fill(stone));
            c.drawPath(poly(a, 478, a + 18, 430, a + 35, 478), fill(side));
            c.drawPath(poly(a - 37, 478, a - 34, 446, a - 31, 478), fill(trim));
            c.drawPath(poly(a + 31, 478, a + 34, 446, a + 37, 478), p);
            c.drawRect(a - 1.4f, 202, a + 1.4f, 228, fill(hue(0xFFD9AE5C, 0)));
            c.drawRect(a - 7, 209, a + 7, 211.6f, p);
        }
    }

    private void lancet(Canvas c, float x, float y, float w, float h, int colour) {
        c.drawPath(poly(x - w / 2, y + h, x - w / 2, y + w * .7f, x - w * .3f, y + w * .25f, x, y, x + w * .3f, y + w * .25f, x + w / 2, y + w * .7f, x + w / 2, y + h), fill(colour));
    }

    /** The eurofunk headquarters: white blocks, the red tower and the round glass corner. */
    private void offices(Canvas c, float x) {
        int white = hue(0xFFF3F3F1, .03f), grey = hue(0xFFC4C8CC, .04f), red = mix(hue(0xFFC8202F, .02f), 0xFFC8202F, .35f), roof = hue(0xFF7E8488, .04f), glass = hue(0xFF6F93A4, .04f), warm = 0xFFFFDC96;
        // the block behind, up the road
        c.drawRect(x + 250, 566, x + 620, 760, fill(grey));
        c.drawRect(x + 244, 558, x + 626, 568, fill(roof));
        for (int r = 0; r < 3; r++) for (int q = 0; q < 9; q++) window(c, x + 268 + q * 38, 584 + r * 42, 28, 19, glass, warm, r * 9 + q);
        // the long white block with the ring of the logo running over it
        c.drawRect(x + 128, 600, x + 520, 760, fill(white));
        c.drawRect(x + 122, 592, x + 526, 602, fill(roof));
        c.drawArc(x + 246, 612, x + 356, 722, 60, 250, false, stroke(red, 25));
        for (int r = 0; r < 3; r++) for (int q = 0; q < 9; q++) window(c, x + 150 + q * 40, 616 + r * 44, 30, 20, glass, warm, 40 + r * 9 + q);
        // the red tower
        c.drawRect(x + 112, 546, x + 226, 760, fill(red));
        c.drawRect(x + 204, 546, x + 226, 760, fill(mix(red, 0xFF000000, .22f)));
        text(c, "eurofunk", x + 158, 580, 18, 0xFFFFFFFF, Paint.Align.CENTER, "sans-serif-medium", 0);
        // the round corner: glass with a red rim under a flat roof
        c.drawRect(x - 40, 634, x + 128, 760, fill(glass));
        for (int r = 0; r < 3; r++) {
            for (int q = 0; q < 8; q++) {                               // panes grow narrow towards the edges of the drum
                float a = x + 44 - 84 * (float) Math.cos(Math.PI * q / 8), b = x + 44 - 84 * (float) Math.cos(Math.PI * (q + 1) / 8);
                boolean on = rnd(r * 8 + q, 940) < .75f;
                c.drawRect(a + 1.2f, 638 + r * 42, b - 1.2f, 674 + r * 42, fill(mix(mix(glass, 0xFFFFFFFF, .10f + .20f * (float) Math.sin(Math.PI * (q + .5f) / 8)), warm, on ? night * .9f : 0)));
            }
        }
        c.drawRect(x - 46, 616, x + 134, 636, fill(red));
        c.drawRect(x - 50, 608, x + 138, 617, fill(roof));
        if (snow > 0) {
            fill(alpha(hue(0xFFF7FAFC, .02f), snow));
            c.drawRect(x - 50, 602, x + 112, 609, p);
            c.drawRect(x + 112, 540, x + 226, 547, p);
            c.drawRect(x + 226, 586, x + 526, 593, p);
            c.drawRect(x + 244, 552, x + 626, 559, p);
        }
    }

    private void window(Canvas c, float x, float y, float w, float h, int glass, int warm, int seed) {
        c.drawRect(x, y, x + w, y + h, fill(mix(glass, warm, rnd(seed, 950) < .55f ? night * .9f : 0)));
        c.drawRect(x + w / 2 - 1, y, x + w / 2 + 1, y + h, fill(hue(0xFFF3F3F1, .03f)));
    }
}

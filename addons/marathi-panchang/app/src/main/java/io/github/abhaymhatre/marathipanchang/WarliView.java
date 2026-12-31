package io.github.abhaymhatre.marathipanchang;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.text.format.DateFormat;
import android.view.View;
import java.time.LocalDate;
import java.time.ZonedDateTime;

/** The Warli village: terracotta by day with the Sun on its path, dark by night with the Moon. */
final class WarliView extends View {
    private static final float GROUND = 650;
    private static final int GOLD_DAY = 0xffffd08a, GOLD_NIGHT = 0xffffdf9a, TEXT = 0xfffff6e6;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG), letters = new Paint(Paint.ANTI_ALIAS_FLAG),
            backdrop = new Paint();
    private final Path path = new Path();
    private final ZonedDateTime fixed;
    private final Typeface font;
    private final Holidays holidays;
    private Scene scene;
    private City city;
    /** The day on screen, counted from today. */
    private int day;
    private boolean hint;
    private Canvas canvas;
    private int chalk, gold, ground, driftX, driftY;
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            update();
            handler.postDelayed(this, 60_000L - System.currentTimeMillis() % 60_000L);
        }
    };

    /** A fixed moment draws that moment only, to check a design ahead of its day. */
    WarliView(Context context, City city, ZonedDateTime fixed) {
        super(context);
        this.city = city;
        this.fixed = fixed;
        holidays = HolidayStore.load(context);
        Typeface found = Typeface.DEFAULT_BOLD;
        try { found = new Typeface.Builder(context.getAssets(), "baloo2.ttf")
                .setFontVariationSettings("'wght' 700").setWeight(700).build();
            if (found == null) found = Typeface.DEFAULT_BOLD; }
        catch (RuntimeException ignored) { /* The TV's own bold Devanagari does. */ }
        font = found;
        ink.setStrokeCap(Paint.Cap.ROUND);
        update();
    }

    /** The line that says which keys do what, for the app only. */
    void showHint() { hint = true; }

    City city() { return city; }
    void setCity(City chosen) { city = chosen; update(); }
    int day() { return day; }
    LocalDate date() { return LocalDate.now(city.zone).plusDays(day); }
    void showDay(int fromToday) { day = fromToday; update(); }

    void start() {
        handler.removeCallbacks(tick);
        tick.run();
    }

    void stop() {
        handler.removeCallbacksAndMessages(null);
    }

    private void update() {
        ZonedDateTime now = fixed == null ? ZonedDateTime.now(city.zone).plusDays(day) : fixed;
        scene = Scene.at(now, city, holidays, DateFormat.is24HourFormat(getContext()));
        // A few pixels of drift, so no line stays on the same spot of the panel for hours.
        int step = now.getMinute() % 8;
        driftX = (step < 4 ? step : 8 - step) * 2 - 4;
        driftY = ((step + 2) % 8 < 4 ? (step + 2) % 8 : 8 - (step + 2) % 8) * 2 - 4;
        setContentDescription(scene.tithi + ", " + scene.date);
        invalidate();
    }

    @Override protected void onDraw(Canvas target) {
        canvas = target;
        boolean night = scene.night;
        chalk = night ? 0xfff1ead9 : 0xfffff3df;
        gold = night ? GOLD_NIGHT : GOLD_DAY;
        ground = night ? 0xff241a2c : 0xff74301a;
        float scale = Math.min(getWidth() / 1280f, getHeight() / 720f);
        canvas.save();
        canvas.translate((getWidth() - 1280 * scale) / 2 + driftX, (getHeight() - 720 * scale) / 2 + driftY);
        canvas.scale(scale, scale);
        backdrop.setShader(new RadialGradient(640, 252, 793, night
                ? new int[]{0xff3d2c45, 0xff241a2c, 0xff170f1e} : new int[]{0xff9a4526, 0xff74301a, 0xff5a2413},
                new float[]{0, .7f, 1}, Shader.TileMode.CLAMP));
        canvas.drawRect(-2000, -2000, 3280, 2720, backdrop);
        border();
        // The Sun and Moon rise and set behind the ground, clear of the times below it.
        canvas.save();
        canvas.clipRect(-2000, -2000, 3280, GROUND - 1);
        sky();
        canvas.restore();
        village();
        words();
        canvas.restore();
    }

    private void border() {
        for (int x = 20; x < 1250; x += 31) {
            shape(chalk, x, 22, x + 15.5f, 42, x + 31, 22);
            dot(x, 50, 3.5f, chalk);
        }
        line(20, 18, 1260, 18, 3);
        line(20, GROUND, 1260, GROUND, 3);
        for (int x = 24; x < 1256; x += 16) {
            line(x, GROUND + 12, x + 8, GROUND + 5, 2);
            line(x + 8, GROUND + 5, x + 16, GROUND + 12, 2);
        }
    }

    private static float skyX(double t) { return (float) (640 - 570 * Math.cos(Math.PI * t)); }
    private static float skyY(double t) { return (float) (GROUND - 535 * Math.sin(Math.PI * t)); }

    private void sky() {
        path.reset();
        path.moveTo(skyX(0), skyY(0));
        for (int i = 1; i <= 80; i++) path.lineTo(skyX(scene.path * i / 80), skyY(scene.path * i / 80));
        stroke(gold, 5);
        canvas.drawPath(path, ink);
        for (double t = scene.path + .047; t < 1; t += .0135) dot(skyX(t), skyY(t), 4, chalk);
        if (scene.night) {
            int[] stars = {250, 110, 330, 130, 170, 290, 960, 130, 900, 90, 1060, 440, 1080, 200, 250, 470, 400, 100, 1180, 250, 70, 430};
            for (int i = 0; i < stars.length; i += 2) {
                line(stars[i] - 5, stars[i + 1], stars[i] + 5, stars[i + 1], 2);
                line(stars[i], stars[i + 1] - 5, stars[i], stars[i + 1] + 5, 2);
            }
            moon(skyX(scene.path), skyY(scene.path), 46);
            return;
        }
        int[] birds = {1010, 455, 1045, 437, 235, 500};
        for (int i = 0; i < birds.length; i += 2) {
            float x = birds[i], y = birds[i + 1];
            path.reset();
            path.moveTo(x - 12, y - 6);
            path.quadTo(x - 5, y - 12, x, y);
            path.quadTo(x + 5, y - 12, x + 12, y - 6);
            stroke(chalk, 3);
            canvas.drawPath(path, ink);
        }
        moon(115, 130, 44);
        text("आजचा चंद्र", 115, 207, 20, TEXT, .85f, Paint.Align.CENTER);
        float x = skyX(scene.path), y = skyY(scene.path);
        dot(x, y, 44, gold);
        for (int i = 0; i < 24; i++) {
            double a = i * Math.PI / 12;
            float u = (float) Math.cos(a), w = (float) Math.sin(a), l = i % 2 == 1 ? 60 : 68;
            stroke(gold, i % 2 == 1 ? 3 : 4);
            canvas.drawLine(x + u * 50, y + w * 50, x + u * l, y + w * l, ink);
        }
        text(scene.dayNumber, x, y + 17, 48, ground, 1, Paint.Align.CENTER);
    }

    /** The lit side is on the right while the Moon grows and on the left while it shrinks. */
    private void moon(float x, float y, float r) {
        canvas.save();
        canvas.translate(x, y);
        canvas.rotate(18);
        dot(0, 0, r, ground);
        canvas.save();
        if (scene.moonWaxing) canvas.scale(-1, 1);
        float bulge = r * (2 * scene.moonLit - 1);
        path.reset();
        path.moveTo(0, -r);
        path.arcTo(new RectF(-r, -r, r, r), 270, -180);
        path.arcTo(new RectF(-Math.abs(bulge), -r, Math.abs(bulge), r), 90, bulge > 0 ? -180 : 180);
        path.close();
        fill(chalk);
        canvas.drawPath(path, ink);
        canvas.restore();
        stroke(chalk, 2.5f);
        canvas.drawCircle(0, 0, r, ink);
        for (int i = 0; i < 24; i++) {
            double a = i * Math.PI / 12;
            dot((float) Math.cos(a) * (r + 10), (float) Math.sin(a) * (r + 10), 3.2f, chalk);
        }
        canvas.restore();
    }

    private void village() {
        hut(150, 110);
        if (scene.gudi) gudi(318); else tree(330, .8f);
        tree(975, .8f);
        hut(1035, 86);
        for (int i = 0; i < 7; i++) dancer(440 + i * 57, GROUND - 20, .76f, i % 2 == 1);
        piper(900, GROUND - 19, .86f);
        if (scene.modak && scene.big != null) {
            float half = width(scene.big, 50) / 2 + 62;
            modak(640 - half);
            modak(640 + half);
        }
    }

    private void hut(float x, float w) {
        float top = GROUND - 88;
        shape(chalk, x - 18, top, x + w / 2, top - 54, x + w + 18, top);
        line(x, top, x, GROUND, 3);
        line(x + w, top, x + w, GROUND, 3);
        for (float i = 8; i < w; i += 10)
            if (i < w / 2 - 16 || i > w / 2 + 16) line(x + i, top + 4, x + i, GROUND - 3, 1.5f);
        fill(scene.night ? 0xffffcf73 : ground);
        canvas.drawRect(x + w / 2 - 14, GROUND - 50, x + w / 2 + 14, GROUND, ink);
        stroke(chalk, 3);
        canvas.drawRect(x + w / 2 - 14, GROUND - 50, x + w / 2 + 14, GROUND, ink);
    }

    private void tree(float x, float k) {
        line(x, GROUND, x, GROUND - 160 * k, 4);
        for (int i = 0; i < 9; i++) {
            float y = GROUND - 34 - i * 13 * k, l = (48 - i * 4) * k;
            for (int s = -1; s <= 1; s += 2) {
                line(x, y, x + s * l, y - 26 * k, 2.5f);
                for (int j = 1; j < 5; j++) {
                    float a = x + s * l * j / 5, b = y - 26 * k * j / 5;
                    line(a, b, a + s * 3, b - 10, 1.8f);
                    line(a, b, a + s * 9, b + 3, 1.8f);
                }
            }
        }
    }

    private void body(float x, float y, float s) {
        canvas.save();
        canvas.translate(x, y);
        canvas.scale(s, s);
        dot(0, -62, 9, chalk);
        line(0, -54, 0, -48, 3);
        shape(chalk, -15, -48, 15, -48, 0, -24);
        shape(chalk, 0, -26, -12, -6, 12, -6);
    }

    private void dancer(float x, float y, float s, boolean bun) {
        body(x, y, s);
        if (bun) dot(8, -68, 5.5f, chalk);
        lines(3, -6, -6, -13, 8, -8, 22);
        lines(3, 6, -6, 16, 6, 14, 22);
        lines(3, -15, -47, -27, -32, -38, -40);
        lines(3, 15, -47, 27, -32, 38, -40);
        canvas.restore();
    }

    private void piper(float x, float y, float s) {
        body(x, y, s);
        line(-6, -6, -6, 22, 3);
        line(6, -6, 6, 22, 3);
        lines(3, -15, -47, -26, -34, -8, -30);
        lines(3, 15, -47, 27, -38, 34, -30);
        path.reset();
        path.moveTo(-2, -58);
        path.quadTo(-40, -56, -52, -14);
        path.lineTo(-66, -20);
        path.quadTo(-50, -62, -4, -64);
        path.close();
        fill(chalk);
        canvas.drawPath(path, ink);
        canvas.restore();
    }

    private void gudi(float x) {
        line(x, GROUND, x, 392, 5);
        shape(chalk, x - 13, 392, x + 13, 392, x + 8, 366, x - 8, 366);
        shape(gold, x - 3, 396, x - 46, 418, x - 30, 432, x - 42, 470, x - 3, 440);
        for (int i = 0; i < 6; i++) dot(x + 10 + (float) Math.sin(i / 5.0 * 3.1) * 8, 400 + i * 11, 5, gold);
    }

    private void modak(float x) {
        path.reset();
        path.moveTo(x, 412);
        path.quadTo(x + 5, 430, x + 22, 440);
        path.quadTo(x + 30, 462, x, 464);
        path.quadTo(x - 30, 462, x - 22, 440);
        path.quadTo(x - 5, 430, x, 412);
        fill(gold);
        canvas.drawPath(path, ink);
        path.reset();
        path.moveTo(x, 422);
        path.lineTo(x, 456);
        for (int s = -1; s <= 1; s += 2) {
            path.moveTo(x + s * 6, 434);
            path.quadTo(x + s * 14, 446, x + s * 10, 457);
        }
        stroke(ground, 2);
        canvas.drawPath(path, ink);
    }

    private void words() {
        Paint.Align center = Paint.Align.CENTER;
        text(scene.shake, 640, 168, 26, gold, 1, center);
        fitted(scene.tithi, 640, 240, 66, 600, TEXT);
        text(scene.date, 640, 288, 31, TEXT, 1, center);
        float left = Math.max(width(scene.nakshatra, 32), width("नक्षत्र", 21)),
                right = Math.max(width(scene.yoga, 32), width("योग", 21)), start = 640 - (left + right + 90) / 2;
        text("नक्षत्र", start + left / 2, 331, 21, TEXT, .8f, center);
        text(scene.nakshatra, start + left / 2, 365, 32, TEXT, 1, center);
        text("योग", start + left + 90 + right / 2, 331, 21, TEXT, .8f, center);
        text(scene.yoga, start + left + 90 + right / 2, 365, 32, TEXT, 1, center);

        text(scene.part, 1236, 92, 25, gold, .85f, Paint.Align.RIGHT);
        text(scene.time, 1236, 157, 78, TEXT, 1, Paint.Align.RIGHT);
        text(scene.left, 36, 700, 27, gold, 1, Paint.Align.LEFT);
        text(scene.right, 1244, 700, 27, gold, 1, Paint.Align.RIGHT);
        if (hint) text(getContext().getString(R.string.hint), 640, 698, 20, TEXT, .7f, center);

        if (scene.big != null) {
            fitted(scene.big, 640, 445, 50, 620, gold);
            float sub = scene.sub.isEmpty() ? 0 : Math.min(620, width(scene.sub, 25));
            float tag = scene.bankToday ? 84 : 0, gap = sub > 0 && tag > 0 ? 16 : 0;
            float x = 640 - (sub + gap + tag) / 2;
            if (sub > 0) fitted(scene.sub, x + sub / 2, 485, 25, 620, TEXT);
            if (tag > 0) tag(x + sub + gap + tag / 2, 477);
            return;
        }
        float total = 44 * (scene.upcoming.size() - 1);
        for (String[] e : scene.upcoming) total += Math.max(width(e[0], 26), width(e[1], 20));
        float x = 640 - total / 2;
        for (String[] e : scene.upcoming) {
            float w = Math.max(width(e[0], 26), width(e[1], 20));
            text(e[0], x + w / 2, 425, 26, gold, 1, center);
            text(e[1], x + w / 2, 451, 20, TEXT, 1, center);
            if (!e[2].isEmpty()) tag(x + w / 2, 475);
            x += w + 44;
        }
    }

    private void tag(float x, float y) {
        stroke(gold, 2);
        canvas.drawRoundRect(x - 42, y - 14, x + 42, y + 14, 14, 14, ink);
        text("बँक सुट्टी", x, y + 6, 18, gold, 1, Paint.Align.CENTER);
    }

    private float width(String text, float size) {
        letters.setTypeface(font);
        letters.setTextSize(size);
        return letters.measureText(text);
    }

    private void fitted(String text, float x, float y, float size, float room, int color) {
        float w = width(text, size);
        text(text, x, y, w > room ? size * room / w : size, color, 1, Paint.Align.CENTER);
    }

    private void text(String text, float x, float y, float size, int color, float alpha, Paint.Align align) {
        letters.setTypeface(font);
        letters.setTextSize(size);
        letters.setColor(color);
        letters.setAlpha(Math.round(alpha * 255));
        letters.setTextAlign(align);
        canvas.drawText(text, x, y, letters);
        letters.setTextAlign(Paint.Align.LEFT);
    }

    private void fill(int color) {
        ink.setStyle(Paint.Style.FILL);
        ink.setColor(color);
    }

    private void stroke(int color, float width) {
        ink.setStyle(Paint.Style.STROKE);
        ink.setStrokeWidth(width);
        ink.setColor(color);
    }

    private void dot(float x, float y, float r, int color) {
        fill(color);
        canvas.drawCircle(x, y, r, ink);
    }

    private void line(float a, float b, float c, float d, float width) {
        stroke(chalk, width);
        canvas.drawLine(a, b, c, d, ink);
    }

    private void lines(float width, float... p) {
        for (int i = 0; i + 3 < p.length; i += 2) line(p[i], p[i + 1], p[i + 2], p[i + 3], width);
    }

    private void shape(int color, float... p) {
        path.reset();
        path.moveTo(p[0], p[1]);
        for (int i = 2; i < p.length; i += 2) path.lineTo(p[i], p[i + 1]);
        path.close();
        fill(color);
        canvas.drawPath(path, ink);
    }
}

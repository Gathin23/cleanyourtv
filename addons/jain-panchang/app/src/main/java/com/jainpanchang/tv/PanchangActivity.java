package com.jainpanchang.tv;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/**
 * Jain panchang month calendar for the remote: each day shows its tithi and the Moon's shape,
 * parv days and festivals in saffron, and the selected day's details on the right.
 * D-pad moves by day/week, CH+/CH- (or fast-forward/rewind) by month, OK jumps to today,
 * holding OK (or Menu) opens settings: city for sunrise, and month style.
 */
public class PanchangActivity extends Activity {
    private CalendarView view;
    private Calendar selected;
    private double lat, lon;
    private boolean amanta;
    private boolean okLong;
    private AlertDialog dialog;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        double[] loc = location(this);
        lat = loc[0];
        lon = loc[1];
        amanta = isAmanta(this);
        selected = today();
        view = new CalendarView(this);
        setContentView(view);
        if (!prefs(this).contains("city")) view.post(this::pickCity);
    }

    @Override
    protected void onResume() {
        super.onResume();
        view.invalidate();
    }

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("settings", MODE_PRIVATE);
    }

    static String cityName(Context c) {
        String n = prefs(c).getString("city", "Delhi");
        return Cities.indexOf(n) < 0 ? "Delhi" : n;
    }

    static double[] location(Context c) {
        return Cities.LATLON[Cities.indexOf(cityName(c))];
    }

    static boolean isAmanta(Context c) {
        return prefs(c).getBoolean("amanta", false);
    }

    private void reload() {
        double[] loc = location(this);
        lat = loc[0];
        lon = loc[1];
        amanta = isAmanta(this);
        view.invalidate();
    }

    private void openSettings() {
        if (dialog != null && dialog.isShowing()) return;
        String[] items = {
            getString(R.string.city_row, cityName(this)),
            getString(R.string.months_row, getString(amanta ? R.string.months_amanta : R.string.months_purnimant)),
        };
        dialog = new AlertDialog.Builder(this)
                .setTitle(R.string.settings)
                .setItems(items, (d, which) -> {
                    if (which == 0) pickCity();
                    else pickMonths();
                })
                .show();
    }

    private void pickCity() {
        int cur = prefs(this).contains("city") ? Cities.indexOf(cityName(this)) : Cities.indexOf("Delhi");
        dialog = new AlertDialog.Builder(this)
                .setTitle(R.string.city_title)
                .setSingleChoiceItems(Cities.NAMES, cur, (d, which) -> {
                    prefs(this).edit().putString("city", Cities.NAMES[which]).apply();
                    d.dismiss();
                    reload();
                })
                .show();
    }

    private void pickMonths() {
        String[] items = {getString(R.string.months_purnimant), getString(R.string.months_amanta)};
        dialog = new AlertDialog.Builder(this)
                .setTitle(R.string.months_title)
                .setSingleChoiceItems(items, amanta ? 1 : 0, (d, which) -> {
                    prefs(this).edit().putBoolean("amanta", which == 1).apply();
                    d.dismiss();
                    reload();
                })
                .show();
    }

    private static Calendar today() {
        Calendar c = Calendar.getInstance();
        c.set(Calendar.HOUR_OF_DAY, 12);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c;
    }

    private JainPanchang.Info info(Calendar c) {
        return JainPanchang.info(c, lat, lon, amanta);
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent e) {
        int k = e.getKeyCode();
        boolean ok = k == KeyEvent.KEYCODE_DPAD_CENTER || k == KeyEvent.KEYCODE_ENTER || k == KeyEvent.KEYCODE_NUMPAD_ENTER;
        if (ok) { // tap: today; hold: settings
            if (e.getAction() == KeyEvent.ACTION_DOWN) {
                if (e.getRepeatCount() == 0) okLong = false;
                else if (!okLong && (e.isLongPress() || e.getEventTime() - e.getDownTime() > 600)) {
                    okLong = true;
                    openSettings();
                }
            } else if (e.getAction() == KeyEvent.ACTION_UP && !okLong) {
                selected = today();
                view.invalidate();
            }
            return true;
        }
        if (e.getAction() != KeyEvent.ACTION_DOWN) return super.dispatchKeyEvent(e);
        switch (k) {
            case KeyEvent.KEYCODE_MENU:
            case KeyEvent.KEYCODE_SETTINGS:
                openSettings(); return true;
            case KeyEvent.KEYCODE_DPAD_LEFT: move(Calendar.DATE, -1); return true;
            case KeyEvent.KEYCODE_DPAD_RIGHT: move(Calendar.DATE, 1); return true;
            case KeyEvent.KEYCODE_DPAD_UP: move(Calendar.DATE, -7); return true;
            case KeyEvent.KEYCODE_DPAD_DOWN: move(Calendar.DATE, 7); return true;
            case KeyEvent.KEYCODE_CHANNEL_UP:
            case KeyEvent.KEYCODE_PAGE_DOWN:
            case KeyEvent.KEYCODE_MEDIA_FAST_FORWARD:
            case KeyEvent.KEYCODE_MEDIA_NEXT:
                move(Calendar.MONTH, 1); return true;
            case KeyEvent.KEYCODE_CHANNEL_DOWN:
            case KeyEvent.KEYCODE_PAGE_UP:
            case KeyEvent.KEYCODE_MEDIA_REWIND:
            case KeyEvent.KEYCODE_MEDIA_PREVIOUS:
                move(Calendar.MONTH, -1); return true;
            default:
                return super.dispatchKeyEvent(e);
        }
    }

    private void move(int field, int amount) {
        selected.add(field, amount);
        view.invalidate();
    }

    // ------------------------------------------------------------------ drawing

    /** Moon as seen from India: lit from the right while waxing, from the left while waning. */
    static void drawMoon(Canvas c, Paint p, Path path, float cx, float cy, float r, double phase, int lit, int dark) {
        p.setShader(null);
        p.setStyle(Paint.Style.FILL);
        p.setColor(dark);
        c.drawCircle(cx, cy, r, p);
        boolean waxing = phase < 180;
        double k = Math.cos(Math.toRadians(waxing ? phase : phase - 180));
        int n = 48;
        path.reset();
        for (int i = 0; i <= n; i++) { // limb, top to bottom
            double a = Math.PI * i / n;
            float dy = (float) (-Math.cos(a) * r), s = (float) Math.sin(a);
            float x = waxing ? cx + r * s : cx - r * s;
            if (i == 0) path.moveTo(x, cy + dy);
            else path.lineTo(x, cy + dy);
        }
        for (int i = n; i >= 0; i--) { // terminator, bottom to top
            double a = Math.PI * i / n;
            float dy = (float) (-Math.cos(a) * r), s = (float) Math.sin(a);
            float x = waxing ? (float) (cx + r * k * s) : (float) (cx + r * k * s);
            path.lineTo(x, cy + dy);
        }
        path.close();
        p.setColor(lit);
        c.drawPath(path, p);
    }

    private final class CalendarView extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private final RectF rect = new RectF();
        private final Typeface outfit, hindi, hindiBold;

        CalendarView(Context c) {
            super(c);
            Typeface o;
            try { o = Typeface.createFromAsset(c.getAssets(), "Outfit.ttf"); } catch (Exception e) { o = Typeface.DEFAULT; }
            outfit = Typeface.create(o, Typeface.NORMAL);
            hindi = Typeface.create("sans-serif", Typeface.NORMAL);
            hindiBold = Typeface.create("sans-serif-medium", Typeface.NORMAL);
            setBackgroundColor(Color.BLACK);
        }

        private void text(Canvas c, String s, float x, float y, float size, Typeface tf, int color) {
            p.setShader(null);
            p.setStyle(Paint.Style.FILL);
            p.setTypeface(tf);
            p.setTextSize(size);
            p.setColor(color);
            c.drawText(s, x, y, p);
        }

        /** Cut to width with an ellipsis. */
        private String fit(String s, float width) {
            if (p.measureText(s) <= width) return s;
            while (s.length() > 1 && p.measureText(s + "…") > width) s = s.substring(0, s.length() - 1);
            return s + "…";
        }

        /** Word-wrap; returns the y after the last line. */
        private float wrap(Canvas c, String s, float x, float y, float width, float size, Typeface tf, int color, float lineH, float maxY) {
            p.setTypeface(tf);
            p.setTextSize(size);
            String line = "";
            for (String w : s.split(" ")) {
                String tryLine = line.isEmpty() ? w : line + " " + w;
                if (p.measureText(tryLine) > width && !line.isEmpty()) {
                    if (y > maxY) return y;
                    text(c, line, x, y, size, tf, color);
                    y += lineH;
                    line = w;
                } else {
                    line = tryLine;
                }
            }
            if (!line.isEmpty() && y <= maxY) { text(c, line, x, y, size, tf, color); y += lineH; }
            return y;
        }

        @Override
        protected void onDraw(Canvas c) {
            float w = getWidth(), u = w / 1280f;
            Calendar sel = selected;
            Calendar now = today();
            JainPanchang.Info si = info(sel);

            // Warm glow, top left.
            p.setShader(new RadialGradient(200 * u, 40 * u, 700 * u, 0x2EFFA733, 0x00FFA733, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, getHeight(), p);
            p.setShader(null);

            // Month grid: first cell is the Sunday on or before the 1st.
            Calendar first = (Calendar) sel.clone();
            first.set(Calendar.DAY_OF_MONTH, 1);
            Calendar cell = (Calendar) first.clone();
            cell.add(Calendar.DATE, -(first.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY));
            int rows = (first.get(Calendar.DAY_OF_WEEK) - 1 + first.getActualMaximum(Calendar.DAY_OF_MONTH) + 6) / 7;

            // Header: civil month, lunar months it spans, samvat years.
            text(c, JainPanchang.CIVIL_MONTHS[sel.get(Calendar.MONTH)] + " " + sel.get(Calendar.YEAR),
                    56 * u, 88 * u, 40 * u, hindiBold, Color.WHITE);
            Calendar last = (Calendar) first.clone();
            last.set(Calendar.DAY_OF_MONTH, first.getActualMaximum(Calendar.DAY_OF_MONTH));
            String m1 = info(first).monthName, m2 = info(last).monthName;
            String lunar = m1.equals(m2) ? m1 : m1 + " – " + m2;
            text(c, lunar + "   ·   वीर निर्वाण संवत् " + si.vns + "   ·   विक्रम संवत् " + si.vs,
                    56 * u, 124 * u, 18 * u, hindi, 0xB3FFFFFF);

            float gx = 56 * u, gy = 176 * u, cw = 112 * u, gap = 6 * u;
            float ch = rows == 6 ? 74 * u : 88 * u;
            String[] wd = {"रवि", "सोम", "मंगल", "बुध", "गुरु", "शुक्र", "शनि"};
            for (int i = 0; i < 7; i++) {
                text(c, wd[i], gx + i * (cw + gap) + 12 * u, gy - 12 * u, 15 * u, hindi, i == 0 ? 0x99FF8A80 : 0x80FFFFFF);
            }
            for (int r = 0; r < rows; r++) {
                for (int col = 0; col < 7; col++) {
                    JainPanchang.Info ci = info(cell);
                    float x = gx + col * (cw + gap), y = gy + r * (ch + gap);
                    boolean inMonth = cell.get(Calendar.MONTH) == sel.get(Calendar.MONTH);
                    boolean isSel = same(cell, sel), isToday = same(cell, now);
                    rect.set(x, y, x + cw, y + ch);
                    p.setStyle(Paint.Style.FILL);
                    p.setColor(ci.festival != null || ci.kalyanak != null ? 0x40FFA733 : ci.parv ? 0x29FFA733 : isSel ? 0x24FFFFFF : 0x10FFFFFF);
                    if (!inMonth) p.setColor((p.getColor() & 0x00FFFFFF) | 0x08000000);
                    c.drawRoundRect(rect, 12 * u, 12 * u, p);
                    int alpha = inMonth ? 0xFF : 0x55;
                    text(c, String.valueOf(cell.get(Calendar.DAY_OF_MONTH)), x + 12 * u, y + 32 * u, 26 * u, outfit,
                            (alpha << 24) | (col == 0 ? 0xFF9A90 : 0xFFFFFF));
                    drawMoon(c, p, path, x + cw - 22 * u, y + 21 * u, 10 * u, ci.phase,
                            (alpha << 24) | 0xF2EEDD, (Math.min(alpha, 0x40) << 24) | 0xFFFFFF);
                    int tc = ci.special() ? 0xFFB347 : 0xFFFFFF;
                    p.setTextSize(13 * u);
                    p.setTypeface(ci.special() ? hindiBold : hindi);
                    text(c, fit(ci.shortTithi(), cw - 20 * u), x + 12 * u, y + 54 * u, 13 * u, ci.special() ? hindiBold : hindi,
                            ((ci.special() ? alpha : alpha * 0xB3 / 0xFF) << 24) | tc);
                    String label = ci.festival != null ? ci.festival.split(" · ")[0]
                            : ci.kalyanak != null ? ci.kalyanak.split(" · ")[0].replace(" कल्याणक", "") : null;
                    if (label != null) {
                        String f = label;
                        p.setTextSize(11 * u);
                        p.setTypeface(hindi);
                        text(c, fit(f, cw - 20 * u), x + 12 * u, y + 70 * u, 11 * u, hindi, (alpha << 24) | 0xFFC977);
                    }
                    if (isToday || isSel) {
                        p.setStyle(Paint.Style.STROKE);
                        p.setStrokeWidth((isSel ? 3 : 1.5f) * u);
                        p.setColor(isSel ? 0xFFFFB347 : 0xB3FFFFFF);
                        rect.inset(1.5f * u, 1.5f * u);
                        c.drawRoundRect(rect, 11 * u, 11 * u, p);
                        p.setStyle(Paint.Style.FILL);
                    }
                    cell.add(Calendar.DATE, 1);
                }
            }

            drawDetails(c, u, sel, si);

            text(c, "◀ ▲ ▼ ▶  दिन      CH + / CH −  महीना      OK  आज      OK दबाकर रखें  सेटिंग",
                    56 * u, 700 * u, 14 * u, hindi, 0x66FFFFFF);
            p.setTextAlign(Paint.Align.RIGHT);
            text(c, cityName(getContext()) + "  ·  " + (amanta ? "अमांत" : "पूर्णिमांत"),
                    1224 * u, 700 * u, 14 * u, hindi, 0x66FFFFFF);
            p.setTextAlign(Paint.Align.LEFT);
        }

        private void drawDetails(Canvas c, float u, Calendar sel, JainPanchang.Info si) {
            float px = 900 * u, py = 150 * u, pw = 324 * u, ph = 516 * u, pad = 24 * u;
            rect.set(px, py, px + pw, py + ph);
            p.setStyle(Paint.Style.FILL);
            p.setColor(0x14FFFFFF);
            c.drawRoundRect(rect, 20 * u, 20 * u, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(1 * u);
            p.setColor(0x1FFFFFFF);
            c.drawRoundRect(rect, 20 * u, 20 * u, p);
            p.setStyle(Paint.Style.FILL);

            float x = px + pad;
            text(c, JainPanchang.WEEKDAYS[sel.get(Calendar.DAY_OF_WEEK) - 1] + ", " + sel.get(Calendar.DAY_OF_MONTH) + " "
                    + JainPanchang.CIVIL_MONTHS[sel.get(Calendar.MONTH)], x, py + 44 * u, 21 * u, hindiBold, Color.WHITE);

            // Big moon with a soft halo, tithi beside it.
            float mx = x + 36 * u, my = py + 106 * u;
            p.setShader(new RadialGradient(mx, my, 70 * u, 0x33F2EEDD, 0x00F2EEDD, Shader.TileMode.CLAMP));
            c.drawCircle(mx, my, 70 * u, p);
            drawMoon(c, p, path, mx, my, 34 * u, si.phase, 0xFFF2EEDD, 0x26FFFFFF);
            int accent = si.special() ? 0xFFFFB347 : Color.WHITE;
            float tx = x + 92 * u;
            text(c, (si.shukla ? "शुक्ल " : "कृष्ण ") + si.tithiName, tx, py + 100 * u, 24 * u, hindiBold, accent);
            text(c, si.monthName + (si.parv ? "  ·  पर्व" : ""), tx, py + 130 * u, 17 * u, hindi, 0xB3FFFFFF);

            float y = py + 190 * u, lh = 31 * u, vx = x + 118 * u;
            Calendar end = Calendar.getInstance();
            end.setTimeInMillis(si.tithiEnd);
            String endText = String.format(java.util.Locale.US, "%02d:%02d", end.get(Calendar.HOUR_OF_DAY), end.get(Calendar.MINUTE));
            if (!same(end, sel)) endText = end.get(Calendar.DAY_OF_MONTH) + " " + JainPanchang.CIVIL_MONTHS[end.get(Calendar.MONTH)] + ", " + endText;
            String[][] rows = {
                {"तिथि समाप्त", endText},
                {"फिर", si.nextTithi},
                {"नक्षत्र", si.nakshatra},
                {"सूर्योदय", hm(si.sunrise)},
                {"सूर्यास्त", hm(si.sunset)},
            };
            for (String[] r : rows) {
                text(c, r[0], x, y, 16 * u, hindi, 0x8CFFFFFF);
                text(c, r[1], vx, y, 16 * u, hindiBold, 0xE6FFFFFF);
                y += lh;
            }

            float maxY = py + ph - 18 * u;
            if (si.festival != null) {
                y += 8 * u;
                y = wrap(c, si.festival.replace(" · ", "  ·  "), x, y, pw - 2 * pad, 18 * u, hindiBold, 0xFFFFB347, 26 * u, maxY);
            }
            if (si.kalyanak != null) {
                y += si.festival != null ? 2 * u : 8 * u;
                for (String k : si.kalyanak.split(" · ")) {
                    y = wrap(c, k, x, y, pw - 2 * pad, 17 * u, hindiBold, 0xFFFFC977, 25 * u, maxY);
                }
            }

            // Next parv days and festivals.
            y += 10 * u;
            if (y < maxY - 40 * u) {
                text(c, "आगामी", x, y, 14 * u, hindi, 0x80FFFFFF);
                y += 28 * u;
                Calendar d = (Calendar) sel.clone();
                List<String> up = new ArrayList<>();
                for (int i = 0; i < 45 && up.size() < 4; i++) {
                    d.add(Calendar.DATE, 1);
                    JainPanchang.Info di = info(d);
                    if (!di.special()) continue;
                    String what = di.festival != null ? di.festival.split(" · ")[0]
                            : di.kalyanak != null ? di.kalyanak.split(" · ")[0] : di.tithiName;
                    up.add(d.get(Calendar.DAY_OF_MONTH) + " " + JainPanchang.CIVIL_MONTHS[d.get(Calendar.MONTH)] + "  ·  " + what);
                }
                for (String s : up) {
                    if (y > maxY) break;
                    p.setColor(0xFFFFB347);
                    c.drawCircle(x + 4 * u, y - 5 * u, 3 * u, p);
                    p.setTextSize(15 * u);
                    p.setTypeface(hindi);
                    text(c, fit(s, pw - 2 * pad - 16 * u), x + 16 * u, y, 15 * u, hindi, 0xD9FFFFFF);
                    y += 26 * u;
                }
            }
        }

        private String hm(double h) {
            int m = (int) Math.round(h * 60);
            return String.format(java.util.Locale.US, "%02d:%02d", m / 60, m % 60);
        }
    }

    private static boolean same(Calendar a, Calendar b) {
        return a.get(Calendar.YEAR) == b.get(Calendar.YEAR) && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR);
    }
}

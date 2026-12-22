package casa.inicio.canales;

import android.animation.ValueAnimator;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.provider.Settings;
import android.text.TextPaint;
import android.text.TextUtils;
import android.text.format.DateFormat;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Todo el inicio en una vista: rejilla de 4x3 canales, barra curva con reloj y botones. Medidas sobre 1920x1080. */
final class HomeView extends View {
    static final int TILE_W = 326, TILE_H = 180, NET_NONE = 0, NET_WIFI = 1, NET_CABLE = 2;
    private static final int COLS = 4, PER_PAGE = 12, BLUE = 0xFF35AEE2;
    private static final int B_APPS = 0, B_NET = 1, B_SETTINGS = 2;
    private static final float[][] BUTTONS = {{163, 968, 84}, {334, 980, 50}, {1757, 968, 84}};

    private final HomeActivity home;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final TextPaint text = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stripes = new Paint();
    private final Path panel = new Path(), edge = new Path();
    private final Matrix m = new Matrix();
    private final RectF r = new RectF();
    private final Shader panelShade = new LinearGradient(0, 858, 0, 1080, 0xFFE2E5E8, 0xFFC6CACF, Shader.TileMode.CLAMP);
    private final Shader discShade = new LinearGradient(0, 880, 0, 1060, 0xFFFFFFFF, 0xFFE4E7EA, Shader.TileMode.CLAMP);

    private List<App> all = new ArrayList<>(), apps = new ArrayList<>();
    private boolean loaded, showAll, onBar;
    private int sel, prevSel = -1, bar = B_APPS, net, page, oldPage = -1, slideDir;
    private float focusT = 1, slideT = 1;
    private App moving;
    private String[] menu;
    private int menuSel;
    private App menuApp;

    private boolean okDown, longDone;
    private final Runnable longPress = () -> { longDone = true; openMenu(); };

    HomeView(HomeActivity a) {
        super(a);
        home = a;
        setFocusable(true);
        setFocusableInTouchMode(true);
        setDefaultFocusHighlightEnabled(false);
        text.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        Bitmap b = Bitmap.createBitmap(1, 4, Bitmap.Config.ARGB_8888);
        for (int y = 0; y < 4; y++) b.setPixel(0, y, y < 2 ? 0xFFF3F5F7 : 0xFFE9ECEF);
        stripes.setShader(new BitmapShader(b, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT));
        curve(edge);
        curve(panel);
        panel.lineTo(1920, 1080);
        panel.lineTo(0, 1080);
        panel.close();
    }

    private static void curve(Path q) {
        q.moveTo(-10, 858);
        q.lineTo(400, 858);
        q.cubicTo(520, 858, 490, 984, 625, 984);
        q.lineTo(1295, 984);
        q.cubicTo(1430, 984, 1400, 858, 1520, 858);
        q.lineTo(1930, 858);
    }

    float scale() { return getResources().getDisplayMetrics().widthPixels / 1920f; }

    // ---- Estado -------------------------------------------------------------------------------------------

    void setApps(List<App> list) {
        all = list;
        loaded = true;
        moving = null;
        menu = null;
        refresh();
    }

    void setNetwork(int n) { net = n; invalidate(); }

    /** Botón Inicio: cierra lo que haya y vuelve al primer canal. */
    void goHome() {
        cancelPress();
        if (moving != null) { moving = null; showAll = false; }
        menu = null;
        showAll = false;
        onBar = false;
        sel = 0;
        refresh();
    }

    private void refresh() {
        apps = showAll ? all : App.home(home, all);
        sel = Math.max(0, Math.min(sel, apps.size() - 1));
        if (apps.isEmpty()) onBar = true;
        page = sel / PER_PAGE;
        oldPage = -1;
        slideT = focusT = 1;
        invalidate();
    }

    private int pages() { return Math.max(1, (apps.size() + PER_PAGE - 1) / PER_PAGE); }

    private void focus(int i) {
        if (i < 0 || i >= apps.size() || (i == sel && !onBar)) return;
        prevSel = onBar ? -1 : sel;
        onBar = false;
        sel = i;
        if (sel / PER_PAGE != page) {
            oldPage = page;
            slideDir = sel / PER_PAGE > page ? 1 : -1;
            page = sel / PER_PAGE;
            animate(260, false);
        }
        animate(130, true);
        announceForAccessibility(apps.get(sel).label);
    }

    private void focusBar(int b) {
        prevSel = -1;
        onBar = true;
        bar = b;
        announceForAccessibility(barName(b));
        animate(130, true);
    }

    private String barName(int b) {
        if (b == B_APPS) return showAll ? "Volver al inicio" : "Todas las apps";
        if (b == B_SETTINGS) return "Ajustes";
        return net == NET_CABLE ? "Red: cable" : net == NET_WIFI ? "Red: wifi" : "Sin conexión";
    }

    private void animate(int ms, boolean isFocus) {
        ValueAnimator v = ValueAnimator.ofFloat(0, 1).setDuration(ms);
        v.setInterpolator(new DecelerateInterpolator());
        final int key = sel;
        if (isFocus) focusT = 0; else slideT = 0;
        v.addUpdateListener(a -> {
            float t = (float) a.getAnimatedValue();
            if (isFocus) { if (key == sel) focusT = t; } else { slideT = t; if (t >= 1) oldPage = -1; }
            invalidate();
        });
        v.start();
        invalidate();
    }

    // ---- Mando, ratón y táctil ----------------------------------------------------------------------------

    private static boolean isOk(int k) {
        return k == KeyEvent.KEYCODE_DPAD_CENTER || k == KeyEvent.KEYCODE_ENTER || k == KeyEvent.KEYCODE_NUMPAD_ENTER
                || k == KeyEvent.KEYCODE_BUTTON_A;
    }

    private void cancelPress() { okDown = false; removeCallbacks(longPress); }

    @Override public boolean onKeyDown(int k, KeyEvent e) {
        if (isOk(k)) {
            if (e.getRepeatCount() == 0) {
                okDown = true;
                longDone = false;
                if (menu == null && moving == null) postDelayed(longPress, 600);
            }
            else if (e.isLongPress() && okDown && !longDone && menu == null && moving == null) {
                removeCallbacks(longPress);
                longPress.run();
            }
            return true;
        }
        if (k == KeyEvent.KEYCODE_BACK || k == KeyEvent.KEYCODE_ESCAPE) {
            if (e.getRepeatCount() == 0) back();
            return true;
        }
        if (k == KeyEvent.KEYCODE_MENU) {
            if (menu != null) menu = null; else if (moving == null) openMenu();
            invalidate();
            return true;
        }
        int dx = k == KeyEvent.KEYCODE_DPAD_LEFT ? -1 : k == KeyEvent.KEYCODE_DPAD_RIGHT ? 1 : 0;
        int dy = k == KeyEvent.KEYCODE_DPAD_UP ? -1 : k == KeyEvent.KEYCODE_DPAD_DOWN ? 1 : 0;
        if (dx == 0 && dy == 0) return super.onKeyDown(k, e);
        cancelPress();
        if (menu != null) {
            menuSel = Math.max(0, Math.min(menu.length - 1, menuSel + dy));
            invalidate();
        } else if (moving != null) {
            shift(dx + dy * COLS);
        } else if (onBar) {
            if (dy < 0) { if (!apps.isEmpty()) focus(sel); }
            else if (dx != 0) focusBar(Math.max(0, Math.min(2, bar + dx)));
        } else {
            step(dx, dy);
        }
        return true;
    }

    @Override public boolean onKeyUp(int k, KeyEvent e) {
        if (!isOk(k)) return super.onKeyUp(k, e);
        boolean click = okDown && !longDone;
        cancelPress();
        if (click) click();
        return true;
    }

    private void step(int dx, int dy) {
        int slot = sel % PER_PAGE, col = slot % COLS, row = slot / COLS, start = page * PER_PAGE;
        int last = Math.min(apps.size(), start + PER_PAGE) - 1;
        if (dx > 0) {
            if (col < COLS - 1) { if (sel < last) focus(sel + 1); }
            else if (page < pages() - 1) focus(Math.min(apps.size() - 1, start + PER_PAGE + row * COLS));
        } else if (dx < 0) {
            if (col > 0) focus(sel - 1);
            else if (page > 0) focus(start - PER_PAGE + row * COLS + COLS - 1);
        } else if (dy < 0) {
            if (row > 0) focus(sel - COLS);
        } else if (row < (last - start) / COLS) {
            focus(Math.min(last, sel + COLS));
        } else {
            focusBar(col < 2 ? B_APPS : B_SETTINGS);
        }
    }

    /** Mueve el canal que se lleva en la mano. */
    private void shift(int by) {
        int to = sel + by;
        if (to < 0 || to >= apps.size()) return;
        apps.add(to, apps.remove(sel));
        prevSel = -1;
        sel = to;
        page = sel / PER_PAGE;
        invalidate();
    }

    private void back() {
        cancelPress();
        if (menu != null) menu = null;
        else if (moving != null) { moving = null; refresh(); }
        else if (showAll) { showAll = false; sel = 0; onBar = false; refresh(); }
        invalidate();
    }

    private void click() {
        if (menu != null) { choose(); return; }
        if (moving != null) { App.saveOrder(home, apps); moving = null; invalidate(); return; }
        if (!onBar) { if (sel < apps.size()) home.open(apps.get(sel)); return; }
        if (bar == B_APPS) { showAll = !showAll; sel = 0; onBar = false; refresh(); }
        else if (bar == B_NET) home.open(Settings.ACTION_WIFI_SETTINGS);
        else home.open(Settings.ACTION_SETTINGS);
    }

    private static final String OPEN = "Abrir", MOVE = "Mover", REMOVE = "Quitar del inicio", ADD = "Poner en el inicio",
            INFO = "Información", SETTINGS = "Ajustes", ORIGINAL = "Abrir el inicio original",
            UNINSTALL = "Quitar este inicio";

    private void openMenu() {
        menuSel = 0;
        if (onBar) {
            if (bar != B_SETTINGS) return;
            menuApp = null;
            menu = new String[] {SETTINGS, ORIGINAL, UNINSTALL};
        } else {
            if (sel >= apps.size()) return;
            menuApp = apps.get(sel);
            menu = showAll ? new String[] {OPEN, App.hidden(home).contains(menuApp.pkg) ? ADD : REMOVE, INFO}
                    : new String[] {OPEN, MOVE, REMOVE, INFO};
        }
        invalidate();
    }

    private void choose() {
        String what = menu[menuSel];
        menu = null;
        switch (what) {
            case OPEN: home.open(menuApp); break;
            case MOVE: moving = menuApp; break;
            case REMOVE: App.setHidden(home, menuApp.pkg, true); refresh(); break;
            case ADD: App.setHidden(home, menuApp.pkg, false); refresh(); break;
            case INFO: home.info(menuApp); break;
            case SETTINGS: home.open(Settings.ACTION_SETTINGS); break;
            case ORIGINAL: home.openOriginal(); break;
            case UNINSTALL: home.uninstall(); break;
            default: break;
        }
        invalidate();
    }

    /** Lo que hay bajo el puntero: 0..11 canal, 100+ botón, 200/201 flechas, 300+ opción del menú, -1 nada. */
    private int hit(float px, float py) {
        float s = getWidth() / 1920f, x = px / s, y = py / s;
        if (menu != null) {
            float top = menuTop();
            for (int i = 0; i < menu.length; i++)
                if (Math.abs(x - 960) < 280 && y > top + 100 + i * 76 && y < top + 176 + i * 76) return 300 + i;
            return -1;
        }
        for (int i = 0; i < 3; i++) if (Math.hypot(x - BUTTONS[i][0], y - BUTTONS[i][1]) < BUTTONS[i][2] + 14) return 100 + i;
        for (int i = 0; i < PER_PAGE; i++)
            if (Math.abs(x - cx(i)) < TILE_W / 2f && Math.abs(y - cy(i)) < TILE_H / 2f) return page * PER_PAGE + i < apps.size() ? i : -1;
        if (y < 840 && x < 130 && page > 0) return 200;
        if (y < 840 && x > 1790 && page < pages() - 1) return 201;
        return -1;
    }

    private void point(int h) {
        if (moving != null || h < 0) return;
        if (h >= 300) { if (menuSel != h - 300) { menuSel = h - 300; invalidate(); } }
        else if (h >= 200) return;
        else if (h >= 100) { if (!onBar || bar != h - 100) focusBar(h - 100); }
        else focus(page * PER_PAGE + h);
    }

    @Override public boolean onHoverEvent(MotionEvent e) {
        if (e.getActionMasked() == MotionEvent.ACTION_HOVER_MOVE) point(hit(e.getX(), e.getY()));
        return true;
    }

    private int touched = -1;

    @Override public boolean onTouchEvent(MotionEvent e) {
        int h = hit(e.getX(), e.getY());
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                touched = h;
                longDone = false;
                point(h);
                if (h >= 0 && h < 200 && menu == null && moving == null) postDelayed(longPress, 600);
                return true;
            case MotionEvent.ACTION_UP:
                removeCallbacks(longPress);
                if (longDone) return true;
                if (moving != null) click();
                else if (h < 0 && menu != null) { menu = null; invalidate(); }
                else if (h == 200) focus((page - 1) * PER_PAGE);
                else if (h == 201) focus((page + 1) * PER_PAGE);
                else if (h >= 0 && h == touched) click();
                return true;
            case MotionEvent.ACTION_CANCEL:
                removeCallbacks(longPress);
                return true;
            default:
                if (h != touched) removeCallbacks(longPress);
                return true;
        }
    }

    // ---- Dibujo -------------------------------------------------------------------------------------------

    private static float cx(int slot) { return 330 + slot % COLS * 420; }
    private static float cy(int slot) { return 176 + slot / COLS * 248; }

    @Override protected void onDraw(Canvas c) {
        c.drawRect(0, 0, getWidth(), getHeight(), stripes);
        c.save();
        c.scale(getWidth() / 1920f, getHeight() / 1080f);
        if (loaded) {
            if (oldPage >= 0 && slideT < 1) drawPage(c, oldPage, -slideDir * slideT * 1920);
            drawPage(c, page, oldPage >= 0 ? slideDir * (1 - slideT) * 1920 : 0);
            if (page > 0) arrow(c, 66, -1);
            if (page < pages() - 1) arrow(c, 1854, 1);
        }
        drawBar(c);
        if (menu != null) drawMenu(c);
        c.restore();
    }

    private void drawPage(Canvas c, int pg, float dx) {
        c.save();
        c.translate(dx, 0);
        int focused = -1;
        for (int i = 0; i < PER_PAGE; i++) {
            int n = pg * PER_PAGE + i;
            if (n == sel && !onBar) focused = i;
            else drawTile(c, n < apps.size() ? apps.get(n) : null, cx(i), cy(i), n == prevSel ? 1 - focusT : 0, false);
        }
        if (focused >= 0) drawTile(c, apps.get(sel), cx(focused), cy(focused), focusT, true);
        c.restore();
    }

    private void drawTile(Canvas c, App a, float x, float y, float f, boolean focused) {
        c.save();
        c.translate(x, y);
        float s = 1 + 0.08f * f;
        c.scale(s, s);
        r.set(-TILE_W / 2f, -TILE_H / 2f, TILE_W / 2f, TILE_H / 2f);
        p.setShader(null);
        p.setStyle(Paint.Style.STROKE);
        if (f > 0) {
            for (int i = 3; i >= 1; i--) {
                p.setColor(moving != null && focused ? 0xFFFF9A2E : BLUE);
                p.setAlpha((int) (f * (i == 1 ? 235 : 45)));
                p.setStrokeWidth(5 + i * 5);
                c.drawRoundRect(r, 24, 24, p);
            }
        }
        p.setColor(f > 0 ? 0xFFFFFFFF : 0xFFC3C7CC);
        p.setStrokeWidth(8);
        c.drawRoundRect(r, 24, 24, p);
        p.setStyle(Paint.Style.FILL);
        if (a == null) {
            p.setColor(0xFFDADDE1);
        } else {
            BitmapShader b = new BitmapShader(a.tile, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            m.setScale(TILE_W / (float) a.tile.getWidth(), TILE_H / (float) a.tile.getHeight());
            m.postTranslate(r.left, r.top);
            b.setLocalMatrix(m);
            p.setColor(0xFFFFFFFF);
            p.setShader(b);
        }
        c.drawRoundRect(r, 22, 22, p);
        p.setShader(null);
        c.restore();
        if (focused && a != null)
            label(c, moving != null ? "Mover: flechas, y OK para soltar" : a.label, x, y + TILE_H / 2f * s + 42, 28, 0xFF5A5F66, 410);
    }

    private void label(Canvas c, String s, float x, float y, float size, int color, float max) {
        text.setTextSize(size);
        text.setColor(color);
        text.setTextAlign(Paint.Align.CENTER);
        c.drawText(s, 0, s.length(), x, y, prepare(s, max));
    }

    private TextPaint prepare(String s, float max) {
        float w = text.measureText(s);
        if (w > max) text.setTextSize(Math.max(18, text.getTextSize() * max / w));
        return text;
    }

    private void arrow(Canvas c, float x, int dir) {
        Path a = new Path();
        a.moveTo(x + dir * 24, 424);
        a.lineTo(x - dir * 16, 388);
        a.lineTo(x - dir * 16, 460);
        a.close();
        p.setStyle(Paint.Style.FILL);
        p.setColor(BLUE);
        c.drawPath(a, p);
    }

    private void drawBar(Canvas c) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFFFFFFFF);
        p.setShader(panelShade);
        c.drawPath(panel, p);
        p.setShader(null);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(16);
        p.setColor(0xFFF8FAFB);
        c.drawPath(edge, p);
        p.setStrokeWidth(5);
        p.setColor(BLUE);
        c.drawPath(edge, p);

        Calendar now = Calendar.getInstance();
        boolean h24 = DateFormat.is24HourFormat(getContext());
        int h = now.get(h24 ? Calendar.HOUR_OF_DAY : Calendar.HOUR);
        if (!h24 && h == 0) h = 12;
        clock(c, h, now.get(Calendar.MINUTE));
        String line;
        if (moving == null && onBar) line = barName(bar);
        else if (showAll) line = "Todas las apps" + (pages() > 1 ? "  " + (page + 1) + " de " + pages() : "");
        else line = new SimpleDateFormat("EEEE, d 'de' MMMM 'de' yyyy", new Locale("es")).format(new Date());
        label(c, line, 960, 1040, 38, 0xFF85898F, 760);

        for (int i = 0; i < 3; i++) {
            float x = BUTTONS[i][0], y = BUTTONS[i][1], rad = BUTTONS[i][2], f = onBar && bar == i ? focusT : 0;
            c.save();
            c.translate(x, y);
            c.scale(1 + 0.07f * f, 1 + 0.07f * f);
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xFFD3D6DA);
            c.drawCircle(0, 0, rad + 15, p);
            p.setColor(0xFFF1F3F5);
            c.drawCircle(0, 0, rad + 11, p);
            if (f > 0) { p.setColor(BLUE); p.setAlpha((int) (90 * f)); c.drawCircle(0, 0, rad + 15, p); }
            c.translate(-x, -y);
            p.setColor(0xFFFFFFFF);
            p.setShader(discShade);
            c.drawCircle(x, y, rad, p);
            p.setShader(null);
            c.translate(x, y);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(rad > 60 ? 6 : 4);
            p.setColor(BLUE);
            c.drawCircle(0, 0, rad, p);
            if (i == B_APPS) iconApps(c); else if (i == B_NET) iconNet(c); else iconGear(c);
            c.restore();
        }
    }

    // Dígitos de siete segmentos: a b c d e f g, un bit por segmento.
    private static final int[] SEG = {0x3F, 0x06, 0x5B, 0x4F, 0x66, 0x6D, 0x7D, 0x07, 0x7F, 0x6F};
    private static final float[][] LINE = {{8, 0, 42, 0}, {50, 8, 50, 32}, {50, 48, 50, 72}, {8, 80, 42, 80}, {0, 48, 0, 72},
            {0, 8, 0, 32}, {8, 40, 42, 40}};

    private void clock(Canvas c, int h, int min) {
        p.setShader(null);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(10);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setColor(0xFF979BA1);
        int[] d = {h / 10, h % 10, min / 10, min % 10};
        float[] x = {800, 880, 990, 1070};
        for (int i = 0; i < 4; i++) {
            if (i == 0 && d[0] == 0) continue;
            for (int s = 0; s < 7; s++)
                if ((SEG[d[i]] >> s & 1) == 1)
                    c.drawLine(x[i] + LINE[s][0], 884 + LINE[s][1], x[i] + LINE[s][2], 884 + LINE[s][3], p);
        }
        p.setStrokeCap(Paint.Cap.BUTT);
        p.setStyle(Paint.Style.FILL);
        c.drawCircle(960, 908, 6, p);
        c.drawCircle(960, 940, 6, p);
    }

    private void iconApps(Canvas c) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(showAll ? 0xFF8A8F96 : BLUE);
        for (int i = 0; i < 4; i++) {
            float x = i % 2 == 0 ? -38 : 6, y = i < 2 ? -32 : 5;
            c.drawRoundRect(x, y, x + 32, y + 27, 7, 7, p);
        }
    }

    private void iconNet(Canvas c) {
        p.setColor(net == NET_NONE ? 0xFFD0544B : 0xFF8A8F96);
        if (net == NET_CABLE) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(5);
            c.drawRoundRect(-22, -20, 22, 18, 5, 5, p);
            p.setStyle(Paint.Style.FILL);
            for (int i = 0; i < 4; i++) c.drawRect(-14 + i * 8, -17, -10 + i * 8, -5, p);
            c.drawRect(-9, 8, 9, 20, p);
            return;
        }
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(6);
        for (int i = 1; i <= 3; i++) c.drawArc(-12 * i, 16 - 12 * i, 12 * i, 16 + 12 * i, 225, 90, false, p);
        p.setStyle(Paint.Style.FILL);
        c.drawCircle(0, 15, 5, p);
        if (net == NET_NONE) {
            p.setStyle(Paint.Style.STROKE);
            c.drawLine(-22, -22, 22, 24, p);
        }
    }

    private void iconGear(Canvas c) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFF8A8F96);
        c.save();
        for (int i = 0; i < 8; i++) {
            c.drawRoundRect(-9, -44, 9, -20, 4, 4, p);
            c.rotate(45);
        }
        c.restore();
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(20);
        c.drawCircle(0, 0, 23, p);
    }

    private float menuTop() { return 540 - (120 + menu.length * 76) / 2f; }

    private void drawMenu(Canvas c) {
        c.drawColor(0x66000000);
        float top = menuTop();
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFFF6F8F9);
        r.set(660, top, 1260, top + 120 + menu.length * 76);
        c.drawRoundRect(r, 30, 30, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(5);
        p.setColor(BLUE);
        c.drawRoundRect(r, 30, 30, p);
        label(c, menuApp == null ? "Inicio" : menuApp.label, 960, top + 65, 36, 0xFF5A5F66, 540);
        for (int i = 0; i < menu.length; i++) {
            float y = top + 100 + i * 76;
            if (i == menuSel) {
                p.setStyle(Paint.Style.FILL);
                p.setColor(BLUE);
                c.drawRoundRect(690, y + 4, 1230, y + 72, 34, 34, p);
            }
            label(c, menu[i], 960, y + 50, 32, i == menuSel ? 0xFFFFFFFF : 0xFF5A5F66, 500);
        }
    }

    @Override protected void onWindowVisibilityChanged(int v) {
        super.onWindowVisibilityChanged(v);
        if (v != VISIBLE) cancelPress();
    }
}

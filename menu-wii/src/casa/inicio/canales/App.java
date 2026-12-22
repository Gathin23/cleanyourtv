package casa.inicio.canales;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.TextUtils;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Una app que se puede abrir, con su mosaico ya dibujado. */
final class App {
    String pkg, label;
    ComponentName component;
    Bitmap tile;

    // Orden y apps ocultas la primera vez; después manda lo que elija la persona.
    private static final List<String> ORDER = Arrays.asList(
            "com.google.android.youtube.tv", "com.android.chrome",
            "org.mupen64plusae.v3.fzurita", "com.softwinner.TvdFileManager", "com.android.gallery3d",
            "com.android.music", "com.softwinner.miracastReceiver");
    private static final List<String> HIDDEN = Arrays.asList("com.android.traceur", "com.android.wallpaper",
            "com.softwinner.update", "com.charon.rocketfly", "com.android.tv.settings");

    // Nombres en español para las apps de la caja que solo lo traen en inglés.
    private static final Map<String, String> NAMES = new HashMap<>();
    static {
        NAMES.put("com.softwinner.TvdFileManager", "Archivos");
        NAMES.put("com.softwinner.miracastReceiver", "Pantalla del móvil");
    }

    /** Todas las apps que se pueden abrir, por nombre. Lento: llamar fuera del hilo principal. */
    static List<App> loadAll(Context c, int w, int h) {
        PackageManager pm = c.getPackageManager();
        Map<String, App> found = new LinkedHashMap<>();
        for (String cat : new String[] {Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER}) {
            for (ResolveInfo r : pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(cat), 0)) {
                ActivityInfo a = r.activityInfo;
                if (a.packageName.equals(c.getPackageName()) || found.containsKey(a.packageName)) continue;
                App app = new App();
                app.pkg = a.packageName;
                app.component = new ComponentName(a.packageName, a.name);
                app.label = NAMES.containsKey(app.pkg) ? NAMES.get(app.pkg) : String.valueOf(a.applicationInfo.loadLabel(pm));
                try {
                    app.tile = draw(pm, a, app.label, w, h);
                } catch (RuntimeException | OutOfMemoryError e) {
                    app.tile = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
                    app.tile.eraseColor(0xFF5B6670);
                }
                found.put(app.pkg, app);
            }
        }
        List<App> all = new ArrayList<>(found.values());
        all.sort((x, y) -> x.label.compareToIgnoreCase(y.label));
        return all;
    }

    private static Bitmap draw(PackageManager pm, ActivityInfo a, String label, int w, int h) {
        Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        Drawable banner = a.loadBanner(pm);
        if (banner != null && banner.getIntrinsicWidth() > 0) {
            c.drawColor(Color.WHITE);
            float s = Math.max(w / (float) banner.getIntrinsicWidth(), h / (float) banner.getIntrinsicHeight());
            int bw = Math.round(banner.getIntrinsicWidth() * s), bh = Math.round(banner.getIntrinsicHeight() * s);
            banner.setBounds((w - bw) / 2, (h - bh) / 2, (w + bw) / 2, (h + bh) / 2);
            banner.draw(c);
            return out;
        }
        Drawable icon = a.loadIcon(pm);
        int tint = colorOf(icon);
        Paint p = new Paint();
        p.setShader(new LinearGradient(0, 0, 0, h, shade(tint, 1.25f), shade(tint, 0.8f), Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        int size = Math.round(h * 0.56f), left = Math.round(h * 0.17f), top = (h - size) / 2;
        icon.setBounds(left, top, left + size, top + size);
        icon.draw(c);
        TextPaint t = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        t.setColor(Color.WHITE);
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        t.setTextSize(h * 0.16f);
        int x = left + size + Math.round(h * 0.12f), room = w - x - Math.round(h * 0.1f);
        for (String word : label.split("\\s+")) {   // Que ninguna palabra se parta en dos líneas.
            float wide = t.measureText(word);
            if (wide > room) t.setTextSize(t.getTextSize() * room / wide * 0.98f);
        }
        StaticLayout text = StaticLayout.Builder.obtain(label, 0, label.length(), t, room)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL).setMaxLines(3).setEllipsize(TextUtils.TruncateAt.END).build();
        c.translate(x, (h - text.getHeight()) / 2f);
        text.draw(c);
        return out;
    }

    /** Color medio de las partes vivas del icono, con el brillo limitado para que se lea texto blanco. */
    private static int colorOf(Drawable d) {
        Bitmap b = Bitmap.createBitmap(24, 24, Bitmap.Config.ARGB_8888);
        d.setBounds(0, 0, 24, 24);
        d.draw(new Canvas(b));
        float r = 0, g = 0, bl = 0, n = 0;
        float[] hsv = new float[3];
        for (int y = 0; y < 24; y++) for (int x = 0; x < 24; x++) {
            int px = b.getPixel(x, y);
            if (Color.alpha(px) < 128) continue;
            Color.colorToHSV(px, hsv);
            float weight = 0.05f + hsv[1] * hsv[2];
            r += Color.red(px) * weight; g += Color.green(px) * weight; bl += Color.blue(px) * weight; n += weight;
        }
        b.recycle();
        if (n == 0) return 0xFF5B6670;
        Color.colorToHSV(Color.rgb((int) (r / n), (int) (g / n), (int) (bl / n)), hsv);
        hsv[1] = Math.min(hsv[1], 0.75f);
        hsv[2] = Math.max(0.3f, Math.min(hsv[2], 0.55f));
        return Color.HSVToColor(hsv);
    }

    private static int shade(int c, float f) {
        return Color.rgb(Math.min(255, (int) (Color.red(c) * f)), Math.min(255, (int) (Color.green(c) * f)),
                Math.min(255, (int) (Color.blue(c) * f)));
    }

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("inicio", Context.MODE_PRIVATE);
    }

    static Set<String> hidden(Context c) {
        return new HashSet<>(prefs(c).getStringSet("ocultas", new HashSet<>(HIDDEN)));
    }

    static void setHidden(Context c, String pkg, boolean hide) {
        Set<String> h = hidden(c);
        if (hide) h.add(pkg); else h.remove(pkg);
        prefs(c).edit().putStringSet("ocultas", h).apply();
    }

    static void saveOrder(Context c, List<App> home) {
        List<String> names = new ArrayList<>();
        for (App a : home) names.add(a.pkg);
        prefs(c).edit().putString("orden", TextUtils.join("\n", names)).apply();
    }

    /** Las del inicio: primero en el orden guardado y al final las nuevas. */
    static List<App> home(Context c, List<App> all) {
        String saved = prefs(c).getString("orden", null);
        List<String> order = saved == null ? ORDER : Arrays.asList(saved.split("\n"));
        Set<String> hide = hidden(c);
        List<App> out = new ArrayList<>();
        for (String pkg : order) for (App a : all) if (a.pkg.equals(pkg) && !hide.contains(pkg) && !out.contains(a)) out.add(a);
        for (App a : all) if (!hide.contains(a.pkg) && !out.contains(a)) out.add(a);
        return out;
    }
}

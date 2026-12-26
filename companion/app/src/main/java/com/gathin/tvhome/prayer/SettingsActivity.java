package com.gathin.tvhome.prayer;

import android.app.Activity;
import android.app.Dialog;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.os.Bundle;
import android.os.Handler;
import android.provider.Settings;
import android.util.Log;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.ArrayAdapter;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.IntConsumer;
import java.util.function.Supplier;

/** Everything the owner can choose, one row each. OK changes a row; on the minutes and the volume, left and right do. */
public class SettingsActivity extends Activity {
    private Prefs prefs;
    private LinearLayout rows;
    private TextView summary, notes;
    private final List<Runnable> values = new ArrayList<>();
    private MediaPlayer sample;
    private final Handler main = new Handler(android.os.Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = new Prefs(this);
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        page.setPadding(px(120), px(30), px(120), 0);
        page.addView(Ui.text(this, "مواقيت الصلاة", 26, R.font.plex_semibold, Ui.WHITE));
        page.addView(summary = Ui.text(this, "", 15, R.font.plex_medium, 0xFFA9E3C8));
        page.addView(notes = Ui.text(this, "", 13.5f, R.font.plex_regular, Ui.AMBER));
        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        rows = new LinearLayout(this);
        rows.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(rows);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, 0, 1);
        lp.topMargin = px(8);
        lp.bottomMargin = px(24);
        page.addView(scroll, lp);
        setContentView(page);
        build();
        rows.post(() -> rows.getChildAt(1).requestFocusFromTouch());
    }

    @Override
    protected void onResume() {
        super.onResume();
        show();
    }

    @Override
    protected void onPause() {
        super.onPause();
        silence();
    }

    private void build() {
        section("المكان");
        row("البلد", () -> country(prefs.country()), this::pickCountry, null);
        row("المدينة", prefs::city, () -> pickCity(prefs.country()), null);
        section("الحساب");
        row("طريقة الحساب", () -> prefs.method().equals("auto") ? "تلقائي: " + Times.label(Times.forCountry(prefs.country()))
                : Times.label(prefs.method()), () -> pick("طريقة الحساب", List.of(Times.LABELS), List.of(Times.CODES).indexOf(prefs.method()),
                i -> save("method", Times.CODES[i])), null);
        row("وقت العصر", () -> prefs.hanafi() ? "حنفي" : "شافعي ومالكي وحنبلي", () -> save("hanafi", !prefs.hanafi()), null);
        for (int i = 0; i < 5; i++) {
            int n = i;
            row("تعديل " + Times.NAMES[i], () -> {
                Instant at = prefs.times(Zones.today(Instant.now())).at[n];
                return minutes(prefs.adjust(n)) + "  ←  " + Screens.clock(at.toEpochMilli());
            }, null, by -> save("adjust" + n, Math.max(-30, Math.min(30, prefs.adjust(n) + by))));
        }
        section("التنبيه والأذان");
        for (int i = 0; i < 5; i++) {
            int n = i;
            row("أذان " + Times.NAMES[i], () -> onOff(prefs.on(n)), () -> save("on" + n, !prefs.on(n)), null);
        }
        row("شريط قبل الأذان بعشر دقائق", () -> onOff(prefs.strip()), () -> save("strip", !prefs.strip()), null);
        row("صوت أذان الفجر", () -> Voices.label(prefs.voice(true)), () -> pickVoice("voice_fajr", true), null);
        row("صوت بقية الصلوات", () -> Voices.label(prefs.voice(false)), () -> pickVoice("voice", false), null);
        row("مستوى الصوت", () -> Ar.digits(prefs.volume()) + "٪ من صوت التلفزيون", null,
                by -> save("volume", Math.max(10, Math.min(100, prefs.volume() + by * 10))));
        row("إيقاف الفيديو وقت الأذان ثم إكماله", () -> onOff(prefs.pause()), () -> save("pause", !prefs.pause()), null);
        row("تشغيل الشاشة وقت الأذان إن كانت مطفأة", () -> onOff(prefs.wake()), () -> save("wake", !prefs.wake()), null);
        section("تجربة");
        row("جرّب الأذان بعد ٣٠ ثانية", () -> "افتح أي تطبيق وانتظر", () -> {
            Alarms.test(this, 30, nextPrayer());
            say("سيبدأ الأذان بعد ٣٠ ثانية. افتح أي تطبيق الآن.");
        }, null);
        row("جرّب شريط التنبيه الآن", () -> "", () -> startForegroundService(new android.content.Intent(this, AdhanService.class)
                .putExtra("strip", true).putExtra("prayer", nextPrayer())
                .putExtra("time", System.currentTimeMillis() + Plan.STRIP_MINUTES * 60_000L)), null);
        row("آخر أذان: التطبيق الذي كان يعمل", () -> prefs.p.getString("last_paused", "لم يُجرَّب بعد"), () -> { }, null);
        row("المصادر والتراخيص", () -> "", this::credits, null);
    }

    private int nextPrayer() {
        Instant now = Instant.now();
        Plan p = Plan.next(now, Zones.today(now), prefs::times, new boolean[]{true, true, true, true, true}, false);
        return p == null ? 0 : p.prayer;
    }

    private void save(String key, Object value) {
        prefs.set(key, value);
        changed();
    }

    private void changed() {
        Alarms.schedule(this);
        DataProvider.changed(this);
        Weather.refresh(this);
        show();
    }

    private void show() {
        LocalDate day = Zones.today(Instant.now());
        Times t = prefs.times(day);
        StringBuilder s = new StringBuilder(prefs.city()).append(" اليوم:  ");
        for (int i = 0; i < 5; i++) s.append(i > 0 ? "  ·  " : "").append(Times.NAMES[i]).append(' ').append(Ar.time(Zones.minutes(t.at[i], day)));
        summary.setText(s);
        List<String> n = new ArrayList<>();
        if (!Settings.canDrawOverlays(this)) n.add("ينقص إذن الظهور فوق التطبيقات: لن تظهر شاشة الأذان.");
        if (prefs.pause() && !PlayingApps.allowed(this)) n.add("ينقص إذن معرفة التطبيق الذي يعمل: قد لا يتوقف الفيديو.");
        long error = prefs.p.getLong("clock_error", 0);
        if (Math.abs(error) > 120_000) n.add("ساعة التلفزيون " + (error > 0 ? "متقدمة" : "متأخرة") + " نحو " + Ar.digits(Math.round(Math.abs(error) / 60_000f)) + " دقيقة: صحّحها ليأتي الأذان في وقته.");
        Instant now = Instant.now();
        if (!ZoneId.of(prefs.zone()).getRules().getOffset(now).equals(ZoneId.systemDefault().getRules().getOffset(now)))
            n.add("توقيت هذه المدينة يختلف عن توقيت التلفزيون. المواقيت المعروضة بتوقيت التلفزيون.");
        notes.setText(String.join("\n", n));
        notes.setVisibility(n.isEmpty() ? View.GONE : View.VISIBLE);
        for (Runnable r : values) r.run();
    }

    // ---- choices -----------------------------------------------------------------------------------

    private List<String[]> cities(String country) {
        List<String[]> all = new ArrayList<>();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(getAssets().open("cities.tsv"), StandardCharsets.UTF_8))) {
            for (String l; (l = r.readLine()) != null; ) {
                String[] f = l.split("\t");
                if (f.length == 5 && (country == null || f[0].equals(country))) all.add(f);
            }
        } catch (IOException e) {
            Log.w("Prayer.Settings", "no cities: " + e);
        }
        return all;
    }

    private static String country(String code) {
        return new Locale("", code).getDisplayCountry(new Locale("ar"));
    }

    private void pickCountry() {
        List<String> codes = new ArrayList<>(), names = new ArrayList<>();
        for (String[] f : cities(null)) if (!codes.contains(f[0])) {
            codes.add(f[0]);
            names.add(country(f[0]));
        }
        pick("البلد", names, codes.indexOf(prefs.country()), i -> pickCity(codes.get(i)));
    }

    /** The country changes only together with its city. */
    private void pickCity(String country) {
        List<String[]> all = cities(country);
        List<String> names = new ArrayList<>();
        int at = 0;
        for (String[] f : all) {
            if (country.equals(prefs.country()) && f[1].equals(prefs.city())) at = names.size();
            names.add(f[1]);
        }
        pick("المدينة، " + country(country), names, at, i -> {
            String[] f = all.get(i);
            prefs.p.edit().putString("country", f[0]).putString("city", f[1]).putString("lat", f[2]).putString("lon", f[3])
                    .putString("zone", f[4]).apply();
            changed();
        });
    }

    private void pickVoice(String key, boolean fajr) {
        List<String> codes = Voices.codes(this), names = new ArrayList<>();
        for (String c : codes) names.add(Voices.label(c));
        pick(fajr ? "صوت أذان الفجر" : "صوت بقية الصلوات", names, codes.indexOf(prefs.voice(fajr)), i -> {
            save(key, codes.get(i));
            listen(codes.get(i));
        });
    }

    /** Twenty seconds of the chosen sound. */
    private void listen(String voice) {
        silence();
        MediaPlayer p = new MediaPlayer();
        try {
            p.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build());
            if (!Voices.open(this, voice, p)) {
                p.release();
                return;
            }
            float v = prefs.volume() / 100f;
            p.setVolume(v * v, v * v);
            p.setOnPreparedListener(MediaPlayer::start);
            p.prepareAsync();
            sample = p;
            say("استمع… أي زر يوقف الصوت.");
            main.postDelayed(this::silence, 20_000);
        } catch (Exception e) {
            p.release();
            say("تعذّر تشغيل هذا الملف.");
        }
    }

    private void silence() {
        main.removeCallbacksAndMessages(null);
        if (sample != null) sample.release();
        sample = null;
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent e) {
        int k = e.getKeyCode();
        if (sample != null && e.getAction() == KeyEvent.ACTION_DOWN && k != KeyEvent.KEYCODE_VOLUME_UP
                && k != KeyEvent.KEYCODE_VOLUME_DOWN && k != KeyEvent.KEYCODE_VOLUME_MUTE) {
            silence();
            if (k == KeyEvent.KEYCODE_BACK) return true;
        }
        return super.dispatchKeyEvent(e);
    }

    private void credits() {
        pick("المصادر والتراخيص", List.of(
                "حساب المواقيت: adhan-java، رخصة MIT",
                "المدن: GeoNames.org، رخصة CC BY 4.0",
                "الطقس: Open-Meteo.com، رخصة CC BY 4.0",
                "أذان بيروت: The_Sound_Side، موقع Freesound، رخصة CC BY 4.0",
                "أذان هامترامك: RJStefanski، موقع Freesound، رخصة CC BY 3.0",
                "أذان باتارا: sazman، موقع Freesound، رخصة CC BY 4.0",
                "الخط: IBM Plex Sans Arabic، رخصة SIL OFL 1.1",
                "صورة المسجد: rawpixel، رخصة CC0"), 0, i -> { });
    }

    private void pick(String title, List<String> names, int selected, IntConsumer chosen) {
        Dialog d = new Dialog(this, android.R.style.Theme_Material_NoActionBar);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        box.setPadding(px(24), px(20), px(24), 0);
        box.setBackground(Ui.box(this, 0xFF101C2A, Ui.EDGE, 18));
        TextView head = Ui.text(this, title, 20, R.font.plex_semibold, Ui.WHITE);
        head.setPadding(px(8), 0, px(8), px(10));
        box.addView(head);
        ListView list = new ListView(this);
        list.setDivider(null);
        list.setVerticalScrollBarEnabled(false);
        android.graphics.drawable.StateListDrawable focus = new android.graphics.drawable.StateListDrawable();
        focus.addState(new int[]{android.R.attr.state_window_focused}, Ui.box(this, Ui.GREEN, Ui.GREEN_EDGE, 12));
        list.setSelector(focus);
        list.setDrawSelectorOnTop(false);
        list.setAdapter(new ArrayAdapter<String>(this, 0, names) {
            @Override
            public View getView(int i, View old, ViewGroup parent) {
                TextView t = old != null ? (TextView) old : Ui.text(SettingsActivity.this, "", 17, R.font.plex_medium, Ui.WHITE);
                t.setText(names.get(i));
                t.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
                t.setPadding(px(18), px(9), px(18), px(11));
                return t;
            }
        });
        list.setOnItemClickListener((a, v, i, id) -> {
            d.dismiss();
            chosen.accept(i);
        });
        box.addView(list, new LinearLayout.LayoutParams(-1, 0, 1));
        d.setContentView(box);
        d.show();
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0));
            w.setLayout(px(560), px(440));
            w.setGravity(Gravity.CENTER);
            w.addFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            w.setDimAmount(0.6f);
        }
        list.setSelection(Math.max(0, selected));
        list.requestFocus();
    }

    // ---- rows --------------------------------------------------------------------------------------

    private void section(String title) {
        TextView t = Ui.text(this, title, 14, R.font.plex_medium, 0xFFA9E3C8);
        t.setPadding(px(18), px(12), px(18), px(5));
        rows.addView(t);
    }

    private void row(String title, Supplier<String> value, Runnable ok, IntConsumer step) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(px(18), px(9), px(18), px(9));
        row.setFocusable(true);
        row.setClickable(true);
        android.graphics.drawable.Drawable plain = Ui.box(this, 0x14FFFFFF, 0, 12), on = Ui.box(this, Ui.GREEN, Ui.GREEN_EDGE, 12);
        row.setBackground(plain);
        row.setDefaultFocusHighlightEnabled(false);
        TextView name = Ui.text(this, title, 17, R.font.plex_medium, Ui.WHITE);
        TextView v = Ui.text(this, "", 16, R.font.plex_regular, Ui.SOFT);
        v.setSingleLine(true);
        v.setGravity(Gravity.END);
        row.addView(name);
        row.addView(v, new LinearLayout.LayoutParams(0, -2, 1));
        values.add(() -> v.setText(value.get()));
        row.setOnFocusChangeListener((x, f) -> {
            row.setBackground(f ? on : plain);
            v.setTextColor(f ? Ui.WHITE : Ui.SOFT);
        });
        if (ok != null) row.setOnClickListener(x -> ok.run());
        if (step != null) {
            row.setOnClickListener(x -> say("يمين ويسار للتغيير."));
            row.setOnKeyListener((x, k, e) -> {
                if (k != KeyEvent.KEYCODE_DPAD_LEFT && k != KeyEvent.KEYCODE_DPAD_RIGHT) return false;
                // The arrows keep their meaning in Arabic too: right adds.
                if (e.getAction() == KeyEvent.ACTION_DOWN) step.accept(k == KeyEvent.KEYCODE_DPAD_RIGHT ? 1 : -1);
                return true;
            });
        }
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = px(6);
        rows.addView(row, lp);
    }

    private static String minutes(int n) {
        return n == 0 ? "بلا تعديل" : (n > 0 ? "+" : "−") + Ar.digits(Math.abs(n)) + " د";
    }

    private static String onOff(boolean on) {
        return on ? "يعمل" : "متوقف";
    }

    private void say(String s) {
        Toast.makeText(this, s, Toast.LENGTH_LONG).show();
    }

    private int px(float dp) {
        return Ui.px(this, dp);
    }
}

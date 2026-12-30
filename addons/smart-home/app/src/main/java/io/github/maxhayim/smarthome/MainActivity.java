package io.github.maxhayim.smarthome;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONException;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;

/**
 * The tile and module card open this: a glance of weather and fuel prices at the top, then your Home
 * Assistant's scenes, lights and switches, climate, sensors, doors and windows, and locks. OK runs a
 * scene or switches a light; Left and Right dim a light or move a thermostat. Locks are shown, never
 * opened. It reads Home Assistant only while this screen is open.
 */
public class MainActivity extends Activity {
    private static final long REFRESH_MS = 10_000;

    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService net = Executors.newSingleThreadExecutor();
    private LinearLayout rows;
    private TextView status;
    private Config config;
    private List<Ha.Entity> entities = new ArrayList<>();
    private String problem;
    private final ReadGate reads = new ReadGate();
    private final Targets targets = new Targets();
    /** One state read 600 ms after the latest command's reply, however many commands went out. */
    private final Runnable afterCommand = this::load;
    private final Runnable refresh = new Runnable() {
        @Override
        public void run() {
            load();
            main.postDelayed(this, REFRESH_MS);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setBackgroundColor(0xFF0D1117);
        page.setPadding(px(48), px(32), px(48), px(24));
        TextView title = new TextView(this);
        title.setText(R.string.app_name);
        title.setTextSize(28);
        title.setTextColor(0xFFFFFFFF);
        status = new TextView(this);
        status.setTextSize(15);
        status.setTextColor(0xFF8B949E);
        status.setPadding(0, 0, 0, px(16));
        page.addView(title);
        page.addView(status);
        ScrollView scroll = new ScrollView(this);
        rows = new LinearLayout(this);
        rows.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(rows);
        page.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(page);
    }

    @Override
    protected void onResume() {
        super.onResume();
        Config.importPushed(this);
        Config was = config;
        config = Config.load(this);
        if (was != null && (!was.url.equals(config.url) || !was.token.equals(config.token))) forget();
        build();
        if (config.complete()) main.post(refresh);
    }

    @Override
    protected void onPause() {
        // Every pending refresh and reply, and reads already queued: nothing runs once the screen is gone.
        main.removeCallbacksAndMessages(null);
        reads.reset();
        targets.clear();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        net.shutdownNow();
        super.onDestroy();
    }

    /** A new address or token: the old server's rows go, so none of them is sent to the new one. */
    private void forget() {
        reads.reset();
        targets.clear();
        main.removeCallbacks(afterCommand);
        problem = null;
        entities = new ArrayList<>();
    }

    private void submit(Runnable job) {
        try {
            net.execute(job);
        } catch (RejectedExecutionException ignored) {
            // Shut down with the screen.
        }
    }

    private void load() {
        int gen = reads.start();
        if (gen < 0) return;
        int since = targets.epoch();
        Config c = config;
        submit(() -> {
            if (!reads.current(gen)) return;
            HaClient.Reply r = new HaClient(c.url, c.token).get("/api/states");
            List<Ha.Entity> found = null;
            String why = null;
            if (r.ok()) {
                try {
                    found = Ha.parse(r.body, c.glance, c.show, c.hide, c.hideUnavailable);
                } catch (JSONException e) {
                    why = getString(R.string.problem_unreadable);
                }
            } else {
                why = Ha.problem(this::getString, r.code);
            }
            List<Ha.Entity> f = found;
            String w = why;
            main.post(() -> {
                if (isFinishing() || !reads.finish(gen)) return;
                problem = w;
                if (f != null) {
                    entities = f;
                    targets.read(since);
                }
                build();
                if (reads.takeAgain()) load();
            });
        });
    }

    private void send(Ha.Call call) {
        if (call == null) return;
        Config c = config;
        // A reply that comes back after leaving the screen or a new connection is dropped: no status, no read.
        int gen = reads.generation();
        targets.sent();
        submit(() -> {
            HaClient.Reply r = new HaClient(c.url, c.token).post(call.path, call.body);
            main.post(() -> {
                if (isFinishing() || !reads.current(gen)) return;
                targets.replied();
                if (!r.ok()) status.setText(Ha.problem(this::getString, r.code));
                main.removeCallbacks(afterCommand);
                main.postDelayed(afterCommand, 600);
            });
        });
    }

    /** Left or Right on a row: lights step by 10 %, thermostats by 0.5° from the last target sent. */
    private void step(Ha.Entity e, int direction) {
        if (e.kind == Ha.Kind.CLIMATE && !Double.isNaN(e.target)) {
            if (e.available()) send(Ha.temperature(e, targets.next(e, direction)));
        } else {
            send(Ha.step(e, direction));
        }
    }

    /** Rebuilds the list; focus stays on the same entity's row, wherever the refresh put it. */
    private void build() {
        View had = rows.getFocusedChild();
        Object focusedKey = had == null ? null : had.getTag();
        int focused = rows.indexOfChild(had);
        rows.removeAllViews();
        if (!config.complete()) {
            status.setText(R.string.setup_hint);
        } else if (problem != null) {
            status.setText(problem);
        } else {
            status.setText(entities.isEmpty() ? getString(R.string.reading) : getString(R.string.connected_to, config.url));
        }
        addGlance(Ha.glance(entities, config.glance));
        Ha.Kind section = null;
        for (Ha.Entity e : entities) {
            if (!Ha.inList(e)) continue;
            if (e.kind != section) {
                section = e.kind;
                heading(Ha.section(this::getString, section));
            }
            Ha.Call press = Ha.press(e);
            boolean steps = Ha.step(e, 1) != null;
            boolean bar = e.kind == Ha.Kind.TOGGLE && e.brightness >= 0;
            Row r = add(new Row(this, e.name, null, bar, press == null ? null : () -> send(Ha.press(e)),
                    steps ? d -> step(e, d) : null));
            r.setTag(e.id);
            r.setValue(e.value(this::getString));
            if (bar) r.setBar("on".equals(e.state) ? e.brightness / 100f : 0f);
            if (!e.available()) r.setAlpha(0.5f);
            if (e.kind == Ha.Kind.LOCK) r.setDetail(getString(R.string.lock_desc));
        }
        heading(getString(R.string.section_connection));
        Row url = add(new Row(this, getString(R.string.address_name), getString(R.string.address_example), false,
                this::editUrl, null));
        url.setTag("connection:url");
        url.setValue(config.url.isEmpty() ? getString(R.string.not_set) : config.url);
        Row token = add(new Row(this, getString(R.string.token_name), getString(R.string.token_desc), false, this::editToken, null));
        token.setTag("connection:token");
        token.setValue(getString(config.token.isEmpty() ? R.string.not_set : R.string.token_set));

        View keep = focusedKey == null ? null : rows.findViewWithTag(focusedKey);
        // Its entity gone: the row now in its place, as before.
        if (keep == null && focused >= 0 && focused < rows.getChildCount()) keep = rows.getChildAt(focused);
        if (keep != null && keep.isFocusable()) keep.requestFocus();
        else if (!config.complete()) url.requestFocus();
        else for (int i = 0; i < rows.getChildCount(); i++) {
            if (rows.getChildAt(i).isFocusable()) {
                rows.getChildAt(i).requestFocus();
                break;
            }
        }
    }

    private void addGlance(Ha.Glance g) {
        if (g.empty()) return;
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.HORIZONTAL);
        box.setGravity(Gravity.CENTER_VERTICAL);
        box.setPadding(px(16), px(8), px(16), px(20));
        if (!g.icon.isEmpty()) {
            ImageView icon = new ImageView(this);
            icon.setImageResource(weatherDrawable(g.icon));
            LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(px(56), px(56));
            ip.setMarginEnd(px(20));
            box.addView(icon, ip);
        }
        LinearLayout text = new LinearLayout(this);
        text.setOrientation(LinearLayout.VERTICAL);
        if (g.weather != null && g.weather.available() && !Double.isNaN(g.weather.current)) {
            TextView temp = new TextView(this);
            temp.setText(Ha.number(g.weather.current) + "°");
            temp.setTextSize(42);
            temp.setTextColor(0xFFFFFFFF);
            temp.setIncludeFontPadding(false);
            text.addView(temp);
        }
        if (!g.prices.isEmpty()) {
            TextView prices = new TextView(this);
            StringBuilder line = new StringBuilder();
            for (Ha.Entity p : g.prices) {
                if (line.length() > 0) line.append("   ");
                line.append(p.name).append(' ').append(p.value(this::getString));
            }
            prices.setText(line.toString());
            prices.setTextSize(16);
            prices.setTextColor(0xFF8B949E);
            prices.setPadding(0, px(4), 0, 0);
            text.addView(prices);
        }
        box.addView(text);
        rows.addView(box);
    }

    private static int weatherDrawable(String icon) {
        switch (icon) {
            case "clear": return R.drawable.ic_weather_clear;
            case "rain": return R.drawable.ic_weather_rain;
            case "snow": return R.drawable.ic_weather_snow;
            case "storm": return R.drawable.ic_weather_storm;
            case "fog": return R.drawable.ic_weather_fog;
            case "night": return R.drawable.ic_weather_night;
            default: return R.drawable.ic_weather_cloudy;
        }
    }

    private void editUrl() {
        edit(getString(R.string.address_name), config.url.isEmpty() ? "http://" : config.url,
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI, v -> {
                    String u = Ha.normalizeUrl(v);
                    if (!u.isEmpty() && !Ha.validUrl(u)) {
                        status.setText(getString(R.string.bad_address, u));
                        return;
                    }
                    Config.saveUrl(this, u);
                    reload();
                });
    }

    private void editToken() {
        edit(getString(R.string.token_name), "", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD, v -> {
            if (v.trim().isEmpty()) return;
            Config.saveToken(this, v);
            reload();
        });
    }

    private void reload() {
        config = Config.load(this);
        forget();
        main.removeCallbacks(refresh);
        build();
        if (config.complete()) main.post(refresh);
    }

    private interface Done {
        void done(String value);
    }

    private void edit(String title, String start, int type, Done done) {
        EditText field = new EditText(this);
        field.setInputType(type);
        field.setSingleLine(true);
        field.setText(start);
        field.setSelection(start.length());
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(title)
                .setView(field)
                .setPositiveButton(R.string.save, (d, w) -> done.done(field.getText().toString()))
                .setNegativeButton(R.string.cancel, null)
                .show();
        field.requestFocus();
    }

    private void heading(String text) {
        TextView h = new TextView(this);
        h.setText(text);
        h.setTextSize(13);
        h.setTextColor(0xFF41BDF5);
        h.setPadding(px(16), px(18), 0, px(4));
        rows.addView(h);
    }

    private Row add(Row r) {
        rows.addView(r, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return r;
    }

    private int px(int dp) {
        return Math.round(dp * getResources().getDisplayMetrics().density);
    }
}

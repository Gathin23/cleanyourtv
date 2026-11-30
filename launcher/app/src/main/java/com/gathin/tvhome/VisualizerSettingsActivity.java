package com.gathin.tvhome;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.content.res.TypedArray;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/**
 * The Visualizer page: every setting in a panel beside the visualizer itself, which follows each change at once. What is
 * chosen here is kept on the TV and wins over the theme until it is reset.
 */
public final class VisualizerSettingsActivity extends Activity {
    private static final int PANEL_DP = 400;
    private static final long RESTART_AFTER_MS = 500;
    private static final int[] RESOLUTIONS = {0, 50, 75, 100};
    /** The settings under each heading, in the order of visualizer_sections. */
    private static final int[][] SECTIONS = {
            {VisualizerOptions.ENABLED, VisualizerOptions.STYLE, VisualizerOptions.RESOLUTION, VisualizerOptions.PACE},
            {VisualizerOptions.REACTION, VisualizerOptions.SENSITIVITY, VisualizerOptions.PUNCH, VisualizerOptions.SPEED},
            {VisualizerOptions.COLORS, VisualizerOptions.NEGATIVE, VisualizerOptions.TRAILS, VisualizerOptions.LINES,
                    VisualizerOptions.STROKE, VisualizerOptions.DISTORT},
            {VisualizerOptions.SHAPES, VisualizerOptions.DEPTH, VisualizerOptions.WIRES, VisualizerOptions.SOLIDS},
            {VisualizerOptions.PIPES, VisualizerOptions.NUMBERS, VisualizerOptions.FRACTALS},
    };

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final TextView[] valueViews = new TextView[VisualizerOptions.COUNT];
    private final String[][] labels = new String[VisualizerOptions.COUNT][];
    private final Runnable restart = this::showVisualizer;
    private SharedPreferences chosen;
    private VisualizerOptions options;
    private VisualizerOptions shown;
    private FrameLayout root;
    private MusicVisual visual;
    private int preview = MusicVisual.PREVIEW_MAIN;
    private boolean resumed;

    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(LauncherLocale.wrap(base));
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        chosen = getSharedPreferences(Config.VISUALIZER_NAME, MODE_PRIVATE);
        options = Config.visualizerOptions(this);
        TypedArray names = getResources().obtainTypedArray(R.array.visualizer_lists);
        for (int i = 0; i < VisualizerOptions.COUNT; i++) labels[i] = getResources().getStringArray(names.getResourceId(i, 0));
        names.recycle();

        root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(0xFF0B0E13);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(40), dp(32), dp(28), dp(40));
        list.addView(text(getString(R.string.visualizer_settings), 30, Color.WHITE));
        list.addView(text(getString(R.string.visualizer_settings_hint), 14, 0xFFACB8C1));
        String[] sections = getResources().getStringArray(R.array.visualizer_sections);
        for (int s = 0; s < SECTIONS.length; s++) {
            TextView heading = text(sections[s], 16, 0xFFB9E7C7);
            heading.setPadding(dp(4), dp(22), 0, dp(6));
            list.addView(heading);
            for (int setting : SECTIONS[s]) list.addView(row(setting));
        }
        View next = action(getString(R.string.visualizer_next), () -> {
            if (visual != null) visual.skip();
        });
        ((LinearLayout.LayoutParams) next.getLayoutParams()).topMargin = dp(26);
        list.addView(next);
        list.addView(action(getString(R.string.visualizer_reset), () -> {
            chosen.edit().clear().apply();
            changed();
            Toast.makeText(this, R.string.visualizer_reset_done, Toast.LENGTH_SHORT).show();
        }));
        scroll.addView(list);
        root.addView(scroll, new FrameLayout.LayoutParams(dp(PANEL_DP), ViewGroup.LayoutParams.MATCH_PARENT,
                Gravity.START | Gravity.TOP));
        setContentView(root);
        refresh();
        ((View) valueViews[VisualizerOptions.ENABLED].getParent()).requestFocus();
    }

    @Override
    protected void onResume() {
        super.onResume();
        resumed = true;
        showVisualizer();
    }

    @Override
    protected void onPause() {
        resumed = false;
        handler.removeCallbacks(restart);
        removeVisualizer();
        super.onPause();
    }

    private void showVisualizer() {
        handler.removeCallbacks(restart);
        removeVisualizer();
        if (!resumed || !options.is(VisualizerOptions.ENABLED)) return;
        visual = MusicVisual.create(this, true, options);
        visual.preview(preview);
        shown = options;
        FrameLayout.LayoutParams beside = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT);
        beside.setMarginStart(dp(PANEL_DP));
        root.addView(visual.view(), 0, beside);
        visual.start();
    }

    private void removeVisualizer() {
        if (visual == null) return;
        visual.stop();
        root.removeView(visual.view());
        visual = null;
    }

    private View row(int setting) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        dress(row);
        TextView name = text(labels[setting][0], 17, Color.WHITE);
        row.addView(name, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        TextView value = text("", 17, 0xFFB9E7C7);
        valueViews[setting] = value;
        row.addView(value);
        row.setOnClickListener(v -> {
            if (setting == VisualizerOptions.SHAPES) pickShapes();
            else step(setting, 1);
        });
        row.setOnKeyListener((v, code, event) -> {
            if (code != KeyEvent.KEYCODE_DPAD_LEFT && code != KeyEvent.KEYCODE_DPAD_RIGHT) return false;
            if (event.getAction() == KeyEvent.ACTION_DOWN && setting != VisualizerOptions.SHAPES) {
                step(setting, code == KeyEvent.KEYCODE_DPAD_RIGHT ? 1 : -1);
            }
            return true;
        });
        row.setOnFocusChangeListener((v, focused) -> {
            if (focused) show(setting);
        });
        return row;
    }

    /** On a special effect's row the preview is that effect, elsewhere the shapes the other settings are about. */
    private void show(int setting) {
        int wanted = setting == VisualizerOptions.PIPES ? MusicVisual.PREVIEW_PIPES
                : setting == VisualizerOptions.NUMBERS ? MusicVisual.PREVIEW_NUMBERS
                : setting == VisualizerOptions.FRACTALS ? MusicVisual.PREVIEW_FRACTALS : MusicVisual.PREVIEW_MAIN;
        if (wanted == preview) return;
        preview = wanted;
        if (visual != null) visual.preview(preview);
    }

    private View action(String label, Runnable run) {
        TextView row = text(label, 17, Color.WHITE);
        row.setGravity(Gravity.CENTER_VERTICAL);
        dress(row);
        row.setOnClickListener(v -> run.run());
        return row;
    }

    private void dress(View row) {
        row.setBackgroundResource(R.drawable.settings_choice_bg);
        row.setPadding(dp(16), 0, dp(16), 0);
        row.setFocusable(true);
        row.setClickable(true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(44));
        lp.topMargin = dp(6);
        row.setLayoutParams(lp);
    }

    private TextView text(String label, int sp, int color) {
        TextView view = new TextView(this);
        view.setText(label);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        view.setTextColor(color);
        return view;
    }

    private void step(int setting, int by) {
        int now = options.get(setting);
        int next;
        if (setting == VisualizerOptions.RESOLUTION) {
            int at = 0;
            while (at < RESOLUTIONS.length - 1 && RESOLUTIONS[at] < now) at++;
            next = RESOLUTIONS[Math.floorMod(at + by, RESOLUTIONS.length)];
        } else {
            next = Math.floorMod(now + by, VisualizerOptions.choices(setting));
        }
        save(setting, next);
    }

    private void pickShapes() {
        String[] names = getResources().getStringArray(R.array.visualizer_shape_names);
        boolean[] on = new boolean[names.length];
        for (int i = 0; i < on.length; i++) on[i] = (options.get(VisualizerOptions.SHAPES) >> i & 1) != 0;
        new AlertDialog.Builder(this).setTitle(labels[VisualizerOptions.SHAPES][0])
                .setMultiChoiceItems(names, on, (dialog, which, checked) -> {
                    int mask = options.get(VisualizerOptions.SHAPES);
                    mask = checked ? mask | 1 << which : mask & ~(1 << which);
                    if (mask == 0) {
                        on[which] = true;
                        ((AlertDialog) dialog).getListView().setItemChecked(which, true);
                        Toast.makeText(this, R.string.visualizer_one_shape, Toast.LENGTH_SHORT).show();
                        return;
                    }
                    save(VisualizerOptions.SHAPES, mask);
                })
                .setPositiveButton(android.R.string.ok, null).show();
    }

    private void save(int setting, int value) {
        chosen.edit().putInt(VisualizerOptions.KEYS[setting], value).apply();
        changed();
    }

    private void changed() {
        SharedPreferences launcher = getSharedPreferences(Config.SETTINGS_NAME, MODE_PRIVATE);
        // Home rebuilds with the new choices when it is next in front.
        launcher.edit().putLong(Config.SETTINGS_REVISION_KEY, launcher.getLong(Config.SETTINGS_REVISION_KEY, 0) + 1).apply();
        options = Config.visualizerOptions(this);
        refresh();
        boolean on = options.is(VisualizerOptions.ENABLED);
        if (!on) {
            handler.removeCallbacks(restart);
            removeVisualizer();
        } else if (visual == null || shown.needsRestart(options)) {
            // After the last of a few quick presses.
            handler.removeCallbacks(restart);
            handler.postDelayed(restart, RESTART_AFTER_MS);
        } else {
            handler.removeCallbacks(restart);
            visual.options(options);
        }
    }

    private void refresh() {
        for (int i = 0; i < VisualizerOptions.COUNT; i++) {
            int v = options.get(i);
            String label;
            if (i == VisualizerOptions.RESOLUTION) {
                label = v == 0 ? getString(R.string.visualizer_auto) : v + "%";
            } else if (i == VisualizerOptions.SHAPES) {
                label = getString(R.string.visualizer_shapes_state, Integer.bitCount(v), VisualizerOptions.SHAPE_COUNT);
            } else {
                label = labels[i][1 + v];
            }
            valueViews[i].setText(i == VisualizerOptions.SHAPES ? label + "  ›" : "‹  " + label + "  ›");
        }
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}

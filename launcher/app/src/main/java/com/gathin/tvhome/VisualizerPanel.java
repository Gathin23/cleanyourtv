package com.gathin.tvhome;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.TypedArray;
import android.graphics.Color;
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

/**
 * The visualizer's settings as a panel to put beside or over the visualizer, which follows each change at once: on their
 * own page and in the screensaver. What is chosen is kept on the TV and wins over the theme until it is reset.
 */
@SuppressLint("ViewConstructor")
final class VisualizerPanel extends FrameLayout {
    static final int WIDTH_DP = 400;
    private static final long RESTART_AFTER_MS = 500;
    private static final int[] RESOLUTIONS = {0, 50, 75, 100};
    /** The settings under each heading, in the order of visualizer_sections. */
    private static final int[][] SECTIONS = {
            {VisualizerOptions.ENABLED, VisualizerOptions.STYLE, VisualizerOptions.RESOLUTION, VisualizerOptions.ADAPT},
            {VisualizerOptions.FEEL, VisualizerOptions.REACTION, VisualizerOptions.SENSITIVITY, VisualizerOptions.PUNCH,
                    VisualizerOptions.SPEED},
            {VisualizerOptions.COLORS, VisualizerOptions.NEGATIVE, VisualizerOptions.TRAILS, VisualizerOptions.LINES,
                    VisualizerOptions.STROKE, VisualizerOptions.DISTORT},
            {VisualizerOptions.SHAPES, VisualizerOptions.PACE, VisualizerOptions.RELIEF, VisualizerOptions.DEPTH, VisualizerOptions.WIRES, VisualizerOptions.SOLIDS},
            {VisualizerOptions.STAY, VisualizerOptions.TOGETHER, VisualizerOptions.ORDER, VisualizerOptions.FADE},
    };
    private static final int EFFECTS_SECTION = 4;
    /** On their own page. */
    private static final int[] EFFECTS = {VisualizerOptions.PIPES, VisualizerOptions.NUMBERS, VisualizerOptions.FRACTALS,
            VisualizerOptions.WORMHOLE, VisualizerOptions.WAVES, VisualizerOptions.GALAXY, VisualizerOptions.LASERS,
            VisualizerOptions.INK, VisualizerOptions.NETWORK, VisualizerOptions.LAVA, VisualizerOptions.MACHINE};

    /** Whoever shows the panel and the visualizer. */
    interface Host {
        /** The running visualizer, or null. */
        MusicVisual visual();

        /** Puts a new visualizer with these settings in its place, or none when they have it off. */
        void restartVisual(VisualizerOptions options);
    }

    private final Host host;
    /** The preview where no special effect's row has the focus. */
    private final int idlePreview;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final TextView[] valueViews = new TextView[VisualizerOptions.COUNT];
    private final TextView[] noteViews = new TextView[VisualizerOptions.COUNT];
    private final String[][] labels = new String[VisualizerOptions.COUNT][];
    private final String[] shapeNames;
    private final TextView[] shapeViews;
    private final SharedPreferences chosen;
    private final ScrollView main;
    private final ScrollView shapes;
    private final ScrollView effects;
    private TextView effectsView;
    private final String[] often;
    private final TextView hint;
    private final Runnable restart = this::restartNow;
    private VisualizerOptions options;
    private VisualizerOptions shown;
    private int preview;
    /** A restart is on its way. */
    private boolean waiting;

    VisualizerPanel(Context context, Host host, int idlePreview, int background) {
        super(context);
        this.host = host;
        this.idlePreview = idlePreview;
        preview = idlePreview;
        chosen = context.getSharedPreferences(Config.VISUALIZER_NAME, Context.MODE_PRIVATE);
        options = Config.visualizerOptions(context);
        shown = options;
        TypedArray names = getResources().obtainTypedArray(R.array.visualizer_lists);
        for (int i = 0; i < VisualizerOptions.COUNT; i++) labels[i] = getResources().getStringArray(names.getResourceId(i, 0));
        names.recycle();
        shapeNames = getResources().getStringArray(R.array.visualizer_shape_names);
        shapeViews = new TextView[shapeNames.length];
        often = getResources().getStringArray(R.array.visualizer_often);
        setBackgroundColor(background);

        LinearLayout list = list();
        list.addView(text(getString(R.string.visualizer_settings), 30, Color.WHITE));
        hint = text(getString(R.string.visualizer_settings_hint), 14, 0xFFACB8C1);
        list.addView(hint);
        String[] sections = getResources().getStringArray(R.array.visualizer_sections);
        for (int s = 0; s < SECTIONS.length; s++) {
            TextView heading = text(sections[s], 16, 0xFFB9E7C7);
            heading.setPadding(dp(4), dp(22), 0, dp(6));
            list.addView(heading);
            if (s == EFFECTS_SECTION) list.addView(effectsRow());
            for (int setting : SECTIONS[s]) list.addView(row(setting));
        }
        View next = action(getString(R.string.visualizer_next), () -> {
            if (host.visual() != null) host.visual().skip();
        });
        ((LinearLayout.LayoutParams) next.getLayoutParams()).topMargin = dp(26);
        list.addView(next);
        list.addView(action(getString(R.string.visualizer_reset), () -> {
            chosen.edit().clear().apply();
            changed();
            hint.setText(R.string.visualizer_reset_done);
        }));
        main = scroll(list);

        LinearLayout shapeList = list();
        shapeList.addView(text(labels[VisualizerOptions.SHAPES][0], 30, Color.WHITE));
        shapeList.addView(text(getString(R.string.visualizer_often_hint), 14, 0xFFACB8C1));
        for (int i = 0; i < shapeNames.length; i++) shapeList.addView(shapeRow(i));
        shapes = scroll(shapeList);
        shapes.setVisibility(GONE);
        LinearLayout effectList = list();
        effectList.addView(text(getString(R.string.visualizer_effects), 30, Color.WHITE));
        effectList.addView(text(getString(R.string.visualizer_often_hint), 14, 0xFFACB8C1));
        for (int setting : EFFECTS) effectList.addView(row(setting));
        effects = scroll(effectList);
        effects.setVisibility(GONE);
        refresh();
    }

    /** Puts the focus on the first row, for when the panel comes up. */
    void open() {
        hint.setText(R.string.visualizer_settings_hint);
        main.scrollTo(0, 0);
        ((View) valueViews[VisualizerOptions.ENABLED].getParent()).requestFocus();
    }

    /** Back: from the shapes or the effects to the settings. Returns false when there is nothing to go back to. */
    boolean back() {
        boolean fromShapes = shapes.getVisibility() == VISIBLE;
        if (!fromShapes && effects.getVisibility() != VISIBLE) return false;
        shapes.setVisibility(GONE);
        effects.setVisibility(GONE);
        main.setVisibility(VISIBLE);
        ((View) (fromShapes ? valueViews[VisualizerOptions.SHAPES] : effectsView).getParent()).requestFocus();
        return true;
    }

    /** For when the panel goes: the visualizer is its own again. */
    void close() {
        while (back());
        handler.removeCallbacks(restart);
        if (waiting) restartNow();
        setPreview(MusicVisual.PREVIEW_OFF);
    }

    VisualizerOptions options() {
        return options;
    }

    /** What a new visualizer should be showing. */
    int preview() {
        return preview;
    }

    private void restartNow() {
        waiting = false;
        shown = options;
        host.restartVisual(options);
    }

    private ScrollView scroll(LinearLayout list) {
        ScrollView scroll = new ScrollView(getContext());
        scroll.setVerticalScrollBarEnabled(false);
        scroll.addView(list);
        addView(scroll, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        return scroll;
    }

    private LinearLayout list() {
        LinearLayout list = new LinearLayout(getContext());
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(40), dp(32), dp(28), dp(40));
        return list;
    }

    private View row(int setting) {
        LinearLayout row = new LinearLayout(getContext());
        row.setGravity(Gravity.CENTER_VERTICAL);
        dress(row);
        if (notes(setting) == 0) {
            valueViews[setting] = fill(row, labels[setting][0]);
        } else {
            // With a line under it that says what the choice means.
            row.setOrientation(LinearLayout.VERTICAL);
            row.setGravity(Gravity.CENTER);
            row.getLayoutParams().height = dp(66);
            LinearLayout top = new LinearLayout(getContext());
            top.setGravity(Gravity.CENTER_VERTICAL);
            valueViews[setting] = fill(top, labels[setting][0]);
            row.addView(top, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            noteViews[setting] = text("", 13, 0xFFACB8C1);
            row.addView(noteViews[setting], new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        row.setOnClickListener(v -> {
            if (setting == VisualizerOptions.SHAPES) showShapes();
            else step(setting, 1);
        });
        row.setOnKeyListener((v, code, event) -> {
            if (code != KeyEvent.KEYCODE_DPAD_LEFT && code != KeyEvent.KEYCODE_DPAD_RIGHT) return false;
            if (event.getAction() == KeyEvent.ACTION_DOWN) {
                if (setting != VisualizerOptions.SHAPES) step(setting, code == KeyEvent.KEYCODE_DPAD_RIGHT ? 1 : -1);
                else if (code == KeyEvent.KEYCODE_DPAD_RIGHT) showShapes();
            }
            return true;
        });
        row.setOnFocusChangeListener((v, focused) -> {
            if (focused) setPreview(previewOf(setting));
        });
        return row;
    }

    /** The lines that say what each choice of a setting means, or 0 where the names say it all. */
    private static int notes(int setting) {
        switch (setting) {
            case VisualizerOptions.ORDER: return R.array.visualizer_order_notes;
            case VisualizerOptions.TOGETHER: return R.array.visualizer_together_notes;
            case VisualizerOptions.FADE: return R.array.visualizer_fade_notes;
            case VisualizerOptions.ADAPT: return R.array.visualizer_adapt_notes;
            case VisualizerOptions.FEEL: return R.array.visualizer_feel_notes;
            case VisualizerOptions.REACTION: return R.array.visualizer_reaction_notes;
            case VisualizerOptions.SENSITIVITY: return R.array.visualizer_sensitivity_notes;
            case VisualizerOptions.PACE: return R.array.visualizer_pace_notes;
            case VisualizerOptions.STAY: return R.array.visualizer_stay_notes;
            case VisualizerOptions.RELIEF: return R.array.visualizer_relief_notes;
            default: return 0;
        }
    }

    private View shapeRow(int shape) {
        LinearLayout row = new LinearLayout(getContext());
        row.setGravity(Gravity.CENTER_VERTICAL);
        dress(row);
        shapeViews[shape] = fill(row, shapeNames[shape]);
        row.setOnClickListener(v -> stepShape(shape, 1));
        row.setOnKeyListener((v, code, event) -> {
            if (code != KeyEvent.KEYCODE_DPAD_LEFT && code != KeyEvent.KEYCODE_DPAD_RIGHT) return false;
            if (event.getAction() == KeyEvent.ACTION_DOWN) stepShape(shape, code == KeyEvent.KEYCODE_DPAD_RIGHT ? 1 : -1);
            return true;
        });
        row.setOnFocusChangeListener((v, focused) -> {
            if (focused) setPreview(MusicVisual.PREVIEW_SHAPE + shape);
        });
        return row;
    }

    /** The way to the effects' page. */
    private View effectsRow() {
        LinearLayout row = new LinearLayout(getContext());
        row.setGravity(Gravity.CENTER_VERTICAL);
        dress(row);
        effectsView = fill(row, getString(R.string.visualizer_effects));
        row.setOnClickListener(v -> show(effects, (View) valueViews[EFFECTS[0]].getParent()));
        row.setOnKeyListener((v, code, event) -> {
            if (code != KeyEvent.KEYCODE_DPAD_LEFT && code != KeyEvent.KEYCODE_DPAD_RIGHT) return false;
            if (event.getAction() == KeyEvent.ACTION_DOWN && code == KeyEvent.KEYCODE_DPAD_RIGHT) v.performClick();
            return true;
        });
        row.setOnFocusChangeListener((v, focused) -> {
            if (focused) setPreview(idlePreview);
        });
        return row;
    }

    /** Name and value into a row; returns the value's view. */
    private TextView fill(LinearLayout row, String name) {
        row.addView(text(name, 17, Color.WHITE), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        TextView value = text("", 17, 0xFFB9E7C7);
        row.addView(value);
        return value;
    }

    private void showShapes() {
        show(shapes, (View) shapeViews[0].getParent());
    }

    private void show(ScrollView page, View first) {
        main.setVisibility(GONE);
        page.setVisibility(VISIBLE);
        page.scrollTo(0, 0);
        first.requestFocus();
    }

    private void stepShape(int shape, int by) {
        int next = Math.floorMod(options.shape(shape) + by, often.length);
        boolean others = false;
        for (int k = 0; k < shapeNames.length; k++) others |= k != shape && options.shape(k) != VisualizerOptions.OFF;
        // With no shape left there is nothing to draw: the last one stays.
        if (next == VisualizerOptions.OFF && !others) next = Math.floorMod(next + by, often.length);
        save(VisualizerOptions.settingOf(shape), options.withShape(shape, next));
    }

    /** A special effect's row previews that effect, whatever else is on. */
    private int previewOf(int setting) {
        if (setting == VisualizerOptions.PIPES) return MusicVisual.PREVIEW_PIPES;
        for (int scene = 1; scene < SceneShow.COUNT; scene++) {
            if (SceneShow.OPTION[scene] == setting) return MusicVisual.PREVIEW_SCENE + scene;
        }
        return idlePreview;
    }

    private void setPreview(int wanted) {
        if (wanted == preview) return;
        preview = wanted;
        if (host.visual() != null) host.visual().preview(wanted);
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
        TextView view = new TextView(getContext());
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
            next = VisualizerOptions.next(setting, now, by);
        }
        save(setting, next);
    }

    private void save(int setting, int value) {
        chosen.edit().putInt(VisualizerOptions.KEYS[setting], value).apply();
        changed();
    }

    private void changed() {
        SharedPreferences launcher = getContext().getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE);
        // Home rebuilds with the new choices when it is next in front.
        launcher.edit().putLong(Config.SETTINGS_REVISION_KEY, launcher.getLong(Config.SETTINGS_REVISION_KEY, 0) + 1).apply();
        options = Config.visualizerOptions(getContext());
        refresh();
        handler.removeCallbacks(restart);
        waiting = false;
        boolean on = options.is(VisualizerOptions.ENABLED);
        if (on != (host.visual() != null) || on && shown.needsRestart(options)) {
            // After the last of a few quick presses.
            waiting = true;
            handler.postDelayed(restart, on ? RESTART_AFTER_MS : 0);
        } else if (on) {
            host.visual().options(options);
        }
    }

    private void refresh() {
        int on = 0;
        for (int i = 0; i < shapeViews.length; i++) {
            int v = options.shape(i);
            if (v != VisualizerOptions.OFF) on++;
            shapeViews[i].setText("‹  " + often[v] + "  ›");
            shapeViews[i].setAlpha(v != VisualizerOptions.OFF ? 1f : 0.5f);
        }
        int effectsOn = 0;
        for (int setting : EFFECTS) {
            boolean off = !options.is(setting);
            if (!off) effectsOn++;
            valueViews[setting].setAlpha(off ? 0.5f : 1f);
        }
        effectsView.setText(getResources().getString(R.string.visualizer_shapes_state, effectsOn, EFFECTS.length) + "  ›");
        for (int i = 0; i < VisualizerOptions.COUNT; i++) {
            if (valueViews[i] == null) continue;
            int v = options.get(i);
            String label;
            if (i == VisualizerOptions.RESOLUTION) {
                label = v == 0 ? getString(R.string.visualizer_auto) : v + "%";
            } else if (i == VisualizerOptions.SHAPES) {
                label = getResources().getString(R.string.visualizer_shapes_state, on, shapeNames.length);
            } else {
                label = labels[i][1 + v];
            }
            if (noteViews[i] != null) noteViews[i].setText(getResources().getStringArray(notes(i))[v]);
            valueViews[i].setText(i == VisualizerOptions.SHAPES ? label + "  ›" : "‹  " + label + "  ›");
        }
    }

    private String getString(int id) {
        return getResources().getString(id);
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}

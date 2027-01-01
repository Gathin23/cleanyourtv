package com.gathin.tvhome;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.TextView;
import android.widget.LinearLayout;
import android.widget.Toast;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Remote-friendly settings owned by the launcher; system settings stay one row away. */
public final class LauncherSettingsActivity extends Activity {
    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(LauncherLocale.wrap(base));   // locale
    }

    static final String EXTRA_REORDER = "com.gathin.tvhome.extra.REORDER_FROM_SETTINGS";
    private SharedPreferences choices;
    private final TextView[] columnChoices = new TextView[4];
    private final TextView[] rowChoices = new TextView[4];
    private static final int[] DOCK_OPACITIES = {100, 70, 50, 30};
    private final TextView[] dockChoices = new TextView[DOCK_OPACITIES.length];
    private static final String[] CLOCK_FORMATS = {"system", "12", "24"};
    private final TextView[] clockChoices = new TextView[CLOCK_FORMATS.length];
    private TextView wallpaperChoice;
    private TextView animationsChoice;
    private TextView advancedChoice;
    private TextView followThemeChoice;
    private TextView openOnStartChoice;
    private int columns;
    private int rowsBelowDock;
    private int dockOpacity;
    private String clockFormat;
    private boolean animations;
    private boolean advancedEffects;

    // ---- New Photos & Screensaver / Clock rows (written into the same choices preferences) ----
    private TextView homeBgChoice, homeBgDimChoice, startDelayChoice, tvSleepChoice, photoIntervalChoice, photoOrderChoice,
            screensaverSourceChoice, homeSourceChoice, displayModeChoice, zoomDepthChoice, motionSpeedChoice, transitionChoice, photoBrightnessChoice, remoteSkipChoice,
            clockShowChoice, clockPositionChoice, clockSwapChoice, clockSizeChoice, clockSecondsChoice, clockDateChoice;
    private boolean homeBg;
    private int wallpaperDim;
    private int intervalSeconds;
    private int tvSleepMinutes;
    private boolean canWriteSecure;
    private String photoOrder;
    private int startDelay;
    private int photoDim;
    private String displayMode;
    private String transitionMode;
    private boolean remoteSkip;
    private boolean clockEnabled;
    private String clockPosition;
    private int clockSwap;
    private String clockSize;
    private boolean clockSeconds;
    private int clockDateMode;
    private String kbDepthStr;
    private String kbSpeedStr;
    private String screensaverSource;
    private String homeSource;

    // The photo and clock keys cleared by "Reset Photos & Clock"; the wallpaper pick is included.
    private static final String[] SECTION_KEYS = {
            "home_bg", "wallpaper_dim", "wallpaper_rotation_minutes", "photo_interval_seconds", "wallpaper_order",
            "home_idle_clock_minutes", "tv_sleep_minutes", "clock_wallpaper_dim", "photo_display_mode", "kb_depth",
            "kb_speed", "photo_transition", "remote_skip", "clock_enabled", "clock_position", "clock_swap_seconds",
            "clock_size", "clock_seconds", "clock_date_mode", "screensaver_source", "home_source", Config.WALLPAPER_CHOICE_KEY};

    private static final int[] DELAYS = {0, 1, 3, 5, 10, 15, 30};
    private static final int[] INTERVAL_SECONDS = {10, 20, 30, 60, 120, 300, 600, 1800};
    private static final int[] SLEEPS = {0, 10, 20, 30, 60, 120};   // minutes of screensaver before sleep; 0 = never
    private static final int[] HOME_DIMS = {50, 70, 85, 90};
    private static final int[] BRIGHT_DIMS = {0, 20, 45, 70};
    private static final int[] SWAPS = {5, 10, 20, 30, 60};

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_launcher_settings);
        choices = getSharedPreferences(Config.SETTINGS_NAME, MODE_PRIVATE);
        Config config = Config.load(this);
        View reorderChoice = findViewById(R.id.reorderChoice);
        reorderChoice.setVisibility(config.launcherSettingsButton ? View.VISIBLE : View.GONE);
        reorderChoice.setOnClickListener(v -> {
            setResult(RESULT_OK, new Intent().putExtra(EXTRA_REORDER, true));
            finish();
        });
        columns = config.columns;
        rowsBelowDock = config.rowsBelowDock;
        dockOpacity = config.dockOpacity;
        clockFormat = config.clockFormat;
        animations = config.animations;
        advancedEffects = config.animations && config.advancedEffects;

        // New rows: effective current values (config already reflects any on-TV override) or the built-in default.
        homeBg = config.wallpaperEnabled;
        wallpaperDim = config.wallpaperDim;
        intervalSeconds = choices.getInt("photo_interval_seconds", config.wallpaperRotationMinutes * 60);
        tvSleepMinutes = choices.getInt("tv_sleep_minutes", 30);
        canWriteSecure = checkSelfPermission("android.permission.WRITE_SECURE_SETTINGS")
                == android.content.pm.PackageManager.PERMISSION_GRANTED;
        photoOrder = config.wallpaperOrder;
        startDelay = config.homeIdleClockMinutes;
        photoDim = config.clockWallpaperDim;
        displayMode = choices.getString("photo_display_mode", "fit");
        transitionMode = choices.getString("photo_transition", "crossfade");
        remoteSkip = choices.getBoolean("remote_skip", false);
        clockEnabled = choices.getBoolean("clock_enabled", true);
        clockPosition = choices.getString("clock_position", "alternate");
        clockSwap = choices.getInt("clock_swap_seconds", 10);
        clockSize = choices.getString("clock_size", "medium");
        clockSeconds = choices.getBoolean("clock_seconds", false);
        clockDateMode = choices.getInt("clock_date_mode", 4);
        kbDepthStr = choices.getString("kb_depth", "medium");
        kbSpeedStr = choices.getString("kb_speed", "medium");
        screensaverSource = choices.getString("screensaver_source", "my_photos");
        homeSource = choices.getString("home_source", "my_photos");

        int[] ids = {R.id.columns4, R.id.columns5, R.id.columns6, R.id.columns7};
        for (int i = 0; i < ids.length; i++) {
            final int value = i + 4;
            columnChoices[i] = findViewById(ids[i]);
            columnChoices[i].setOnClickListener(v -> {
                if (columns == value) return;
                columns = value;
                choices.edit().putInt("columns", value).apply();
                changed();
                refresh();
            });
        }
        int[] rowIds = {R.id.rows0, R.id.rows1, R.id.rows2, R.id.rows3};
        for (int i = 0; i < rowIds.length; i++) {
            final int value = i;
            rowChoices[i] = findViewById(rowIds[i]);
            rowChoices[i].setOnClickListener(v -> {
                if (rowsBelowDock == value) return;
                rowsBelowDock = value;
                choices.edit().putInt(Config.ROWS_BELOW_DOCK_KEY, value).apply();
                changed();
                refresh();
            });
        }
        int[] dockIds = {R.id.dock100, R.id.dock70, R.id.dock50, R.id.dock30};
        for (int i = 0; i < dockIds.length; i++) {
            final int value = DOCK_OPACITIES[i];
            dockChoices[i] = findViewById(dockIds[i]);
            dockChoices[i].setOnClickListener(v -> {
                if (dockOpacity == value) return;
                dockOpacity = value;
                choices.edit().putInt(Config.DOCK_OPACITY_KEY, value).apply();
                changed();
                refresh();
            });
        }
        int[] clockIds = {R.id.clockSystem, R.id.clock12, R.id.clock24};
        for (int i = 0; i < clockIds.length; i++) {
            final String value = CLOCK_FORMATS[i];
            clockChoices[i] = findViewById(clockIds[i]);
            clockChoices[i].setOnClickListener(v -> {
                if (value.equals(clockFormat)) return;
                clockFormat = value;
                choices.edit().putString(Config.CLOCK_FORMAT_KEY, value).apply();
                changed();
                refresh();
            });
        }
        // Mirror text alignment without globally opting the launcher into RTL.
        if (getResources().getBoolean(R.bool.rtl_menu_bar))
            findViewById(android.R.id.content).setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        if (getResources().getBoolean(R.bool.rtl_app_grid)) {
            reverseRow(columnChoices);
            reverseRow(rowChoices);
            reverseRow(dockChoices);
            reverseRow(clockChoices);
        }
        wallpaperChoice = findViewById(R.id.wallpaperChoice);
        wallpaperChoice.setOnClickListener(v -> showWallpaperPicker());
        animationsChoice = findViewById(R.id.animationsChoice);
        animationsChoice.setOnClickListener(v -> {
            animations = !animations;
            if (!animations) advancedEffects = false;
            choices.edit().putBoolean("animations", animations)
                    .putBoolean("advanced_effects", advancedEffects).apply();
            changed();
            refresh();
        });
        advancedChoice = findViewById(R.id.advancedChoice);
        advancedChoice.setOnClickListener(v -> {
            if (advancedEffects) {
                setAdvanced(false);
            } else {
                new AlertDialog.Builder(this)
                        .setTitle(R.string.advanced_effects)
                        .setMessage(R.string.advanced_effects_warning)
                        .setPositiveButton(R.string.enable, (dialog, which) -> setAdvanced(true))
                        .setNegativeButton(android.R.string.cancel, null)
                        .show();
            }
        });
        openOnStartChoice = findViewById(R.id.openOnStartChoice);
        if (config.openOnStartChoice) {
            findViewById(R.id.startupSection).setVisibility(View.VISIBLE);
            openOnStartChoice.setVisibility(View.VISIBLE);
            openOnStartChoice.setOnClickListener(v -> showOpenOnStartPicker());
        }

        // ---- Photos & Screensaver ----
        homeBgChoice = findViewById(R.id.homeBgChoice);
        homeBgChoice.setOnClickListener(v -> {
            homeBg = !homeBg;
            choices.edit().putBoolean("home_bg", homeBg).apply();
            changed();
            refresh();
        });
        homeBgDimChoice = findViewById(R.id.homeBgDimChoice);
        homeBgDimChoice.setOnClickListener(v -> {
            String[] labels = new String[HOME_DIMS.length];
            for (int i = 0; i < HOME_DIMS.length; i++) labels[i] = percent(HOME_DIMS[i]);
            showPicker(R.string.home_bg_dim_label, labels, indexOf(HOME_DIMS, wallpaperDim), i -> {
                wallpaperDim = HOME_DIMS[i];
                choices.edit().putInt("wallpaper_dim", wallpaperDim).apply();
            });
        });
        startDelayChoice = findViewById(R.id.startDelayChoice);
        startDelayChoice.setOnClickListener(v -> {
            String[] labels = new String[DELAYS.length];
            for (int i = 0; i < DELAYS.length; i++) labels[i] = minutes(DELAYS[i]);
            showPicker(R.string.start_delay_label, labels, indexOf(DELAYS, startDelay), i -> {
                startDelay = DELAYS[i];
                choices.edit().putInt("home_idle_clock_minutes", startDelay).apply();
                applySleepTimeout();   // total idle before screen-off depends on the start delay too
            });
        });
        tvSleepChoice = findViewById(R.id.tvSleepChoice);
        tvSleepChoice.setOnClickListener(v -> {
            String[] labels = new String[SLEEPS.length];
            for (int i = 0; i < SLEEPS.length; i++)
                labels[i] = SLEEPS[i] == 0 ? getString(R.string.tv_sleep_never) : minutes(SLEEPS[i]);
            showPicker(R.string.tv_sleep_label, labels, indexOf(SLEEPS, tvSleepMinutes), i -> {
                tvSleepMinutes = SLEEPS[i];
                choices.edit().putInt("tv_sleep_minutes", tvSleepMinutes).apply();
                applySleepTimeout();
            });
        });
        photoIntervalChoice = findViewById(R.id.photoIntervalChoice);
        photoIntervalChoice.setOnClickListener(v -> {
            String[] labels = new String[INTERVAL_SECONDS.length];
            for (int i = 0; i < INTERVAL_SECONDS.length; i++) labels[i] = intervalLabel(INTERVAL_SECONDS[i]);
            showPicker(R.string.photo_interval_label, labels, indexOf(INTERVAL_SECONDS, intervalSeconds), i -> {
                intervalSeconds = INTERVAL_SECONDS[i];
                choices.edit().putInt("photo_interval_seconds", intervalSeconds).apply();
            });
        });
        photoOrderChoice = findViewById(R.id.photoOrderChoice);
        photoOrderChoice.setOnClickListener(v -> {
            String[] values = {WallpaperRotation.ORDER_SHUFFLE, WallpaperRotation.ORDER_SEQUENTIAL};
            String[] labels = {getString(R.string.order_shuffle), getString(R.string.order_sorted)};
            showPicker(R.string.photo_order_label, labels, indexOf(values, photoOrder), i -> {
                photoOrder = values[i];
                choices.edit().putString("wallpaper_order", photoOrder).apply();
            });
        });
        screensaverSourceChoice = findViewById(R.id.screensaverSourceChoice);
        screensaverSourceChoice.setOnClickListener(v -> {
            String[] values = {"my_photos", "builtin", "unsplash"};
            String[] labels = {getString(R.string.src_my_photos), getString(R.string.src_builtin),
                    getString(R.string.src_unsplash)};
            showPicker(R.string.source_screensaver_label, labels, indexOf(values, screensaverSource), i -> {
                screensaverSource = values[i];
                choices.edit().putString("screensaver_source", screensaverSource).apply();
                if ("unsplash".equals(screensaverSource)) {
                    Toast.makeText(this, R.string.unsplash_fetching, Toast.LENGTH_SHORT).show();
                    UnsplashWallpapers.fetch(this, true);
                }
            });
        });
        homeSourceChoice = findViewById(R.id.homeSourceChoice);
        homeSourceChoice.setOnClickListener(v -> {
            String[] values = {"my_photos", "builtin", "unsplash"};
            String[] labels = {getString(R.string.src_my_photos), getString(R.string.src_builtin),
                    getString(R.string.src_unsplash)};
            showPicker(R.string.source_home_label, labels, indexOf(values, homeSource), i -> {
                homeSource = values[i];
                choices.edit().putString("home_source", homeSource).apply();
                if ("unsplash".equals(homeSource)) {
                    Toast.makeText(this, R.string.unsplash_fetching, Toast.LENGTH_SHORT).show();
                    UnsplashWallpapers.fetch(this, true);
                }
            });
        });
        displayModeChoice = findViewById(R.id.displayModeChoice);
        displayModeChoice.setOnClickListener(v -> {
            String[] values = {"fit", "fill", "kenburns"};
            String[] labels = {getString(R.string.mode_fit), getString(R.string.mode_fill),
                    getString(R.string.mode_kenburns)};
            showPicker(R.string.display_mode_label, labels, indexOf(values, displayMode), i -> {
                displayMode = values[i];
                choices.edit().putString("photo_display_mode", displayMode).apply();
            });
        });
        zoomDepthChoice = findViewById(R.id.zoomDepthChoice);
        zoomDepthChoice.setOnClickListener(v -> {
            String[] values = {"subtle", "medium", "strong"};
            String[] labels = {getString(R.string.depth_subtle), getString(R.string.depth_medium),
                    getString(R.string.depth_strong)};
            showPicker(R.string.zoom_depth_label, labels, indexOf(values, kbDepthStr), i -> {
                kbDepthStr = values[i];
                choices.edit().putString("kb_depth", kbDepthStr).apply();
            });
        });
        motionSpeedChoice = findViewById(R.id.motionSpeedChoice);
        motionSpeedChoice.setOnClickListener(v -> {
            String[] values = {"slow", "medium", "fast"};
            String[] labels = {getString(R.string.speed_slow), getString(R.string.speed_medium),
                    getString(R.string.speed_fast)};
            showPicker(R.string.motion_speed_label, labels, indexOf(values, kbSpeedStr), i -> {
                kbSpeedStr = values[i];
                choices.edit().putString("kb_speed", kbSpeedStr).apply();
            });
        });
        transitionChoice = findViewById(R.id.transitionChoice);
        transitionChoice.setOnClickListener(v -> {
            String[] values = {"none", "crossfade", "fadeblack", "slide"};
            String[] labels = {getString(R.string.trans_none), getString(R.string.trans_crossfade),
                    getString(R.string.trans_fadeblack), getString(R.string.trans_slide)};
            showPicker(R.string.transition_label, labels, indexOf(values, transitionMode), i -> {
                transitionMode = values[i];
                choices.edit().putString("photo_transition", transitionMode).apply();
            });
        });
        photoBrightnessChoice = findViewById(R.id.photoBrightnessChoice);
        photoBrightnessChoice.setOnClickListener(v -> {
            String[] labels = {getString(R.string.bright_bright), getString(R.string.bright_normal),
                    getString(R.string.bright_dim), getString(R.string.bright_dark)};
            showPicker(R.string.photo_brightness_label, labels, brightnessIndex(photoDim), i -> {
                photoDim = BRIGHT_DIMS[i];
                choices.edit().putInt("clock_wallpaper_dim", photoDim).apply();
            });
        });
        remoteSkipChoice = findViewById(R.id.remoteSkipChoice);
        remoteSkipChoice.setOnClickListener(v -> {
            remoteSkip = !remoteSkip;
            choices.edit().putBoolean("remote_skip", remoteSkip).apply();
            changed();
            refresh();
        });

        // ---- Clock ----
        clockShowChoice = findViewById(R.id.clockShowChoice);
        clockShowChoice.setOnClickListener(v -> {
            clockEnabled = !clockEnabled;
            choices.edit().putBoolean("clock_enabled", clockEnabled).apply();
            changed();
            refresh();
        });
        clockPositionChoice = findViewById(R.id.clockPositionChoice);
        clockPositionChoice.setOnClickListener(v -> {
            String[] values = {"alternate", "left", "right"};
            String[] labels = {getString(R.string.pos_alternate), getString(R.string.pos_left),
                    getString(R.string.pos_right)};
            showPicker(R.string.clock_position_label, labels, indexOf(values, clockPosition), i -> {
                clockPosition = values[i];
                choices.edit().putString("clock_position", clockPosition).apply();
            });
        });
        clockSwapChoice = findViewById(R.id.clockSwapChoice);
        clockSwapChoice.setOnClickListener(v -> {
            String[] labels = new String[SWAPS.length];
            for (int i = 0; i < SWAPS.length; i++) labels[i] = seconds(SWAPS[i]);
            showPicker(R.string.clock_swap_label, labels, indexOf(SWAPS, clockSwap), i -> {
                clockSwap = SWAPS[i];
                choices.edit().putInt("clock_swap_seconds", clockSwap).apply();
            });
        });
        clockSizeChoice = findViewById(R.id.clockSizeChoice);
        clockSizeChoice.setOnClickListener(v -> {
            String[] values = {"small", "medium", "large"};
            String[] labels = {getString(R.string.size_small), getString(R.string.size_medium),
                    getString(R.string.size_large)};
            showPicker(R.string.clock_size_label, labels, indexOf(values, clockSize), i -> {
                clockSize = values[i];
                choices.edit().putString("clock_size", clockSize).apply();
            });
        });
        clockSecondsChoice = findViewById(R.id.clockSecondsChoice);
        clockSecondsChoice.setOnClickListener(v -> {
            clockSeconds = !clockSeconds;
            choices.edit().putBoolean("clock_seconds", clockSeconds).apply();
            changed();
            refresh();
        });
        clockDateChoice = findViewById(R.id.clockDateChoice);
        clockDateChoice.setOnClickListener(v -> {
            String[] labels = {getString(R.string.date_off), getString(R.string.date_weekday_day),
                    getString(R.string.date_day_month), getString(R.string.date_weekday_day_month),
                    getString(R.string.date_full)};
            int checked = clockDateMode >= 0 && clockDateMode < labels.length ? clockDateMode : 4;
            showPicker(R.string.clock_date_label, labels, checked, i -> {
                clockDateMode = i;
                choices.edit().putInt("clock_date_mode", clockDateMode).apply();
            });
        });

        followThemeChoice = findViewById(R.id.followThemeChoice);
        followThemeChoice.setOnClickListener(v -> resetAll());
        findViewById(R.id.resetSectionChoice).setOnClickListener(v -> resetSection());
        findViewById(R.id.defaultHomeChoice).setOnClickListener(v ->
                open(new Intent(this, HomeSettingsActivity.class)));
        findViewById(R.id.tvSettingsChoice).setOnClickListener(v ->
                open(SystemSettings.intent(this, Settings.ACTION_SETTINGS)));
        findViewById(R.id.startNowChoice).setOnClickListener(v ->
                startActivity(new Intent(this, ClockActivity.class).putExtra(ClockActivity.EXTRA_PREVIEW, true)));
        refresh();
        if (config.launcherSettingsButton) reorderChoice.requestFocus();
        else columnChoices[Math.max(0, Math.min(columns - 4, 3))].requestFocus();
    }

    private interface Pick {
        void at(int index);
    }

    private void showPicker(int titleRes, String[] labels, int checked, Pick onPick) {
        new AlertDialog.Builder(this)
                .setTitle(titleRes)
                .setSingleChoiceItems(labels, checked, (dialog, which) -> {
                    dialog.dismiss();
                    onPick.at(which);
                    changed();
                    refresh();
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void reverseRow(TextView[] views) {
        LinearLayout row = (LinearLayout) views[0].getParent();
        row.removeAllViews();
        for (int i = views.length - 1; i >= 0; i--) row.addView(views[i]);
    }

    private void showWallpaperPicker() {
        File dir = Config.dir(this);
        List<File> images = new java.util.ArrayList<>(WallpaperRotation.images(
                dir == null ? null : new File(dir, "wallpapers")));
        File single = dir == null ? null : new File(dir, Config.WALLPAPER_NAME);
        if (single != null && single.isFile()) images.add(0, single);
        // Common choices first so they are reachable without scrolling the long photo list:
        // 0 = all photos (theme rotation, the default), 1 = none (plain background), then each photo.
        String[] labels = new String[images.size() + 2];
        labels[0] = getString(R.string.wallpaper_all);
        labels[1] = getString(R.string.wallpaper_none);
        for (int i = 0; i < images.size(); i++) labels[i + 2] = images.get(i).getName();
        String current = choices.getString(Config.WALLPAPER_CHOICE_KEY, null);
        int idx = indexOf(images, current);
        int checked = current == null ? 0 : "none".equals(current) ? 1 : (idx >= 0 ? idx + 2 : 0);
        new AlertDialog.Builder(this)
                .setTitle(R.string.wallpaper_label)
                .setSingleChoiceItems(labels, checked, (dialog, which) -> {
                    dialog.dismiss();
                    if (which == 0) {
                        choices.edit().remove(Config.WALLPAPER_CHOICE_KEY).apply();
                    } else if (which == 1) {
                        choices.edit().putString(Config.WALLPAPER_CHOICE_KEY, "none").apply();
                    } else {
                        choices.edit().putString(Config.WALLPAPER_CHOICE_KEY,
                                images.get(which - 2).getName()).apply();
                    }
                    changed();
                    refresh();
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    /** Off, then every app with a TV entry point by name. Saved at once; it is read on the next boot. */
    private void showOpenOnStartPicker() {
        PackageManager pm = getPackageManager();
        List<String[]> apps = new ArrayList<>();
        Intent tv = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER);
        for (ResolveInfo r : pm.queryIntentActivities(tv, 0)) {
            String pkg = r.activityInfo.packageName;
            if (pkg.equals(getPackageName())) continue;
            boolean seen = false;
            for (String[] a : apps) seen |= a[1].equals(pkg);
            if (!seen) apps.add(new String[]{r.loadLabel(pm).toString(), pkg});
        }
        Collections.sort(apps, (a, b) -> a[0].compareToIgnoreCase(b[0]));
        String[] labels = new String[apps.size() + 1];
        labels[0] = getString(R.string.off);
        String current = choices.getString(OpenOnStart.KEY, "");
        int checked = 0;
        for (int i = 0; i < apps.size(); i++) {
            labels[i + 1] = apps.get(i)[0];
            if (apps.get(i)[1].equals(current)) checked = i + 1;
        }
        new AlertDialog.Builder(this)
                .setTitle(R.string.open_on_start_label)
                .setSingleChoiceItems(labels, checked, (dialog, which) -> {
                    dialog.dismiss();
                    if (which == 0) choices.edit().remove(OpenOnStart.KEY).apply();
                    else {
                        OpenOnStart.skipThisBoot(this);
                        choices.edit().putString(OpenOnStart.KEY, apps.get(which - 1)[1]).apply();
                    }
                    refresh();
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    /** The picked app's name, its package when it is gone, or Off. */
    private String openOnStartLabel() {
        String pkg = choices.getString(OpenOnStart.KEY, "");
        if (pkg.isEmpty()) return getString(R.string.off);
        try {
            PackageManager pm = getPackageManager();
            return pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString();
        } catch (PackageManager.NameNotFoundException e) {
            return pkg;
        }
    }

    private static int indexOf(List<File> images, String name) {
        if (name == null) return -1;
        for (int i = 0; i < images.size(); i++) {
            if (images.get(i).getName().equals(name)) return i;
        }
        return -1;
    }

    private static int indexOf(int[] values, int value) {
        for (int i = 0; i < values.length; i++) if (values[i] == value) return i;
        return -1;
    }

    private static int indexOf(String[] values, String value) {
        for (int i = 0; i < values.length; i++) if (values[i].equals(value)) return i;
        return -1;
    }

    private String minutes(int m) {
        return m == 0 ? getString(R.string.off) : getString(R.string.unit_min, m);
    }

    private String intervalLabel(int sec) {
        return sec < 60 ? getString(R.string.unit_sec, sec) : getString(R.string.unit_min, sec / 60);
    }

    /**
     * Sets the system screen-off timer to (start delay + TV-sleep) minutes, so the screensaver runs for the
     * chosen time before the TV sleeps. Only acts once the user has chosen a TV-sleep value. Needs
     * WRITE_SECURE_SETTINGS (granted by the build's re-grant step); warns once if it is missing.
     */
    private void applySleepTimeout() {
        if (!choices.contains("tv_sleep_minutes")) return;
        long ms = tvSleepMinutes == 0 ? 86_400_000L : (long) (startDelay + tvSleepMinutes) * 60_000L;
        int value = (int) Math.min(Integer.MAX_VALUE, ms);
        boolean ok;
        try {
            ok = android.provider.Settings.Secure.putInt(getContentResolver(), "sleep_timeout", value);
        } catch (Throwable t) {
            ok = false;
        }
        if (!ok) Toast.makeText(this, R.string.tv_sleep_no_perm, Toast.LENGTH_LONG).show();
    }

    private String seconds(int s) {
        return getString(R.string.unit_sec, s);
    }

    private String percent(int p) {
        return getString(R.string.percent_value, p);
    }

    private int brightnessIndex(int dim) {
        if (dim <= 10) return 0;
        if (dim <= 32) return 1;
        if (dim <= 57) return 2;
        return 3;
    }

    private String brightnessLabel(int dim) {
        switch (brightnessIndex(dim)) {
            case 0: return getString(R.string.bright_bright);
            case 1: return getString(R.string.bright_normal);
            case 2: return getString(R.string.bright_dim);
            default: return getString(R.string.bright_dark);
        }
    }

    private String orderLabel(String order) {
        return WallpaperRotation.ORDER_SEQUENTIAL.equals(order)
                ? getString(R.string.order_sorted) : getString(R.string.order_shuffle);
    }

    private String sourceLabel(String s) {
        if ("builtin".equals(s)) return getString(R.string.src_builtin);
        if ("unsplash".equals(s)) return getString(R.string.src_unsplash);
        return getString(R.string.src_my_photos);
    }

    private String modeLabel(String mode) {
        if ("kenburns".equals(mode)) return getString(R.string.mode_kenburns);
        if ("fill".equals(mode)) return getString(R.string.mode_fill);
        return getString(R.string.mode_fit);
    }

    private String depthLabel(String d) {
        if ("subtle".equals(d)) return getString(R.string.depth_subtle);
        if ("strong".equals(d)) return getString(R.string.depth_strong);
        return getString(R.string.depth_medium);
    }

    private String speedLabel(String s) {
        if ("slow".equals(s)) return getString(R.string.speed_slow);
        if ("fast".equals(s)) return getString(R.string.speed_fast);
        return getString(R.string.speed_medium);
    }

    private String transitionLabel(String t) {
        if ("none".equals(t)) return getString(R.string.trans_none);
        if ("fadeblack".equals(t)) return getString(R.string.trans_fadeblack);
        if ("slide".equals(t)) return getString(R.string.trans_slide);
        return getString(R.string.trans_crossfade);
    }

    private String positionLabel(String p) {
        if ("left".equals(p)) return getString(R.string.pos_left);
        if ("right".equals(p)) return getString(R.string.pos_right);
        return getString(R.string.pos_alternate);
    }

    private String sizeLabel(String s) {
        if ("small".equals(s)) return getString(R.string.size_small);
        if ("large".equals(s)) return getString(R.string.size_large);
        return getString(R.string.size_medium);
    }

    private String dateLabel(int mode) {
        switch (mode) {
            case 0: return getString(R.string.date_off);
            case 1: return getString(R.string.date_weekday_day);
            case 2: return getString(R.string.date_day_month);
            case 3: return getString(R.string.date_weekday_day_month);
            default: return getString(R.string.date_full);
        }
    }

    private void changed() {
        setResult(RESULT_OK);
        choices.edit().putLong(Config.SETTINGS_REVISION_KEY,
                choices.getLong(Config.SETTINGS_REVISION_KEY, 0) + 1).apply();
    }

    private void setAdvanced(boolean enabled) {
        advancedEffects = enabled;
        choices.edit().putBoolean("advanced_effects", enabled).apply();
        changed();
        refresh();
    }

    /** Clear only the Photos & Screensaver and Clock choices; reload their effective defaults. */
    private void resetSection() {
        SharedPreferences.Editor e = choices.edit();
        for (String k : SECTION_KEYS) e.remove(k);
        e.commit();
        Config c = Config.load(this);
        homeBg = c.wallpaperEnabled;
        wallpaperDim = c.wallpaperDim;
        intervalSeconds = c.wallpaperRotationMinutes * 60;
        tvSleepMinutes = 30;
        photoOrder = c.wallpaperOrder;
        startDelay = c.homeIdleClockMinutes;
        photoDim = c.clockWallpaperDim;
        screensaverSource = "my_photos";
        homeSource = "my_photos";
        displayMode = "fit";
        kbDepthStr = "medium";
        kbSpeedStr = "medium";
        transitionMode = "crossfade";
        remoteSkip = false;
        clockEnabled = true;
        clockPosition = "alternate";
        clockSwap = 10;
        clockSize = "medium";
        clockSeconds = false;
        clockDateMode = 4;
        changed();
        Toast.makeText(this, R.string.reset_done, Toast.LENGTH_SHORT).show();
        refresh();
    }

    /** Clear every on-TV choice and fall back to the theme / built-in defaults. */
    private void resetAll() {
        if (!hasOnTvChoices()) return;
        SharedPreferences.Editor e = choices.edit();
        e.remove("columns").remove(Config.ROWS_BELOW_DOCK_KEY).remove("animations")
                .remove("advanced_effects").remove(Config.WALLPAPER_CHOICE_KEY)
                .remove(Config.DOCK_OPACITY_KEY).remove(Config.CLOCK_FORMAT_KEY).remove(OpenOnStart.KEY);
        for (String k : SECTION_KEYS) e.remove(k);
        e.commit();
        Config current = Config.load(this);
        columns = current.columns;
        rowsBelowDock = current.rowsBelowDock;
        dockOpacity = current.dockOpacity;
        clockFormat = current.clockFormat;
        animations = current.animations;
        advancedEffects = current.animations && current.advancedEffects;
        homeBg = current.wallpaperEnabled;
        wallpaperDim = current.wallpaperDim;
        intervalSeconds = current.wallpaperRotationMinutes * 60;
        tvSleepMinutes = 30;
        photoOrder = current.wallpaperOrder;
        startDelay = current.homeIdleClockMinutes;
        photoDim = current.clockWallpaperDim;
        screensaverSource = "my_photos";
        homeSource = "my_photos";
        displayMode = "fit";
        kbDepthStr = "medium";
        kbSpeedStr = "medium";
        transitionMode = "crossfade";
        remoteSkip = false;
        clockEnabled = true;
        clockPosition = "alternate";
        clockSwap = 10;
        clockSize = "medium";
        clockSeconds = false;
        clockDateMode = 4;
        changed();
        refresh();
    }

    private void refresh() {
        for (int i = 0; i < columnChoices.length; i++) {
            columnChoices[i].setSelected(columns == i + 4);
        }
        for (int i = 0; i < rowChoices.length; i++) {
            rowChoices[i].setSelected(rowsBelowDock == i);
        }
        for (int i = 0; i < dockChoices.length; i++) {
            dockChoices[i].setSelected(dockOpacity == DOCK_OPACITIES[i]);
        }
        for (int i = 0; i < clockChoices.length; i++) {
            clockChoices[i].setSelected(CLOCK_FORMATS[i].equals(clockFormat));
        }
        animationsChoice.setText(getString(R.string.animations_state,
                getString(animations ? R.string.on : R.string.off)));
        advancedChoice.setText(getString(R.string.advanced_effects_state,
                getString(advancedEffects ? R.string.on : R.string.off)));
        advancedChoice.setEnabled(animations);
        advancedChoice.setAlpha(animations ? 1f : 0.5f);
        String wallpaperCurrent = choices.getString(Config.WALLPAPER_CHOICE_KEY, null);
        wallpaperChoice.setText(getString(R.string.wallpaper_state,
                "none".equals(wallpaperCurrent) ? getString(R.string.wallpaper_none)
                        : wallpaperCurrent != null ? wallpaperCurrent
                        : getString(R.string.wallpaper_all)));
        openOnStartChoice.setText(getString(R.string.open_on_start_state, openOnStartLabel()));

        homeBgChoice.setText(getString(R.string.home_bg_state, getString(homeBg ? R.string.on : R.string.off)));
        homeBgDimChoice.setText(getString(R.string.home_bg_dim_state, percent(wallpaperDim)));
        startDelayChoice.setText(getString(R.string.start_delay_state, minutes(startDelay)));
        tvSleepChoice.setText(getString(R.string.tv_sleep_state,
                tvSleepMinutes == 0 ? getString(R.string.tv_sleep_never) : minutes(tvSleepMinutes)));
        photoIntervalChoice.setText(getString(R.string.photo_interval_state, intervalLabel(intervalSeconds)));
        photoOrderChoice.setText(getString(R.string.photo_order_state, orderLabel(photoOrder)));
        screensaverSourceChoice.setText(getString(R.string.source_screensaver_state, sourceLabel(screensaverSource)));
        homeSourceChoice.setText(getString(R.string.source_home_state, sourceLabel(homeSource)));
        displayModeChoice.setText(getString(R.string.display_mode_state, modeLabel(displayMode)));
        zoomDepthChoice.setText(getString(R.string.zoom_depth_state, depthLabel(kbDepthStr)));
        motionSpeedChoice.setText(getString(R.string.motion_speed_state, speedLabel(kbSpeedStr)));
        boolean kb = "kenburns".equals(displayMode);
        zoomDepthChoice.setEnabled(kb);
        zoomDepthChoice.setAlpha(kb ? 1f : 0.5f);
        motionSpeedChoice.setEnabled(kb);
        motionSpeedChoice.setAlpha(kb ? 1f : 0.5f);
        transitionChoice.setText(getString(R.string.transition_state, transitionLabel(transitionMode)));
        photoBrightnessChoice.setText(getString(R.string.photo_brightness_state, brightnessLabel(photoDim)));
        remoteSkipChoice.setText(getString(R.string.remote_skip_state,
                getString(remoteSkip ? R.string.remote_skip_photos : R.string.remote_wake)));

        clockShowChoice.setText(getString(R.string.clock_show_state, getString(clockEnabled ? R.string.on : R.string.off)));
        clockPositionChoice.setText(getString(R.string.clock_position_state, positionLabel(clockPosition)));
        clockSwapChoice.setText(getString(R.string.clock_swap_state, seconds(clockSwap)));
        clockSwapChoice.setEnabled("alternate".equals(clockPosition));
        clockSwapChoice.setAlpha("alternate".equals(clockPosition) ? 1f : 0.5f);
        clockSizeChoice.setText(getString(R.string.clock_size_state, sizeLabel(clockSize)));
        clockSecondsChoice.setText(getString(R.string.clock_seconds_state, getString(clockSeconds ? R.string.on : R.string.off)));
        clockDateChoice.setText(getString(R.string.clock_date_state, dateLabel(clockDateMode)));

        followThemeChoice.setSelected(!hasOnTvChoices());
    }

    private boolean hasOnTvChoices() {
        if (choices.contains("columns") || choices.contains(Config.ROWS_BELOW_DOCK_KEY)
                || choices.contains("animations") || choices.contains("advanced_effects")
                || choices.contains(Config.WALLPAPER_CHOICE_KEY) || choices.contains(Config.DOCK_OPACITY_KEY)
                || choices.contains(Config.CLOCK_FORMAT_KEY) || choices.contains(OpenOnStart.KEY)) {
            return true;
        }
        for (String k : SECTION_KEYS) if (choices.contains(k)) return true;
        return false;
    }

    private void open(Intent intent) {
        try {
            startActivity(intent);
        } catch (ActivityNotFoundException | SecurityException e) {
            Toast.makeText(this, R.string.not_available, Toast.LENGTH_LONG).show();
        }
    }
}

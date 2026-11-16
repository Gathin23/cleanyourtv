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
    private TextView prayerCardChoice;
    private TextView prayerCalcMethodChoice;
    private TextView prayerMadhhabChoice;
    private TextView prayerOffsetChoice;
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
        // Mirror text alignment without globally opting the launcher into RTL. Numeric rows
        // still need explicit ordering in Android's no-supportsRtl compatibility mode.
        if (getResources().getBoolean(R.bool.rtl_menu_bar))
            findViewById(android.R.id.content).setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        if (getResources().getBoolean(R.bool.rtl_app_grid)) {
            reverseRow(columnChoices);
            reverseRow(rowChoices);
            reverseRow(dockChoices);
            reverseRow(clockChoices);
        }
        prayerCardChoice = findViewById(R.id.prayerCardChoice);
        prayerCardChoice.setOnClickListener(v -> showPrayerModePicker());
        prayerCalcMethodChoice = findViewById(R.id.prayerCalcMethodChoice);
        prayerCalcMethodChoice.setOnClickListener(v -> showPrayerMethodPicker());
        prayerMadhhabChoice = findViewById(R.id.prayerMadhhabChoice);
        prayerMadhhabChoice.setOnClickListener(v -> showPrayerMadhhabPicker());
        prayerOffsetChoice = findViewById(R.id.prayerOffsetChoice);
        prayerOffsetChoice.setOnClickListener(v -> showPrayerOffsetPicker());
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
            openOnStartChoice.setVisibility(View.VISIBLE);
            openOnStartChoice.setOnClickListener(v -> showOpenOnStartPicker());
        }
        followThemeChoice = findViewById(R.id.followThemeChoice);
        followThemeChoice.setOnClickListener(v -> {
            if (!hasOnTvChoices()) return;
            choices.edit().remove("columns").remove(Config.ROWS_BELOW_DOCK_KEY).remove("animations")
                    .remove("advanced_effects").remove(Config.WALLPAPER_CHOICE_KEY)
                    .remove(Config.DOCK_OPACITY_KEY).remove(Config.CLOCK_FORMAT_KEY).remove(OpenOnStart.KEY)
                    .remove("show_prayer_card").remove("prayer_dashboard_mode").remove("prayer_calc_method")
                    .remove("prayer_madhhab").remove("prayer_offset_minutes").commit();
            Config current = Config.load(this);
            columns = current.columns;
            rowsBelowDock = current.rowsBelowDock;
            dockOpacity = current.dockOpacity;
            clockFormat = current.clockFormat;
            animations = current.animations;
            advancedEffects = current.animations && current.advancedEffects;
            changed();
            refresh();
        });
        findViewById(R.id.defaultHomeChoice).setOnClickListener(v ->
                open(new Intent(this, HomeSettingsActivity.class)));
        findViewById(R.id.tvSettingsChoice).setOnClickListener(v ->
                open(SystemSettings.intent(this, Settings.ACTION_SETTINGS)));
        refresh();
        if (config.launcherSettingsButton) reorderChoice.requestFocus();
        else columnChoices[Math.max(0, Math.min(columns - 4, 3))].requestFocus();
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
        // A theme with a single wallpaper.jpg offers that picture too (Config maps the choice back to it).
        File single = dir == null ? null : new File(dir, Config.WALLPAPER_NAME);
        if (single != null && single.isFile()) images.add(0, single);
        String[] labels = new String[images.size() + 1];
        for (int i = 0; i < images.size(); i++) labels[i] = images.get(i).getName();
        labels[images.size()] = getString(R.string.wallpaper_none);
        String current = choices.getString(Config.WALLPAPER_CHOICE_KEY, null);
        int checked = "none".equals(current) ? images.size()
                : indexOf(images, current);
        new AlertDialog.Builder(this)
                .setTitle(R.string.wallpaper_label)
                .setSingleChoiceItems(labels, checked, (dialog, which) -> {
                    dialog.dismiss();
                    if (which == images.size()) {
                        choices.edit().putString(Config.WALLPAPER_CHOICE_KEY, "none").apply();
                    } else {
                        choices.edit().putString(Config.WALLPAPER_CHOICE_KEY,
                                images.get(which).getName()).apply();
                    }
                    changed();
                    Toast.makeText(this, R.string.wallpaper_applied, Toast.LENGTH_SHORT).show();
                    refresh();
                })
                .setNeutralButton(R.string.wallpaper_theme_default, (dialog, which) -> {
                    choices.edit().remove(Config.WALLPAPER_CHOICE_KEY).apply();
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

    /**
     * A choice was saved. Home rebuilds when it next resumes because the change count moved, whether these
     * settings are left with Back or with the remote's Home button (which cancels the activity result).
     */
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
        if (prayerCardChoice != null) {
            Config cfg = Config.load(this);
            boolean enabled = choices.getBoolean("show_prayer_card", cfg.showPrayerCard);
            String mode = choices.getString("prayer_dashboard_mode", cfg.prayerDashboardMode);
            String modeLabel = !enabled ? getString(R.string.prayer_mode_off)
                    : ("compact".equalsIgnoreCase(mode) ? getString(R.string.prayer_mode_compact)
                    : ("pill".equalsIgnoreCase(mode) ? getString(R.string.prayer_mode_pill)
                    : getString(R.string.prayer_mode_full)));
            prayerCardChoice.setText(getString(R.string.prayer_card_setting_label, modeLabel));

            if (prayerCalcMethodChoice != null) {
                prayerCalcMethodChoice.setVisibility(enabled ? View.VISIBLE : View.GONE);
                String method = choices.getString("prayer_calc_method", cfg.prayerCalcMethod);
                String methodLabel = "uk14".equalsIgnoreCase(method) ? getString(R.string.prayer_method_uk14)
                        : ("isna".equalsIgnoreCase(method) ? getString(R.string.prayer_method_isna)
                        : ("uk".equalsIgnoreCase(method) ? getString(R.string.prayer_method_uk)
                        : ("egypt".equalsIgnoreCase(method) ? getString(R.string.prayer_method_egypt)
                        : ("makkah".equalsIgnoreCase(method) ? getString(R.string.prayer_method_makkah)
                        : ("karachi".equalsIgnoreCase(method) ? getString(R.string.prayer_method_karachi)
                        : ("tehran".equalsIgnoreCase(method) ? getString(R.string.prayer_method_tehran)
                        : getString(R.string.prayer_method_mwl)))))));
                prayerCalcMethodChoice.setText(getString(R.string.prayer_calc_method_label, methodLabel));
            }
            if (prayerMadhhabChoice != null) {
                prayerMadhhabChoice.setVisibility(enabled ? View.VISIBLE : View.GONE);
                String madhhab = choices.getString("prayer_madhhab", cfg.prayerMadhhab);
                String madhhabLabel = "hanafi".equalsIgnoreCase(madhhab)
                        ? getString(R.string.prayer_madhhab_hanafi)
                        : getString(R.string.prayer_madhhab_shafi);
                prayerMadhhabChoice.setText(getString(R.string.prayer_madhhab_label, madhhabLabel));
            }
            if (prayerOffsetChoice != null) {
                prayerOffsetChoice.setVisibility(enabled ? View.VISIBLE : View.GONE);
                int offset = choices.getInt("prayer_offset_minutes", cfg.prayerOffsetMinutes);
                String offsetLabel = offset == 0 ? getString(R.string.prayer_offset_none)
                        : getString(R.string.prayer_offset_format, offset);
                prayerOffsetChoice.setText(getString(R.string.prayer_offset_label, offsetLabel));
            }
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
                        : getString(R.string.wallpaper_theme_default)));
        openOnStartChoice.setText(getString(R.string.open_on_start_state, openOnStartLabel()));
        followThemeChoice.setSelected(!hasOnTvChoices());
    }

    private void showPrayerModePicker() {
        Config config = Config.load(this);
        boolean enabled = choices.getBoolean("show_prayer_card", config.showPrayerCard);
        String mode = choices.getString("prayer_dashboard_mode", config.prayerDashboardMode);
        String[] labels = {
            getString(R.string.prayer_mode_off),
            getString(R.string.prayer_mode_full),
            getString(R.string.prayer_mode_compact),
            getString(R.string.prayer_mode_pill)
        };
        int current = !enabled ? 0 : ("compact".equalsIgnoreCase(mode) ? 2 : ("pill".equalsIgnoreCase(mode) ? 3 : 1));
        new AlertDialog.Builder(this)
                .setTitle(R.string.prayer_times)
                .setSingleChoiceItems(labels, current, (dialog, which) -> {
                    dialog.dismiss();
                    if (which == 0) {
                        choices.edit().putBoolean("show_prayer_card", false).apply();
                    } else if (which == 1) {
                        choices.edit().putBoolean("show_prayer_card", true)
                                .putString("prayer_dashboard_mode", "full").apply();
                    } else if (which == 2) {
                        choices.edit().putBoolean("show_prayer_card", true)
                                .putString("prayer_dashboard_mode", "compact").apply();
                    } else {
                        choices.edit().putBoolean("show_prayer_card", true)
                                .putString("prayer_dashboard_mode", "pill").apply();
                    }
                    changed();
                    refresh();
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private static final String[] CALC_METHODS = {"uk14", "mwl", "isna", "uk", "egypt", "makkah", "karachi", "tehran"};
    private void showPrayerMethodPicker() {
        Config config = Config.load(this);
        String currentMethod = choices.getString("prayer_calc_method", config.prayerCalcMethod);
        int checked = 0;
        for (int i = 0; i < CALC_METHODS.length; i++) {
            if (CALC_METHODS[i].equalsIgnoreCase(currentMethod)) {
                checked = i;
                break;
            }
        }
        String[] labels = {
            getString(R.string.prayer_method_uk14),
            getString(R.string.prayer_method_mwl),
            getString(R.string.prayer_method_isna),
            getString(R.string.prayer_method_uk),
            getString(R.string.prayer_method_egypt),
            getString(R.string.prayer_method_makkah),
            getString(R.string.prayer_method_karachi),
            getString(R.string.prayer_method_tehran)
        };
        new AlertDialog.Builder(this)
                .setTitle(R.string.prayer_calc_method_title)
                .setSingleChoiceItems(labels, checked, (dialog, which) -> {
                    dialog.dismiss();
                    choices.edit().putString("prayer_calc_method", CALC_METHODS[which]).apply();
                    changed();
                    refresh();
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void showPrayerMadhhabPicker() {
        Config config = Config.load(this);
        String current = choices.getString("prayer_madhhab", config.prayerMadhhab);
        int checked = "hanafi".equalsIgnoreCase(current) ? 1 : 0;
        String[] labels = {
            getString(R.string.prayer_madhhab_shafi),
            getString(R.string.prayer_madhhab_hanafi)
        };
        new AlertDialog.Builder(this)
                .setTitle(R.string.prayer_madhhab_title)
                .setSingleChoiceItems(labels, checked, (dialog, which) -> {
                    dialog.dismiss();
                    choices.edit().putString("prayer_madhhab", which == 1 ? "hanafi" : "shafi").apply();
                    changed();
                    refresh();
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private static final int[] OFFSETS = {-30, -20, -15, -10, -5, 0, 5, 10, 15, 20, 28, 30};
    private void showPrayerOffsetPicker() {
        Config config = Config.load(this);
        int currentOffset = choices.getInt("prayer_offset_minutes", config.prayerOffsetMinutes);
        int checked = 5;
        for (int i = 0; i < OFFSETS.length; i++) {
            if (OFFSETS[i] == currentOffset) {
                checked = i;
                break;
            }
        }
        String[] labels = new String[OFFSETS.length];
        for (int i = 0; i < OFFSETS.length; i++) {
            labels[i] = OFFSETS[i] == 0 ? getString(R.string.prayer_offset_none)
                    : getString(R.string.prayer_offset_format, OFFSETS[i]);
        }
        new AlertDialog.Builder(this)
                .setTitle(R.string.prayer_offset_title)
                .setSingleChoiceItems(labels, checked, (dialog, which) -> {
                    dialog.dismiss();
                    choices.edit().putInt("prayer_offset_minutes", OFFSETS[which]).apply();
                    changed();
                    refresh();
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private boolean hasOnTvChoices() {
        return choices.contains("columns") || choices.contains(Config.ROWS_BELOW_DOCK_KEY)
                || choices.contains("animations") || choices.contains("advanced_effects")
                || choices.contains(Config.WALLPAPER_CHOICE_KEY) || choices.contains(Config.DOCK_OPACITY_KEY)
                || choices.contains(Config.CLOCK_FORMAT_KEY) || choices.contains(OpenOnStart.KEY)
                || choices.contains("show_prayer_card") || choices.contains("prayer_dashboard_mode")
                || choices.contains("prayer_calc_method") || choices.contains("prayer_madhhab")
                || choices.contains("prayer_offset_minutes");
    }

    private void open(Intent intent) {
        try {
            startActivity(intent);
        } catch (ActivityNotFoundException | SecurityException e) {
            Toast.makeText(this, R.string.not_available, Toast.LENGTH_LONG).show();
        }
    }
}

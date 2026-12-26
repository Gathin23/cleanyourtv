package com.gathin.tvhome;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;

/** Standalone desktop settings page: where the top Settings button goes (TV maker settings,
 *  Android settings or the desktop quick menu), which vendor settings component to use, and the
 *  core desktop layout choices. Remote-friendly and persisted in Config.SETTINGS_NAME. */
public final class DesktopSettingsActivity extends Activity {
    private SharedPreferences choices;
    private final TextView[] columnChoices = new TextView[4];
    private final TextView[] dockChoices = new TextView[4];
    private final TextView[] clockChoices = new TextView[3];
    private static final int[] DOCK_OPACITIES = {100, 70, 50, 30};
    private static final String[] CLOCK_FORMATS = {"system", "12", "24"};
    private TextView targetChoice;
    private TextView vendorChoice;
    private TextView animationsChoice;
    private int columns;
    private int dockOpacity;
    private String clockFormat;
    private boolean animations;

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(LauncherLocale.wrap(base));
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_desktop_settings);
        choices = getSharedPreferences(Config.SETTINGS_NAME, MODE_PRIVATE);
        Config config = Config.load(this);
        columns = config.columns;
        dockOpacity = config.dockOpacity;
        clockFormat = config.clockFormat;
        animations = config.animations;

        int[] columnIds = {R.id.columns4, R.id.columns5, R.id.columns6, R.id.columns7};
        for (int i = 0; i < columnIds.length; i++) {
            final int value = i + 4;
            columnChoices[i] = findViewById(columnIds[i]);
            columnChoices[i].setOnClickListener(v -> {
                if (columns == value) return;
                columns = value;
                choices.edit().putInt("columns", value).apply();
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

        if (getResources().getBoolean(R.bool.rtl_menu_bar))
            findViewById(android.R.id.content).setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        if (getResources().getBoolean(R.bool.rtl_app_grid)) {
            reverseRow(columnChoices);
            reverseRow(dockChoices);
            reverseRow(clockChoices);
        }

        targetChoice = findViewById(R.id.settingsTargetChoice);
        targetChoice.setOnClickListener(v -> showTargetPicker());
        vendorChoice = findViewById(R.id.vendorComponentChoice);
        vendorChoice.setOnClickListener(v -> showVendorPicker());

        animationsChoice = findViewById(R.id.animationsChoice);
        animationsChoice.setOnClickListener(v -> {
            animations = !animations;
            choices.edit().putBoolean("animations", animations)
                    .putBoolean("advanced_effects", animations && config.advancedEffects).apply();
            changed();
            refresh();
        });

        findViewById(R.id.openLauncherSettingsChoice).setOnClickListener(v ->
                startActivity(new Intent(this, LauncherSettingsActivity.class)));
        findViewById(R.id.openSystemSettingsChoice).setOnClickListener(v -> {
            Intent target = SystemSettings.intent(this, Settings.ACTION_SETTINGS);
            try {
                startActivity(target);
            } catch (Exception ignored) {
                Toast.makeText(this, R.string.not_available, Toast.LENGTH_SHORT).show();
            }
        });
        refresh();
        targetChoice.requestFocus();
    }

    private void reverseRow(TextView[] views) {
        android.widget.LinearLayout row = (android.widget.LinearLayout) views[0].getParent();
        row.removeAllViews();
        for (int i = views.length - 1; i >= 0; i--) row.addView(views[i]);
    }

    private void showTargetPicker() {
        final String[] values = {SystemSettings.TARGET_VENDOR, SystemSettings.TARGET_NATIVE,
                SystemSettings.TARGET_PANEL};
        String[] labels = {getString(R.string.desktop_settings_vendor),
                getString(R.string.desktop_settings_native),
                getString(R.string.desktop_settings_panel)};
        int checked = -1;
        for (int i = 0; i < values.length; i++) if (values[i].equals(SystemSettings.target(this))) checked = i;
        new AlertDialog.Builder(this)
                .setTitle(R.string.desktop_settings_target)
                .setSingleChoiceItems(labels, checked, (dialog, which) -> {
                    SystemSettings.setTarget(this, values[which]);
                    dialog.dismiss();
                    refresh();
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void showVendorPicker() {
        final List<String> available = SystemSettings.availableVendorComponents(this);
        String custom = SystemSettings.customVendorComponent(this);
        java.util.List<String> labels = new java.util.ArrayList<>();
        for (String component : available) {
            labels.add(component.startsWith(custom) && !custom.isEmpty()
                    ? getString(R.string.desktop_settings_vendor_auto, component)
                    : component);
        }
        labels.add(getString(R.string.desktop_settings_vendor_custom));
        final String[] items = labels.toArray(new String[0]);
        new AlertDialog.Builder(this)
                .setTitle(R.string.desktop_settings_vendor_component)
                .setItems(items, (dialog, which) -> {
                    if (which < available.size()) {
                        SystemSettings.setCustomVendorComponent(this, "");
                    } else {
                        showCustomComponentDialog();
                    }
                    refresh();
                })
                .show();
    }

    private void showCustomComponentDialog() {
        EditText input = new EditText(this);
        input.setText(SystemSettings.customVendorComponent(this));
        input.setHint(R.string.desktop_settings_vendor_hint);
        input.setSingleLine(true);
        new AlertDialog.Builder(this)
                .setTitle(R.string.desktop_settings_vendor_custom)
                .setView(input)
                .setPositiveButton(android.R.string.ok, (dialog, which) -> {
                    String value = input.getText().toString().trim();
                    if (value.isEmpty()) {
                        SystemSettings.setCustomVendorComponent(this, "");
                        return;
                    }
                    ComponentName cn = ComponentName.unflattenFromString(value);
                    ActivityInfo info = null;
                    if (cn != null) {
                        try {
                            info = getPackageManager().getActivityInfo(cn, 0);
                        } catch (PackageManager.NameNotFoundException ignored) {
                        }
                    }
                    if (info == null || !info.exported) {
                        Toast.makeText(this, R.string.desktop_settings_invalid_component,
                                Toast.LENGTH_SHORT).show();
                        return;
                    }
                    SystemSettings.setCustomVendorComponent(this, cn.flattenToString());
                    refresh();
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void changed() {
        setResult(RESULT_OK);
        choices.edit().putLong(Config.SETTINGS_REVISION_KEY,
                choices.getLong(Config.SETTINGS_REVISION_KEY, 0) + 1).apply();
    }

    private void refresh() {
        String target = SystemSettings.target(this);
        int targetLabel = SystemSettings.TARGET_NATIVE.equals(target)
                ? R.string.desktop_settings_native
                : SystemSettings.TARGET_PANEL.equals(target)
                        ? R.string.desktop_settings_panel
                        : R.string.desktop_settings_vendor;
        targetChoice.setText(getString(R.string.desktop_settings_target) + ": " + getString(targetLabel));

        List<String> available = SystemSettings.availableVendorComponents(this);
        String custom = SystemSettings.customVendorComponent(this);
        String current = !custom.isEmpty() && available.contains(custom) ? custom
                : (available.isEmpty() ? null : available.get(0));
        String vendorText = current == null
                ? getString(R.string.desktop_settings_vendor_none)
                : getString(R.string.desktop_settings_vendor_auto, current);
        vendorChoice.setText(getString(R.string.desktop_settings_vendor_component) + ": " + vendorText);

        for (int i = 0; i < columnChoices.length; i++)
            columnChoices[i].setSelected(columns == i + 4);
        for (int i = 0; i < dockChoices.length; i++)
            dockChoices[i].setSelected(dockOpacity == DOCK_OPACITIES[i]);
        for (int i = 0; i < clockChoices.length; i++)
            clockChoices[i].setSelected(clockFormat.equals(CLOCK_FORMATS[i]));
        animationsChoice.setText(getString(R.string.desktop_settings_animations) + ": "
                + getString(animations ? R.string.desktop_settings_on : R.string.desktop_settings_off));
    }
}

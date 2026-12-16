package com.gathin.tvhome;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Remote-friendly settings owned by the launcher; system settings stay one row away. */
public final class LauncherSettingsActivity extends Activity {
    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(LauncherLocale.wrap(base));   // locale
    }

    static final String EXTRA_REORDER = "com.gathin.tvhome.extra.REORDER_FROM_SETTINGS";
    static final String EXTRA_PIN_VERIFIED = "com.gathin.tvhome.extra.PIN_VERIFIED";

    private static final int[] DOCK_OPACITIES = {100, 70, 50, 30};
    private static final String[] CLOCK_FORMATS = {"system", "12", "24"};
    private static final int[][] PIN_WINDOW_PRESETS = {
            {16 * 60, 17 * 60},
            {20 * 60, 21 * 60},
            {21 * 60, 22 * 60}
    };
    private static final int[] AUTO_LAUNCH_TIME_PRESETS = {19 * 60, 20 * 60, 21 * 60};

    private SharedPreferences choices;
    private Config config;
    private final TextView[] columnChoices = new TextView[4];
    private final TextView[] rowChoices = new TextView[4];
    private final TextView[] dockChoices = new TextView[DOCK_OPACITIES.length];
    private final TextView[] clockChoices = new TextView[CLOCK_FORMATS.length];
    private TextView wallpaperChoice;
    private TextView animationsChoice;
    private TextView advancedChoice;
    private TextView followThemeChoice;
    private TextView openOnStartChoice;

    private View pinLockToggleRow;
    private View pinLockWindowRow;
    private View pinChangeRow;
    private View lockedAppsRow;
    private View autoLaunchToggleRow;
    private View autoLaunchTimeRow;
    private View autoLaunchAppRow;
    private View singleAppModeRow;
    private View boostPillRow;
    private View boostNowRow;
    private View weatherCityRow;
    private View remoteHotkeysRow;

    private WeatherPicker weatherPicker;
    private Dialog activePinDialog;
    private boolean pinVerifiedForSession;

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
        config = Config.load(this);
        pinVerifiedForSession = state != null
                ? state.getBoolean(EXTRA_PIN_VERIFIED, false)
                : getIntent().getBooleanExtra(EXTRA_PIN_VERIFIED, false);
        weatherPicker = new WeatherPicker(this, this::applyProChange);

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

        bindProRows();

        followThemeChoice = findViewById(R.id.followThemeChoice);
        followThemeChoice.setOnClickListener(v -> {
            if (!hasOnTvChoices()) return;
            choices.edit().remove("columns").remove(Config.ROWS_BELOW_DOCK_KEY).remove("animations")
                    .remove("advanced_effects").remove(Config.WALLPAPER_CHOICE_KEY)
                    .remove(Config.DOCK_OPACITY_KEY).remove(Config.CLOCK_FORMAT_KEY).remove(OpenOnStart.KEY).commit();
            Config current = Config.load(this);
            config = current;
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

        if (requiresSettingsPin() && !pinVerifiedForSession) {
            verifyCurrentPin(R.string.pin_lock_settings_subtitle, () -> pinVerifiedForSession = true, this::finish);
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putBoolean(EXTRA_PIN_VERIFIED, pinVerifiedForSession);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (weatherPicker != null) weatherPicker.setActive(true);
        refreshProRows();
    }

    @Override
    protected void onPause() {
        super.onPause();
        HomeKeyService.capturingRemoteKey = false;
        if (weatherPicker != null) weatherPicker.setActive(false);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        HomeKeyService.capturingRemoteKey = false;
        if (weatherPicker != null) weatherPicker.destroy();
        dismissActivePinDialog();
    }

    private void bindProRows() {
        pinLockToggleRow = bindProRow(R.id.pinLockToggleRow, R.string.pro_pin_lock_title,
                v -> togglePinLock());
        pinLockWindowRow = bindProRow(R.id.pinLockWindowRow, R.string.pro_pin_window_title,
                v -> withProtectedAccess(this::showPinWindowPicker));
        pinChangeRow = bindProRow(R.id.pinChangeRow, R.string.pro_pin_change_title, v -> {
            String currentPin = ProPrefs.pinLockCode(this, config);
            verifyCurrentPin(R.string.pro_pin_enter_current,
                    () -> promptNewPinFlow(currentPin), null);
        });
        lockedAppsRow = bindProRow(R.id.lockedAppsRow, R.string.pro_locked_apps_title,
                v -> withProtectedAccess(this::showLockedAppsPicker));

        autoLaunchToggleRow = bindProRow(R.id.autoLaunchToggleRow, R.string.pro_auto_launch_title, v -> {
            ProPrefs.setAutoLaunchEnabled(this, !ProPrefs.isAutoLaunchEnabled(this, config));
            applyProChange();
        });
        autoLaunchTimeRow = bindProRow(R.id.autoLaunchTimeRow, R.string.pro_auto_launch_time_title,
                v -> showAutoLaunchTimePicker());
        autoLaunchAppRow = bindProRow(R.id.autoLaunchAppRow, R.string.pro_auto_launch_app_title,
                v -> showAutoLaunchAppPicker());

        singleAppModeRow = bindProRow(R.id.singleAppModeRow, R.string.pro_single_app_title, v -> {
            ProPrefs.setSingleAppMode(this, !ProPrefs.isSingleAppEnabled(this, config));
            applyProChange();
        });
        boostPillRow = bindProRow(R.id.boostPillRow, R.string.pro_boost_pill_title, v -> {
            ProPrefs.setBoostPillEnabled(this, !ProPrefs.isBoostPillEnabled(this, config));
            applyProChange();
        });
        boostNowRow = bindProRow(R.id.boostNowRow, R.string.pro_boost_now_title, v -> {
            RamBoost.boostAndToast(this, "");
            refreshProRows();
        });

        weatherCityRow = bindProRow(R.id.weatherCityRow, R.string.pro_weather_city_title, v -> {
            if (weatherPicker != null) {
                weatherPicker.show(WeatherClient.effectiveLocation(this, config));
            }
        });
        remoteHotkeysRow = bindProRow(R.id.remoteHotkeysRow, R.string.pro_hotkeys_title,
                v -> showRemoteHotkeysPicker());
    }

    private View bindProRow(int id, int titleRes, View.OnClickListener listener) {
        View row = findViewById(id);
        ((TextView) row.findViewById(R.id.proRowTitle)).setText(titleRes);
        row.setOnClickListener(listener);
        return row;
    }

    private void setProRowSummary(View row, CharSequence summary) {
        if (row == null) return;
        ((TextView) row.findViewById(R.id.proRowSummary)).setText(summary);
    }

    private boolean requiresSettingsPin() {
        return ProSettingsHelper.requiresSettingsPin(
                ProPrefs.isPinLockEnabled(this, config), ProPrefs.lockedApps(this));
    }

    private void withProtectedAccess(Runnable action) {
        if (requiresSettingsPin() && !pinVerifiedForSession) {
            verifyCurrentPin(R.string.pin_lock_settings_subtitle, () -> {
                pinVerifiedForSession = true;
                action.run();
            }, null);
            return;
        }
        action.run();
    }

    private void verifyCurrentPin(int subtitleRes, Runnable onVerified, Runnable onCancel) {
        dismissActivePinDialog();
        activePinDialog = PinLockOverlay.showDialogPrompt(
                this,
                PinLockOverlay.Mode.APP_LOCK,
                getString(R.string.pin_lock_app_title),
                getString(subtitleRes),
                ProPrefs.pinLockCode(this, config),
                () -> {
                    activePinDialog = null;
                    pinVerifiedForSession = true;
                    if (onVerified != null) onVerified.run();
                },
                () -> {
                    activePinDialog = null;
                    if (onCancel != null) onCancel.run();
                });
    }

    private void togglePinLock() {
        boolean currentlyEnabled = ProPrefs.isPinLockEnabled(this, config);
        if (currentlyEnabled) {
            verifyCurrentPin(R.string.pro_pin_disable_subtitle, () -> {
                ProPrefs.setPinLockEnabled(this, false);
                applyProChange();
            }, null);
        } else {
            ProPrefs.setPinLockEnabled(this, true);
            applyProChange();
        }
    }

    private void promptNewPinFlow(String verifiedCurrentPin) {
        dismissActivePinDialog();
        activePinDialog = PinLockOverlay.showNewPinPrompt(
                this,
                getString(R.string.pro_pin_enter_new_title),
                getString(R.string.pro_pin_enter_new_subtitle),
                newPin -> promptConfirmNewPin(verifiedCurrentPin, newPin),
                () -> activePinDialog = null);
    }

    private void promptConfirmNewPin(String verifiedCurrentPin, String newPin) {
        dismissActivePinDialog();
        activePinDialog = PinLockOverlay.showDialogPrompt(
                this,
                PinLockOverlay.Mode.APP_LOCK,
                getString(R.string.pro_pin_confirm_new_title),
                getString(R.string.pro_pin_confirm_new_subtitle),
                newPin,
                () -> {
                    activePinDialog = null;
                    applyValidatedPinChange(
                            ProPrefs.pinLockCode(this, config), verifiedCurrentPin, newPin, newPin);
                },
                () -> activePinDialog = null);
    }

    private void applyValidatedPinChange(
            String expectedCurrentPin, String enteredCurrentPin, String newPin, String confirmPin) {
        switch (ProSettingsHelper.validatePinChange(
                expectedCurrentPin, enteredCurrentPin, newPin, confirmPin)) {
            case NONE:
                ProPrefs.setPinLockCode(this, newPin);
                Toast.makeText(this, R.string.pro_pin_changed, Toast.LENGTH_SHORT).show();
                applyProChange();
                break;
            case INVALID_CURRENT:
            case INVALID_NEW:
            case MISMATCH:
                Toast.makeText(this, R.string.pin_lock_wrong, Toast.LENGTH_SHORT).show();
                break;
        }
    }

    private void dismissActivePinDialog() {
        if (activePinDialog != null) {
            try {
                if (activePinDialog.isShowing()) activePinDialog.dismiss();
            } catch (RuntimeException ignored) {
            }
            activePinDialog = null;
        }
    }

    private void showPinWindowPicker() {
        int currentStart = ProPrefs.pinLockStartMin(this, config);
        int currentEnd = ProPrefs.pinLockEndMin(this, config);
        String[] labels = new String[PIN_WINDOW_PRESETS.length + 1];
        int checked = PIN_WINDOW_PRESETS.length;
        for (int i = 0; i < PIN_WINDOW_PRESETS.length; i++) {
            int s = PIN_WINDOW_PRESETS[i][0];
            int e = PIN_WINDOW_PRESETS[i][1];
            labels[i] = ProSettingsHelper.formatTimeWindow(s, e);
            if (s == currentStart && e == currentEnd) checked = i;
        }
        labels[PIN_WINDOW_PRESETS.length] = getString(R.string.pro_custom_time_window);

        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(R.string.pro_pin_window_title)
                .setSingleChoiceItems(labels, checked, (dialog, which) -> {
                    dialog.dismiss();
                    if (which < PIN_WINDOW_PRESETS.length) {
                        ProPrefs.setPinLockWindow(
                                this, PIN_WINDOW_PRESETS[which][0], PIN_WINDOW_PRESETS[which][1]);
                        applyProChange();
                    } else {
                        showTimeWindowStepperDialog(currentStart, currentEnd);
                    }
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void showLockedAppsPicker() {
        List<ProSettingsHelper.AppOption> apps = queryLaunchableApps(null, true);
        if (apps.isEmpty()) {
            Toast.makeText(this, R.string.library_empty, Toast.LENGTH_SHORT).show();
            return;
        }
        Set<String> selected = new LinkedHashSet<>(ProPrefs.lockedApps(this));
        String[] labels = new String[apps.size()];
        boolean[] checked = new boolean[apps.size()];
        for (int i = 0; i < apps.size(); i++) {
            ProSettingsHelper.AppOption option = apps.get(i);
            labels[i] = option.label;
            checked[i] = selected.contains(option.packageName);
        }
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(R.string.pro_locked_apps_title)
                .setMultiChoiceItems(labels, checked, (dialog, which, isChecked) -> {
                    String pkg = apps.get(which).packageName;
                    if (isChecked) selected.add(pkg);
                    else selected.remove(pkg);
                })
                .setPositiveButton(android.R.string.ok, (dialog, which) -> {
                    ProPrefs.setLockedApps(this, selected);
                    applyProChange();
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void showAutoLaunchTimePicker() {
        int currentMin = ProPrefs.autoLaunchTimeMin(this, config);
        String[] labels = new String[AUTO_LAUNCH_TIME_PRESETS.length + 1];
        int checked = AUTO_LAUNCH_TIME_PRESETS.length;
        for (int i = 0; i < AUTO_LAUNCH_TIME_PRESETS.length; i++) {
            labels[i] = ProSettingsHelper.formatTimeOfDay(AUTO_LAUNCH_TIME_PRESETS[i]);
            if (AUTO_LAUNCH_TIME_PRESETS[i] == currentMin) checked = i;
        }
        labels[AUTO_LAUNCH_TIME_PRESETS.length] = getString(R.string.pro_custom_time);

        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(R.string.pro_auto_launch_time_title)
                .setSingleChoiceItems(labels, checked, (dialog, which) -> {
                    dialog.dismiss();
                    if (which < AUTO_LAUNCH_TIME_PRESETS.length) {
                        ProPrefs.setAutoLaunchTimeMin(this, AUTO_LAUNCH_TIME_PRESETS[which]);
                        applyProChange();
                    } else {
                        showSingleTimeStepperDialog(currentMin);
                    }
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void showAutoLaunchAppPicker() {
        List<ProSettingsHelper.AppOption> apps =
                queryLaunchableApps(ProSettingsHelper.MYTV_PACKAGE, true);
        if (apps.isEmpty()) {
            Toast.makeText(this, R.string.library_empty, Toast.LENGTH_SHORT).show();
            return;
        }
        String current = ProPrefs.autoLaunchPackage(this, config);
        String[] labels = new String[apps.size()];
        int checked = -1;
        for (int i = 0; i < apps.size(); i++) {
            ProSettingsHelper.AppOption option = apps.get(i);
            labels[i] = ProSettingsHelper.MYTV_PACKAGE.equals(option.packageName)
                    ? getString(R.string.pro_recommended_suffix, option.label)
                    : option.label;
            if (option.packageName.equals(current)) checked = i;
        }
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(R.string.pro_auto_launch_app_title)
                .setSingleChoiceItems(labels, checked, (dialog, which) -> {
                    dialog.dismiss();
                    ProPrefs.setAutoLaunchPackage(this, apps.get(which).packageName);
                    applyProChange();
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void showRemoteHotkeysPicker() {
        Map<String, String> userHotkeys = ProPrefs.hotkeyMap(this);
        List<String> keys = ProSettingsHelper.collectEditableHotkeyKeys(userHotkeys, config.appKeys);
        String[] rows = new String[keys.size() + 1];
        rows[0] = getString(R.string.pro_hotkey_capture_action);
        for (int i = 0; i < keys.size(); i++) {
            String key = keys.get(i);
            String target = ProSettingsHelper.resolveHotkeyTarget(key, userHotkeys, config.appKeys);
            rows[i + 1] = getString(R.string.pro_state_with_detail,
                    hotkeyFullName(key), hotkeyTargetLabel(target));
        }
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(R.string.pro_hotkeys_title)
                .setItems(rows, (dialog, which) -> {
                    if (which == 0) showRemoteKeyCaptureDialog();
                    else showHotkeyTargetPicker(keys.get(which - 1));
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void showRemoteKeyCaptureDialog() {
        final boolean[] captured = {false};
        HomeKeyService.capturingRemoteKey = true;
        AlertDialog dialog = new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(R.string.pro_hotkey_capture_title)
                .setMessage(R.string.pro_hotkey_capture_message)
                .setNegativeButton(android.R.string.cancel, (d, w) -> {
                    HomeKeyService.capturingRemoteKey = false;
                    showRemoteHotkeysPicker();
                })
                .setOnCancelListener(d -> {
                    HomeKeyService.capturingRemoteKey = false;
                    showRemoteHotkeysPicker();
                })
                .create();
        dialog.setOnDismissListener(d -> HomeKeyService.capturingRemoteKey = false);
        dialog.setOnKeyListener((d, keyCode, event) -> {
            if (event == null) return false;
            if (keyCode == KeyEvent.KEYCODE_BACK || keyCode == KeyEvent.KEYCODE_ESCAPE
                    || keyCode == KeyEvent.KEYCODE_DPAD_UP || keyCode == KeyEvent.KEYCODE_DPAD_DOWN
                    || keyCode == KeyEvent.KEYCODE_DPAD_LEFT || keyCode == KeyEvent.KEYCODE_DPAD_RIGHT
                    || keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER
                    || keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER || keyCode == KeyEvent.KEYCODE_HOME) {
                return false;
            }
            if (event.getAction() != KeyEvent.ACTION_DOWN) return true;
            if (event.getRepeatCount() > 0 || captured[0]) return true;
            int scanCode = event.getScanCode();
            if (!ProSettingsHelper.isCapturableRemoteKey(keyCode, scanCode)) {
                Toast.makeText(this, R.string.pro_hotkey_capture_unsupported, Toast.LENGTH_SHORT).show();
                return true;
            }
            String token = ProSettingsHelper.formatCapturedKeyToken(keyCode, scanCode);
            if (token.isEmpty()) return true;
            captured[0] = true;
            HomeKeyService.capturingRemoteKey = false;
            d.dismiss();
            showHotkeyTargetPicker(token);
            return true;
        });
        dialog.show();
    }

    private void showHotkeyTargetPicker(String keyName) {
        String current = ProSettingsHelper.resolveHotkeyTarget(
                keyName, ProPrefs.hotkeyMap(this), config.appKeys);
        List<String> targets = new ArrayList<>();
        List<String> labels = new ArrayList<>();

        for (String action : ProSettingsHelper.QUICK_HOTKEY_ACTIONS) {
            targets.add(action);
            labels.add(hotkeyTargetLabel(action));
        }
        for (ProSettingsHelper.AppOption app : queryLaunchableApps(ProSettingsHelper.MYTV_PACKAGE, true)) {
            targets.add(app.packageName);
            labels.add(app.label);
        }
        targets.add("");
        labels.add(getString(R.string.pro_hotkey_clear));

        int checked = targets.size() - 1;
        for (int i = 0; i < targets.size() - 1; i++) {
            if (targets.get(i).equals(current)) {
                checked = i;
                break;
            }
        }
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(hotkeyFullName(keyName))
                .setSingleChoiceItems(labels.toArray(new String[0]), checked, (dialog, which) -> {
                    dialog.dismiss();
                    ProPrefs.setHotkey(this, keyName, targets.get(which));
                    applyProChange();
                    showRemoteHotkeysPicker();
                })
                .setNegativeButton(android.R.string.cancel, (dialog, which) -> showRemoteHotkeysPicker())
                .show();
    }

    private void showSingleTimeStepperDialog(int initialMin) {
        float density = getResources().getDisplayMetrics().density;
        TimeStepper stepper = createTimeStepper(initialMin, null, density);
        LinearLayout container = new LinearLayout(this);
        container.setGravity(Gravity.CENTER);
        int pad = Math.round(20 * density);
        container.setPadding(pad, pad, pad, pad / 2);
        container.addView(stepper.root);

        AlertDialog dialog = new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(R.string.pro_auto_launch_time_title)
                .setView(container)
                .setPositiveButton(android.R.string.ok, (d, w) -> {
                    ProPrefs.setAutoLaunchTimeMin(this, stepper.minuteOfDay);
                    applyProChange();
                })
                .setNegativeButton(android.R.string.cancel, null)
                .create();
        dialog.show();
        stepper.firstFocus.requestFocus();
    }

    private void showTimeWindowStepperDialog(int initialStartMin, int initialEndMin) {
        float density = getResources().getDisplayMetrics().density;
        TimeStepper startStepper = createTimeStepper(initialStartMin, getString(R.string.pro_time_start), density);
        TimeStepper endStepper = createTimeStepper(initialEndMin, getString(R.string.pro_time_end), density);

        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.HORIZONTAL);
        container.setGravity(Gravity.CENTER);
        int pad = Math.round(20 * density);
        container.setPadding(pad, pad, pad, pad / 2);
        container.addView(startStepper.root);

        TextView arrow = new TextView(this);
        arrow.setText("→");
        arrow.setTextColor(Color.WHITE);
        arrow.setTextSize(22f);
        arrow.setPadding(Math.round(16 * density), 0, Math.round(16 * density), 0);
        container.addView(arrow);
        container.addView(endStepper.root);

        AlertDialog dialog = new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(R.string.pro_pin_window_title)
                .setView(container)
                .setPositiveButton(android.R.string.ok, null)
                .setNegativeButton(android.R.string.cancel, null)
                .create();
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            if (startStepper.minuteOfDay == endStepper.minuteOfDay) {
                Toast.makeText(this, R.string.pro_pin_window_invalid, Toast.LENGTH_SHORT).show();
                return;
            }
            dialog.dismiss();
            ProPrefs.setPinLockWindow(this, startStepper.minuteOfDay, endStepper.minuteOfDay);
            applyProChange();
        });
        startStepper.firstFocus.requestFocus();
    }

    private static final class TimeStepper {
        int minuteOfDay;
        final LinearLayout root;
        View firstFocus;

        TimeStepper(int minuteOfDay, LinearLayout root) {
            this.minuteOfDay = ProSettingsHelper.clampMinuteOfDay(minuteOfDay);
            this.root = root;
        }
    }

    private TimeStepper createTimeStepper(int initialMin, String label, float density) {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);

        if (label != null && !label.isEmpty()) {
            TextView header = new TextView(this);
            header.setText(label);
            header.setTextColor(0xFFACB8C1);
            header.setTextSize(15f);
            header.setGravity(Gravity.CENTER);
            header.setPadding(0, 0, 0, Math.round(8 * density));
            root.addView(header);
        }

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER);

        TextView hourValue = createStepperValueText();
        TextView minValue = createStepperValueText();
        TimeStepper stepper = new TimeStepper(initialMin, root);

        Runnable sync = () -> {
            hourValue.setText(String.format(java.util.Locale.US, "%02d", stepper.minuteOfDay / 60));
            minValue.setText(String.format(java.util.Locale.US, "%02d", stepper.minuteOfDay % 60));
        };
        sync.run();

        View hourUp = createStepperButton("▲", density, v -> {
            stepper.minuteOfDay = ProSettingsHelper.stepHour(stepper.minuteOfDay, 1);
            sync.run();
        });
        View hourDown = createStepperButton("▼", density, v -> {
            stepper.minuteOfDay = ProSettingsHelper.stepHour(stepper.minuteOfDay, -1);
            sync.run();
        });
        View minUp = createStepperButton("▲", density, v -> {
            stepper.minuteOfDay = ProSettingsHelper.stepMinute(stepper.minuteOfDay, 5);
            sync.run();
        });
        View minDown = createStepperButton("▼", density, v -> {
            stepper.minuteOfDay = ProSettingsHelper.stepMinute(stepper.minuteOfDay, -5);
            sync.run();
        });

        row.addView(buildStepperColumn(hourUp, hourValue, hourDown));

        TextView colon = new TextView(this);
        colon.setText(":");
        colon.setTextColor(Color.WHITE);
        colon.setTextSize(24f);
        colon.setTypeface(Typeface.DEFAULT_BOLD);
        colon.setPadding(Math.round(8 * density), 0, Math.round(8 * density), 0);
        row.addView(colon);

        row.addView(buildStepperColumn(minUp, minValue, minDown));
        root.addView(row);
        stepper.firstFocus = hourUp;
        return stepper;
    }

    private LinearLayout buildStepperColumn(View up, TextView value, View down) {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER);
        col.addView(up);
        col.addView(value);
        col.addView(down);
        return col;
    }

    private TextView createStepperValueText() {
        TextView tv = new TextView(this);
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(26f);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(0, 6, 0, 6);
        return tv;
    }

    private TextView createStepperButton(String symbol, float density, View.OnClickListener onClick) {
        TextView btn = new TextView(this);
        btn.setText(symbol);
        btn.setTextColor(Color.WHITE);
        btn.setTextSize(16f);
        btn.setTypeface(Typeface.DEFAULT_BOLD);
        btn.setGravity(Gravity.CENTER);
        btn.setBackgroundResource(R.drawable.settings_choice_bg);
        btn.setFocusable(true);
        btn.setClickable(true);
        btn.setLayoutParams(new LinearLayout.LayoutParams(
                Math.round(58 * density), Math.round(42 * density)));
        btn.setOnClickListener(onClick);
        return btn;
    }

    private void reverseRow(TextView[] views) {
        LinearLayout row = (LinearLayout) views[0].getParent();
        row.removeAllViews();
        for (int i = views.length - 1; i >= 0; i--) row.addView(views[i]);
    }

    private void showWallpaperPicker() {
        File dir = Config.dir(this);
        List<File> images = new ArrayList<>(WallpaperRotation.images(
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
        List<ProSettingsHelper.AppOption> apps = queryLaunchableApps(null, false);
        String[] labels = new String[apps.size() + 1];
        labels[0] = getString(R.string.off);
        String current = choices.getString(OpenOnStart.KEY, "");
        int checked = 0;
        for (int i = 0; i < apps.size(); i++) {
            labels[i + 1] = apps.get(i).label;
            if (apps.get(i).packageName.equals(current)) checked = i + 1;
        }
        new AlertDialog.Builder(this)
                .setTitle(R.string.open_on_start_label)
                .setSingleChoiceItems(labels, checked, (dialog, which) -> {
                    dialog.dismiss();
                    if (which == 0) choices.edit().remove(OpenOnStart.KEY).apply();
                    else {
                        OpenOnStart.skipThisBoot(this);
                        choices.edit().putString(OpenOnStart.KEY, apps.get(which - 1).packageName).apply();
                    }
                    refresh();
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private List<ProSettingsHelper.AppOption> queryLaunchableApps(
            String preferredPkg, boolean includePhoneLauncher) {
        PackageManager pm = getPackageManager();
        List<ProSettingsHelper.AppOption> raw = new ArrayList<>();
        String[] categories = includePhoneLauncher
                ? new String[]{Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER}
                : new String[]{Intent.CATEGORY_LEANBACK_LAUNCHER};
        for (String category : categories) {
            Intent query = new Intent(Intent.ACTION_MAIN).addCategory(category);
            for (ResolveInfo r : pm.queryIntentActivities(query, 0)) {
                if (r.activityInfo == null) continue;
                String pkg = r.activityInfo.packageName;
                CharSequence label = r.loadLabel(pm);
                raw.add(new ProSettingsHelper.AppOption(label != null ? label.toString() : pkg, pkg));
            }
        }
        return ProSettingsHelper.sortAppOptions(raw, getPackageName(), preferredPkg);
    }

    /** The picked app's name, its package when it is gone, or Off. */
    private String openOnStartLabel() {
        String pkg = choices.getString(OpenOnStart.KEY, "");
        if (pkg.isEmpty()) return getString(R.string.off);
        return resolveAppLabel(pkg);
    }

    private String resolveAppLabel(String pkg) {
        if (pkg == null || pkg.isEmpty()) return getString(R.string.pro_none);
        return PinLockOverlay.resolveAppLabel(this, pkg);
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

    private void applyProChange() {
        changed();
        ProAlarmReceiver.scheduleAll(this);
        sendBroadcast(new Intent(HomeKeyService.ACTION_RELOAD_PRO).setPackage(getPackageName()));
        refreshProRows();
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
        refreshProRows();
    }

    private void refreshProRows() {
        if (pinLockToggleRow == null) return;
        boolean pinEnabled = ProPrefs.isPinLockEnabled(this, config);
        String windowText = ProSettingsHelper.formatTimeWindow(
                ProPrefs.pinLockStartMin(this, config), ProPrefs.pinLockEndMin(this, config));
        setProRowSummary(pinLockToggleRow, pinEnabled
                ? getString(R.string.pro_state_with_detail, getString(R.string.on), windowText)
                : getString(R.string.off));
        setProRowSummary(pinLockWindowRow, windowText);
        setProRowSummary(pinChangeRow, "••••");
        setProRowSummary(lockedAppsRow, summarizeLockedApps(ProPrefs.lockedApps(this)));

        boolean autoEnabled = ProPrefs.isAutoLaunchEnabled(this, config);
        String autoTimeText = ProSettingsHelper.formatTimeOfDay(ProPrefs.autoLaunchTimeMin(this, config));
        String autoPkg = ProPrefs.autoLaunchPackage(this, config);
        setProRowSummary(autoLaunchToggleRow, autoEnabled
                ? getString(R.string.pro_state_with_detail, getString(R.string.on), autoTimeText)
                : getString(R.string.off));
        setProRowSummary(autoLaunchTimeRow, autoTimeText);
        setProRowSummary(autoLaunchAppRow, resolveAppLabel(autoPkg));

        setProRowSummary(singleAppModeRow,
                getString(ProPrefs.isSingleAppEnabled(this, config) ? R.string.on : R.string.off));
        setProRowSummary(boostPillRow,
                getString(ProPrefs.isBoostPillEnabled(this, config) ? R.string.on : R.string.off));
        long freeMb = MemInfo.availableMb();
        setProRowSummary(boostNowRow, freeMb >= 0
                ? getString(R.string.quick_boost_subtitle, freeMb)
                : getString(R.string.quick_boost_hint));

        setProRowSummary(weatherCityRow, WeatherClient.effectiveLocation(this, config).city);
        setProRowSummary(remoteHotkeysRow, summarizeHotkeys());
    }

    private String summarizeLockedApps(Set<String> locked) {
        if (locked == null || locked.isEmpty()) return getString(R.string.pro_none);
        if (locked.size() <= 2) {
            StringBuilder sb = new StringBuilder();
            for (String pkg : locked) {
                if (sb.length() > 0) sb.append(", ");
                sb.append(resolveAppLabel(pkg));
            }
            return sb.toString();
        }
        return getResources().getQuantityString(R.plurals.library_app_count, locked.size(), locked.size());
    }

    private String summarizeHotkeys() {
        Map<String, String> userHotkeys = ProPrefs.hotkeyMap(this);
        List<String> keys = ProSettingsHelper.collectEditableHotkeyKeys(userHotkeys, config.appKeys);
        StringBuilder sb = new StringBuilder();
        int shown = 0;
        int totalActive = 0;
        for (String key : keys) {
            String target = ProSettingsHelper.resolveHotkeyTarget(key, userHotkeys, config.appKeys);
            if (target.isEmpty()) continue;
            totalActive++;
            if (shown >= 3) continue;
            if (sb.length() > 0) sb.append(" · ");
            sb.append(getString(R.string.pro_hotkey_row_format,
                    hotkeyShortName(key), hotkeyTargetLabel(target)));
            shown++;
        }
        if (totalActive > shown) sb.append(" (+").append(totalActive - shown).append(')');
        return sb.length() > 0 ? sb.toString() : getString(R.string.pro_hotkey_default);
    }

    private String hotkeyFullName(String key) {
        switch (key) {
            case "KEYCODE_PROG_RED": return getString(R.string.pro_hotkey_red);
            case "KEYCODE_PROG_GREEN": return getString(R.string.pro_hotkey_green);
            case "KEYCODE_PROG_YELLOW": return getString(R.string.pro_hotkey_yellow);
            case "KEYCODE_PROG_BLUE": return getString(R.string.pro_hotkey_blue);
            default: return ProSettingsHelper.hotkeyDisplayLabel(key);
        }
    }

    private String hotkeyShortName(String key) {
        switch (key) {
            case "KEYCODE_PROG_RED": return getString(R.string.pro_hotkey_red_short);
            case "KEYCODE_PROG_GREEN": return getString(R.string.pro_hotkey_green_short);
            case "KEYCODE_PROG_YELLOW": return getString(R.string.pro_hotkey_yellow_short);
            case "KEYCODE_PROG_BLUE": return getString(R.string.pro_hotkey_blue_short);
            default: return ProSettingsHelper.hotkeyDisplayLabel(key);
        }
    }

    private String hotkeyTargetLabel(String target) {
        if (target == null || target.isEmpty()) return getString(R.string.pro_hotkey_default);
        switch (target) {
            case "vn.mytvnet.b2cott": return getString(R.string.pro_hotkey_target_mytv);
            case "com.antigem.ch.htv7": return getString(R.string.pro_hotkey_target_htv7);
            case "com.antigem.ch.thvl1": return getString(R.string.pro_hotkey_target_thvl1);
            case "com.google.android.youtube.tv": return getString(R.string.pro_hotkey_target_youtube);
            case "com.tcl.browser": return getString(R.string.pro_hotkey_target_browser);
            case "com.netflix.ninja": return getString(R.string.pro_hotkey_target_netflix);
            case "net.fptplay.ottbox": return getString(R.string.pro_hotkey_target_fpt);
            case "boost": return getString(R.string.pro_hotkey_target_boost);
            case "com.gathin.tvhome/.QuickSettingsActivity":
                return getString(R.string.pro_hotkey_target_quick_settings);
            case "sleep": return getString(R.string.pro_hotkey_target_sleep);
            case "home": return getString(R.string.pro_hotkey_target_home);
            case "screensaver": return getString(R.string.pro_hotkey_target_screensaver);
            case "settings": return getString(R.string.pro_hotkey_target_settings);
            case "ignore": return getString(R.string.pro_hotkey_target_ignore);
            default: return resolveAppLabel(target);
        }
    }

    private boolean hasOnTvChoices() {
        return choices.contains("columns") || choices.contains(Config.ROWS_BELOW_DOCK_KEY)
                || choices.contains("animations") || choices.contains("advanced_effects")
                || choices.contains(Config.WALLPAPER_CHOICE_KEY) || choices.contains(Config.DOCK_OPACITY_KEY)
                || choices.contains(Config.CLOCK_FORMAT_KEY) || choices.contains(OpenOnStart.KEY);
    }

    private void open(Intent intent) {
        try {
            startActivity(intent);
        } catch (ActivityNotFoundException | SecurityException e) {
            Toast.makeText(this, R.string.not_available, Toast.LENGTH_LONG).show();
        }
    }
}

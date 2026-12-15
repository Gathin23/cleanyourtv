package com.gathin.tvhome;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Shared weather preset & Open-Meteo city search picker used by {@link WeatherActivity} and
 * {@link LauncherSettingsActivity}.
 */
final class WeatherPicker {

    private final Activity activity;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Runnable onLocationChanged;
    private ExecutorService io;
    private boolean active = true;
    private int searchId;

    WeatherPicker(Activity activity, Runnable onLocationChanged) {
        this.activity = activity;
        this.onLocationChanged = onLocationChanged;
    }

    void setActive(boolean active) {
        this.active = active;
        if (!active) searchId++;
    }

    void destroy() {
        setActive(false);
        if (io != null) {
            io.shutdownNow();
            io = null;
        }
    }

    void show(WeatherClient.Location location) {
        List<String> labels = new ArrayList<>();
        labels.add(activity.getString(R.string.weather_search_other_city));
        for (WeatherClient.Place p : WeatherClient.PRESET_CITIES) {
            labels.add(p.name);
        }
        boolean hasCustom = location != null && location.custom;
        if (hasCustom) {
            labels.add(activity.getString(R.string.weather_use_theme_city));
        }
        new AlertDialog.Builder(activity, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(R.string.weather_pick_title)
                .setItems(labels.toArray(new CharSequence[0]), (d, which) -> {
                    if (which == 0) {
                        pickCityBySearch();
                    } else if (hasCustom && which == labels.size() - 1) {
                        WeatherClient.clearCustomLocation(activity);
                        notifyChanged();
                    } else {
                        WeatherClient.saveCustomLocation(activity, WeatherClient.PRESET_CITIES[which - 1]);
                        notifyChanged();
                    }
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void pickCityBySearch() {
        searchId++;
        EditText input = new EditText(activity);
        input.setSingleLine(true);
        input.setHint(R.string.weather_pick_hint);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        input.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        int pad = Math.round(24 * activity.getResources().getDisplayMetrics().density);
        LinearLayout box = new LinearLayout(activity);
        box.setPadding(pad, pad / 2, pad, 0);
        box.addView(input, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        AlertDialog dialog = new AlertDialog.Builder(activity, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(R.string.weather_pick_title)
                .setView(box)
                .setPositiveButton(R.string.weather_pick_search, (d, w) -> searchCity(input.getText().toString()))
                .setNegativeButton(android.R.string.cancel, null)
                .create();
        input.setOnEditorActionListener((v, action, event) -> {
            if (action != EditorInfo.IME_ACTION_SEARCH) return false;
            dialog.dismiss();
            searchCity(input.getText().toString());
            return true;
        });
        dialog.show();
        input.requestFocus();
    }

    private void searchCity(String typed) {
        if (!active || activity.isFinishing() || activity.isDestroyed()) return;
        final int search = ++searchId;
        if (typed.trim().isEmpty()) {
            pickCityBySearch();
            return;
        }
        Locale locale = activity.getResources().getConfiguration().getLocales().get(0);
        executor().execute(() -> {
            List<WeatherClient.Place> found;
            try {
                found = WeatherClient.search(typed, locale);
            } catch (Exception e) {
                found = null;
            }
            final List<WeatherClient.Place> places = found;
            main.post(() -> {
                if (activity.isDestroyed() || activity.isFinishing() || !active || search != searchId) {
                    return;
                }
                if (places == null) {
                    Toast.makeText(activity, R.string.weather_offline_short, Toast.LENGTH_LONG).show();
                } else if (places.isEmpty()) {
                    Toast.makeText(activity, activity.getString(R.string.weather_pick_none, typed.trim()),
                            Toast.LENGTH_LONG).show();
                    pickCityBySearch();
                } else {
                    choosePlace(places);
                }
            });
        });
    }

    private void choosePlace(List<WeatherClient.Place> places) {
        CharSequence[] rows = new CharSequence[places.size()];
        for (int i = 0; i < rows.length; i++) {
            WeatherClient.Place p = places.get(i);
            rows[i] = p.detail.isEmpty() ? p.name : p.name + " · " + p.detail;
        }
        new AlertDialog.Builder(activity, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(R.string.weather_pick_title)
                .setItems(rows, (d, which) -> {
                    WeatherClient.saveCustomLocation(activity, places.get(which));
                    notifyChanged();
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private ExecutorService executor() {
        if (io == null || io.isShutdown()) {
            io = Executors.newSingleThreadExecutor();
        }
        return io;
    }

    private void notifyChanged() {
        if (onLocationChanged != null) onLocationChanged.run();
    }
}

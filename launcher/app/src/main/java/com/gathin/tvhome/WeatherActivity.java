package com.gathin.tvhome;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.text.format.DateFormat;
import android.view.LayoutInflater;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Full-screen weather detail page opened from Home's Weather badge: current conditions, US AQI, and
 * 3-to-7-day forecast from Open-Meteo, plus quick city switching and display options.
 */
public final class WeatherActivity extends Activity {
    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(LauncherLocale.wrap(base));
    }

    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Runnable tick = () -> refresh(false);

    private Config config;
    private WeatherClient.Location location;
    private WeatherClient.Options options;
    private WeatherClient.Report lastReport;
    private View root;
    private View content;
    private TextView message;
    private boolean resumed;
    private boolean shown;
    private int requestId;
    private int searchId;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_weather);
        config = Config.load(this);
        location = WeatherClient.effectiveLocation(this, config);
        options = WeatherClient.readOptions(this);

        root = findViewById(R.id.weatherRoot);
        content = findViewById(R.id.weatherContent);
        message = findViewById(R.id.weatherMessage);

        View btnCity = findViewById(R.id.btnWeatherCity);
        View btnRefresh = findViewById(R.id.btnWeatherRefresh);
        View btnSettings = findViewById(R.id.btnWeatherSettings);

        btnCity.setOnClickListener(v -> showCityMenu());
        btnRefresh.setOnClickListener(v -> refresh(true));
        btnSettings.setOnClickListener(v -> showSettings());
        btnCity.requestFocus();

        WeatherClient.Report cached = WeatherClient.readCached(
                this, location.latitude, location.longitude, System.currentTimeMillis());
        if (cached != null) show(cached);
    }

    @Override
    protected void onResume() {
        super.onResume();
        resumed = true;
        refresh(false);
    }

    @Override
    protected void onPause() {
        super.onPause();
        resumed = false;
        requestId++;
        searchId++;
        main.removeCallbacks(tick);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        io.shutdownNow();
    }

    private void refresh(boolean forceToast) {
        main.removeCallbacks(tick);
        if (!resumed) return;
        final int request = ++requestId;
        final double lat = location.latitude;
        final double lon = location.longitude;
        final int days = options.forecastDays;
        if (!shown) {
            message.setText(R.string.weather_loading);
            message.setVisibility(View.VISIBLE);
        }
        io.execute(() -> {
            WeatherClient.Report fetched;
            try {
                fetched = WeatherClient.fetch(lat, lon, Math.max(days, WeatherClient.MAX_DAYS));
                WeatherClient.saveCached(WeatherActivity.this, lat, lon, fetched);
            } catch (Exception e) {
                fetched = null;
            }
            final WeatherClient.Report result = fetched;
            main.post(() -> {
                if (isDestroyed() || !resumed || request != requestId) return;
                if (result != null) {
                    show(result);
                } else {
                    if (!shown) {
                        message.setText(R.string.weather_offline);
                        message.setVisibility(View.VISIBLE);
                    } else if (forceToast) {
                        Toast.makeText(WeatherActivity.this, R.string.weather_offline_short, Toast.LENGTH_SHORT).show();
                    }
                }
                main.postDelayed(tick, result != null ? WeatherClient.REFRESH_MS : WeatherClient.RETRY_MS);
            });
        });
    }

    private void show(WeatherClient.Report r) {
        shown = true;
        lastReport = r;
        root.setBackground(WeatherClient.backdrop(r.code, r.day));
        ((TextView) findViewById(R.id.weatherPlace)).setText(location.city);
        ((ImageView) findViewById(R.id.weatherIcon)).setImageResource(WeatherClient.iconRes(r.code, r.day));
        ((TextView) findViewById(R.id.weatherTemp)).setText(
                WeatherClient.degrees(r.tempC, options.fahrenheit) + "°");
        ((TextView) findViewById(R.id.weatherSky)).setText(WeatherClient.skyRes(r.code, r.day));

        StringBuilder feels = new StringBuilder();
        feels.append(getString(R.string.weather_feels_like,
                WeatherClient.degrees(r.feelsC, options.fahrenheit)));
        if (options.showHumidity) {
            feels.append(" · ").append(getString(R.string.weather_humidity, r.humidity));
        }
        if (options.showWind) {
            feels.append(" · ").append(options.fahrenheit
                    ? getString(R.string.weather_wind_mph, WeatherClient.mph(r.windKmh))
                    : getString(R.string.weather_wind, r.windKmh));
        }
        ((TextView) findViewById(R.id.weatherFeels)).setText(feels);

        TextView air = findViewById(R.id.weatherAqi);
        if (r.aqi >= 0) {
            air.setText(getString(R.string.weather_aqi_line, r.aqi, getString(WeatherClient.aqiLabelRes(r.aqi))));
            air.setTextColor(WeatherClient.aqiTextColour(r.aqi));
            GradientDrawable pill = new GradientDrawable();
            pill.setColor(WeatherClient.aqiColour(r.aqi));
            pill.setCornerRadius(100 * getResources().getDisplayMetrics().density);
            air.setBackground(pill);
            air.setVisibility(View.VISIBLE);
        } else {
            air.setVisibility(View.GONE);
        }

        LinearLayout days = findViewById(R.id.weatherDays);
        days.removeAllViews();
        LayoutInflater inflater = getLayoutInflater();
        int count = Math.min(options.forecastDays, r.days.size());
        boolean compact = count > 4;
        int gap = Math.round((compact ? 10 : 14) * getResources().getDisplayMetrics().density);
        Locale locale = getResources().getConfiguration().getLocales().get(0);
        for (int i = 0; i < count; i++) {
            WeatherClient.Day d = r.days.get(i);
            View card = inflater.inflate(R.layout.item_weather_day, days, false);
            ((TextView) card.findViewById(R.id.dayName)).setText(d.date.getDayOfWeek()
                    .getDisplayName(compact ? TextStyle.SHORT : TextStyle.FULL, locale));
            ((ImageView) card.findViewById(R.id.dayIcon)).setImageResource(WeatherClient.iconRes(d.code, true));
            ((TextView) card.findViewById(R.id.daySky)).setText(WeatherClient.skyRes(d.code, true));
            ((TextView) card.findViewById(R.id.dayTemps)).setText(getString(R.string.weather_high_low,
                    WeatherClient.degrees(d.maxC, options.fahrenheit),
                    WeatherClient.degrees(d.minC, options.fahrenheit)));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            lp.setMarginEnd(i < count - 1 ? gap : 0);
            card.setLayoutParams(lp);
            days.addView(card);
        }

        String updatedTime = DateFormat.getTimeFormat(this).format(new Date(r.fetchedAtMs));
        ((TextView) findViewById(R.id.weatherUpdated)).setText(
                getString(R.string.weather_updated, updatedTime));
        message.setVisibility(View.GONE);
        content.setVisibility(View.VISIBLE);
    }

    private void showCityMenu() {
        List<String> labels = new ArrayList<>();
        labels.add(getString(R.string.weather_search_other_city));
        for (WeatherClient.Place p : WeatherClient.PRESET_CITIES) {
            labels.add(p.name);
        }
        if (location.custom) {
            labels.add(getString(R.string.weather_use_theme_city));
        }
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(R.string.weather_pick_title)
                .setItems(labels.toArray(new CharSequence[0]), (d, which) -> {
                    if (which == 0) {
                        pickCityBySearch();
                    } else if (location.custom && which == labels.size() - 1) {
                        WeatherClient.clearCustomLocation(this);
                        applyNewLocation();
                    } else {
                        WeatherClient.saveCustomLocation(this, WeatherClient.PRESET_CITIES[which - 1]);
                        applyNewLocation();
                    }
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void pickCityBySearch() {
        searchId++;
        EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setHint(R.string.weather_pick_hint);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        input.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        int pad = Math.round(24 * getResources().getDisplayMetrics().density);
        LinearLayout box = new LinearLayout(this);
        box.setPadding(pad, pad / 2, pad, 0);
        box.addView(input, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        AlertDialog dialog = new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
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
        if (!resumed) return;
        final int search = ++searchId;
        if (typed.trim().isEmpty()) {
            pickCityBySearch();
            return;
        }
        Locale locale = getResources().getConfiguration().getLocales().get(0);
        io.execute(() -> {
            List<WeatherClient.Place> found;
            try {
                found = WeatherClient.search(typed, locale);
            } catch (Exception e) {
                found = null;
            }
            final List<WeatherClient.Place> places = found;
            main.post(() -> {
                if (isDestroyed() || !resumed || search != searchId) return;
                if (places == null) {
                    Toast.makeText(this, R.string.weather_offline_short, Toast.LENGTH_LONG).show();
                } else if (places.isEmpty()) {
                    Toast.makeText(this, getString(R.string.weather_pick_none, typed.trim()), Toast.LENGTH_LONG).show();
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
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(R.string.weather_pick_title)
                .setItems(rows, (d, which) -> {
                    WeatherClient.saveCustomLocation(this, places.get(which));
                    applyNewLocation();
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void applyNewLocation() {
        location = WeatherClient.effectiveLocation(this, config);
        lastReport = null;
        shown = false;
        content.setVisibility(View.INVISIBLE);
        message.setVisibility(View.VISIBLE);
        message.setText(R.string.weather_loading);
        refresh(false);
    }

    private String[] optionRows() {
        return new String[]{
                getString(R.string.weather_setting_value, getString(R.string.weather_setting_units),
                        getString(options.fahrenheit ? R.string.weather_unit_f : R.string.weather_unit_c)),
                getString(R.string.weather_setting_value, getString(R.string.weather_setting_days),
                        dayCount(options.forecastDays)),
                getString(R.string.weather_setting_value, getString(R.string.weather_setting_humidity),
                        getString(options.showHumidity ? R.string.on : R.string.off)),
                getString(R.string.weather_setting_value, getString(R.string.weather_setting_wind),
                        getString(options.showWind ? R.string.on : R.string.off)),
                getString(R.string.weather_setting_reset)
        };
    }

    private String dayCount(int days) {
        return getResources().getQuantityString(R.plurals.weather_day_count, days, days);
    }

    private void showSettings() {
        ArrayAdapter<String> rows = new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, new ArrayList<>());
        rows.addAll(optionRows());
        AlertDialog dialog = new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(R.string.weather_settings)
                .setAdapter(rows, null)
                .setNegativeButton(R.string.weather_settings_done, null)
                .create();
        Runnable changed = () -> {
            options = WeatherClient.readOptions(this);
            rows.setNotifyOnChange(false);
            rows.clear();
            rows.addAll(optionRows());
            rows.notifyDataSetChanged();
            if (lastReport != null) show(lastReport);
        };
        dialog.show();
        dialog.getListView().setOnItemClickListener((parent, view, position, id) -> {
            if (position == 0) {
                new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                        .setTitle(R.string.weather_setting_units)
                        .setSingleChoiceItems(new String[]{
                                        getString(R.string.weather_unit_c),
                                        getString(R.string.weather_unit_f)},
                                options.fahrenheit ? 1 : 0, (picker, which) -> {
                                    WeatherClient.saveFahrenheit(this, which == 1);
                                    changed.run();
                                    picker.dismiss();
                                })
                        .setNegativeButton(android.R.string.cancel, null)
                        .show();
            } else if (position == 1) {
                String[] choices = new String[WeatherClient.MAX_DAYS - WeatherClient.MIN_DAYS + 1];
                for (int i = 0; i < choices.length; i++) {
                    choices[i] = dayCount(i + WeatherClient.MIN_DAYS);
                }
                new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                        .setTitle(R.string.weather_setting_days)
                        .setSingleChoiceItems(choices, options.forecastDays - WeatherClient.MIN_DAYS, (picker, which) -> {
                            WeatherClient.saveForecastDays(this, which + WeatherClient.MIN_DAYS);
                            changed.run();
                            picker.dismiss();
                        })
                        .setNegativeButton(android.R.string.cancel, null)
                        .show();
            } else if (position == 2) {
                WeatherClient.saveShowHumidity(this, !options.showHumidity);
                changed.run();
            } else if (position == 3) {
                WeatherClient.saveShowWind(this, !options.showWind);
                changed.run();
            } else if (position == 4) {
                WeatherClient.resetOptions(this);
                changed.run();
            }
        });
        dialog.getListView().requestFocus();
        dialog.getListView().setSelection(0);
    }
}

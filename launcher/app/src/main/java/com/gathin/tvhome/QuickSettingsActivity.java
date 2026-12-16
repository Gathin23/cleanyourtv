package com.gathin.tvhome;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

/**
 * The panel the remote's Settings button opens when {@code settings_key_panel} is on (HomeKeyService):
 * a few glass rows under the Settings pill, over Home or whatever app is playing. Translucent and in a
 * task of its own, so the app behind keeps running and Back returns to it. Pressing Settings again
 * closes the panel.
 */
public final class QuickSettingsActivity extends Activity {
    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(LauncherLocale.wrap(base));   // locale
    }


    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_quick_settings);
        if (getResources().getBoolean(R.bool.rtl_menu_bar)) {
            View panel = findViewById(R.id.panel);
            android.widget.FrameLayout.LayoutParams position =
                    (android.widget.FrameLayout.LayoutParams) panel.getLayoutParams();
            position.gravity = android.view.Gravity.TOP | android.view.Gravity.LEFT;
            int inset = position.getMarginEnd();
            position.setMarginEnd(0);
            position.setMargins(inset, position.topMargin, 0, position.bottomMargin);
            panel.setLayoutParams(position);
        }
        findViewById(R.id.scrim).setOnClickListener(v -> finish());
        bindQuickHeader();
        LinearLayout rows = findViewById(R.id.rows);
        addRow(rows, R.drawable.ic_settings, R.string.tv_settings, 0, SystemSettings.intent(this, Settings.ACTION_SETTINGS));
        addRow(rows, R.drawable.ic_picture, R.string.quick_picture, 0, SystemSettings.displayIntent(this));
        addRow(rows, R.drawable.ic_wifi, R.string.quick_network, 0, SystemSettings.intent(this, Settings.ACTION_WIFI_SETTINGS));
        addRow(rows, R.drawable.ic_apps, R.string.quick_apps, R.string.quick_apps_hint,
                SystemSettings.intent(this, Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS));
        addBoostRow(rows);
        addSleepTimerRow(rows);
        // Through Home, so it rebuilds with the new choices when Launcher settings closes.
        addRow(rows, R.drawable.ic_home_settings, R.string.launcher_settings, 0,
                new Intent(this, MainActivity.class).setAction(MainActivity.ACTION_LAUNCHER_SETTINGS));
        rows.getChildAt(0).requestFocus();
    }

    static boolean shouldBindQuickWeather(boolean weatherEnabled) {
        return weatherEnabled;
    }

    private void bindQuickHeader() {
        View header = findViewById(R.id.quickHeader);
        ImageView weatherIcon = findViewById(R.id.quickWeatherIcon);
        TextView weatherText = findViewById(R.id.quickWeatherText);
        if (header == null || weatherIcon == null || weatherText == null) return;
        Config cfg = Config.load(this);
        ClockFormat.apply(header, cfg.clockFormat);
        if (!shouldBindQuickWeather(cfg.weatherEnabled)) {
            weatherIcon.setVisibility(View.GONE);
            weatherText.setVisibility(View.GONE);
            return;
        }
        weatherIcon.setVisibility(View.VISIBLE);
        weatherText.setVisibility(View.VISIBLE);
        WeatherClient.Location loc = WeatherClient.effectiveLocation(this, cfg);
        WeatherClient.Options opt = WeatherClient.readOptions(this);
        WeatherClient.Report cached = WeatherClient.readCached(
                this, loc.latitude, loc.longitude, System.currentTimeMillis());
        if (cached != null) {
            renderQuickWeather(weatherIcon, weatherText, cached, opt, loc.city);
            return;
        }
        weatherIcon.setImageResource(R.drawable.ic_weather_partly_cloudy);
        weatherText.setText(WeatherClient.formatQuickHeaderSummary(null, opt.fahrenheit, "", loc.city));
        final Context appCtx = getApplicationContext();
        final java.lang.ref.WeakReference<QuickSettingsActivity> selfRef =
                new java.lang.ref.WeakReference<>(this);
        Thread fetch = new Thread(() -> {
            try {
                WeatherClient.Report fresh = WeatherClient.fetch(
                        loc.latitude, loc.longitude, opt.forecastDays);
                WeatherClient.saveCached(appCtx, loc.latitude, loc.longitude, fresh);
                QuickSettingsActivity act = selfRef.get();
                if (act == null || act.isFinishing() || act.isDestroyed()) return;
                act.runOnUiThread(() -> {
                    QuickSettingsActivity target = selfRef.get();
                    if (target != null && !target.isFinishing() && !target.isDestroyed()) {
                        target.renderQuickWeather(weatherIcon, weatherText, fresh, opt, loc.city);
                    }
                });
            } catch (Exception ignored) {
            }
        }, "quick-weather");
        fetch.setDaemon(true);
        fetch.start();
    }

    private void renderQuickWeather(
            ImageView icon, TextView text, WeatherClient.Report report,
            WeatherClient.Options opt, String city) {
        icon.setImageResource(WeatherClient.iconRes(report.code, report.day));
        int deg = WeatherClient.degrees(report.tempC, opt.fahrenheit);
        String sky = getString(WeatherClient.skyRes(report.code, report.day));
        text.setText(WeatherClient.formatQuickHeaderSummary(deg, opt.fahrenheit, sky, city));
    }

    /** Settings pressed again while the panel is up. */
    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        finish();
    }

    /** Anything else taking the screen (Home, an app, a screensaver) closes the panel. */
    @Override
    @SuppressWarnings("deprecation")
    protected void onPause() {
        super.onPause();
        finish();
        overridePendingTransition(0, 0);
    }

    private void addRow(LinearLayout rows, int icon, int title, int status, Intent target) {
        View row = getLayoutInflater().inflate(R.layout.item_input, rows, false);
        ((ImageView) row.findViewById(R.id.icon)).setImageResource(icon);
        ((TextView) row.findViewById(R.id.title)).setText(title);
        row.findViewById(R.id.dot).setVisibility(View.GONE);
        TextView hint = row.findViewById(R.id.status);
        if (status != 0) hint.setText(status);
        else hint.setVisibility(View.GONE);
        row.setOnClickListener(v -> {
            try {
                startActivity(target.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            } catch (ActivityNotFoundException | SecurityException e) {
                Toast.makeText(this, R.string.not_available, Toast.LENGTH_SHORT).show();
            }
            finish();
        });
        rows.addView(row);
    }

    private void addBoostRow(LinearLayout rows) {
        View row = getLayoutInflater().inflate(R.layout.item_input, rows, false);
        ((ImageView) row.findViewById(R.id.icon)).setImageResource(R.drawable.ic_ram_boost);
        ((TextView) row.findViewById(R.id.title)).setText(R.string.quick_boost);
        row.findViewById(R.id.dot).setVisibility(View.GONE);
        TextView hint = row.findViewById(R.id.status);
        long freeMb = MemInfo.availableMb();
        if (freeMb >= 0) hint.setText(getString(R.string.quick_boost_subtitle, freeMb));
        else hint.setText(R.string.quick_boost_hint);
        row.setOnClickListener(v -> {
            RamBoost.boostAndToast(this, "");
            finish();
        });
        rows.addView(row);
    }

    private void addSleepTimerRow(LinearLayout rows) {
        View row = getLayoutInflater().inflate(R.layout.item_input, rows, false);
        ((ImageView) row.findViewById(R.id.icon)).setImageResource(R.drawable.ic_weather_moon);
        ((TextView) row.findViewById(R.id.title)).setText(R.string.quick_sleep_timer);
        View dot = row.findViewById(R.id.dot);
        TextView hint = row.findViewById(R.id.status);
        int initialRemaining = SleepTimer.remainingMinutes(
                ProPrefs.sleepUntilMs(this), System.currentTimeMillis());
        updateSleepTimerRow(dot, hint, initialRemaining);
        row.setOnClickListener(v -> {
            long nowMs = System.currentTimeMillis();
            int currentRemaining = SleepTimer.remainingMinutes(ProPrefs.sleepUntilMs(this), nowMs);
            int nextMin = SleepTimer.nextPreset(currentRemaining);
            ProPrefs.setSleepUntilMs(this, SleepTimer.deadlineForMinutes(nextMin, nowMs));
            ProAlarmReceiver.scheduleAll(this);
            updateSleepTimerRow(dot, hint, nextMin);
        });
        rows.addView(row);
    }

    private void updateSleepTimerRow(View dot, TextView hint, int remainingMin) {
        hint.setVisibility(View.VISIBLE);
        if (remainingMin > 0) {
            dot.setVisibility(View.VISIBLE);
            hint.setText(getString(R.string.sleep_timer_remaining, remainingMin));
        } else {
            dot.setVisibility(View.GONE);
            hint.setText(R.string.off);
        }
    }
}

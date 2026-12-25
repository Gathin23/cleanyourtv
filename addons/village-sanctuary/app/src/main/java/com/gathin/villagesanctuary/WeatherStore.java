package com.gathin.villagesanctuary;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Fetches live weather from Open-Meteo every 35 minutes while visible and caches the latest reading in
 * SharedPreferences so restarts and offline periods stay smooth.
 */
final class WeatherStore {
    private static final String TAG = "VillageWeather";
    private static final String PREFS = "sanctuary_weather";
    private static final String KEY_TEMP = "temp_c";
    private static final String KEY_CODE = "code";
    private static final String KEY_WIND = "wind_kmh";
    private static final String KEY_SUNRISE = "sunrise";
    private static final String KEY_SUNSET = "sunset";
    private static final String KEY_AT = "fetched_at";

    interface Listener {
        void onWeather(WeatherReport report);
    }

    private final SharedPreferences prefs;
    private final Listener listener;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Runnable pollTask = this::pollNow;

    private volatile WeatherReport current;
    private boolean started;
    private boolean destroyed;
    private int requestSeq;

    WeatherStore(Context context, Listener listener) {
        this.prefs = context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        this.listener = listener;
        this.current = readFromPrefs(prefs);
    }

    WeatherReport current() {
        return current;
    }

    void start() {
        if (destroyed || started) return;
        started = true;
        listener.onWeather(current);
        long age = System.currentTimeMillis() - current.fetchedAtMs;
        if (!current.live || age < 0 || age >= SanctuaryConfig.POLL_INTERVAL_MS) {
            pollNow();
        } else {
            main.postDelayed(pollTask, SanctuaryConfig.POLL_INTERVAL_MS - age);
        }
    }

    void stop() {
        started = false;
        requestSeq++;
        main.removeCallbacks(pollTask);
    }

    void destroy() {
        stop();
        destroyed = true;
        executor.shutdownNow();
    }

    private void pollNow() {
        main.removeCallbacks(pollTask);
        if (!started || destroyed) return;
        final int seq = ++requestSeq;
        executor.execute(() -> {
            WeatherReport fetched = fetchNow();
            final WeatherReport result = fetched;
            main.post(() -> {
                if (destroyed || !started || seq != requestSeq) return;
                if (result != null) {
                    current = result;
                    writeToPrefs(prefs, result);
                    listener.onWeather(result);
                    main.postDelayed(pollTask, SanctuaryConfig.POLL_INTERVAL_MS);
                } else {
                    main.postDelayed(pollTask, SanctuaryConfig.RETRY_INTERVAL_MS);
                }
            });
        });
    }

    private static WeatherReport fetchNow() {
        try {
            String body = httpGet(WeatherReport.buildForecastUrl(
                    SanctuaryConfig.LATITUDE, SanctuaryConfig.LONGITUDE));
            return WeatherReport.parseOpenMeteoJson(
                    body,
                    System.currentTimeMillis(),
                    LocalDate.now().getDayOfYear(),
                    SanctuaryConfig.LATITUDE);
        } catch (Exception e) {
            Log.w(TAG, "Open-Meteo poll failed, keeping cached/fallback state: " + e.getMessage());
            return null;
        }
    }

    private static WeatherReport readFromPrefs(SharedPreferences prefs) {
        int doy = LocalDate.now().getDayOfYear();
        if (!prefs.contains(KEY_AT)) {
            return WeatherReport.seasonalFallback(doy, SanctuaryConfig.LATITUDE);
        }
        long at = prefs.getLong(KEY_AT, 0L);
        int[] sun = WeatherReport.fallbackSunMinutes(doy, SanctuaryConfig.LATITUDE);
        return new WeatherReport(
                Double.longBitsToDouble(prefs.getLong(KEY_TEMP, Double.doubleToRawLongBits(24.0))),
                prefs.getInt(KEY_CODE, 0),
                prefs.getFloat(KEY_WIND, 6.0f),
                prefs.getInt(KEY_SUNRISE, sun[0]),
                prefs.getInt(KEY_SUNSET, sun[1]),
                at,
                at > 0L);
    }

    private static void writeToPrefs(SharedPreferences prefs, WeatherReport report) {
        prefs.edit()
                .putLong(KEY_TEMP, Double.doubleToRawLongBits(report.tempC))
                .putInt(KEY_CODE, report.weatherCode)
                .putFloat(KEY_WIND, report.windKmh)
                .putInt(KEY_SUNRISE, report.sunriseMinute)
                .putInt(KEY_SUNSET, report.sunsetMinute)
                .putLong(KEY_AT, report.fetchedAtMs)
                .apply();
    }

    private static String httpGet(String url) throws IOException {
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setConnectTimeout(SanctuaryConfig.HTTP_TIMEOUT_MS);
        conn.setReadTimeout(SanctuaryConfig.HTTP_TIMEOUT_MS);
        conn.setRequestProperty("User-Agent", "CleanYourTV-VillageSanctuary/1.0");
        try (InputStream in = conn.getInputStream()) {
            ByteArrayOutputStream out = new ByteArrayOutputStream(2048);
            byte[] buf = new byte[2048];
            for (int n; (n = in.read(buf)) != -1; ) {
                out.write(buf, 0, n);
            }
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        } finally {
            conn.disconnect();
        }
    }
}

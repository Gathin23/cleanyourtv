package com.gathin.tvhome.prayer;

import android.content.Context;
import android.util.Log;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * The city's temperature from Open-Meteo, fetched only while the launcher asks for it. Sends the city's coordinates and
 * nothing else. The answer's Date header also tells whether the TV's clock is right, which the adhan depends on.
 */
final class Weather {
    private static final long EVERY = 30 * 60_000L, RETRY = 5 * 60_000L, OLD = 3 * 3_600_000L;
    private static final AtomicBoolean BUSY = new AtomicBoolean();

    private Weather() {
    }

    static boolean fresh(Prefs p) {
        long age = System.currentTimeMillis() - p.p.getLong("weather_at", 0);
        return age >= 0 && age < OLD && place(p).equals(p.p.getString("weather_place", ""));
    }

    private static String place(Prefs p) {
        return String.format(Locale.ROOT, "latitude=%.2f&longitude=%.2f", p.latitude(), p.longitude());
    }

    static void refresh(Context context) {
        Context ctx = context.getApplicationContext();
        Prefs p = new Prefs(ctx);
        String place = place(p);
        long now = System.currentTimeMillis();
        boolean same = place.equals(p.p.getString("weather_place", "")), tried = place.equals(p.p.getString("tried_place", ""));
        if (same && Math.abs(now - p.p.getLong("weather_at", 0)) < EVERY) return;
        if (tried && Math.abs(now - p.p.getLong("tried_at", 0)) < RETRY) return;
        if (!BUSY.compareAndSet(false, true)) return;
        p.set("tried_at", now);
        p.set("tried_place", place);
        new Thread(() -> {
            HttpURLConnection c = null;
            try {
                c = (HttpURLConnection) new URL("https://api.open-meteo.com/v1/forecast?" + place + "&current=temperature_2m").openConnection();
                c.setConnectTimeout(10_000);
                c.setReadTimeout(10_000);
                c.setRequestProperty("User-Agent", "tv-prayer-companion");
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                try (InputStream in = c.getInputStream()) {
                    byte[] buf = new byte[2048];
                    for (int n; (n = in.read(buf)) > 0 && out.size() < 20_000; ) out.write(buf, 0, n);
                }
                double degrees = new JSONObject(out.toString("UTF-8")).getJSONObject("current").getDouble("temperature_2m");
                p.set("temperature", (int) Math.round(degrees));
                p.set("weather_place", place);
                p.set("weather_at", System.currentTimeMillis());
                if (c.getDate() > 0) p.set("clock_error", System.currentTimeMillis() - c.getDate());
                DataProvider.changed(ctx);
            } catch (Exception e) {
                Log.w("Prayer.Weather", "no weather: " + e);
            } finally {
                if (c != null) c.disconnect();
                BUSY.set(false);
            }
        }, "weather").start();
    }
}

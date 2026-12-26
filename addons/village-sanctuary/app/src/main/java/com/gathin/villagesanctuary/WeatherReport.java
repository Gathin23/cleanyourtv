package com.gathin.villagesanctuary;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.Locale;

/**
 * Weather snapshot fetched from Open-Meteo or restored from local cache/seasonal fallback.
 */
final class WeatherReport {
    final double tempC;
    final int weatherCode;
    final WeatherKind kind;
    final float windKmh;
    final int sunriseMinute;
    final int sunsetMinute;
    final long fetchedAtMs;
    final boolean live;

    WeatherReport(double tempC, int weatherCode, float windKmh, int sunriseMinute, int sunsetMinute,
            long fetchedAtMs, boolean live) {
        this.tempC = tempC;
        this.weatherCode = weatherCode;
        this.kind = WeatherKind.fromWmoCode(weatherCode);
        this.windKmh = Math.max(0f, windKmh);
        this.sunriseMinute = clampMinute(sunriseMinute, 375);
        this.sunsetMinute = clampMinute(sunsetMinute, 1085);
        this.fetchedAtMs = fetchedAtMs;
        this.live = live;
    }

    static String buildForecastUrl(double latitude, double longitude) {
        return String.format(Locale.ROOT,
                "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f"
                        + "&current=temperature_2m,weather_code,wind_speed_10m&daily=sunrise,sunset"
                        + "&timezone=auto&forecast_days=1",
                latitude, longitude);
    }

    static WeatherReport parseOpenMeteoJson(String jsonText, long nowMs, int fallbackDayOfYear, double latitude)
            throws JSONException {
        JSONObject root = new JSONObject(jsonText);
        JSONObject current = root.getJSONObject("current");
        double temp = current.getDouble("temperature_2m");
        int code = current.optInt("weather_code", 0);
        float wind = (float) current.optDouble("wind_speed_10m", 6.0);

        int[] sunFallback = fallbackSunMinutes(fallbackDayOfYear, latitude);
        int sunrise = sunFallback[0];
        int sunset = sunFallback[1];
        JSONObject daily = root.optJSONObject("daily");
        if (daily != null) {
            sunrise = parseIsoTimeMinute(firstString(daily.optJSONArray("sunrise")), sunrise);
            sunset = parseIsoTimeMinute(firstString(daily.optJSONArray("sunset")), sunset);
        }
        if (sunset <= sunrise + 60) {
            sunrise = sunFallback[0];
            sunset = sunFallback[1];
        }
        return new WeatherReport(temp, code, wind, sunrise, sunset, nowMs, true);
    }

    /** Offline/seasonal fallback when cached network data is unavailable. */
    static WeatherReport seasonalFallback(int dayOfYear, double latitude) {
        int[] sun = fallbackSunMinutes(dayOfYear, latitude);
        // Gentle northern-India seasonal curve for Kanpur/Noida (~15°C winter .. 36°C May .. 29°C monsoon)
        double rad = 2.0 * Math.PI * ((dayOfYear - 15) / 365.0);
        double seasonTemp = 25.5 - 10.5 * Math.cos(rad);
        return new WeatherReport(seasonTemp, 0, 7.0f, sun[0], sun[1], 0L, false);
    }

    /**
     * Approximate sunrise and sunset in local minutes from midnight using solar declination for dayOfYear (1..366).
     */
    static int[] fallbackSunMinutes(int dayOfYear, double latitude) {
        int doy = Math.max(1, Math.min(366, dayOfYear));
        double decl = 0.409 * Math.sin(2.0 * Math.PI * (doy - 81) / 365.0);
        double latRad = Math.toRadians(Math.max(-60.0, Math.min(60.0, latitude)));
        double cosH = -Math.tan(latRad) * Math.tan(decl);
        cosH = Math.max(-0.95, Math.min(0.95, cosH));
        double halfDayHours = Math.toDegrees(Math.acos(cosH)) / 15.0;
        double solarNoonMinutes = 12.25 * 60.0; // ~12:15 local IST median in UP/NCR
        int sunrise = (int) Math.round(solarNoonMinutes - halfDayHours * 60.0);
        int sunset = (int) Math.round(solarNoonMinutes + halfDayHours * 60.0);
        return new int[]{clampMinute(sunrise, 375), clampMinute(sunset, 1085)};
    }

    static int parseIsoTimeMinute(String iso, int fallback) {
        if (iso == null) return fallback;
        int t = iso.indexOf('T');
        if (t < 0 || t + 5 >= iso.length()) return fallback;
        try {
            int hh = Integer.parseInt(iso.substring(t + 1, t + 3));
            int mm = Integer.parseInt(iso.substring(t + 4, t + 6));
            if (hh >= 0 && hh < 24 && mm >= 0 && mm < 60) return hh * 60 + mm;
        } catch (NumberFormatException ignored) {
        }
        return fallback;
    }

    private static String firstString(JSONArray arr) {
        return arr != null && arr.length() > 0 ? arr.optString(0, null) : null;
    }

    private static int clampMinute(int minute, int fallback) {
        return minute >= 0 && minute < 1440 ? minute : fallback;
    }
}

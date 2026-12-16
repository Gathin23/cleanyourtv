package com.gathin.tvhome;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Open-Meteo weather client and local cache for the Home header badge and WeatherActivity.
 * Fetches only while Home or WeatherActivity is visible on screen; never polls in the background.
 */
final class WeatherClient {
    static final long REFRESH_MS = 20 * 60_000L;
    static final long RETRY_MS = 2 * 60_000L;
    static final long CACHE_STALE_MS = 3 * 60 * 60_000L;
    static final int MIN_DAYS = 3;
    static final int MAX_DAYS = 7;
    static final int DEFAULT_DAYS = 5;
    private static final int TIMEOUT_MS = 8_000;

    static final String DEFAULT_CITY = "TP. Hồ Chí Minh";
    static final double DEFAULT_LAT = 10.8231;
    static final double DEFAULT_LON = 106.6297;

    private static final String PREFS = "weather_store";
    private static final String KEY_USER_SET = "user_set";
    private static final String KEY_CITY = "user_city";
    private static final String KEY_LAT = "user_lat";
    private static final String KEY_LON = "user_lon";
    private static final String KEY_CACHE_JSON = "cache_json";
    private static final String KEY_CACHE_LAT = "cache_lat";
    private static final String KEY_CACHE_LON = "cache_lon";
    private static final String KEY_FAHRENHEIT = "fahrenheit";
    private static final String KEY_DAYS = "forecast_days";
    private static final String KEY_HUMIDITY = "show_humidity";
    private static final String KEY_WIND = "show_wind";

    static final Place[] PRESET_CITIES = {
            new Place("TP. Hồ Chí Minh", "Việt Nam", 10.8231, 106.6297),
            new Place("Hà Nội", "Việt Nam", 21.0285, 105.8542),
            new Place("Đà Nẵng", "Việt Nam", 16.0544, 108.2022),
            new Place("Cần Thơ", "Việt Nam", 10.0452, 105.7469),
            new Place("Vĩnh Long", "Việt Nam", 10.2537, 105.9722),
            new Place("Hải Phòng", "Việt Nam", 20.8449, 106.6881),
            new Place("Nha Trang", "Khánh Hòa, Việt Nam", 12.2388, 109.1967),
            new Place("Đà Lạt", "Lâm Đồng, Việt Nam", 11.9404, 108.4583),
            new Place("Huế", "Thừa Thiên Huế, Việt Nam", 16.4637, 107.5909),
            new Place("Vũng Tàu", "Bà Rịa - Vũng Tàu, Việt Nam", 10.4114, 107.1362),
    };

    private WeatherClient() {
    }

    static final class Place {
        final String name;
        final String detail;
        final double latitude;
        final double longitude;

        Place(String name, String detail, double latitude, double longitude) {
            this.name = name;
            this.detail = detail;
            this.latitude = latitude;
            this.longitude = longitude;
        }
    }

    static final class Location {
        final String city;
        final double latitude;
        final double longitude;
        final boolean custom;

        Location(String city, double latitude, double longitude, boolean custom) {
            this.city = city;
            this.latitude = latitude;
            this.longitude = longitude;
            this.custom = custom;
        }
    }

    static final class Day {
        final LocalDate date;
        final int code;
        final double maxC;
        final double minC;

        Day(LocalDate date, int code, double maxC, double minC) {
            this.date = date;
            this.code = code;
            this.maxC = maxC;
            this.minC = minC;
        }
    }

    static final class Report {
        final double tempC;
        final double feelsC;
        final int code;
        final boolean day;
        final List<Day> days;
        final int aqi;
        final int humidity;
        final int windKmh;
        final long fetchedAtMs;

        Report(double tempC, double feelsC, int code, boolean day, List<Day> days,
               int aqi, int humidity, int windKmh, long fetchedAtMs) {
            this.tempC = tempC;
            this.feelsC = feelsC;
            this.code = code;
            this.day = day;
            this.days = Collections.unmodifiableList(days);
            this.aqi = aqi;
            this.humidity = humidity;
            this.windKmh = windKmh;
            this.fetchedAtMs = fetchedAtMs;
        }
    }

    static final class Options {
        final boolean fahrenheit;
        final int forecastDays;
        final boolean showHumidity;
        final boolean showWind;

        Options(boolean fahrenheit, int forecastDays, boolean showHumidity, boolean showWind) {
            this.fahrenheit = fahrenheit;
            this.forecastDays = forecastDays;
            this.showHumidity = showHumidity;
            this.showWind = showWind;
        }
    }

    static double[] parseCoordinates(String latStr, String lonStr) {
        if (latStr == null || lonStr == null) return null;
        String la = latStr.trim(), lo = lonStr.trim();
        if (la.isEmpty() || lo.isEmpty()) return null;
        try {
            double lat = Double.parseDouble(la);
            double lon = Double.parseDouble(lo);
            if (!Double.isFinite(lat) || !Double.isFinite(lon)) return null;
            if (lat < -90 || lat > 90 || lon < -180 || lon > 180) return null;
            return new double[]{lat, lon};
        } catch (NumberFormatException e) {
            return null;
        }
    }

    static Location effectiveLocation(Context ctx, Config cfg) {
        SharedPreferences prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        if (prefs.getBoolean(KEY_USER_SET, false)) {
            String city = prefs.getString(KEY_CITY, "");
            double lat = Double.longBitsToDouble(prefs.getLong(KEY_LAT, 0L));
            double lon = Double.longBitsToDouble(prefs.getLong(KEY_LON, 0L));
            if (!city.isEmpty() && Double.isFinite(lat) && Double.isFinite(lon)) {
                return new Location(city, lat, lon, true);
            }
        }
        if (cfg != null) {
            double[] coords = parseCoordinates(cfg.weatherLat, cfg.weatherLon);
            if (coords != null && !cfg.weatherCity.isEmpty()) {
                return new Location(cfg.weatherCity, coords[0], coords[1], false);
            }
        }
        return new Location(DEFAULT_CITY, DEFAULT_LAT, DEFAULT_LON, false);
    }

    static void saveCustomLocation(Context ctx, Place place) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putBoolean(KEY_USER_SET, true)
                .putString(KEY_CITY, place.name)
                .putLong(KEY_LAT, Double.doubleToRawLongBits(place.latitude))
                .putLong(KEY_LON, Double.doubleToRawLongBits(place.longitude))
                .apply();
    }

    static void clearCustomLocation(Context ctx) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .remove(KEY_USER_SET)
                .remove(KEY_CITY)
                .remove(KEY_LAT)
                .remove(KEY_LON)
                .apply();
    }

    static Options readOptions(Context ctx) {
        SharedPreferences prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        int days = clampDays(prefs.getInt(KEY_DAYS, DEFAULT_DAYS));
        return new Options(
                prefs.getBoolean(KEY_FAHRENHEIT, false),
                days,
                prefs.getBoolean(KEY_HUMIDITY, true),
                prefs.getBoolean(KEY_WIND, true));
    }

    static void saveFahrenheit(Context ctx, boolean fahrenheit) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_FAHRENHEIT, fahrenheit).apply();
    }

    static void saveForecastDays(Context ctx, int days) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putInt(KEY_DAYS, clampDays(days)).apply();
    }

    static void saveShowHumidity(Context ctx, boolean show) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_HUMIDITY, show).apply();
    }

    static void saveShowWind(Context ctx, boolean show) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_WIND, show).apply();
    }

    static void resetOptions(Context ctx) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .remove(KEY_FAHRENHEIT)
                .remove(KEY_DAYS)
                .remove(KEY_HUMIDITY)
                .remove(KEY_WIND)
                .apply();
    }

    static int clampDays(int days) {
        return Math.max(MIN_DAYS, Math.min(MAX_DAYS, days));
    }

    static Report readCached(Context ctx, double lat, double lon, long nowMs) {
        SharedPreferences prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String json = prefs.getString(KEY_CACHE_JSON, null);
        if (json == null || json.isEmpty()) return null;
        double cachedLat = Double.longBitsToDouble(prefs.getLong(KEY_CACHE_LAT, 0L));
        double cachedLon = Double.longBitsToDouble(prefs.getLong(KEY_CACHE_LON, 0L));
        if (Math.abs(cachedLat - lat) > 0.02 || Math.abs(cachedLon - lon) > 0.02) return null;
        try {
            Report report = decodeReport(new JSONObject(json));
            if (report.fetchedAtMs <= 0 || nowMs - report.fetchedAtMs > CACHE_STALE_MS) return null;
            return report;
        } catch (JSONException | RuntimeException e) {
            return null;
        }
    }

    static void saveCached(Context ctx, double lat, double lon, Report report) {
        try {
            String encoded = encodeReport(report).toString();
            ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                    .putString(KEY_CACHE_JSON, encoded)
                    .putLong(KEY_CACHE_LAT, Double.doubleToRawLongBits(lat))
                    .putLong(KEY_CACHE_LON, Double.doubleToRawLongBits(lon))
                    .apply();
        } catch (JSONException ignored) {
        }
    }

    static JSONObject encodeReport(Report r) throws JSONException {
        JSONObject o = new JSONObject();
        o.put("tempC", r.tempC);
        o.put("feelsC", r.feelsC);
        o.put("code", r.code);
        o.put("day", r.day);
        o.put("aqi", r.aqi);
        o.put("humidity", r.humidity);
        o.put("windKmh", r.windKmh);
        o.put("fetchedAtMs", r.fetchedAtMs);
        JSONArray days = new JSONArray();
        for (Day d : r.days) {
            JSONObject item = new JSONObject();
            item.put("date", d.date.toString());
            item.put("code", d.code);
            item.put("maxC", d.maxC);
            item.put("minC", d.minC);
            days.put(item);
        }
        o.put("days", days);
        return o;
    }

    static Report decodeReport(JSONObject o) throws JSONException {
        JSONArray arr = o.getJSONArray("days");
        List<Day> days = new ArrayList<>();
        for (int i = 0; i < arr.length(); i++) {
            JSONObject item = arr.getJSONObject(i);
            days.add(new Day(
                    LocalDate.parse(item.getString("date")),
                    item.getInt("code"),
                    item.getDouble("maxC"),
                    item.getDouble("minC")));
        }
        return new Report(
                o.getDouble("tempC"),
                o.getDouble("feelsC"),
                o.getInt("code"),
                o.getBoolean("day"),
                days,
                o.optInt("aqi", -1),
                o.optInt("humidity", 0),
                o.optInt("windKmh", 0),
                o.getLong("fetchedAtMs"));
    }

    static List<Place> search(String name, Locale locale) throws IOException, JSONException {
        String lang = locale != null && !locale.getLanguage().isEmpty() ? locale.getLanguage() : "en";
        JSONObject reply = get("https://geocoding-api.open-meteo.com/v1/search?count=6&format=json&name="
                + URLEncoder.encode(name.trim(), "UTF-8") + "&language=" + URLEncoder.encode(lang, "UTF-8"));
        List<Place> out = new ArrayList<>();
        JSONArray results = reply.optJSONArray("results");
        if (results == null) return out;
        for (int i = 0; i < results.length(); i++) {
            JSONObject r = results.getJSONObject(i);
            StringBuilder detail = new StringBuilder(r.optString("admin1"));
            String country = r.optString("country");
            if (!country.isEmpty()) detail.append(detail.length() > 0 ? ", " : "").append(country);
            out.add(new Place(r.getString("name"), detail.toString(), r.getDouble("latitude"), r.getDouble("longitude")));
        }
        return out;
    }

    static Report fetch(double latitude, double longitude, int days) throws IOException, JSONException {
        String where = String.format(Locale.ROOT, "latitude=%.4f&longitude=%.4f", latitude, longitude);
        JSONObject reply = get("https://api.open-meteo.com/v1/forecast?" + where + "&models=icon_seamless"
                + "&current=temperature_2m,relative_humidity_2m,apparent_temperature,weather_code,is_day,wind_speed_10m"
                + "&daily=weather_code,temperature_2m_max,temperature_2m_min&timezone=auto&forecast_days="
                + (clampDays(days) + 1));
        return parseForecastResponse(reply, aqiOrUnknown(where), System.currentTimeMillis());
    }

    static Report parseForecastResponse(JSONObject reply, int aqi, long fetchedAtMs) throws JSONException {
        JSONObject current = reply.getJSONObject("current");
        double temp = current.getDouble("temperature_2m");
        double humidity = current.getDouble("relative_humidity_2m");
        int code = snowIfCold(current.getInt("weather_code"), temp, humidity);
        return new Report(
                temp,
                current.getDouble("apparent_temperature"),
                code,
                current.getInt("is_day") == 1,
                parseDays(reply.getJSONObject("daily")),
                aqi,
                (int) Math.round(humidity),
                (int) Math.round(current.optDouble("wind_speed_10m", 0)),
                fetchedAtMs);
    }

    private static List<Day> parseDays(JSONObject daily) throws JSONException {
        JSONArray dates = daily.getJSONArray("time");
        JSONArray codes = daily.getJSONArray("weather_code");
        JSONArray max = daily.getJSONArray("temperature_2m_max");
        JSONArray min = daily.getJSONArray("temperature_2m_min");
        List<Day> out = new ArrayList<>();
        for (int i = 1; i < dates.length(); i++) {
            if (codes.isNull(i) || max.isNull(i) || min.isNull(i)) break;
            out.add(new Day(
                    LocalDate.parse(dates.getString(i)),
                    snowIfCold(codes.getInt(i), max.getDouble(i), 100),
                    max.getDouble(i),
                    min.getDouble(i)));
        }
        return out;
    }

    private static int aqiOrUnknown(String where) {
        try {
            JSONObject current = get("https://air-quality-api.open-meteo.com/v1/air-quality?" + where
                    + "&current=us_aqi").getJSONObject("current");
            return current.isNull("us_aqi") ? -1 : current.getInt("us_aqi");
        } catch (IOException | JSONException e) {
            return -1;
        }
    }

    private static JSONObject get(String url) throws IOException, JSONException {
        HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
        connection.setConnectTimeout(TIMEOUT_MS);
        connection.setReadTimeout(TIMEOUT_MS);
        try (InputStream in = connection.getInputStream()) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            for (int n; (n = in.read(buffer)) != -1; ) out.write(buffer, 0, n);
            return new JSONObject(new String(out.toByteArray(), StandardCharsets.UTF_8));
        } finally {
            connection.disconnect();
        }
    }

    static int snowIfCold(int code, double tempC, double humidity) {
        if (wetBulb(tempC, humidity) > 1.0) return code;
        switch (code) {
            case 51: case 53: case 61: case 80: return 71;
            case 55: case 63: case 81: return 73;
            case 65: case 82: return 75;
            default: return code;
        }
    }

    static double wetBulb(double t, double rh) {
        return t * Math.atan(0.151977 * Math.sqrt(rh + 8.313659)) + Math.atan(t + rh) - Math.atan(rh - 1.676331)
                + 0.00391838 * Math.pow(rh, 1.5) * Math.atan(0.023101 * rh) - 4.686035;
    }

    static int degrees(double celsius, boolean fahrenheit) {
        return (int) Math.round(fahrenheit ? celsius * 9 / 5 + 32 : celsius);
    }

    static int mph(int kmh) {
        return (int) Math.round(kmh / 1.609344);
    }

    static String compactTempText(double celsius, boolean fahrenheit) {
        return degrees(celsius, fahrenheit) + (fahrenheit ? "°F" : "°C");
    }

    static String formatTopPillText(
            boolean iconOnly, double celsius, boolean fahrenheit, String fullPillText) {
        return iconOnly ? compactTempText(celsius, fahrenheit) : fullPillText;
    }

    static String formatQuickHeaderSummary(Integer tempDeg, boolean fahrenheit, String skyLabel, String city) {
        String sky = skyLabel == null ? "" : skyLabel.trim();
        String place = city == null ? "" : city.trim();
        if (tempDeg != null) {
            String temp = tempDeg + (fahrenheit ? "°F" : "°C");
            String detail = !sky.isEmpty() ? sky : place;
            return detail.isEmpty() ? temp : temp + " · " + detail;
        }
        return !sky.isEmpty() ? sky : place;
    }

    static String shortPillText(Context ctx, Report r, boolean fahrenheit) {
        return formatQuickHeaderSummary(degrees(r.tempC, fahrenheit), fahrenheit,
                ctx.getString(skyRes(r.code, r.day)), "");
    }

    static int iconRes(int code, boolean day) {
        if (code == 0) return day ? R.drawable.ic_weather_sun : R.drawable.ic_weather_moon;
        if (code == 1 || code == 2) return R.drawable.ic_weather_partly_cloudy;
        if (code == 3 || code == 45 || code == 48) return R.drawable.ic_weather_cloud;
        if ((code >= 71 && code <= 77) || code == 85 || code == 86) return R.drawable.ic_weather_snow;
        if (code >= 95) return R.drawable.ic_weather_storm;
        if (code >= 51) return R.drawable.ic_weather_rain;
        return R.drawable.ic_weather_cloud;
    }

    static int skyRes(int code, boolean day) {
        switch (code) {
            case 0: return day ? R.string.weather_sky_sunny : R.string.weather_sky_clear;
            case 1: return day ? R.string.weather_sky_mostly_sunny : R.string.weather_sky_mostly_clear;
            case 2: return R.string.weather_sky_partly_cloudy;
            case 3: return R.string.weather_sky_cloudy;
            case 45: case 48: return R.string.weather_sky_fog;
            case 51: case 53: case 55: return R.string.weather_sky_drizzle;
            case 56: case 57: return R.string.weather_sky_freezing_drizzle;
            case 61: return R.string.weather_sky_light_rain;
            case 63: return R.string.weather_sky_rain;
            case 65: return R.string.weather_sky_heavy_rain;
            case 66: case 67: return R.string.weather_sky_freezing_rain;
            case 71: return R.string.weather_sky_light_snow;
            case 73: return R.string.weather_sky_snow;
            case 75: return R.string.weather_sky_heavy_snow;
            case 77: return R.string.weather_sky_snow_grains;
            case 80: case 81: case 82: return R.string.weather_sky_showers;
            case 85: case 86: return R.string.weather_sky_snow_showers;
            default: return code >= 95 ? R.string.weather_sky_thunderstorm : R.string.weather_sky_cloudy;
        }
    }

    private static final int[] AQI_MAX = {50, 100, 150, 200, 300, Integer.MAX_VALUE};
    private static final int[] AQI_LABEL = {
            R.string.weather_aqi_good,
            R.string.weather_aqi_moderate,
            R.string.weather_aqi_sensitive,
            R.string.weather_aqi_unhealthy,
            R.string.weather_aqi_very_unhealthy,
            R.string.weather_aqi_hazardous,
    };
    private static final int[] AQI_COLOUR = {0xE643A047, 0xE6FBC02D, 0xE6FB8C00, 0xE6E53935, 0xE68E24AA, 0xE67E0023};

    static int aqiBand(int aqi) {
        int band = 0;
        while (aqi > AQI_MAX[band]) band++;
        return band;
    }

    static int aqiLabelRes(int aqi) {
        return AQI_LABEL[aqiBand(aqi)];
    }

    static int aqiColour(int aqi) {
        return AQI_COLOUR[aqiBand(aqi)];
    }

    static int aqiTextColour(int aqi) {
        return aqiBand(aqi) == 1 ? 0xFF1A1A1A : 0xFFFFFFFF;
    }

    static Drawable backdrop(int code, boolean day) {
        int[] colours;
        if (code <= 1) {
            colours = day ? new int[]{0xFF235C94, 0xFF091322} : new int[]{0xFF0D1B3E, 0xFF040710};
        } else if (code == 45 || code == 48) {
            colours = new int[]{0xFF4F555E, 0xFF0F1115};
        } else if ((code >= 71 && code <= 77) || code == 85 || code == 86) {
            colours = new int[]{0xFF5D7285, 0xFF101820};
        } else if (code >= 95) {
            colours = new int[]{0xFF2C2042, 0xFF07050D};
        } else if (code >= 51) {
            colours = new int[]{0xFF1C2B3D, 0xFF060A10};
        } else {
            colours = new int[]{0xFF2F3B4A, 0xFF0B0F15};
        }
        return new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, colours);
    }
}

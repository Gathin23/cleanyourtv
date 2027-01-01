package com.gathin.tvhome;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;

/**
 * Fetches curated landscape photos from Unsplash into {@code <dir>/unsplash/} for the "Online (Unsplash)"
 * content source. Each refresh mixes a few randomly-chosen categories (landscape, cityscape, space, ...) so the
 * cache holds a variety and the selection rotates over time. Runs on a background thread; refreshes when the
 * cache is empty or older than the interval. The Access Key is injected at build time from local.properties
 * (unsplash.accessKey) via BuildConfig, so it never lives in source control. Follows the Unsplash API guideline
 * to hit each photo's download endpoint.
 */
final class UnsplashWallpapers {
    private static final String TAG = "TvHome.Unsplash";
    private static final int WANT = 24;                                  // photos to keep cached
    private static final long REFRESH_MS = 1L * 24 * 60 * 60 * 1000L;    // re-pull after ~1 day
    private static final long COOLDOWN_MS = 10L * 60 * 1000L;            // don't spam the API on repeated picks
    private static final int IMG_W = 2560, IMG_H = 1440;
    // Wallpaper-friendly categories; a few are chosen at random each refresh and mixed into one batch.
    private static final String[] CATEGORIES = {
            "landscape", "nature", "mountains", "ocean", "cityscape",
            "architecture", "minimal", "space", "travel", "aerial"
    };
    private static final int CATS_PER_FETCH = 3;
    private static volatile boolean running;

    /** Called at launch: fetch only if Unsplash is the chosen source for some surface and the cache is stale. */
    static void ensure(Context ctx) {
        SharedPreferences s = ctx.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE);
        boolean used = "unsplash".equals(s.getString("screensaver_source", "my_photos"))
                || "unsplash".equals(s.getString("home_source", "my_photos"));
        if (used) fetch(ctx, false);
    }

    /** force = bypass the freshness check (used when the user picks Unsplash in Settings). */
    static void fetch(Context ctx, boolean force) {
        final String key = BuildConfig.UNSPLASH_ACCESS_KEY;
        if (key == null || key.isEmpty()) {
            Log.w(TAG, "No Unsplash access key configured (local.properties unsplash.accessKey)");
            return;
        }
        if (running) return;
        File base = Config.dir(ctx);
        if (base == null) return;
        final File dir = new File(base, "unsplash");
        if (!dir.isDirectory() && !dir.mkdirs()) return;
        File stamp = new File(dir, ".fetched");
        int have = WallpaperRotation.images(dir).size();
        long age = stamp.exists() ? System.currentTimeMillis() - stamp.lastModified() : Long.MAX_VALUE;
        if (!force && have >= WANT && age < REFRESH_MS) return;   // cache still good
        if (force && have >= WANT && age < COOLDOWN_MS) return;   // just fetched; avoid hammering the API
        running = true;
        final Context app = ctx.getApplicationContext();
        new Thread(() -> {
            try {
                if (pull(key, dir)) {
                    try { new FileOutputStream(stamp).close(); } catch (Exception ignored) { }
                    // Let Home / the screensaver pick up the new pool on their next config read.
                    SharedPreferences sp = app.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE);
                    sp.edit().putLong(Config.SETTINGS_REVISION_KEY,
                            sp.getLong(Config.SETTINGS_REVISION_KEY, 0) + 1).apply();
                }
            } catch (Throwable t) {
                Log.w(TAG, "fetch failed: " + t);
            } finally {
                running = false;
            }
        }, "unsplash-fetch").start();
    }

    private static boolean pull(String key, File dir) throws Exception {
        List<String> cats = new ArrayList<>(Arrays.asList(CATEGORIES));
        Collections.shuffle(cats);
        int catCount = Math.min(CATS_PER_FETCH, cats.size());
        int perCat = Math.max(1, (WANT + catCount - 1) / catCount);
        HashSet<String> kept = new HashSet<>();
        int n = 0;
        for (int ci = 0; ci < catCount && n < WANT; ci++) {
            String api = "https://api.unsplash.com/photos/random?count=" + perCat
                    + "&orientation=landscape&query=" + URLEncoder.encode(cats.get(ci), "UTF-8")
                    + "&client_id=" + key;
            String json;
            try { json = httpGet(api); }
            catch (Exception e) { Log.w(TAG, "query '" + cats.get(ci) + "' failed: " + e); continue; }
            if (json == null) continue;
            JSONArray arr = new JSONArray(json);
            for (int i = 0; i < arr.length() && n < WANT; i++) {
                JSONObject p = arr.optJSONObject(i);
                if (p == null) continue;
                String id = p.optString("id", "");
                JSONObject urls = p.optJSONObject("urls");
                if (id.isEmpty() || urls == null) continue;
                String raw = urls.optString("raw", "");
                if (raw.isEmpty()) continue;
                File out = new File(dir, "unsplash_" + id + ".jpg");
                if (out.isFile() && out.length() > 0) { kept.add(out.getName()); n++; continue; }
                String sep = raw.contains("?") ? "&" : "?";
                String dl = raw + sep + "w=" + IMG_W + "&h=" + IMG_H + "&fit=crop&crop=entropy&q=80&fm=jpg";
                if (download(dl, out)) {
                    kept.add(out.getName());
                    n++;
                    // Unsplash API guideline: notify the download endpoint when a photo is used.
                    JSONObject links = p.optJSONObject("links");
                    String loc = links == null ? "" : links.optString("download_location", "");
                    if (!loc.isEmpty()) {
                        try { httpGet(loc + (loc.contains("?") ? "&" : "?") + "client_id=" + key); }
                        catch (Exception ignored) { }
                    }
                }
            }
        }
        if (n == 0) return false;
        File[] old = dir.listFiles();   // prune anything not in this fresh set
        if (old != null) for (File f : old) {
            if (f.getName().startsWith("unsplash_") && !kept.contains(f.getName())) f.delete();
        }
        return true;
    }

    private static String httpGet(String urlStr) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(urlStr).openConnection();
        c.setConnectTimeout(12000);
        c.setReadTimeout(15000);
        c.setRequestProperty("Accept-Version", "v1");
        c.setRequestProperty("User-Agent", "CleanYourTV");
        try {
            int code = c.getResponseCode();
            if (code < 200 || code >= 300) { Log.w(TAG, "HTTP " + code); return null; }
            StringBuilder sb = new StringBuilder();
            try (InputStream in = c.getInputStream();
                 BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
                char[] buf = new char[4096];
                int k;
                while ((k = r.read(buf)) != -1) sb.append(buf, 0, k);
            }
            return sb.toString();
        } finally {
            c.disconnect();
        }
    }

    private static boolean download(String urlStr, File out) {
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(urlStr).openConnection();
            c.setConnectTimeout(12000);
            c.setReadTimeout(20000);
            c.setInstanceFollowRedirects(true);
            int code = c.getResponseCode();
            if (code < 200 || code >= 300) return false;
            try (InputStream in = c.getInputStream(); OutputStream os = new FileOutputStream(out)) {
                byte[] b = new byte[16384];
                int k;
                while ((k = in.read(b)) != -1) os.write(b, 0, k);
            }
            return out.length() > 0;
        } catch (Exception e) {
            Log.w(TAG, "download failed: " + e);
            if (out.exists()) out.delete();
            return false;
        } finally {
            if (c != null) c.disconnect();
        }
    }
}

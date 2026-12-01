package com.gathin.tvhome;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageInstaller;
import android.content.pm.PackageManager;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.function.Consumer;

/**
 * Keeps the launcher on the newest build of the fork's release branch: CI publishes each one as a GitHub release
 * named build-<versionCode> (.github/workflows/release.yml). This TV has no device owner, so Android shows its own
 * install confirmation; everything up to that is done here. Off when config.xml's update_repo is empty.
 */
final class Updater {
    private static final String TAG = "Updater";
    private static final String PREFS = "updater";
    private static final String CHECKED_AT = "checked_at";
    private static final long DAY_MS = 24L * 60 * 60 * 1000;
    private static final int TIMEOUT_MS = 15_000;

    static final class Release {
        final int versionCode;
        final String apkUrl;

        Release(int versionCode, String apkUrl) {
            this.versionCode = versionCode;
            this.apkUrl = apkUrl;
        }
    }

    private Updater() {}

    static boolean enabled(Context ctx) {
        return !ctx.getString(R.string.update_repo).isEmpty();
    }

    static int installedVersion(Context ctx) {
        try {
            PackageInfo info = ctx.getPackageManager().getPackageInfo(ctx.getPackageName(), 0);
            return info.versionCode;
        } catch (PackageManager.NameNotFoundException e) {
            return 0;
        }
    }

    /** A newer release Home found but could not show because it was no longer in front. */
    private static volatile Release pending;
    private static volatile boolean checking;

    /**
     * At most once a day, reports a newer release on the main thread, or nothing. A check only counts once GitHub
     * has answered, so a TV that comes back on before its Wi-Fi asks again on the next Home. A release kept with
     * {@link #keep} is reported first, without asking GitHub.
     */
    static void checkDaily(Context ctx, Consumer<Release> newer) {
        if (!enabled(ctx)) return;
        Release waiting = pending;
        if (waiting != null) {
            pending = null;
            if (waiting.versionCode > installedVersion(ctx)) {
                newer.accept(waiting);
                return;
            }
        }
        SharedPreferences prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        if (checking || System.currentTimeMillis() - prefs.getLong(CHECKED_AT, 0) < DAY_MS) return;
        checking = true;
        fetch(ctx, (answered, release) -> {
            checking = false;
            if (answered) prefs.edit().putLong(CHECKED_AT, System.currentTimeMillis()).apply();
            if (release != null) newer.accept(release);
        });
    }

    static void keep(Release release) {
        pending = release;
    }

    /** Reports the latest release when it is newer than this build, else null, on the main thread. */
    static void check(Context ctx, Consumer<Release> result) {
        fetch(ctx, (answered, release) -> result.accept(release));
    }

    private interface Answer {
        void accept(boolean answered, Release newer);
    }

    private static void fetch(Context ctx, Answer answer) {
        Context app = ctx.getApplicationContext();
        Handler main = new Handler(Looper.getMainLooper());
        new Thread(() -> {
            Release latest = null;
            boolean answered = false;
            try {
                latest = latest(app.getString(R.string.update_repo));
                answered = true;
            } catch (IOException | RuntimeException | org.json.JSONException e) {
                Log.w(TAG, "no release to compare with", e);
            }
            Release newer = latest != null && latest.versionCode > installedVersion(app) ? latest : null;
            boolean reached = answered;
            main.post(() -> answer.accept(reached, newer));
        }, "UpdateCheck").start();
    }

    private static Release latest(String repo) throws IOException, org.json.JSONException {
        JSONObject json = new JSONObject(new String(get("https://api.github.com/repos/" + repo + "/releases/latest"),
                StandardCharsets.UTF_8));
        String tag = json.getString("tag_name");
        if (!tag.startsWith("build-")) return null;
        JSONArray assets = json.getJSONArray("assets");
        for (int i = 0; i < assets.length(); i++) {
            JSONObject asset = assets.getJSONObject(i);
            if (asset.getString("name").endsWith(".apk")) {
                return new Release(Integer.parseInt(tag.substring("build-".length())),
                        asset.getString("browser_download_url"));
            }
        }
        return null;
    }

    /** Downloads the release and starts Android's installer, which asks the viewer to confirm. */
    static void install(Context ctx, Release release, Consumer<Boolean> started) {
        Context app = ctx.getApplicationContext();
        Handler main = new Handler(Looper.getMainLooper());
        new Thread(() -> {
            boolean ok = false;
            try {
                byte[] apk = get(release.apkUrl);
                PackageInstaller installer = app.getPackageManager().getPackageInstaller();
                PackageInstaller.SessionParams params =
                        new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
                params.setAppPackageName(app.getPackageName());
                int id = installer.createSession(params);
                try (PackageInstaller.Session session = installer.openSession(id)) {
                    try (OutputStream out = session.openWrite("launcher.apk", 0, apk.length)) {
                        out.write(apk);
                        session.fsync(out);
                    }
                    Intent status = new Intent(app, UpdateReceiver.class);
                    session.commit(PendingIntent.getBroadcast(app, id, status, PendingIntent.FLAG_UPDATE_CURRENT)
                            .getIntentSender());
                }
                ok = true;
            } catch (IOException | RuntimeException e) {
                Log.w(TAG, "update not installed", e);
            }
            boolean result = ok;
            main.post(() -> started.accept(result));
        }, "UpdateInstall").start();
    }

    private static byte[] get(String address) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(address).openConnection();
        connection.setConnectTimeout(TIMEOUT_MS);
        connection.setReadTimeout(TIMEOUT_MS);
        connection.setRequestProperty("Accept", "application/vnd.github+json");
        connection.setRequestProperty("User-Agent", "cleanyourtv-launcher");
        try (InputStream in = connection.getInputStream(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[64 * 1024];
            for (int n; (n = in.read(buffer)) > 0; ) out.write(buffer, 0, n);
            return out.toByteArray();
        } finally {
            connection.disconnect();
        }
    }
}

package com.majnioui.tv.prayer;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.util.Log;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/**
 * Publishes upcoming prayer times as turns for the CleanYourTV launcher's game_day feed.
 * Shows directly under the clock: "PRAYER TIMES · NEWCASTLE", "Asr in 1h 24m", etc.
 */
public class PrayerProvider extends ContentProvider {
    private static final String TAG = "PrayerProvider";
    public static final String AUTHORITY = "com.majnioui.tv.prayer.feed";
    public static final Uri CONTENT_URI = Uri.parse("content://" + AUTHORITY + "/turns");

    private static final String[] COLUMNS = {
            "top_line",
            "word",
            "start_ms",
            "end_ms",
            "colour",
            "calendar",
            "turn_seconds"
    };

    private static final String PREFS_NAME = "prayer_prefs";
    private static final String KEY_DATE = "cached_date";
    private static final String KEY_PLACE = "place";

    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection, String[] selectionArgs, String sortOrder) {
        MatrixCursor cursor = new MatrixCursor(COLUMNS);
        Context ctx = getContext();
        if (ctx == null) return cursor;

        SharedPreferences prefs = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        String savedDate = prefs.getString(KEY_DATE, "");
        String today = new SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(new Date());

        if (!today.equals(savedDate)) {
            // Trigger background fetch if cache is stale
            PrayerScheduler.fetchTimingsAndSchedule(ctx);
        }

        String place = prefs.getString(KEY_PLACE, ctx.getString(R.string.place));
        String topLine = "PRAYER · " + place.toUpperCase(Locale.ROOT);

        Calendar now = Calendar.getInstance();
        long nowMs = now.getTimeInMillis();
        int nowMinute = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE);

        // Prayer names to publish: Fajr (0), Dhuhr (2), Asr (3), Maghrib (4), Isha (5)
        for (int i = 0; i < PrayerScheduler.NAMES.length; i++) {
            if (i == 1) continue; // Skip sunrise

            String name = PrayerScheduler.NAMES[i];
            int min = prefs.getInt("min_" + name, -1);
            if (min < 0) continue;

            Calendar prayerCal = (Calendar) now.clone();
            prayerCal.set(Calendar.HOUR_OF_DAY, min / 60);
            prayerCal.set(Calendar.MINUTE, min % 60);
            prayerCal.set(Calendar.SECOND, 0);
            prayerCal.set(Calendar.MILLISECOND, 0);

            long startMs = prayerCal.getTimeInMillis();
            // Live window for 20 minutes after start
            long endMs = startMs + 20 * 60 * 1000L;

            if (endMs > nowMs) {
                // Future prayer today or currently live
                int emerald = 0xFF2BB673; // Accent color matching Prayer Times
                cursor.addRow(new Object[] {
                        topLine,
                        name,
                        startMs,
                        endMs,
                        emerald,
                        "PrayerTimes",
                        30
                });
            }
        }

        // If all prayers for today have ended, show tomorrow's Fajr
        if (cursor.getCount() == 0) {
            int fajrMin = prefs.getInt("min_Fajr", -1);
            if (fajrMin >= 0) {
                Calendar tomorrowFajr = (Calendar) now.clone();
                tomorrowFajr.add(Calendar.DAY_OF_YEAR, 1);
                tomorrowFajr.set(Calendar.HOUR_OF_DAY, fajrMin / 60);
                tomorrowFajr.set(Calendar.MINUTE, fajrMin % 60);
                tomorrowFajr.set(Calendar.SECOND, 0);
                tomorrowFajr.set(Calendar.MILLISECOND, 0);

                long startMs = tomorrowFajr.getTimeInMillis();
                long endMs = startMs + 20 * 60 * 1000L;
                cursor.addRow(new Object[] {
                        topLine,
                        "Fajr",
                        startMs,
                        endMs,
                        0xFF2BB673,
                        "PrayerTimes",
                        30
                });
            }
        }

        return cursor;
    }

    @Override
    public String getType(Uri uri) {
        return "vnd.android.cursor.dir/vnd.tvhome.turns";
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        return null;
    }

    @Override
    public int delete(Uri uri, String selection, String[] selectionArgs) {
        return 0;
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) {
        return 0;
    }
}

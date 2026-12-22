package io.github.kanishksachdeva.continuewatching;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.media.tv.TvContract;
import android.provider.BaseColumns;
import android.util.Log;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Read-only access to the system Watch Next table. */
public final class WatchNextRepository {
    private static final String TAG = "ContinueWatching";
    static final int MAX_ITEMS = 8;
    static final long STALE_MILLIS = 90L * 24L * 60L * 60L * 1000L;
    private final android.content.ContentResolver resolver;
    private final PackageManager packageManager;

    public WatchNextRepository(Context context) {
        resolver = context.getContentResolver();
        packageManager = context.getPackageManager();
    }

    public static String[] projection() {
        return new String[] { BaseColumns._ID, TvContract.BaseTvColumns.COLUMN_PACKAGE_NAME,
                TvContract.WatchNextPrograms.COLUMN_TITLE, TvContract.WatchNextPrograms.COLUMN_EPISODE_TITLE,
                TvContract.WatchNextPrograms.COLUMN_SEASON_DISPLAY_NUMBER,
                TvContract.WatchNextPrograms.COLUMN_EPISODE_DISPLAY_NUMBER,
                TvContract.WatchNextPrograms.COLUMN_POSTER_ART_URI,
                TvContract.WatchNextPrograms.COLUMN_INTENT_URI,
                TvContract.WatchNextPrograms.COLUMN_WATCH_NEXT_TYPE,
                TvContract.WatchNextPrograms.COLUMN_LAST_ENGAGEMENT_TIME_UTC_MILLIS,
                TvContract.WatchNextPrograms.COLUMN_LAST_PLAYBACK_POSITION_MILLIS,
                TvContract.WatchNextPrograms.COLUMN_DURATION_MILLIS,
                TvContract.WatchNextPrograms.COLUMN_SEARCHABLE };
    }

    private static String[] fallbackProjection() {
        return new String[] { BaseColumns._ID, TvContract.BaseTvColumns.COLUMN_PACKAGE_NAME,
                TvContract.WatchNextPrograms.COLUMN_TITLE, TvContract.WatchNextPrograms.COLUMN_EPISODE_TITLE,
                TvContract.WatchNextPrograms.COLUMN_INTENT_URI,
                TvContract.WatchNextPrograms.COLUMN_LAST_ENGAGEMENT_TIME_UTC_MILLIS,
                TvContract.WatchNextPrograms.COLUMN_LAST_PLAYBACK_POSITION_MILLIS,
                TvContract.WatchNextPrograms.COLUMN_DURATION_MILLIS,
                TvContract.WatchNextPrograms.COLUMN_WATCH_NEXT_TYPE };
    }

    public List<WatchNextItem> query() throws SecurityException {
        try {
            return read(projection());
        } catch (SecurityException e) {
            throw e;
        } catch (android.database.sqlite.SQLiteException | IllegalArgumentException e) {
            try {
                return read(fallbackProjection());
            } catch (SecurityException se) {
                throw se;
            } catch (RuntimeException ignored) {
                logFailure(ignored);
                return Collections.emptyList();
            }
        } catch (RuntimeException e) {
            logFailure(e);
            return Collections.emptyList();
        }
    }

    private List<WatchNextItem> read(String[] columns) {
        try (Cursor cursor = resolver.query(TvContract.WatchNextPrograms.CONTENT_URI, columns,
                null, null, null)) {
            if (cursor == null) return Collections.emptyList();
            long now = System.currentTimeMillis();
            ArrayList<WatchNextItem> rows = new ArrayList<>();
            while (cursor.moveToNext()) {
                WatchNextItem item = readRow(cursor, now);
                if (item != null) rows.add(item);
            }
            return select(rows);
        }
    }


    static boolean keepRow(long engagementMillis, long positionMillis, long durationMillis, long nowMillis) {
        if (positionMillis < 0 || durationMillis < 0) return false;
        if (durationMillis > 0 && positionMillis > 0
                && (double) positionMillis / (double) durationMillis > 0.95d) {
            return false;
        }
        if (engagementMillis > 0 && nowMillis - engagementMillis > STALE_MILLIS) return false;
        return true;
    }

    static List<WatchNextItem> select(List<WatchNextItem> items) {
        Map<String, WatchNextItem> unique = new HashMap<>();
        for (WatchNextItem item : items) {
            if (item == null) continue;
            String key = dedupeKey(item);
            WatchNextItem old = unique.get(key);
            if (old == null || better(item, old)) unique.put(key, item);
        }
        ArrayList<WatchNextItem> result = new ArrayList<>(unique.values());
        result.sort(Comparator.comparing(WatchNextItem::isInProgress).reversed()
                .thenComparing(Comparator.comparingLong((WatchNextItem i) -> i.lastEngagementTimeUtcMillis).reversed())
                .thenComparing(i -> i.title.toLowerCase(Locale.ROOT))
                .thenComparingLong(i -> i.rowId));
        return result.size() > MAX_ITEMS ? new ArrayList<>(result.subList(0, MAX_ITEMS)) : result;
    }

    private WatchNextItem readRow(Cursor c, long now) {
        String title = string(c, TvContract.WatchNextPrograms.COLUMN_TITLE);
        String pkg = string(c, TvContract.BaseTvColumns.COLUMN_PACKAGE_NAME);
        if (title == null || title.trim().isEmpty() || pkg == null || pkg.trim().isEmpty()) return null;
        long engagement = number(c, TvContract.WatchNextPrograms.COLUMN_LAST_ENGAGEMENT_TIME_UTC_MILLIS);
        long position = number(c, TvContract.WatchNextPrograms.COLUMN_LAST_PLAYBACK_POSITION_MILLIS);
        long duration = number(c, TvContract.WatchNextPrograms.COLUMN_DURATION_MILLIS);
        if (!keepRow(engagement, position, duration, now)) return null;
        String cleanPackage = pkg.trim();
        return new WatchNextItem(number(c, BaseColumns._ID), title.trim(),
                string(c, TvContract.WatchNextPrograms.COLUMN_EPISODE_TITLE), cleanPackage,
                applicationLabel(cleanPackage), string(c, TvContract.WatchNextPrograms.COLUMN_INTENT_URI),
                string(c, TvContract.WatchNextPrograms.COLUMN_POSTER_ART_URI), null, engagement, position,
                duration, (int) number(c, TvContract.WatchNextPrograms.COLUMN_WATCH_NEXT_TYPE),
                number(c, TvContract.WatchNextPrograms.COLUMN_SEASON_DISPLAY_NUMBER),
                number(c, TvContract.WatchNextPrograms.COLUMN_EPISODE_DISPLAY_NUMBER));
    }

    private String applicationLabel(String pkg) {
        try {
            ApplicationInfo info = packageManager.getApplicationInfo(pkg, 0);
            CharSequence label = packageManager.getApplicationLabel(info);
            return label == null || label.toString().trim().isEmpty() ? pkg : label.toString();
        } catch (PackageManager.NameNotFoundException e) {
            return pkg;
        } catch (RuntimeException e) {
            return pkg;
        }
    }

    static String dedupeKey(WatchNextItem item) {
        return item.packageName + "\u0000" + item.title.trim().toLowerCase(Locale.ROOT);
    }

    static boolean better(WatchNextItem a, WatchNextItem b) {
        if (a.lastEngagementTimeUtcMillis != b.lastEngagementTimeUtcMillis) {
            return a.lastEngagementTimeUtcMillis > b.lastEngagementTimeUtcMillis;
        }
        if (a.lastPlaybackPositionMillis != b.lastPlaybackPositionMillis) {
            return a.lastPlaybackPositionMillis > b.lastPlaybackPositionMillis;
        }
        return a.rowId > b.rowId;
    }

    private static String string(Cursor c, String column) {
        int i = c.getColumnIndex(column);
        return i < 0 || c.isNull(i) ? null : c.getString(i);
    }

    private static long number(Cursor c, String column) {
        int i = c.getColumnIndex(column);
        return i < 0 || c.isNull(i) ? 0L : c.getLong(i);
    }

    private static void logFailure(RuntimeException e) {
        Log.e(TAG, "Watch Next query failed: " + e.getClass().getSimpleName());
    }
}

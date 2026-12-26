package com.gathin.tvhome.prayer;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.Binder;
import android.os.Bundle;

import java.time.Instant;
import java.time.LocalDate;

/** Hands today's times and the weather to the launcher, which is signed with the same key. Read only. */
public class DataProvider extends ContentProvider {
    static final Uri URI = Uri.parse("content://com.gathin.tvhome.prayer.data");

    static void changed(Context ctx) {
        ctx.getContentResolver().notifyChange(URI, null);
    }

    @Override
    public Bundle call(String method, String arg, Bundle extras) {
        Context ctx = getContext();
        // A provider's permission does not cover call(): ask for it here.
        ctx.enforceCallingOrSelfPermission("com.gathin.tvhome.prayer.READ", "prayer data");
        if (!"today".equals(method)) return null;
        long id = Binder.clearCallingIdentity();
        try {
            // Also puts the alarm back if the app was force-stopped, which drops it.
            Alarms.schedule(ctx);
            Prefs p = new Prefs(ctx);
            LocalDate day = Zones.today(Instant.now());
            Times t = p.times(day);
            int[] at = new int[5];
            for (int i = 0; i < 5; i++) at[i] = Zones.minutes(t.at[i], day);
            Bundle b = new Bundle();
            b.putLong("day", day.toEpochDay());
            b.putIntArray("at", at);
            b.putInt("sunrise", Zones.minutes(t.sunrise, day));
            b.putInt("fajr_tomorrow", Zones.minutes(p.times(day.plusDays(1)).at[0], day.plusDays(1)));
            b.putString("city", p.city());
            if (Weather.fresh(p)) b.putInt("temperature", p.p.getInt("temperature", 0));
            Weather.refresh(ctx);
            return b;
        } finally {
            Binder.restoreCallingIdentity(id);
        }
    }

    @Override public boolean onCreate() { return true; }
    @Override public Cursor query(Uri u, String[] a, String b, String[] c, String d) { return null; }
    @Override public String getType(Uri u) { return null; }
    @Override public Uri insert(Uri u, ContentValues v) { return null; }
    @Override public int delete(Uri u, String s, String[] a) { return 0; }
    @Override public int update(Uri u, ContentValues v, String s, String[] a) { return 0; }
}

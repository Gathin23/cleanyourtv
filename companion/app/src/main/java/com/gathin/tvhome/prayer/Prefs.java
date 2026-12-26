package com.gathin.tvhome.prayer;

import android.content.Context;
import android.content.SharedPreferences;

import java.time.LocalDate;

/** What the owner chose. */
final class Prefs {
    final SharedPreferences p;

    Prefs(Context ctx) {
        p = ctx.getSharedPreferences("prayer", Context.MODE_PRIVATE);
    }

    String country() { return p.getString("country", "EG"); }
    String city() { return p.getString("city", "القاهرة"); }
    double latitude() { return Double.parseDouble(p.getString("lat", "30.0626")); }
    double longitude() { return Double.parseDouble(p.getString("lon", "31.2497")); }
    String zone() { return p.getString("zone", "Africa/Cairo"); }
    String method() { return p.getString("method", "auto"); }
    boolean hanafi() { return p.getBoolean("hanafi", false); }
    int adjust(int i) { return p.getInt("adjust" + i, 0); }
    boolean on(int i) { return p.getBoolean("on" + i, true); }
    boolean strip() { return p.getBoolean("strip", true); }
    boolean pause() { return p.getBoolean("pause", true); }
    boolean wake() { return p.getBoolean("wake", false); }
    String voice(boolean fajr) { return p.getString(fajr ? "voice_fajr" : "voice", fajr ? "patara" : "beirut"); }
    int volume() { return p.getInt("volume", 80); }

    void set(String key, Object value) {
        SharedPreferences.Editor e = p.edit();
        if (value instanceof Boolean) e.putBoolean(key, (Boolean) value);
        else if (value instanceof Integer) e.putInt(key, (Integer) value);
        else if (value instanceof Long) e.putLong(key, (Long) value);
        else e.putString(key, String.valueOf(value));
        e.apply();
    }

    Times times(LocalDate day) {
        return Times.of(day, latitude(), longitude(), country(), method(), hanafi(),
                new int[]{adjust(0), adjust(1), adjust(2), adjust(3), adjust(4)});
    }
}

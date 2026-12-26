package com.gathin.tvhome;

import android.content.ContentResolver;
import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;

import java.time.LocalDate;

/**
 * Today's prayer times and weather as the Islamic home screen shows them. The launcher neither calculates nor
 * downloads anything: the companion app (companion/) hands these over. Without it they are sample values, and
 * {@link #demo} makes every place that shows them say so.
 */
final class Prayer {
    static final String[] NAMES = {"الفجر", "الظهر", "العصر", "المغرب", "العشاء"};
    static final String DATA = "content://com.gathin.tvhome.prayer.data";
    static final int NO_TEMPERATURE = Integer.MIN_VALUE;
    private static final int DAY = 24 * 60;

    /** Minutes after midnight, in the order of NAMES. */
    final int[] at;
    final int sunrise, fajrTomorrow;
    final String city;
    final int temperature;
    final boolean demo;

    Prayer(int[] at, int sunrise, int fajrTomorrow, String city, int temperature, boolean demo) {
        this.at = at;
        this.sunrise = sunrise;
        this.fajrTomorrow = fajrTomorrow;
        this.city = city;
        this.temperature = temperature;
        this.demo = demo;
    }

    static Prayer sample() {
        return new Prayer(new int[]{5 * 60 + 15, 11 * 60 + 55, 14 * 60 + 45, 17 * 60, 18 * 60 + 25}, 6 * 60 + 47, 5 * 60 + 15,
                "القاهرة", 16, true);
    }

    /** What the companion last said, if that was today: Home's first frame does not wait for it. */
    static Prayer saved(Context ctx) {
        SharedPreferences p = ctx.getSharedPreferences("prayer_data", Context.MODE_PRIVATE);
        try {
            if (p.getLong("day", -1) != LocalDate.now().toEpochDay()) return p.contains("day") ? ask(ctx) : sample();
            String[] f = p.getString("times", "").split(",");
            int[] v = new int[7];
            for (int i = 0; i < 7; i++) v[i] = Integer.parseInt(f[i]);
            return new Prayer(java.util.Arrays.copyOf(v, 5), v[5], v[6], p.getString("city", ""), NO_TEMPERATURE, false);
        } catch (RuntimeException e) {
            return sample();
        }
    }

    /** Asks the companion, which is started for it if needed: not on the main thread, but for the first frame of a new day. */
    static Prayer ask(Context ctx) {
        try {
            ContentResolver r = ctx.getContentResolver();
            Bundle b = r.call(Uri.parse(DATA), "today", null, null);
            int[] at = b == null ? null : b.getIntArray("at");
            if (at == null || at.length != 5) return sample();
            Prayer p = new Prayer(at, b.getInt("sunrise"), b.getInt("fajr_tomorrow"), b.getString("city", ""),
                    b.getInt("temperature", NO_TEMPERATURE), false);
            StringBuilder s = new StringBuilder();
            for (int m : at) s.append(m).append(',');
            ctx.getSharedPreferences("prayer_data", Context.MODE_PRIVATE).edit().putLong("day", b.getLong("day"))
                    .putString("times", s.append(p.sunrise).append(',').append(p.fajrTomorrow).toString())
                    .putString("city", p.city).apply();
            return p;
        } catch (RuntimeException e) {   // not installed, or signed with another key
            Log.w("TvHome.Prayer", "no companion: " + e);
            return sample();
        }
    }

    /** The time on a card: after Isha the first card is tomorrow's Fajr. */
    int shown(int i, int now) {
        return i == 0 && now >= at[4] ? fajrTomorrow : at[i];
    }

    /** The next prayer after this minute; after Isha, tomorrow's Fajr. */
    int next(int now) {
        for (int i = 0; i < at.length; i++) if (at[i] > now) return i;
        return 0;
    }

    int minutesToNext(int now) {
        int i = next(now);
        return (shown(i, now) - now + DAY) % DAY;
    }

    /** The background's part of the day: fajr until half an hour after sunrise, maghrib from half an hour before sunset. */
    String period(int now) {
        if (now < at[0]) return "night";
        if (now < sunrise + 30) return "fajr";
        if (now < at[3] - 30) return "day";
        return now < at[4] ? "maghrib" : "night";
    }

    static int nowMinutes() {
        java.time.LocalTime t = java.time.LocalTime.now();
        return t.getHour() * 60 + t.getMinute();
    }
}

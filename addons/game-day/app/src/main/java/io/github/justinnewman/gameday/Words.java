package io.github.justinnewman.gameday;

import android.content.Context;
import android.content.res.Resources;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * The TV's language for the screens and for what Home is handed. The sport, the colour and a fetch error stay in
 * English in the calendar list, the setup file and the saved status; they are translated only when shown.
 */
final class Words {
    private Words() {
    }

    /** Call before building turns, so their top line names a game in the TV's language. */
    static void load(Context c) {
        Titles.matchupFormat = c.getString(R.string.matchup);
    }

    static String sport(Context c, Sport s) {
        return c.getResources().getStringArray(R.array.sport_names)[s.ordinal()];
    }

    static String word(Context c, Sport s) {
        return c.getResources().getStringArray(R.array.sport_words)[s.ordinal()];
    }

    /** The translation of a word in front of the countdown, as {@link Titles#word} gives it. */
    static String word(Context c, String english) {
        for (Sport s : Sport.values()) {
            if (s.word().equals(english)) return word(c, s);
        }
        return english;
    }

    static String colour(Context c, int index) {
        Resources r = c.getResources();
        return c.getString(R.string.colour_shade, r.getStringArray(R.array.colour_names)[index % Palette.COLUMNS],
                r.getStringArray(R.array.shade_names)[index / Palette.COLUMNS]);
    }

    /** {@link Ago#text} in the TV's language. */
    static String ago(Context c, long nowMs, long thenMs) {
        if (thenMs <= 0) return c.getString(R.string.never);
        long minutes = Math.max(0, nowMs - thenMs) / 60_000L;
        if (minutes < 1) return c.getString(R.string.just_now);
        if (minutes < 60) return count(c, R.plurals.minutes_ago, minutes);
        if (minutes < 24 * 60) return count(c, R.plurals.hours_ago, minutes / 60);
        if (minutes < 48 * 60) return c.getString(R.string.yesterday);
        return count(c, R.plurals.days_ago, minutes / (24 * 60));
    }

    private static String count(Context c, int plural, long n) {
        return c.getResources().getQuantityString(plural, (int) n, (int) n);
    }

    /** {@link Repository#when}, with a 24 hour clock and Portuguese days on a Portuguese TV. */
    static String when(Schedule.Turn t, ZoneId zone) {
        Locale locale = Locale.getDefault();
        if (!"pt".equals(locale.getLanguage())) return Repository.when(t, zone);
        return DateTimeFormatter.ofPattern("EEE HH:mm", locale).format(Instant.ofEpochMilli(t.startMs).atZone(zone));
    }

    /** A fetch error as {@link Fetcher} or {@link Ics} saved it, in the TV's language. */
    static String error(Context c, String english) {
        switch (english) {
            case "No answer": return c.getString(R.string.error_no_answer);
            case "Too many redirects": return c.getString(R.string.error_too_many_redirects);
            case "Over 5 MB": return c.getString(R.string.error_too_big);
            case "Not a calendar link": return c.getString(R.string.error_not_calendar);
            default:
                String code = english.substring(english.indexOf('(') + 1).replace(")", "");
                if (english.startsWith("Link moved (")) return c.getString(R.string.error_link_moved, code);
                if (english.startsWith("Link refused (")) return c.getString(R.string.error_link_refused, code);
                return english;
        }
    }
}

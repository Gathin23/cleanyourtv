package dev.mpauwels.releases;

import android.content.Context;

import java.util.Locale;

/**
 * The words that the plain classes write into a release or a download. English until {@link MainActivity} puts in
 * the TV's language, so the JVM tests read them without Android resources.
 */
final class Words {
    static String film = "Film", season = "Season %1$d", digital = "Digital release", physical = "Physical release",
            cinemas = "In cinemas", importing = "Importing", paused = "Paused", amount = "%1$.1f of %2$.1f GB";
    /** How the sizes are written: a decimal comma on a Portuguese TV, a point elsewhere. */
    static Locale numbers = Locale.ROOT;

    private Words() {
    }

    static void load(Context c) {
        film = c.getString(R.string.film);
        season = c.getString(R.string.season_number);
        digital = c.getString(R.string.digital_release);
        physical = c.getString(R.string.physical_release);
        cinemas = c.getString(R.string.in_cinemas);
        importing = c.getString(R.string.importing);
        paused = c.getString(R.string.paused);
        amount = c.getString(R.string.amount);
        numbers = "pt".equals(Locale.getDefault().getLanguage()) ? Locale.getDefault() : Locale.ROOT;
    }
}

package com.gathin.hindipanchang;

import android.content.Context;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Gregorian dates in the TV's language where it has patterns (values/strings.xml), in English otherwise. */
final class Dates {
    private Dates() {}

    static String format(Context context, int patternRes, LocalDate date) {
        Locale locale = Locale.forLanguageTag(context.getString(R.string.date_locale));
        String text = DateTimeFormatter.ofPattern(context.getString(patternRes), locale).format(date);
        // Portuguese writes weekdays and months in lower case; these start a line.
        return text.substring(0, 1).toUpperCase(locale) + text.substring(1);
    }
}

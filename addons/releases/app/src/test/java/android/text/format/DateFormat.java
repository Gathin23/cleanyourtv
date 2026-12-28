package android.text.format;

import java.util.Locale;

/** Test stand-in for the one call MainActivity makes: android.jar's stub returns null, which DateTimeFormatter refuses. */
public class DateFormat {
    public static String getBestDateTimePattern(Locale locale, String skeleton) {
        return "EEEE d MMMM";
    }
}

package io.github.nickld.frigateglance;

import java.util.Locale;
import java.util.LinkedHashMap;
import java.util.Map;

/** The card's footer: which button does what, in words a remote's owner recognises. */
final class CardText {
    private static final Map<String, String> SHORT = Map.of(
            "KEYCODE_DPAD_LEFT", "◀",
            "KEYCODE_DPAD_RIGHT", "▶",
            "KEYCODE_DPAD_UP", "▲",
            "KEYCODE_DPAD_DOWN", "▼");
    private static final Map<String, Integer> COLOURS = Map.of(
            "KEYCODE_PROG_RED", R.string.key_red,
            "KEYCODE_PROG_GREEN", R.string.key_green,
            "KEYCODE_PROG_YELLOW", R.string.key_yellow,
            "KEYCODE_PROG_BLUE", R.string.key_blue);

    private CardText() {}

    static String footer(Words w, String dismissKey, String snoozeKey, int snoozeMinutes) {
        return footer(w, dismissKey, snoozeKey, snoozeMinutes, null);
    }

    /** fullscreenKey null while the full screen feature is off. Keys that need a hold get a pill on the card, no word. */
    static String footer(Words w, String dismissKey, String snoozeKey, int snoozeMinutes, String fullscreenKey) {
        return String.join(" · ", parts(w, dismissKey, snoozeKey, snoozeMinutes, fullscreenKey).values());
    }

    /** The footer's actions in order (KeyRules.DISMISS, SNOOZE, FULLSCREEN) with their labels. */
    static Map<Integer, String> parts(Words w, String dismissKey, String snoozeKey, int snoozeMinutes, String fullscreenKey) {
        Map<Integer, String> m = new LinkedHashMap<>();
        m.put(KeyRules.DISMISS, w.get(R.string.footer_dismiss, key(w, dismissKey)));
        m.put(KeyRules.SNOOZE, w.get(R.string.footer_snooze, key(w, snoozeKey), duration(w, snoozeMinutes)));
        if (fullscreenKey != null) m.put(KeyRules.FULLSCREEN, w.get(R.string.footer_fullscreen, key(w, fullscreenKey)));
        return m;
    }

    /** Shown over an empty picture when Frigate sends no frame: what went wrong, and where to fix it. */
    static String noPicture(Words w, boolean newCertificate, String error) {
        if (newCertificate) return w.get(R.string.no_picture_certificate);
        if (error == null || error.isEmpty()) return w.get(R.string.no_picture);
        // An SSL or socket error arrives as "java.net.Foo: why"; the class name means nothing on a TV.
        return w.get(R.string.no_picture_why, error.replaceFirst("^([a-z]+\\.)+[A-Za-z]+(Exception|Error): ", ""));
    }

    static String duration(Words w, int minutes) {
        return minutes % 60 == 0 ? w.get(R.string.duration_hours, minutes / 60) : w.get(R.string.duration_minutes, minutes);
    }

    static String key(Words w, String name) {
        String s = SHORT.get(name);
        if (s != null) return s;
        Integer colour = COLOURS.get(name);
        if (colour != null) return w.get(colour);
        String[] words = name.replaceFirst("^KEYCODE_", "").toLowerCase(Locale.ROOT).split("_");
        StringBuilder out = new StringBuilder();
        for (String word : words) {
            if (word.isEmpty()) continue;
            if (out.length() > 0) out.append(' ');
            out.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        }
        return out.toString();
    }
}

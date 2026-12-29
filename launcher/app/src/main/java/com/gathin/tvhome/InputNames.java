package com.gathin.tvhome;

import java.util.Locale;

/**
 * Philips (TP Vision) saves an input's name from its Sources menu as "Name&TYPE", the type picking the icon there
 * ("Xbox&GAME_CONSOLE", "Ordinateur&COMPUTER"), and an unnamed port as the text "null". Shown as is, the Inputs
 * menu read "Xbox&GAME_CONSOLE · HDMI 1" and "null · HDMI 4". This gives "🎮 Xbox" and no name; the TV's own
 * setting is left as it is.
 */
final class InputNames {
    private InputNames() {
    }

    /**
     * An HDMI-CEC device's own name, or null when it has none. Android then answers with the label of the TV's
     * input service, so a Sony BRAVIA listed a nameless device as "ExternalTvInput · HDMI 3".
     */
    static CharSequence device(CharSequence label, CharSequence serviceLabel) {
        if (label == null || label.toString().trim().isEmpty()) return null;
        return serviceLabel != null && label.toString().contentEquals(serviceLabel) ? null : label;
    }

    static String tidy(CharSequence raw) {
        if (raw == null) return null;
        String s = raw.toString().trim();
        if (s.isEmpty() || s.equals("null")) return null;
        int amp = s.lastIndexOf('&');
        if (amp < 0) return s;
        String type = s.substring(amp + 1);
        // Only a type in Philips' form (three or more capitals, digits or underscores, or "PC") is taken off, so "Tom & Jerry" stays.
        if (!type.matches("[A-Z][A-Z0-9_]{2,}") && !type.equals("PC")) return s;
        String name = s.substring(0, amp).trim();
        String emoji = emoji(type);
        if (name.isEmpty()) return emoji;
        return emoji == null ? name : emoji + " " + name;
    }

    private static String emoji(String type) {
        String t = type.toUpperCase(Locale.ROOT);
        if (t.contains("GAME")) return "🎮";                                                   // 🎮
        if (t.contains("COMPUTER") || t.equals("PC")) return "💻";                             // 💻
        if (t.contains("BLU") || t.contains("DVD") || t.contains("DISC")) return "📀";         // 📀
        if (t.contains("BOX") || t.contains("STB") || t.contains("SAT") || t.contains("CABLE")) return "📡"; // 📡
        if (t.contains("AUDIO") || t.contains("SOUND") || t.contains("AMP")) return "🔊";      // 🔊
        if (t.contains("CAM")) return "📷";                                                    // 📷
        return null;
    }
}

package io.github.nickld.frigateglance;

/** Whether a button pressed in the key picker may become a card key, and if not, the reason shown to the owner. */
final class KeyChoice {
    private KeyChoice() {}

    static String problem(Words w, String key, String otherKey) {
        return problem(w, key, otherKey, w.get(R.string.action_other_card));
    }

    /** others: name of each other card key ("Snooze", "Full screen") to its key. */
    static String problem(Words w, String key, java.util.Map<String, String> others) {
        String p = problem(w, key, "", "");
        if (p != null) return p;
        for (java.util.Map.Entry<String, String> e : others.entrySet()) {
            if (key.equals(e.getValue())) return w.get(R.string.choice_taken, e.getKey());
        }
        return null;
    }

    /** Null when the key can be used; otherwise one sentence saying why not. */
    static String problem(Words w, String key, String otherKey, String otherName) {
        switch (key) {
            case "KEYCODE_DPAD_CENTER":
            case "KEYCODE_ENTER":
                return w.get(R.string.choice_ok);
            case "KEYCODE_BACK":
                return w.get(R.string.choice_back);
            case "KEYCODE_HOME":
                return w.get(R.string.choice_home);
            case "KEYCODE_UNKNOWN":
                return w.get(R.string.choice_unknown);
            default:
                break;
        }
        if (key.equals(otherKey)) return w.get(R.string.choice_taken, otherName);
        return null;
    }
}

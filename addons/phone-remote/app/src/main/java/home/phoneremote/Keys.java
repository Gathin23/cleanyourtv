package home.phoneremote;

import java.util.HashMap;
import java.util.Map;

/** The only keys the phone can press. Names come from the phone, numbers are Android key codes. */
final class Keys {
    private static final Map<String, Integer> MAP = new HashMap<>();

    static {
        MAP.put("up", 19);
        MAP.put("down", 20);
        MAP.put("left", 21);
        MAP.put("right", 22);
        MAP.put("ok", 23);
        MAP.put("back", 4);
        MAP.put("home", 3);
        MAP.put("play", 85);
        MAP.put("volup", 24);
        MAP.put("voldown", 25);
        MAP.put("mute", 164);
        MAP.put("power", 26);
        MAP.put("menu", 82);
        MAP.put("enter", 66);
        MAP.put("del", 67);
    }

    private Keys() {}

    /** The key code for a name, or -1. */
    static int code(String name) {
        Integer c = name == null ? null : MAP.get(name);
        return c == null ? -1 : c;
    }

    static boolean allowed(int code) { return MAP.containsValue(code); }
}

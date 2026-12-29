package io.github.kanishksachdeva.continuewatching;

import java.util.Locale;

/** Checks applied to a provider's package and deep-link URI before an item is opened. */
final class WatchLaunch {
    private WatchLaunch() {}

    static boolean allowedScheme(String scheme) {
        if (scheme == null) return false;
        String value = scheme.toLowerCase(Locale.ROOT);
        return "http".equals(value) || "https".equals(value) || "intent".equals(value)
                || "youtube".equals(value) || "vnd.youtube".equals(value);
    }

    static boolean validPackage(String packageName) {
        if (packageName == null) return false;
        return packageName.matches("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+");
    }
}

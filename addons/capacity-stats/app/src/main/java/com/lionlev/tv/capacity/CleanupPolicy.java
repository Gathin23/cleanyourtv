package com.lionlev.tv.capacity;

import java.util.Set;

/** Conservative allow-list: only ordinary, explicitly selected TV apps. */
final class CleanupPolicy {
    static boolean protectedApp(String name, String self, Set<String> homes) {
        return name == null || name.equals(self) || homes.contains(name)
                || name.startsWith("com.gathin.") || name.startsWith("com.android.")
                || name.startsWith("com.tcl.") || name.equals("com.google.android.gms")
                || name.equals("com.google.android.apps.mediashell")
                || name.equals("com.google.android.tvlauncher")
                || name.equals("com.google.android.apps.tv.launcherx")
                || name.equals("io.github.pbanddev.tatami")
                || name.toLowerCase(java.util.Locale.ROOT).contains("chromecast");
    }
    static boolean reviewable(String name, boolean eligible, Set<String> exceptions) {
        return eligible && !exceptions.contains(name);
    }

    static boolean eligible(String name, boolean system, String self, Set<String> homes) {
        return !system && !protectedApp(name, self, homes);
    }
}

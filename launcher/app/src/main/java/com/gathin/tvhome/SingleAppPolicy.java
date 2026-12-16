package com.gathin.tvhome;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Policy defining which heavy media packages may be trimmed when switching apps on low-RAM TVs.
 */
public final class SingleAppPolicy {

    private static final String MYTV_PACKAGE = "vn.mytvnet.b2cott";
    private static final String MYTV_SHORTCUT_PREFIX = "com.antigem.ch.";

    /** Default set of heavy streaming/browser packages eligible for single-app cleanup. */
    public static final Set<String> DEFAULT_HEAVY_MEDIA = Collections.unmodifiableSet(
            new LinkedHashSet<>(Arrays.asList(
                    "vn.mytvnet.b2cott",
                    "com.google.android.youtube.tv",
                    "com.tcl.browser",
                    "net.fptplay.ottbox",
                    "vng.zing.mp3",
                    "com.hisense.odinbrowser",
                    "com.internet.tvbrowser"
            )));

    /** System packages that must never be killed by the single-app cleanup policy. */
    public static final Set<String> PROTECTED_SYSTEM = Collections.unmodifiableSet(
            new LinkedHashSet<>(Arrays.asList(
                    "com.android.systemui",
                    "com.android.tv.settings",
                    "com.android.settings"
            )));

    private SingleAppPolicy() {
    }

    /** Returns {@code true} if {@code pkg} is one of the tracked heavy media packages. */
    public static boolean isMediaPackage(String pkg) {
        return pkg != null && DEFAULT_HEAVY_MEDIA.contains(pkg);
    }

    /** Returns {@code true} if {@code pkg} is a MyTV channel shortcut wrapper package. */
    public static boolean isMyTvShortcut(String pkg) {
        return pkg != null && pkg.startsWith(MYTV_SHORTCUT_PREFIX);
    }

    /** Returns {@code true} for translucent overlay screens like Quick Settings that must not kill active media. */
    public static boolean isOverlayTarget(String target) {
        if (target == null) return false;
        String clean = target.trim();
        return clean.equals(".QuickSettingsActivity") || clean.endsWith("/.QuickSettingsActivity");
    }

    /**
     * Activity/component-aware overload of {@link #targetsToKillOnOpen(String, String, String)}
     * that preserves active media when launching overlay screens such as Quick Settings.
     */
    public static List<String> targetsToKillOnTarget(
            String previousMediaPkg, String nextTarget, String launcherPkg) {
        if (isOverlayTarget(nextTarget)) {
            return Collections.emptyList();
        }
        String clean = nextTarget == null ? "" : nextTarget.trim();
        String nextPkg = clean;
        if (!clean.startsWith("input:")) {
            int slash = clean.indexOf('/');
            if (slash > 0) nextPkg = clean.substring(0, slash).trim();
        }
        return targetsToKillOnOpen(previousMediaPkg, nextPkg, launcherPkg);
    }

    /**
     * Returns the packages to stop when transitioning from {@code previousMediaPkg} to
     * {@code nextPkg}. Never targets {@code launcherPkg}, {@link #PROTECTED_SYSTEM},
     * {@code nextPkg}, non-media apps, or MyTV when handing off from a {@code com.antigem.ch.*}
     * channel shortcut.
     */
    public static List<String> targetsToKillOnOpen(
            String previousMediaPkg, String nextPkg, String launcherPkg) {
        if (previousMediaPkg == null || previousMediaPkg.isEmpty()) {
            return Collections.emptyList();
        }
        if (!isMediaPackage(previousMediaPkg)
                || PROTECTED_SYSTEM.contains(previousMediaPkg)
                || previousMediaPkg.equals(launcherPkg)
                || previousMediaPkg.equals(nextPkg)) {
            return Collections.emptyList();
        }
        if (MYTV_PACKAGE.equals(previousMediaPkg) && isMyTvShortcut(nextPkg)) {
            return Collections.emptyList();
        }
        return Collections.singletonList(previousMediaPkg);
    }
}

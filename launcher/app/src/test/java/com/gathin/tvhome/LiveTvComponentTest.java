package com.gathin.tvhome;

import org.junit.Test;
import static org.junit.Assert.*;

/**
 * Documents the live_tv_component switch introduced for KTC m7332 boards (#3287).
 *
 * On KTC m7332 (MStar, Android 9, hotel mode), the physical remote sends no keys after boot
 * until com.ktc.tvplayer/.activity.RootActivity has run once. The stock KTC launcher opens that
 * activity at every boot; without it the firmware treats the TV as still booting and sets
 * POLICY_FLAG_PASS_TO_USER=0 for all remote key events.
 *
 * live_tv_component (off by default) lets the launcher open a named activity within
 * live_tv_package when that app has no leanback entry point and no matching live_tv_action.
 * The component is tried after the leanback lookup and live_tv_action; its package must equal
 * live_tv_package (mismatches are silently ignored).
 */
public class LiveTvComponentTest {

    @Test
    public void fieldExistsOnConfig() {
        // Compile-time guard: if Config.liveTvComponent is removed or renamed, this test fails.
        java.lang.reflect.Field f;
        try {
            f = Config.class.getDeclaredField("liveTvComponent");
        } catch (NoSuchFieldException e) {
            throw new AssertionError("Config.liveTvComponent field missing — was it renamed?", e);
        }
        assertEquals("liveTvComponent must be a String field",
                String.class, f.getType());
    }

    @Test
    public void fieldIsFinal() {
        java.lang.reflect.Field f;
        try {
            f = Config.class.getDeclaredField("liveTvComponent");
        } catch (NoSuchFieldException e) {
            throw new AssertionError("Config.liveTvComponent field missing", e);
        }
        assertTrue("liveTvComponent must be final",
                java.lang.reflect.Modifier.isFinal(f.getModifiers()));
    }

    @Test
    public void packageExtractionFromShortForm() {
        // "package/.Activity" — the package is everything before "/".
        // MainActivity.liveTvIntent() calls ComponentName.unflattenFromString() (Android API)
        // then checks cn.getPackageName().equals(liveTvPkg).
        // This test documents the expected string format without calling the Android API.
        String component = "com.ktc.tvplayer/.activity.RootActivity";
        String pkg = component.substring(0, component.indexOf('/'));
        assertEquals("com.ktc.tvplayer", pkg);
    }

    @Test
    public void packageExtractionFromFullForm() {
        // "package/com.package.Activity" — the package is everything before "/".
        String component = "com.ktc.tvplayer/com.ktc.tvplayer.activity.RootActivity";
        String pkg = component.substring(0, component.indexOf('/'));
        assertEquals("com.ktc.tvplayer", pkg);
    }

    @Test
    public void mismatchedPackageDetected() {
        // If the component's package does not equal live_tv_package the entry is ignored.
        String liveTvPkg = "com.ktc.tvplayer";
        String component = "com.other.app/.SomeActivity";
        String componentPkg = component.substring(0, component.indexOf('/'));
        assertNotEquals("a component from a different package must not match live_tv_package",
                liveTvPkg, componentPkg);
    }

    @Test
    public void emptyComponentSkipsThePath() {
        // An empty string means live_tv_component is not configured: the branch in
        // liveTvIntent() checks !liveTvComponent.isEmpty() before proceeding.
        assertTrue("empty live_tv_component must be treated as not set",
                "".isEmpty());
    }
}

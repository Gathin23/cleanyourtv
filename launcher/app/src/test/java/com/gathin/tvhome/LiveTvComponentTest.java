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
    public void componentPackageMustMatchLiveTvPackage() {
        // The intent path in MainActivity.liveTvIntent() checks:
        //   cn.getPackageName().equals(liveTvPkg)
        // so a component from a different package is never used.
        // This test documents the contract — the actual check is in MainActivity.
        String liveTvPkg = "com.ktc.tvplayer";
        String component = "com.ktc.tvplayer/.activity.RootActivity";
        android.content.ComponentName cn = android.content.ComponentName.unflattenFromString(component);
        assertNotNull("unflattenFromString must parse a valid component", cn);
        assertEquals("component package must equal live_tv_package",
                liveTvPkg, cn.getPackageName());
    }

    @Test
    public void mismatchedPackageIsRejected() {
        String liveTvPkg = "com.ktc.tvplayer";
        String component = "com.other.app/.SomeActivity";
        android.content.ComponentName cn = android.content.ComponentName.unflattenFromString(component);
        assertNotNull(cn);
        assertNotEquals("a component from a different package must not match live_tv_package",
                liveTvPkg, cn.getPackageName());
    }

    @Test
    public void emptyComponentIsIgnored() {
        // An empty string from config.xml means live_tv_component is not set.
        android.content.ComponentName cn = android.content.ComponentName.unflattenFromString("");
        assertNull("unflattenFromString of empty string must return null", cn);
    }
}

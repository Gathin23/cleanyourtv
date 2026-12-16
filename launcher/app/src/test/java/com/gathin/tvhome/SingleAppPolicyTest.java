package com.gathin.tvhome;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.Test;

public class SingleAppPolicyTest {

    private static final String LAUNCHER = "com.gathin.tvhome";
    private static final String MYTV = "vn.mytvnet.b2cott";
    private static final String YOUTUBE = "com.google.android.youtube.tv";

    @Test
    public void defaultHeavyMediaAndProtectedSetsContainExpectedPackages() {
        List<String> expectedMedia = Arrays.asList(
                "vn.mytvnet.b2cott",
                "com.google.android.youtube.tv",
                "com.tcl.browser",
                "net.fptplay.ottbox",
                "vng.zing.mp3",
                "com.hisense.odinbrowser",
                "com.internet.tvbrowser");
        for (String pkg : expectedMedia) {
            assertTrue("Expected media package: " + pkg, SingleAppPolicy.isMediaPackage(pkg));
        }
        assertFalse(SingleAppPolicy.isMediaPackage(null));
        assertFalse(SingleAppPolicy.isMediaPackage(LAUNCHER));
        assertFalse(SingleAppPolicy.isMediaPackage("com.android.settings"));

        assertTrue(SingleAppPolicy.PROTECTED_SYSTEM.contains("com.android.systemui"));
        assertTrue(SingleAppPolicy.PROTECTED_SYSTEM.contains("com.android.tv.settings"));
        assertTrue(SingleAppPolicy.PROTECTED_SYSTEM.contains("com.android.settings"));
    }

    @Test
    public void isMyTvShortcutMatchesChannelShortcutPrefix() {
        assertTrue(SingleAppPolicy.isMyTvShortcut("com.antigem.ch.vtv1"));
        assertTrue(SingleAppPolicy.isMyTvShortcut("com.antigem.ch.htv7"));
        assertFalse(SingleAppPolicy.isMyTvShortcut(null));
        assertFalse(SingleAppPolicy.isMyTvShortcut(MYTV));
        assertFalse(SingleAppPolicy.isMyTvShortcut("com.antigem.other"));
    }

    @Test
    public void targetsToKillNeverIncludesProtectedLauncherSelfOrNonMedia() {
        assertEquals(Collections.emptyList(),
                SingleAppPolicy.targetsToKillOnOpen(LAUNCHER, YOUTUBE, LAUNCHER));
        assertEquals(Collections.emptyList(),
                SingleAppPolicy.targetsToKillOnOpen("com.android.systemui", YOUTUBE, LAUNCHER));
        assertEquals(Collections.emptyList(),
                SingleAppPolicy.targetsToKillOnOpen("com.android.tv.settings", YOUTUBE, LAUNCHER));
        assertEquals(Collections.emptyList(),
                SingleAppPolicy.targetsToKillOnOpen("com.android.settings", YOUTUBE, LAUNCHER));
        assertEquals(Collections.emptyList(),
                SingleAppPolicy.targetsToKillOnOpen(YOUTUBE, YOUTUBE, LAUNCHER));
        assertEquals(Collections.emptyList(),
                SingleAppPolicy.targetsToKillOnOpen("com.example.calculator", YOUTUBE, LAUNCHER));
        assertEquals(Collections.emptyList(),
                SingleAppPolicy.targetsToKillOnOpen(null, YOUTUBE, LAUNCHER));
    }

    @Test
    public void targetsToKillKillsPreviousHeavyMediaExceptMyTvHandoffFromShortcut() {
        for (String mediaPkg : SingleAppPolicy.DEFAULT_HEAVY_MEDIA) {
            String nextPkg = mediaPkg.equals(YOUTUBE) ? MYTV : YOUTUBE;
            assertEquals(Collections.singletonList(mediaPkg),
                    SingleAppPolicy.targetsToKillOnOpen(mediaPkg, nextPkg, LAUNCHER));
            assertEquals(Collections.singletonList(mediaPkg),
                    SingleAppPolicy.targetsToKillOnOpen(mediaPkg, LAUNCHER, LAUNCHER));
        }

        // Switching to a com.antigem.ch.* shortcut hands off to MyTV -> do NOT kill MyTV
        assertEquals(Collections.emptyList(),
                SingleAppPolicy.targetsToKillOnOpen(MYTV, "com.antigem.ch.vtv1", LAUNCHER));

        // Switching from YouTube to a MyTV channel shortcut SHOULD still kill YouTube
        assertEquals(Collections.singletonList(YOUTUBE),
                SingleAppPolicy.targetsToKillOnOpen(YOUTUBE, "com.antigem.ch.vtv1", LAUNCHER));
    }

    @Test
    public void overlayTargetsLikeQuickSettingsNeverKillBackgroundMedia() {
        assertTrue(SingleAppPolicy.isOverlayTarget("com.gathin.tvhome/.QuickSettingsActivity"));
        assertTrue(SingleAppPolicy.isOverlayTarget(".QuickSettingsActivity"));
        assertFalse(SingleAppPolicy.isOverlayTarget("com.gathin.tvhome/.MainActivity"));
        assertFalse(SingleAppPolicy.isOverlayTarget(YOUTUBE));

        assertEquals(Collections.emptyList(),
                SingleAppPolicy.targetsToKillOnTarget(MYTV, "com.gathin.tvhome/.QuickSettingsActivity", LAUNCHER));
        assertEquals(Collections.emptyList(),
                SingleAppPolicy.targetsToKillOnTarget(YOUTUBE, ".QuickSettingsActivity", LAUNCHER));
        assertEquals(Collections.singletonList(YOUTUBE),
                SingleAppPolicy.targetsToKillOnTarget(YOUTUBE, "net.fptplay.ottbox/.MainActivity", LAUNCHER));
    }
}

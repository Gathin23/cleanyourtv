package com.gathin.tvhome;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.view.KeyEvent;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class LauncherSettingsHelperTest {

    @Test
    public void formatAndStepTimeWrapHoursAndMinutesCleanly() {
        assertEquals("00:00", ProSettingsHelper.formatTimeOfDay(-10));
        assertEquals("20:05", ProSettingsHelper.formatTimeOfDay(20 * 60 + 5));
        assertEquals("23:59", ProSettingsHelper.formatTimeOfDay(2000));
        assertEquals("16:00 - 17:00", ProSettingsHelper.formatTimeWindow(960, 1020));

        assertEquals(21 * 60 + 15, ProSettingsHelper.stepHour(20 * 60 + 15, 1));
        assertEquals(0 * 60 + 15, ProSettingsHelper.stepHour(23 * 60 + 15, 1));
        assertEquals(23 * 60 + 15, ProSettingsHelper.stepHour(0 * 60 + 15, -1));

        assertEquals(20 * 60 + 20, ProSettingsHelper.stepMinute(20 * 60 + 15, 5));
        assertEquals(20 * 60 + 0, ProSettingsHelper.stepMinute(20 * 60 + 55, 5));
        assertEquals(20 * 60 + 55, ProSettingsHelper.stepMinute(20 * 60 + 0, -5));
    }

    @Test
    public void validatePinChangeChecksCurrentPinFormatAndConfirmation() {
        assertEquals(ProSettingsHelper.PinChangeError.INVALID_CURRENT,
                ProSettingsHelper.validatePinChange("2301", "0000", "4567", "4567"));
        assertEquals(ProSettingsHelper.PinChangeError.INVALID_CURRENT,
                ProSettingsHelper.validatePinChange("2301", "23", "4567", "4567"));
        assertEquals(ProSettingsHelper.PinChangeError.INVALID_NEW,
                ProSettingsHelper.validatePinChange("2301", "2301", "12a4", "12a4"));
        assertEquals(ProSettingsHelper.PinChangeError.MISMATCH,
                ProSettingsHelper.validatePinChange("2301", "2301", "4567", "4568"));
        assertEquals(ProSettingsHelper.PinChangeError.NONE,
                ProSettingsHelper.validatePinChange("2301", "2301", "4567", "4567"));
    }

    @Test
    public void sortAppOptionsDeduplicatesExcludesSelfAndPrioritizesPreferred() {
        List<ProSettingsHelper.AppOption> raw = Arrays.asList(
                new ProSettingsHelper.AppOption("YouTube", "com.google.android.youtube.tv"),
                new ProSettingsHelper.AppOption("Home", "com.gathin.tvhome"),
                new ProSettingsHelper.AppOption("BrowseHere", "com.tcl.browser"),
                new ProSettingsHelper.AppOption("MyTV", "vn.mytvnet.b2cott"),
                new ProSettingsHelper.AppOption("MyTV Duplicate", "vn.mytvnet.b2cott"),
                new ProSettingsHelper.AppOption("HTV7", "com.antigem.ch.htv7")
        );

        List<ProSettingsHelper.AppOption> sorted =
                ProSettingsHelper.sortAppOptions(raw, "com.gathin.tvhome", "vn.mytvnet.b2cott");
        assertEquals(4, sorted.size());
        assertEquals("vn.mytvnet.b2cott", sorted.get(0).packageName);
        assertEquals("com.tcl.browser", sorted.get(1).packageName);
        assertEquals("com.antigem.ch.htv7", sorted.get(2).packageName);
        assertEquals("com.google.android.youtube.tv", sorted.get(3).packageName);

        List<ProSettingsHelper.AppOption> alphabetical =
                ProSettingsHelper.sortAppOptions(raw, "com.gathin.tvhome", null);
        assertEquals(4, alphabetical.size());
        assertEquals("com.tcl.browser", alphabetical.get(0).packageName);
        assertEquals("com.antigem.ch.htv7", alphabetical.get(1).packageName);
        assertEquals("vn.mytvnet.b2cott", alphabetical.get(2).packageName);
        assertEquals("com.google.android.youtube.tv", alphabetical.get(3).packageName);
    }

    @Test
    public void resolveHotkeyTargetPrefersUserOverrideAndFallsBackToConfig() {
        List<String> configKeys = Arrays.asList(
                "KEYCODE_PROG_RED:com.antigem.ch.htv7",
                "KEYCODE_PROG_BLUE:sleep"
        );
        Map<String, String> userHotkeys = new LinkedHashMap<>();
        userHotkeys.put("KEYCODE_PROG_RED", "vn.mytvnet.b2cott");

        assertEquals("vn.mytvnet.b2cott",
                ProSettingsHelper.resolveHotkeyTarget("KEYCODE_PROG_RED", userHotkeys, configKeys));
        assertEquals("sleep",
                ProSettingsHelper.resolveHotkeyTarget("KEYCODE_PROG_BLUE", userHotkeys, configKeys));
        assertEquals("",
                ProSettingsHelper.resolveHotkeyTarget("KEYCODE_PROG_GREEN", userHotkeys, configKeys));

        assertEquals("com.antigem.ch.htv7",
                ProSettingsHelper.resolveHotkeyTarget("KEYCODE_PROG_RED", Collections.emptyMap(), configKeys));
        assertEquals("com.wbd.hbomax",
                ProSettingsHelper.resolveHotkeyTarget("scan:490", Collections.emptyMap(),
                        Arrays.asList("scan:490:com.wbd.hbomax")));
    }

    @Test
    public void requiresSettingsPinReflectsPinLockOrLockedApps() {
        assertFalse(ProSettingsHelper.requiresSettingsPin(false, Collections.emptySet()));
        assertFalse(ProSettingsHelper.requiresSettingsPin(false, null));
        assertTrue(ProSettingsHelper.requiresSettingsPin(true, Collections.emptySet()));
        assertTrue(ProSettingsHelper.requiresSettingsPin(false, Collections.singleton("com.google.android.youtube.tv")));
    }

    @Test
    public void capturableRemoteKeyRejectsNavigationAndAcceptsAppOrScanKeys() {
        int[] blocked = {
                KeyEvent.KEYCODE_UNKNOWN,
                -1,
                KeyEvent.KEYCODE_HOME,
                KeyEvent.KEYCODE_BACK,
                KeyEvent.KEYCODE_DPAD_UP,
                KeyEvent.KEYCODE_DPAD_DOWN,
                KeyEvent.KEYCODE_DPAD_LEFT,
                KeyEvent.KEYCODE_DPAD_RIGHT,
                KeyEvent.KEYCODE_DPAD_CENTER,
                KeyEvent.KEYCODE_ENTER,
                KeyEvent.KEYCODE_NUMPAD_ENTER,
                KeyEvent.KEYCODE_ESCAPE,
                KeyEvent.KEYCODE_POWER,
                KeyEvent.KEYCODE_VOLUME_UP,
                KeyEvent.KEYCODE_VOLUME_DOWN,
                KeyEvent.KEYCODE_VOLUME_MUTE,
                KeyEvent.KEYCODE_CHANNEL_UP,
                KeyEvent.KEYCODE_CHANNEL_DOWN
        };
        for (int code : blocked) {
            assertFalse("keyCode " + code + " should not be capturable",
                    ProSettingsHelper.isCapturableRemoteKey(code));
        }

        int[] allowed = {
                4062, 4168, 4020, 4065, 4159, 4103,
                KeyEvent.KEYCODE_PROG_RED,
                KeyEvent.KEYCODE_BUTTON_1,
                KeyEvent.KEYCODE_F1,
                KeyEvent.KEYCODE_GUIDE,
                KeyEvent.KEYCODE_INFO,
                KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
        };
        for (int code : allowed) {
            assertTrue("keyCode " + code + " should be capturable",
                    ProSettingsHelper.isCapturableRemoteKey(code));
        }
        assertTrue(ProSettingsHelper.isCapturableRemoteKey(KeyEvent.KEYCODE_UNKNOWN, 490));
        assertFalse(ProSettingsHelper.isCapturableRemoteKey(KeyEvent.KEYCODE_UNKNOWN, 0));
        assertFalse(ProSettingsHelper.isCapturableRemoteKey(KeyEvent.KEYCODE_BACK, 490));
    }

    @Test
    public void formatCapturedKeyTokenProducesValidRemoteKeyTokens() {
        assertEquals("scan:490", ProSettingsHelper.formatCapturedKeyToken(KeyEvent.KEYCODE_UNKNOWN, 490));
        assertEquals("", ProSettingsHelper.formatCapturedKeyToken(KeyEvent.KEYCODE_UNKNOWN, 0));
        assertEquals("", ProSettingsHelper.formatCapturedKeyToken(KeyEvent.KEYCODE_BACK, 490));
        assertEquals("KEYCODE_PROG_RED", ProSettingsHelper.formatCapturedKeyToken(KeyEvent.KEYCODE_PROG_RED, 0));
        assertEquals("KEYCODE_PROG_GREEN", ProSettingsHelper.formatCapturedKeyToken(KeyEvent.KEYCODE_PROG_GREEN, 0));
        assertEquals("KEYCODE_PROG_YELLOW", ProSettingsHelper.formatCapturedKeyToken(KeyEvent.KEYCODE_PROG_YELLOW, 0));
        assertEquals("KEYCODE_PROG_BLUE", ProSettingsHelper.formatCapturedKeyToken(KeyEvent.KEYCODE_PROG_BLUE, 0));
        assertEquals("4062", ProSettingsHelper.formatCapturedKeyToken(4062, 100));
        assertEquals("190", ProSettingsHelper.formatCapturedKeyToken(190, 0));
    }

    @Test
    public void hotkeyDisplayLabelAndCollectEditableKeysCoverPhysicalAndCustomButtons() {
        assertEquals("Netflix", ProSettingsHelper.hotkeyDisplayLabel("4062"));
        assertEquals("VTV", ProSettingsHelper.hotkeyDisplayLabel("4168"));
        assertEquals("TCL", ProSettingsHelper.hotkeyDisplayLabel("4020"));
        assertEquals("YouTube", ProSettingsHelper.hotkeyDisplayLabel("4065"));
        assertEquals("Browser", ProSettingsHelper.hotkeyDisplayLabel("4159"));
        assertEquals("FPT Play", ProSettingsHelper.hotkeyDisplayLabel("4103"));
        assertEquals("Scan #490", ProSettingsHelper.hotkeyDisplayLabel("scan:490"));
        assertEquals("Key #190", ProSettingsHelper.hotkeyDisplayLabel("190"));
        assertEquals("Red", ProSettingsHelper.hotkeyDisplayLabel("KEYCODE_PROG_RED"));

        List<String> configKeys = Arrays.asList(
                "4062:com.netflix.ninja",
                "4168:vn.mytvnet.b2cott",
                "4062:com.netflix.ninja"
        );
        Map<String, String> userHotkeys = new LinkedHashMap<>();
        userHotkeys.put("4168", "com.google.android.youtube.tv");
        userHotkeys.put("scan:490", "net.fptplay.ottbox");

        assertEquals(Arrays.asList("4062", "4168", "scan:490"),
                ProSettingsHelper.collectEditableHotkeyKeys(userHotkeys, configKeys));
        assertEquals(Arrays.asList("4062", "4168", "4020", "4065", "4159", "4103"),
                ProSettingsHelper.collectEditableHotkeyKeys(Collections.emptyMap(), Collections.emptyList()));
    }

    @Test
    public void heroTargetKeyAndCallbackGuardPreventStaleRapidFocusRace() {
        String mytv = ProSettingsHelper.heroTargetKey("vn.mytvnet.b2cott", "MyTV");
        String youtube = ProSettingsHelper.heroTargetKey("com.google.android.youtube.tv", "YouTube");
        assertTrue(ProSettingsHelper.shouldApplyHeroCallback(mytv, mytv, false, true));
        assertFalse(ProSettingsHelper.shouldApplyHeroCallback(youtube, mytv, false, true));
        assertFalse(ProSettingsHelper.shouldApplyHeroCallback(mytv, mytv, true, true));
        assertFalse(ProSettingsHelper.shouldApplyHeroCallback(mytv, mytv, false, false));
    }

    @Test
    public void homeFallbackAndCaptureBypassHonorNonNavKeysAndScancodes() {
        assertTrue(RemoteKeys.shouldDispatchHomeFallbackHotkey(265, 0, true, false));
        assertTrue(RemoteKeys.shouldDispatchHomeFallbackHotkey(191, 0, true, false));
        assertTrue(RemoteKeys.shouldDispatchHomeFallbackHotkey(4062, 0, true, false));
        assertTrue(RemoteKeys.shouldDispatchHomeFallbackHotkey(KeyEvent.KEYCODE_UNKNOWN, 490, false, true));
        assertFalse(RemoteKeys.shouldDispatchHomeFallbackHotkey(KeyEvent.KEYCODE_DPAD_CENTER, 0, true, false));
        assertFalse(RemoteKeys.shouldDispatchHomeFallbackHotkey(4062, 0, false, false));
        assertTrue(HomeKeyService.shouldBypassForKeyCapture(true));
        assertFalse(HomeKeyService.shouldBypassForKeyCapture(false));
    }
}

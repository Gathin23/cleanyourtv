package com.gathin.tvhome;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class LauncherSettingsHelperTest {

    @Test
    public void parseTimeOfDayMinutesHandlesValidAndInvalidInputs() {
        assertEquals(0, ProSettingsHelper.parseTimeOfDayMinutes("00:00"));
        assertEquals(510, ProSettingsHelper.parseTimeOfDayMinutes("8:30"));
        assertEquals(1200, ProSettingsHelper.parseTimeOfDayMinutes(" 20:00 "));
        assertEquals(1439, ProSettingsHelper.parseTimeOfDayMinutes("23:59"));

        assertEquals(-1, ProSettingsHelper.parseTimeOfDayMinutes(null));
        assertEquals(-1, ProSettingsHelper.parseTimeOfDayMinutes(""));
        assertEquals(-1, ProSettingsHelper.parseTimeOfDayMinutes("24:00"));
        assertEquals(-1, ProSettingsHelper.parseTimeOfDayMinutes("12:60"));
        assertEquals(-1, ProSettingsHelper.parseTimeOfDayMinutes("12:5"));
        assertEquals(-1, ProSettingsHelper.parseTimeOfDayMinutes("1200"));
        assertEquals(-1, ProSettingsHelper.parseTimeOfDayMinutes("-1:00"));
        assertEquals(-1, ProSettingsHelper.parseTimeOfDayMinutes("ab:cd"));
    }

    @Test
    public void parseTimeWindowRejectsMalformedAndDegenerateRanges() {
        assertArrayEquals(new int[]{960, 1020}, ProSettingsHelper.parseTimeWindow("16:00 - 17:00"));
        assertArrayEquals(new int[]{1200, 1260}, ProSettingsHelper.parseTimeWindow("20:00–21:00"));
        assertArrayEquals(new int[]{1350, 360}, ProSettingsHelper.parseTimeWindow("22:30-06:00"));

        assertNull(ProSettingsHelper.parseTimeWindow(null));
        assertNull(ProSettingsHelper.parseTimeWindow(""));
        assertNull(ProSettingsHelper.parseTimeWindow("16:00"));
        assertNull(ProSettingsHelper.parseTimeWindow("16:00 - 16:00"));
        assertNull(ProSettingsHelper.parseTimeWindow("25:00 - 26:00"));
    }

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
    }

    @Test
    public void requiresSettingsPinReflectsPinLockOrLockedApps() {
        assertFalse(ProSettingsHelper.requiresSettingsPin(false, Collections.emptySet()));
        assertFalse(ProSettingsHelper.requiresSettingsPin(false, null));
        assertTrue(ProSettingsHelper.requiresSettingsPin(true, Collections.emptySet()));
        assertTrue(ProSettingsHelper.requiresSettingsPin(false, Collections.singleton("com.google.android.youtube.tv")));
    }
}

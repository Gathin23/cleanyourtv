package com.gathin.tvhome;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.Test;

public class ProPrefsTest {

    private static int keyCode(String name) {
        switch (name) {
            case "KEYCODE_PROG_RED": return 183;
            case "KEYCODE_PROG_GREEN": return 184;
            case "KEYCODE_PROG_BLUE": return 186;
            case "KEYCODE_BUTTON_8": return 195;
            default: return 0;
        }
    }

    @Test
    public void effectiveBoolWinsOverThemeOnlyWhenOverridePresent() {
        assertTrue(ProPrefs.effectiveBool(null, true));
        assertFalse(ProPrefs.effectiveBool(null, false));
        assertTrue(ProPrefs.effectiveBool(Boolean.TRUE, false));
        assertFalse(ProPrefs.effectiveBool(Boolean.FALSE, true));
    }

    @Test
    public void nullContextBoolGettersHonorDefaultValues() {
        assertFalse(ProPrefs.isPinLockEnabled(null));
        assertFalse(ProPrefs.isAutoLaunchEnabled(null));
        assertTrue(ProPrefs.isSingleAppEnabled(null));
        assertTrue(ProPrefs.isBoostPillEnabled(null));
    }

    @Test
    public void effectiveIntValidatesRangeAndFallsBackToClampedThemeValue() {
        assertEquals(960, ProPrefs.effectiveInt(ProPrefs.UNSET_INT, 960, 0, 1439));
        assertEquals(1200, ProPrefs.effectiveInt(-5, 1200, 0, 1439));
        assertEquals(1200, ProPrefs.effectiveInt(1440, 1200, 0, 1439));
        assertEquals(0, ProPrefs.effectiveInt(0, 960, 0, 1439));
        assertEquals(1439, ProPrefs.effectiveInt(1439, 960, 0, 1439));
        assertEquals(1080, ProPrefs.effectiveInt(1080, 960, 0, 1439));
        assertEquals(0, ProPrefs.effectiveInt(ProPrefs.UNSET_INT, -10, 0, 1439));
        assertEquals(1439, ProPrefs.effectiveInt(ProPrefs.UNSET_INT, 2000, 0, 1439));
    }

    @Test
    public void effectivePinRequiresValidFourDigitOverrideAndFallsBackCleanly() {
        assertEquals("0000", ProPrefs.effectivePin("0000", "2301"));
        assertEquals("4321", ProPrefs.effectivePin("4321", "2301"));
        assertEquals("9876", ProPrefs.effectivePin(null, "9876"));
        assertEquals("9876", ProPrefs.effectivePin("", "9876"));
        assertEquals("9876", ProPrefs.effectivePin("123", "9876"));
        assertEquals("9876", ProPrefs.effectivePin("12345", "9876"));
        assertEquals("9876", ProPrefs.effectivePin("12a4", "9876"));
        assertEquals("9876", ProPrefs.effectivePin(" 234", "9876"));
        assertEquals(ProPrefs.DEFAULT_PIN, ProPrefs.effectivePin(null, null));
        assertEquals(ProPrefs.DEFAULT_PIN, ProPrefs.effectivePin("bad", ""));
    }

    @Test
    public void effectivePackageTrimsAndFallsBackOnBlank() {
        assertEquals("net.fptplay.ottbox", ProPrefs.effectivePackage(" net.fptplay.ottbox ", "vn.mytvnet.b2cott"));
        assertEquals("vn.mytvnet.b2cott", ProPrefs.effectivePackage(null, " vn.mytvnet.b2cott "));
        assertEquals("vn.mytvnet.b2cott", ProPrefs.effectivePackage("   ", "vn.mytvnet.b2cott"));
        assertEquals("", ProPrefs.effectivePackage(null, null));
    }

    @Test
    public void hotkeySerializationRoundTripsAndPreservesColonTargets() {
        assertEquals("", ProPrefs.serializeHotkeys(null));
        assertEquals("", ProPrefs.serializeHotkeys(Collections.emptyMap()));
        assertTrue(ProPrefs.deserializeHotkeys(null).isEmpty());
        assertTrue(ProPrefs.deserializeHotkeys(" \n ").isEmpty());

        Map<String, String> hotkeys = new LinkedHashMap<>();
        hotkeys.put("KEYCODE_PROG_RED", "vn.mytvnet.b2cott");
        hotkeys.put("190", "com.google.android.youtube.tv");
        hotkeys.put("KEYCODE_PROG_BLUE", "boost");
        hotkeys.put("KEYCODE_PROG_GREEN", "input:com.tcl.tvinput/.HdmiInputService/HW5");
        hotkeys.put("191", "action:android.settings.DISPLAY_SETTINGS");
        hotkeys.put("scan:490", "com.wbd.hbomax");
        hotkeys.put("hold:KEYCODE_BUTTON_8", "org.xbmc.kodi");
        hotkeys.put("hold:scan:490", "input:HW1");
        hotkeys.put("front:172", "guide:vn.mytvnet.b2cott");

        String serialized = ProPrefs.serializeHotkeys(hotkeys);
        Map<String, String> parsed = ProPrefs.deserializeHotkeys(serialized);
        assertEquals(hotkeys, parsed);
    }

    @Test
    public void hotkeyDeserializationIgnoresMalformedLinesAndSerializationSanitizes() {
        String noisy = String.join("\n",
                "",
                "missingcolon",
                ":target",
                "KEYCODE_PROG_RED:",
                "hold:",
                "scan:",
                "hold:scan:",
                "hold::target",
                "scan::target",
                "KEYCODE_PROG_RED:vn.mytvnet.b2cott",
                "KEYCODE_PROG_RED:com.antigem.ch.htv7",
                "scan:490:com.wbd.hbomax"
        );
        Map<String, String> parsed = ProPrefs.deserializeHotkeys(noisy);
        assertEquals(2, parsed.size());
        assertEquals("com.antigem.ch.htv7", parsed.get("KEYCODE_PROG_RED"));
        assertEquals("com.wbd.hbomax", parsed.get("scan:490"));

        Map<String, String> unsafe = new LinkedHashMap<>();
        unsafe.put("bad\nkey", "com.example");
        unsafe.put("KEYCODE_PROG_RED", "bad\ntarget");
        unsafe.put("bad:key", "com.example");
        unsafe.put("KEYCODE_PROG_BLUE", "boost");
        unsafe.put(" ", "sleep");
        unsafe.put("KEYCODE_PROG_GREEN", " ");
        assertEquals("KEYCODE_PROG_BLUE:boost", ProPrefs.serializeHotkeys(unsafe));
    }

    @Test
    public void hotkeyEntriesFeedRemoteKeysParsers() {
        Map<String, String> hotkeys = new LinkedHashMap<>();
        hotkeys.put("KEYCODE_PROG_RED", "vn.mytvnet.b2cott");
        hotkeys.put("KEYCODE_PROG_BLUE", "boost");
        hotkeys.put("scan:490", "com.wbd.hbomax");
        hotkeys.put("4062", "com.netflix.ninja");
        hotkeys.put("4103", "net.fptplay.ottbox");
        hotkeys.put("hold:KEYCODE_BUTTON_8", "org.xbmc.kodi");
        hotkeys.put("hold:scan:491", "sleep");
        hotkeys.put("front:172", "guide:vn.mytvnet.b2cott");

        List<String> entries = ProPrefs.hotkeyEntries(hotkeys);
        assertEquals(entries, ProPrefs.hotkeyEntries(ProPrefs.serializeHotkeys(hotkeys)));

        Map<Integer, String> appKeys = RemoteKeys.parseAppKeys(entries, ProPrefsTest::keyCode);
        assertEquals("vn.mytvnet.b2cott", appKeys.get(183));
        assertEquals("boost", appKeys.get(186));
        assertEquals("com.netflix.ninja", appKeys.get(4062));
        assertEquals("net.fptplay.ottbox", appKeys.get(4103));
        assertEquals("org.xbmc.kodi", RemoteKeys.parseHoldAppKeys(entries, ProPrefsTest::keyCode).get(195));
        assertEquals("com.wbd.hbomax", RemoteKeys.parseAppScancodes(entries).get(490));
        assertEquals("sleep", RemoteKeys.parseHoldAppScancodes(entries).get(491));
        assertEquals("guide:vn.mytvnet.b2cott",
                RemoteKeys.parseFrontAppKeys(entries, ProPrefsTest::keyCode).get(172));
    }

    @Test
    public void normalizePackageSetTrimsDeduplicatesAndDropsEmpty() {
        assertTrue(ProPrefs.normalizePackageSet(null).isEmpty());
        Set<String> normalized = ProPrefs.normalizePackageSet(Arrays.asList(
                null, "", "  ", " com.google.android.youtube.tv ", "com.tcl.browser", "com.tcl.browser"
        ));
        assertEquals(Arrays.asList("com.google.android.youtube.tv", "com.tcl.browser"),
                Arrays.asList(normalized.toArray(new String[0])));
    }

    @Test
    public void themeSyncResetKeysCoverAllUserProOverridesButPreserveRuntimeState() {
        List<String> resetKeys = Arrays.asList(ProPrefs.THEME_RESET_PREF_KEYS);
        assertTrue(resetKeys.contains(ProPrefs.KEY_PIN_LOCK_ENABLED));
        assertTrue(resetKeys.contains(ProPrefs.KEY_PIN_LOCK_CODE));
        assertTrue(resetKeys.contains(ProPrefs.KEY_PIN_LOCK_START_MIN));
        assertTrue(resetKeys.contains(ProPrefs.KEY_PIN_LOCK_END_MIN));
        assertTrue(resetKeys.contains(ProPrefs.KEY_AUTO_LAUNCH_ENABLED));
        assertTrue(resetKeys.contains(ProPrefs.KEY_AUTO_LAUNCH_TIME_MIN));
        assertTrue(resetKeys.contains(ProPrefs.KEY_AUTO_LAUNCH_PACKAGE));
        assertTrue(resetKeys.contains(ProPrefs.KEY_SINGLE_APP_MODE));
        assertTrue(resetKeys.contains(ProPrefs.KEY_BOOST_PILL));
        assertTrue(resetKeys.contains(ProPrefs.KEY_LOCKED_APPS));
        assertTrue(resetKeys.contains(ProPrefs.KEY_HOTKEYS));
        assertFalse(resetKeys.contains(ProPrefs.KEY_PIN_UNLOCKED_WINDOW));
        assertFalse(resetKeys.contains(ProPrefs.KEY_AUTO_LAUNCH_DONE_DATE));
        assertFalse(resetKeys.contains(ProPrefs.KEY_SLEEP_UNTIL_MS));
    }
}

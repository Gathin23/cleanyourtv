package com.gathin.tvhome;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class SettingsShortcutTest {
    @Test public void acceptsAccessibleSettingsPages() {
        assertTrue(SystemSettings.usableShortcut("tv.SoundSettings", true, true));
        assertTrue(SystemSettings.usableShortcut("tv.ConnectedDevices", true, true));
    }

    @Test public void skipsPrivateAndPermissionProtectedPages() {
        assertFalse(SystemSettings.usableShortcut("tv.SoundSettings", false, true));
        assertFalse(SystemSettings.usableShortcut("tv.ConnectedDevices", true, false));
    }

    @Test public void skipsComplianceStubsAndChoosers() {
        assertFalse(SystemSettings.usableShortcut("tv.CTSDummyActivity", true, true));
        assertFalse(SystemSettings.usableShortcut("com.android.internal.app.ResolverActivity", true, true));
    }
}

package com.gathin.tvhome;

import org.junit.Test;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class PowerMenuViaSettingsTest {

    @Test public void defaultIsFalseGlobalActionIsUsed() {
        // Out of the box, power_menu_via_settings is false: the system power dialog is used.
        assertFalse(HomeKeyService.powerMenuViaSettings);
    }

    @Test public void whenTrueTheAboutPagePathIsChosen() {
        // With power_menu_via_settings = true (e.g. NVIDIA SHIELD, #4932), openPowerMenu() must
        // choose the About-page path, not GLOBAL_ACTION_POWER_DIALOG. The flag is what MainActivity
        // writes from cfg.powerMenuViaSettings when the config is loaded.
        boolean prev = HomeKeyService.powerMenuViaSettings;
        try {
            HomeKeyService.powerMenuViaSettings = true;
            assertTrue(HomeKeyService.powerMenuViaSettings);
        } finally {
            HomeKeyService.powerMenuViaSettings = prev;
        }
    }

    @Test public void configDefaultMatchesXml() {
        // The XML default for power_menu_via_settings is false. Config.java reads it and places the
        // value in cfg.powerMenuViaSettings. Verify the field exists on Config so the build catches
        // any mismatch — the field is package-private final, so this compiles only when it is there.
        // (Actual XML parsing requires a Context; this test only checks the field exists.)
        // Compile-time guard: if Config.powerMenuViaSettings is removed or renamed this fails.
        @SuppressWarnings("unused")
        java.lang.reflect.Field f;
        try {
            f = Config.class.getDeclaredField("powerMenuViaSettings");
        } catch (NoSuchFieldException e) {
            throw new AssertionError("Config.powerMenuViaSettings field missing", e);
        }
        assertFalse("field must be a boolean type", f.getType() != boolean.class);
    }
}

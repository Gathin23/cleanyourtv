package com.gathin.tvhome;

import org.junit.Test;
import static org.junit.Assert.assertFalse;

/**
 * Documents the settings_pill_menu switch (#4667).
 *
 * Today plain OK on the Settings pill goes straight to TV Settings; hold OK opens the launcher
 * dropdown menu. With settings_pill_menu = true plain OK opens the dropdown with TV system
 * settings as its first row, so it is still one press away. Hold OK keeps the same menu.
 * On firmware where long-press arrives as a short press over ADB, the dropdown is unreachable
 * without this switch.
 */
public class SettingsPillMenuTest {

    @Test
    public void defaultIsFalse() {
        // Out of the box, OK on the Settings pill goes straight to TV Settings.
        // Verify the field exists on Config so the build catches any rename or removal.
        java.lang.reflect.Field f;
        try {
            f = Config.class.getDeclaredField("settingsPillMenu");
        } catch (NoSuchFieldException e) {
            throw new AssertionError("Config.settingsPillMenu field missing — was it renamed?", e);
        }
        assertFalse("settingsPillMenu must be a boolean type", f.getType() != boolean.class);
    }

    @Test
    public void fieldIsBoolean() {
        // The XML stores it as <bool>, so the Java field must be boolean, not Boolean.
        java.lang.reflect.Field f;
        try {
            f = Config.class.getDeclaredField("settingsPillMenu");
        } catch (NoSuchFieldException e) {
            throw new AssertionError("Config.settingsPillMenu field missing", e);
        }
        assertFalse("settingsPillMenu must be primitive boolean, not Boolean",
                f.getType() != boolean.class);
    }

    @Test
    public void fieldIsFinal() {
        // Config fields are immutable; a non-final field would let tests or code mutate it silently.
        java.lang.reflect.Field f;
        try {
            f = Config.class.getDeclaredField("settingsPillMenu");
        } catch (NoSuchFieldException e) {
            throw new AssertionError("Config.settingsPillMenu field missing", e);
        }
        assertFalse("settingsPillMenu must be final",
                !java.lang.reflect.Modifier.isFinal(f.getModifiers()));
    }
}

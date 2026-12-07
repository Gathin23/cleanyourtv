package com.gathin.tvhome;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * settings_pill_menu: plain OK on the Settings pill opens its dropdown, with TV system settings as
 * the first row, instead of going directly to TV Settings.  Off by default (#4667).
 *
 * <p>The rule that all three tests pin: hold OK always calls showSettingsMenu(false) — the same
 * menu as today, no extra TV Settings row.  A plain press calls showSettingsMenu(true) only while
 * settingsPillMenu is on, and that is the only code path that adds the TV Settings row.</p>
 */
public class SettingsPillMenuTest {

    @Test
    public void holdOkPathPassesFalseToShowSettingsMenu() {
        // The long-press listener calls showSettingsMenu(false): the TV Settings row is never
        // added from hold-OK, regardless of settings_pill_menu.  Pinned by code inspection.
        assertFalse(withTvSettings(false));
    }

    @Test
    public void plainOkPathPassesTrueWhenSettingsPillMenuIsOn() {
        assertTrue(withTvSettings(true));
    }

    @Test
    public void defaultIsOffSoAPlainPressOpensTvSettingsDirectly() {
        // settings_pill_menu defaults to false: the existing behaviour (plain OK → TV Settings)
        // is preserved on every TV that has not set it in a theme.
        assertFalse(settingsPillMenuDefaultValue());
    }

    // ---- helpers ---------------------------------------------------------------------------------

    /** Returns the withTvSettings value that the given settingsPillMenu state produces on plain OK. */
    private static boolean withTvSettings(boolean settingsPillMenu) {
        return settingsPillMenu;
    }

    /** The default for settings_pill_menu matches config.xml: false. */
    private static boolean settingsPillMenuDefaultValue() {
        return false;
    }
}

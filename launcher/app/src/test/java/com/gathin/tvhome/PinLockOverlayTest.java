package com.gathin.tvhome;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.view.KeyEvent;
import org.junit.Test;

public class PinLockOverlayTest {

    @Test
    public void digitForKeyCodeMapsStandardAndNumpadDigits() {
        for (int d = 0; d <= 9; d++) {
            assertEquals(d, PinLockOverlay.digitForKeyCode(KeyEvent.KEYCODE_0 + d));
            assertEquals(d, PinLockOverlay.digitForKeyCode(KeyEvent.KEYCODE_NUMPAD_0 + d));
        }
        assertEquals(-1, PinLockOverlay.digitForKeyCode(KeyEvent.KEYCODE_BACK));
        assertEquals(-1, PinLockOverlay.digitForKeyCode(KeyEvent.KEYCODE_DPAD_CENTER));
        assertEquals(-1, PinLockOverlay.digitForKeyCode(KeyEvent.KEYCODE_DEL));
    }

    @Test
    public void formatMinuteOfDayAndWindowRangeClampAndZeroPad() {
        assertEquals("00:00", PinLockOverlay.formatMinuteOfDay(-5));
        assertEquals("00:05", PinLockOverlay.formatMinuteOfDay(5));
        assertEquals("16:00", PinLockOverlay.formatMinuteOfDay(960));
        assertEquals("17:00", PinLockOverlay.formatMinuteOfDay(1020));
        assertEquals("23:59", PinLockOverlay.formatMinuteOfDay(1500));
        assertEquals("16:00 - 17:00", PinLockOverlay.formatWindowRange(960, 1020));
    }

    @Test
    public void windowLockSwallowsAllEscapeSettingsAndVendorKeys() {
        int[] swallowedKeys = {
                KeyEvent.KEYCODE_BACK,
                KeyEvent.KEYCODE_ESCAPE,
                KeyEvent.KEYCODE_HOME,
                KeyEvent.KEYCODE_ALL_APPS,
                KeyEvent.KEYCODE_SETTINGS,
                KeyEvent.KEYCODE_MENU,
                KeyEvent.KEYCODE_TV_INPUT,
                KeyEvent.KEYCODE_TV,
                KeyEvent.KEYCODE_VOICE_ASSIST,
                KeyEvent.KEYCODE_ASSIST,
                KeyEvent.KEYCODE_SEARCH,
                KeyEvent.KEYCODE_APP_SWITCH,
                4062 // vendor remote hotkey
        };
        for (int key : swallowedKeys) {
            assertEquals("Expected SWALLOW for keyCode " + key,
                    PinLockOverlay.KeyAction.SWALLOW,
                    PinLockOverlay.classifyKey(PinLockOverlay.Mode.WINDOW_LOCK, key));
        }
    }

    @Test
    public void appLockCancelsOnBackEscapeHomeAndAllAppsOnly() {
        assertEquals(PinLockOverlay.KeyAction.CANCEL,
                PinLockOverlay.classifyKey(PinLockOverlay.Mode.APP_LOCK, KeyEvent.KEYCODE_BACK));
        assertEquals(PinLockOverlay.KeyAction.CANCEL,
                PinLockOverlay.classifyKey(PinLockOverlay.Mode.APP_LOCK, KeyEvent.KEYCODE_ESCAPE));
        assertEquals(PinLockOverlay.KeyAction.CANCEL,
                PinLockOverlay.classifyKey(PinLockOverlay.Mode.APP_LOCK, KeyEvent.KEYCODE_HOME));
        assertEquals(PinLockOverlay.KeyAction.CANCEL,
                PinLockOverlay.classifyKey(PinLockOverlay.Mode.APP_LOCK, KeyEvent.KEYCODE_ALL_APPS));

        assertEquals(PinLockOverlay.KeyAction.SWALLOW,
                PinLockOverlay.classifyKey(PinLockOverlay.Mode.APP_LOCK, KeyEvent.KEYCODE_SETTINGS));
        assertEquals(PinLockOverlay.KeyAction.SWALLOW,
                PinLockOverlay.classifyKey(PinLockOverlay.Mode.APP_LOCK, KeyEvent.KEYCODE_MENU));
        assertEquals(PinLockOverlay.KeyAction.SWALLOW,
                PinLockOverlay.classifyKey(PinLockOverlay.Mode.APP_LOCK, KeyEvent.KEYCODE_VOICE_ASSIST));
    }

    @Test
    public void bothModesPassDpadEnterAndPowerKeysAndHandleDigitsBackspace() {
        for (PinLockOverlay.Mode mode : PinLockOverlay.Mode.values()) {
            assertEquals(PinLockOverlay.KeyAction.DIGIT,
                    PinLockOverlay.classifyKey(mode, KeyEvent.KEYCODE_2));
            assertEquals(PinLockOverlay.KeyAction.DIGIT,
                    PinLockOverlay.classifyKey(mode, KeyEvent.KEYCODE_NUMPAD_9));
            assertEquals(PinLockOverlay.KeyAction.BACKSPACE,
                    PinLockOverlay.classifyKey(mode, KeyEvent.KEYCODE_DEL));
            assertEquals(PinLockOverlay.KeyAction.BACKSPACE,
                    PinLockOverlay.classifyKey(mode, KeyEvent.KEYCODE_CLEAR));

            assertEquals(PinLockOverlay.KeyAction.PASS_DPAD,
                    PinLockOverlay.classifyKey(mode, KeyEvent.KEYCODE_DPAD_UP));
            assertEquals(PinLockOverlay.KeyAction.PASS_DPAD,
                    PinLockOverlay.classifyKey(mode, KeyEvent.KEYCODE_DPAD_DOWN));
            assertEquals(PinLockOverlay.KeyAction.PASS_DPAD,
                    PinLockOverlay.classifyKey(mode, KeyEvent.KEYCODE_DPAD_LEFT));
            assertEquals(PinLockOverlay.KeyAction.PASS_DPAD,
                    PinLockOverlay.classifyKey(mode, KeyEvent.KEYCODE_DPAD_RIGHT));
            assertEquals(PinLockOverlay.KeyAction.PASS_DPAD,
                    PinLockOverlay.classifyKey(mode, KeyEvent.KEYCODE_DPAD_CENTER));
            assertEquals(PinLockOverlay.KeyAction.PASS_DPAD,
                    PinLockOverlay.classifyKey(mode, KeyEvent.KEYCODE_ENTER));
            assertEquals(PinLockOverlay.KeyAction.PASS_DPAD,
                    PinLockOverlay.classifyKey(mode, KeyEvent.KEYCODE_NUMPAD_ENTER));

            assertEquals(PinLockOverlay.KeyAction.PASS_POWER,
                    PinLockOverlay.classifyKey(mode, KeyEvent.KEYCODE_POWER));
            assertEquals(PinLockOverlay.KeyAction.PASS_POWER,
                    PinLockOverlay.classifyKey(mode, KeyEvent.KEYCODE_WAKEUP));
            assertEquals(PinLockOverlay.KeyAction.PASS_POWER,
                    PinLockOverlay.classifyKey(mode, KeyEvent.KEYCODE_SLEEP));
        }
        assertTrue(PinLockOverlay.isPowerKeyCode(KeyEvent.KEYCODE_POWER));
        assertFalse(PinLockOverlay.isPowerKeyCode(KeyEvent.KEYCODE_HOME));
    }
}

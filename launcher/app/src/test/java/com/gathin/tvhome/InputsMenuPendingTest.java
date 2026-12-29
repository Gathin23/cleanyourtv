package com.gathin.tvhome;

import org.junit.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;

import static org.junit.Assert.*;

/**
 * Guards the inputsMenuPending fix for handle_view_inputs on a resumed Home (#1053).
 *
 * On Android 9 (HiSmartTV A4 and similar), when the Input key is pressed while Home is already
 * in front, InputsRequestActivity starts over a resumed MainActivity. The activity goes through
 * a brief onPause → onNewIntent → onResume cycle, and the window may not have focus when the
 * post() callback runs — the popup is silently dropped instead of shown.
 *
 * The fix defers to onWindowFocusChanged when the window lacks focus at the time openInputsIfAsked
 * runs: it sets inputsMenuPending and opens the menu once hasFocus is true. The flag is cleared
 * in onPause so a lost request never pops the menu late.
 *
 * These tests pin the field so a rename or removal fails fast in CI before reaching a TV.
 */
public class InputsMenuPendingTest {

    @Test
    public void inputsMenuPendingFieldExists() {
        try {
            Field f = MainActivity.class.getDeclaredField("inputsMenuPending");
            assertNotNull(f);
        } catch (NoSuchFieldException e) {
            throw new AssertionError(
                    "MainActivity.inputsMenuPending field missing — the deferred Inputs menu fix "
                    + "for handle_view_inputs on a resumed Home was removed (#1053)", e);
        }
    }

    @Test
    public void inputsMenuPendingFieldIsBoolean() {
        try {
            Field f = MainActivity.class.getDeclaredField("inputsMenuPending");
            assertEquals("inputsMenuPending must be boolean", boolean.class, f.getType());
        } catch (NoSuchFieldException e) {
            throw new AssertionError("MainActivity.inputsMenuPending field missing", e);
        }
    }

    @Test
    public void inputsMenuPendingFieldIsNotFinal() {
        // The flag is set/cleared during the lifecycle; it must not be final.
        try {
            Field f = MainActivity.class.getDeclaredField("inputsMenuPending");
            assertFalse("inputsMenuPending must not be final (it is set at runtime)",
                    Modifier.isFinal(f.getModifiers()));
        } catch (NoSuchFieldException e) {
            throw new AssertionError("MainActivity.inputsMenuPending field missing", e);
        }
    }
}

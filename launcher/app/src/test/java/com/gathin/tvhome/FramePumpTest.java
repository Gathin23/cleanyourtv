package com.gathin.tvhome;

import org.junit.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;

import static org.junit.Assert.*;

/**
 * Guards the focus_frame_pump switch introduced in #2879.
 *
 * On MediaTek m5621 sets (debug.sf.latch_unsignaled=1) the compositor sometimes holds back a
 * one-frame CLIENT-composition change, so a focus highlight that moves in a single frame is not
 * shown until the next key press. FramePump posts N extra invalidate frames after every focus
 * move so the held-back frame is replaced before the user sees the stale state.
 *
 * The pump constant and the Config field are pinned here so a rename or removal fails fast
 * before it reaches a TV.
 */
public class FramePumpTest {

    @Test
    public void frameCountIsPositive() {
        assertTrue("FRAMES must be > 0 for the pump to do anything", FramePump.FRAMES > 0);
    }

    @Test
    public void frameCountIsReasonable() {
        // 8 frames at 60 Hz ≈ 130 ms — enough to outlast the compositor hold without being
        // perceptible as extra lag. Keep it under 2 s worth of frames.
        assertTrue("FRAMES too large (> 120)", FramePump.FRAMES <= 120);
    }

    @Test
    public void configFieldExists() {
        try {
            Field f = Config.class.getDeclaredField("focusFramePump");
            assertNotNull(f);
        } catch (NoSuchFieldException e) {
            throw new AssertionError("Config.focusFramePump field missing — focus_frame_pump switch removed? (#2879)", e);
        }
    }

    @Test
    public void configFieldIsBooleanAndFinal() {
        try {
            Field f = Config.class.getDeclaredField("focusFramePump");
            assertEquals("focusFramePump must be boolean", boolean.class, f.getType());
            assertTrue("focusFramePump must be final", Modifier.isFinal(f.getModifiers()));
        } catch (NoSuchFieldException e) {
            throw new AssertionError("Config.focusFramePump field missing", e);
        }
    }
}

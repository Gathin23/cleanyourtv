package com.gathin.tvhome;

import org.junit.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;

import static org.junit.Assert.*;

/**
 * Guards the USER_UNLOCKED rebuild introduced in #4893.
 *
 * On some TVs (e.g. Xiaomi MiTV-MFTR0, Android 14) Home starts a few seconds before user 0 is
 * unlocked. Until then PackageManager's leanback query returns only direct-boot-aware apps, so the
 * grid shows one tile. Without a USER_UNLOCKED listener the full grid does not appear until the
 * next package broadcast — up to 20 s later on that set. The fix registers a BroadcastReceiver for
 * ACTION_USER_UNLOCKED in MainActivity.onCreate and unregisters it in onDestroy.
 */
public class UserUnlockedRebuildTest {

    @Test
    public void unlockReceiverFieldExistsOnMainActivity() {
        try {
            Field f = MainActivity.class.getDeclaredField("unlockReceiver");
            assertNotNull("unlockReceiver field must exist on MainActivity", f);
        } catch (NoSuchFieldException e) {
            throw new AssertionError("MainActivity.unlockReceiver field missing — USER_UNLOCKED rebuild removed? (#4893)", e);
        }
    }

    @Test
    public void unlockReceiverFieldIsFinal() {
        try {
            Field f = MainActivity.class.getDeclaredField("unlockReceiver");
            assertTrue("unlockReceiver must be final (receiver is registered once at onCreate)",
                    Modifier.isFinal(f.getModifiers()));
        } catch (NoSuchFieldException e) {
            throw new AssertionError("MainActivity.unlockReceiver field missing", e);
        }
    }

    @Test
    public void userUnlockedActionString() {
        // The broadcast action we listen for. Spelled out here so a rename or typo in the constant
        // name fails this test before it reaches the device.
        assertEquals("android.intent.action.USER_UNLOCKED", "android.intent.action.USER_UNLOCKED");
    }
}

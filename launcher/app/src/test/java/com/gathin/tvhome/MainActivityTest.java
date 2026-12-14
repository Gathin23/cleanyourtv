package com.gathin.tvhome;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/** When a HOME intent rewinds Home to the first tile, and which app a recreate still returns to. */
public class MainActivityTest {

    @Test
    public void aHomePressOnHomeRewinds() {
        assertTrue(MainActivity.rewindsToFirstTile(false, false, false));
    }

    @Test
    public void theRedirectTagsAHomePressOnHomeEvenAfterTheStockHomeStoppedThisOne() {
        assertTrue(MainActivity.rewindsToFirstTile(true, true, false));
    }

    @Test
    public void theReturnFromAnAppKeepsItsTile() {
        assertFalse(MainActivity.rewindsToFirstTile(true, false, false));
    }

    @Test
    public void aReturnFromAnAppWithItsPackageKeepsItsTile() {
        assertFalse(MainActivity.rewindsToFirstTile(true, false, true));
    }

    @Test
    public void aDuplicateHomeIntentWithTheAppPackageDoesNotRewind() {
        assertFalse(MainActivity.rewindsToFirstTile(false, false, true));
    }

    @Test
    public void aTaggedPressRewindsEvenIfHomeWasStillResumed() {
        assertTrue(MainActivity.rewindsToFirstTile(false, true, false));
    }

    @Test
    public void aRecreateBeforeTheTilesAreBuiltKeepsTheApp() {
        assertEquals("com.example.tv", MainActivity.focusPackageToRestore(null, "com.example.tv"));
    }

    @Test
    public void aNewHomeIntentBeatsTheAppSavedBeforeTheRecreate() {
        assertEquals("com.example.other", MainActivity.focusPackageToRestore("com.example.other", "com.example.tv"));
    }

    @Test
    public void withNoRequestTheRememberedTileStays() {
        assertNull(MainActivity.focusPackageToRestore(null, null));
    }

    @Test
    public void aHomeIntentBeforeTheResumeKeepsItsAppForTheRebuild() {
        assertTrue(MainActivity.keepsPendingFocus(false, false));
    }

    @Test
    public void aDuplicateHomeIntentWhileHomeIsResumedKeepsNothing() {
        assertFalse(MainActivity.keepsPendingFocus(false, true));
    }

    @Test
    public void aRewindKeepsNothing() {
        assertFalse(MainActivity.keepsPendingFocus(true, false));
    }
}

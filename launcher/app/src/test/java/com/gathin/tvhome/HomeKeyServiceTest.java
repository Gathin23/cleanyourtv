package com.gathin.tvhome;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class HomeKeyServiceTest {
    private static final long SOON = 45_000L;

    @Test public void aKeyOnHomeWithNoHelperBoundDoesNothing() {
        HomeKeyService.running = null;
        HomeKeyService.keyOnHome();
    }

    @Test public void aTapIsAShortPress() {
        assertTrue(HomeKeyService.isShortPress(1_000, 1_120, 400));
    }

    @Test public void holdingPastTheTimeoutIsALongPress() {
        assertFalse(HomeKeyService.isShortPress(1_000, 1_400, 400));
        assertFalse(HomeKeyService.isShortPress(1_000, 3_000, 400));
    }

    @Test public void firstBindOfANewBootProbes() {
        assertTrue(HomeKeyService.firstBindAfterBoot(12, 11, SOON));
        assertTrue(HomeKeyService.firstBindAfterBoot(1, -1, SOON));
    }

    @Test public void aRebindInTheSameBootDoesNot() {
        assertFalse(HomeKeyService.firstBindAfterBoot(12, 12, SOON));
    }

    @Test public void aBindLongAfterBootDoesNot() {
        assertFalse(HomeKeyService.firstBindAfterBoot(12, 11, HomeKeyService.BOOT_WINDOW_MS));
    }

    @Test public void noBootCountMeansNoProbe() {
        assertFalse(HomeKeyService.firstBindAfterBoot(-1, -1, SOON));
    }

    private static final String TV = "com.mediatek.wwtv.tvcenter";

    @Test public void liveTvBeforeAnyKeyGoesHome() {
        assertTrue(HomeKeyService.powerOnRedirect(TV, TV, SOON, HomeKeyService.BOOT_WINDOW_MS));
    }

    @Test public void otherAppsAndInputsAreLeftAlone() {
        assertFalse(HomeKeyService.powerOnRedirect(TV, "com.netflix.ninja", SOON, HomeKeyService.BOOT_WINDOW_MS));
        assertFalse(HomeKeyService.powerOnRedirect(TV, null, SOON, HomeKeyService.BOOT_WINDOW_MS));
    }

    @Test public void afterAKeyOrTheWindowLiveTvStays() {
        assertFalse(HomeKeyService.powerOnRedirect(TV, TV, SOON, 0));
        assertFalse(HomeKeyService.powerOnRedirect(TV, TV, HomeKeyService.BOOT_WINDOW_MS, HomeKeyService.BOOT_WINDOW_MS));
    }

    @Test public void offMeansNothing() {
        assertFalse(HomeKeyService.powerOnRedirect("", TV, SOON, HomeKeyService.BOOT_WINDOW_MS));
    }

    @Test public void alwaysGoesHomeAfterScreenOnUntilAKey() {
        assertTrue(HomeKeyService.stillArmed(SOON, SOON + HomeKeyService.SCREEN_ON_WINDOW_MS));
        assertFalse(HomeKeyService.stillArmed(SOON, 0));
    }

    @Test public void stockHomeLookupCoversVendorHomeCategories() {
        // Coocaa OS declares its home under HOME.CC / HOME.CC_MAIN and never under CATEGORY_HOME (#1351).
        assertEquals(3, HomeKeyService.STOCK_HOME_CATEGORIES.length);
        assertEquals("android.intent.category.HOME", HomeKeyService.STOCK_HOME_CATEGORIES[0]);
        assertEquals("android.intent.category.HOME.CC", HomeKeyService.STOCK_HOME_CATEGORIES[1]);
        assertEquals("android.intent.category.HOME.CC_MAIN", HomeKeyService.STOCK_HOME_CATEGORIES[2]);
    }

    @Test public void bootHomeComesFromTheHomepagePackageNotTheClassPrefix() {
        // #1351: the boot activity com.coocaa.homepage.vast.HomePageActivity does not start with the
        // stock package com.tianci.movieplatform, yet persist.service.homepage.pkg names that package.
        assertEquals("com.coocaa.homepage.vast.HomePageActivity",
                HomeKeyService.bootHomeActivity("com.tianci.movieplatform",
                        "com.coocaa.homepage.vast.HomePageActivity", "com.tianci.movieplatform"));
    }

    @Test public void aBootHomeForAnotherPackageIsLeftOut() {
        assertEquals("", HomeKeyService.bootHomeActivity("com.other.stuff",
                "com.coocaa.homepage.vast.HomePageActivity", "com.tianci.movieplatform"));
    }

    @Test public void noHomepagePairNamesNoBootHome() {
        assertEquals("", HomeKeyService.bootHomeActivity("", "com.coocaa.homepage.vast.HomePageActivity",
                "com.tianci.movieplatform"));
        assertEquals("", HomeKeyService.bootHomeActivity("com.tianci.movieplatform", "",
                "com.tianci.movieplatform"));
        assertEquals("", HomeKeyService.bootHomeActivity(null, null, "com.tianci.movieplatform"));
    }

    @Test public void looksAgainOnlyWhileTheStockHomeKeptTheScreen() {
        assertTrue(HomeKeyService.redirectAgain(false, false, 2));
        assertFalse(HomeKeyService.redirectAgain(true, false, 2));
        assertFalse(HomeKeyService.redirectAgain(false, true, 2));
        assertFalse(HomeKeyService.redirectAgain(false, false, 0));
    }

    @Test public void voiceSearchResultsInTheStockHomeStay() {
        String stock = "com.google.android.apps.tv.launcherx";
        assertTrue(HomeKeyService.opensStockHome(HomeKeyService.ASSISTANT_PACKAGE, stock));
        assertTrue(HomeKeyService.opensStockHome(stock, stock));
        assertFalse(HomeKeyService.opensStockHome("com.google.android.youtube.tv", stock));
        assertTrue(HomeKeyService.deepLinked(SOON, SOON + HomeKeyService.DEEP_LINK_WINDOW_MS));
    }

    @Test public void aStockHomeLongAfterADeepLinkIsSentBack() {
        assertFalse(HomeKeyService.deepLinked(SOON + HomeKeyService.DEEP_LINK_WINDOW_MS, SOON + HomeKeyService.DEEP_LINK_WINDOW_MS));
        assertFalse(HomeKeyService.deepLinked(SOON, 0));
    }

    @Test public void theBurstIsShorterThanTheDeepLinkWindow() {
        assertTrue(HomeKeyService.DEEP_LINK_BURST_MS < HomeKeyService.DEEP_LINK_WINDOW_MS);
        assertTrue(HomeKeyService.STOCK_HOME_DELAY_MS < 500);
    }

    @Test public void windowWatchTurnsOnForAnyRedirectOrProPolicy() {
        assertFalse(HomeKeyService.shouldWatchWindowChanges(false, false, false, false, false, false));
        assertTrue(HomeKeyService.shouldWatchWindowChanges(true, false, false, false, false, false));
        assertTrue(HomeKeyService.shouldWatchWindowChanges(false, true, false, false, false, false));
        assertTrue(HomeKeyService.shouldWatchWindowChanges(false, false, true, false, false, false));
        assertTrue(HomeKeyService.shouldWatchWindowChanges(false, false, false, true, false, false));
        assertTrue(HomeKeyService.shouldWatchWindowChanges(false, false, false, false, true, false));
        assertTrue(HomeKeyService.shouldWatchWindowChanges(false, false, false, false, false, true));
        assertTrue(HomeKeyService.shouldWatchWindowChanges(false, false, false, false, false, false, true));
        assertFalse(HomeKeyService.shouldWatchWindowChanges(false, false, false, false, false, false, false));
    }

    @Test public void sleepTimerLocksScreenOnlyWhenExpiredAndInteractive() {
        long now = 1_700_000_000_000L;
        assertFalse(HomeKeyService.shouldLockScreenForSleep(0L, now, true));
        assertFalse(HomeKeyService.shouldLockScreenForSleep(now + 1_000L, now, true));
        assertFalse(HomeKeyService.shouldLockScreenForSleep(now, now, false));
        assertFalse(HomeKeyService.shouldLockScreenForSleep(now - 5_000L, now, false));
        assertTrue(HomeKeyService.shouldLockScreenForSleep(now, now, true));
        assertTrue(HomeKeyService.shouldLockScreenForSleep(now - 5_000L, now, true));
    }

    @Test public void foregroundPackageTracksActivitiesAndIgnoresNonActivities() {
        assertEquals("", HomeKeyService.nextForegroundPackage("", null, true));
        assertEquals("com.google.android.youtube.tv",
                HomeKeyService.nextForegroundPackage("", "com.google.android.youtube.tv", true));
        assertEquals("com.google.android.youtube.tv",
                HomeKeyService.nextForegroundPackage("com.google.android.youtube.tv", "com.android.systemui", false));
        assertEquals("vn.mytvnet.b2cott",
                HomeKeyService.nextForegroundPackage("com.google.android.youtube.tv", "vn.mytvnet.b2cott", true));
    }

    @Test public void evaluateAutoLaunchDefersDuringPinLockAndDecidesByForeground() {
        String own = "com.gathin.tvhome";
        String mytv = "vn.mytvnet.b2cott";
        String yt = "com.google.android.youtube.tv";
        String today = "2026-12-15";

        assertEquals(HomeKeyService.AutoLaunchDecision.DEFER_PIN_LOCK,
                HomeKeyService.evaluateAutoLaunch(true, true, mytv, 1200, 1200, today, "", yt, own));
        assertEquals(HomeKeyService.AutoLaunchDecision.NOT_DUE,
                HomeKeyService.evaluateAutoLaunch(false, true, mytv, 1199, 1200, today, "", yt, own));
        assertEquals(HomeKeyService.AutoLaunchDecision.NOT_DUE,
                HomeKeyService.evaluateAutoLaunch(false, true, mytv, 1201, 1200, today, today, yt, own));
        assertEquals(HomeKeyService.AutoLaunchDecision.SKIP_ALREADY_ACTIVE,
                HomeKeyService.evaluateAutoLaunch(false, true, mytv, 1200, 1200, today, "", mytv, own));
        assertEquals(HomeKeyService.AutoLaunchDecision.LAUNCH_IMMEDIATELY,
                HomeKeyService.evaluateAutoLaunch(false, true, mytv, 1200, 1200, today, "", own, own));
        assertEquals(HomeKeyService.AutoLaunchDecision.LAUNCH_IMMEDIATELY,
                HomeKeyService.evaluateAutoLaunch(false, true, mytv, 1200, 1200, today, "", "", own));
        assertEquals(HomeKeyService.AutoLaunchDecision.SHOW_COUNTDOWN,
                HomeKeyService.evaluateAutoLaunch(false, true, mytv, 1201, 1200, today, "", yt, own));
    }

    @Test public void autoLaunchOverlayCountdownTicksDownAndSupportsCancel() {
        AutoLaunchOverlay.CountdownState state = new AutoLaunchOverlay.CountdownState();
        assertFalse(state.isShowing());
        assertFalse(state.cancelByUser());
        assertFalse(state.tick());

        state.start("vn.mytvnet.b2cott", "2026-12-15");
        assertTrue(state.isShowing());
        assertTrue(state.isShowingFor("vn.mytvnet.b2cott", "2026-12-15"));
        assertFalse(state.isShowingFor("com.other", "2026-12-15"));
        assertEquals(5, state.remainingSeconds());

        assertFalse(state.tick());
        assertEquals(4, state.remainingSeconds());
        assertFalse(state.tick());
        assertEquals(3, state.remainingSeconds());
        assertFalse(state.tick());
        assertEquals(2, state.remainingSeconds());
        assertFalse(state.tick());
        assertEquals(1, state.remainingSeconds());
        assertTrue(state.tick());
        assertFalse(state.isShowing());
        assertEquals(0, state.remainingSeconds());

        state.start("vn.mytvnet.b2cott", "2026-12-15");
        assertFalse(state.tick());
        assertEquals(4, state.remainingSeconds());
        assertTrue(state.cancelByUser());
        assertFalse(state.isShowing());
        assertEquals(0, state.remainingSeconds());
        assertFalse(state.cancelByUser());
    }

    @Test public void protectedSettingsIncludesTvSystemAndVendorSettingsOnly() {
        assertTrue(HomeKeyService.isProtectedSettingsPackage("com.android.tv.settings"));
        assertTrue(HomeKeyService.isProtectedSettingsPackage("com.android.settings"));
        assertTrue(HomeKeyService.isProtectedSettingsPackage("com.xiaomi.mitv.settings"));
        assertTrue(HomeKeyService.isProtectedSettingsPackage("com.tcl.settings"));
        assertFalse(HomeKeyService.isProtectedSettingsPackage("com.gathin.tvhome"));
        assertFalse(HomeKeyService.isProtectedSettingsPackage("com.google.android.youtube.tv"));
        assertFalse(HomeKeyService.isProtectedSettingsPackage(""));
        assertFalse(HomeKeyService.isProtectedSettingsPackage(null));
    }

    @Test public void sessionUnlockSurvivesSystemUiAndResetsOnOtherActivities() {
        String yt = "com.google.android.youtube.tv";
        assertFalse(HomeKeyService.shouldClearSessionUnlock("", "com.gathin.tvhome", true));
        assertFalse(HomeKeyService.shouldClearSessionUnlock(yt, yt, true));
        assertFalse(HomeKeyService.shouldClearSessionUnlock(yt, "com.android.systemui", false));
        assertFalse(HomeKeyService.shouldClearSessionUnlock(yt, "com.android.systemui", true));
        assertFalse(HomeKeyService.shouldClearSessionUnlock(yt, "com.google.android.gms", false));

        assertTrue(HomeKeyService.shouldClearSessionUnlock(yt, "com.gathin.tvhome", true));
        assertTrue(HomeKeyService.shouldClearSessionUnlock(yt, "com.netflix.ninja", true));
        assertTrue(HomeKeyService.shouldClearSessionUnlock(yt, "com.android.tv.settings", false));
    }

    @Test public void appLockPromptsForLockedAppsAndProtectedSettingsWhenNotSessionUnlocked() {
        Set<String> locked = new HashSet<>(Arrays.asList("com.google.android.youtube.tv"));
        String own = "com.gathin.tvhome";

        assertFalse(HomeKeyService.shouldPromptAppLock(true, own, "", "com.google.android.youtube.tv", true, locked, true));
        assertFalse(HomeKeyService.shouldPromptAppLock(false, own, "", own, true, locked, true));
        assertFalse(HomeKeyService.shouldPromptAppLock(false, own, "com.google.android.youtube.tv",
                "com.google.android.youtube.tv", true, locked, true));

        assertTrue(HomeKeyService.shouldPromptAppLock(false, own, "", "com.google.android.youtube.tv", true, locked, false));
        assertTrue(HomeKeyService.shouldPromptAppLock(false, own, "", "com.android.tv.settings", true, locked, true));
        assertTrue(HomeKeyService.shouldPromptAppLock(false, own, "", "com.android.settings", false, Collections.emptySet(), true));
        assertFalse(HomeKeyService.shouldPromptAppLock(false, own, "", "com.android.tv.settings", true, Collections.emptySet(), false));
        assertFalse(HomeKeyService.shouldPromptAppLock(false, own, "", "com.netflix.ninja", true, locked, true));
    }

    @Test public void mediaTrackingTransitionsKillCompetingMediaAndRespectOverlaysAndShortcuts() {
        String own = "com.gathin.tvhome";
        String mytv = "vn.mytvnet.b2cott";
        String yt = "com.google.android.youtube.tv";
        String shortcut = "com.antigem.ch.vtv1";

        // Opening MyTV starts tracking it without killing anything
        HomeKeyService.MediaTrackTransition t1 =
                HomeKeyService.nextMediaTrackingState("", mytv, true, false, own);
        assertEquals(mytv, t1.nextLastMediaPkg);
        assertEquals("", t1.killMediaPkg);

        // Transient SystemUI, non-activity dialogs, and QuickSettings overlay keep MyTV alive
        HomeKeyService.MediaTrackTransition tSys =
                HomeKeyService.nextMediaTrackingState(mytv, "com.android.systemui", true, false, own);
        assertEquals(mytv, tSys.nextLastMediaPkg);
        assertEquals("", tSys.killMediaPkg);

        HomeKeyService.MediaTrackTransition tDialog =
                HomeKeyService.nextMediaTrackingState(mytv, own, false, false, own);
        assertEquals(mytv, tDialog.nextLastMediaPkg);
        assertEquals("", tDialog.killMediaPkg);

        HomeKeyService.MediaTrackTransition tQuickSettings =
                HomeKeyService.nextMediaTrackingState(mytv, own, true, true, own);
        assertEquals(mytv, tQuickSettings.nextLastMediaPkg);
        assertEquals("", tQuickSettings.killMediaPkg);

        // MyTV channel shortcut preserves MyTV and kills nothing
        HomeKeyService.MediaTrackTransition tShortcut =
                HomeKeyService.nextMediaTrackingState(mytv, shortcut, true, false, own);
        assertEquals(mytv, tShortcut.nextLastMediaPkg);
        assertEquals("", tShortcut.killMediaPkg);

        // Switching from MyTV to YouTube kills MyTV and tracks YouTube
        HomeKeyService.MediaTrackTransition tSwitch =
                HomeKeyService.nextMediaTrackingState(mytv, yt, true, false, own);
        assertEquals(yt, tSwitch.nextLastMediaPkg);
        assertEquals(mytv, tSwitch.killMediaPkg);

        // Switching from YouTube to a MyTV channel shortcut kills YouTube
        HomeKeyService.MediaTrackTransition tYtToShortcut =
                HomeKeyService.nextMediaTrackingState(yt, shortcut, true, false, own);
        assertEquals("", tYtToShortcut.nextLastMediaPkg);
        assertEquals(yt, tYtToShortcut.killMediaPkg);

        // Returning to Home (MainActivity) kills active media and resets tracking
        HomeKeyService.MediaTrackTransition tHome =
                HomeKeyService.nextMediaTrackingState(yt, own, true, false, own);
        assertEquals("", tHome.nextLastMediaPkg);
        assertEquals(yt, tHome.killMediaPkg);

        // Switching to a non-media app kills active media and resets tracking
        HomeKeyService.MediaTrackTransition tOther =
                HomeKeyService.nextMediaTrackingState(mytv, "com.netflix.ninja", true, false, own);
        assertEquals("", tOther.nextLastMediaPkg);
        assertEquals(mytv, tOther.killMediaPkg);
    }
}

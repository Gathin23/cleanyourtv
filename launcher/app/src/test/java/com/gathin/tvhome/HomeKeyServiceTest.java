package com.gathin.tvhome;

import android.view.KeyEvent;
import org.junit.Test;

import java.util.Collections;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class HomeKeyServiceTest {
    private static final long SOON = 45_000L;
    // Hisense JuUI 9 (Android 11, com.jamdeo.tv.vod): the stock home window reports the silo class
    // com.ju.homepage.launcher.LauncherActivity, not the declared HOME activity com.ju.main.launcher.LauncherActivity.
    private static final String JUUI = "com.jamdeo.tv.vod";
    private static final Set<String> JUUI_HOME = Collections.singleton("com.ju.main.launcher.LauncherActivity");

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

    // home_long_press_home with "hold:KEYCODE_HOME:notifications" in app_keys and no tap entry for Home.
    @Test public void aHoldOnlyHomeEntryLeavesTheTapToHome() {
        assertTrue(HomeKeyService.holdOnlyHome(true, KeyEvent.KEYCODE_HOME, null, "notifications"));
    }

    @Test public void aHomeEntryWithATapTargetIsRemoteKeysOwn() {
        assertFalse(HomeKeyService.holdOnlyHome(true, KeyEvent.KEYCODE_HOME, "com.netflix.ninja", "notifications"));
    }

    @Test public void aHoldOnlyEntryOnAnotherKeyStillSwallowsItsTap() {
        assertFalse(HomeKeyService.holdOnlyHome(true, KeyEvent.KEYCODE_PROG_YELLOW, null, "sleep"));
    }

    @Test public void withoutTheSwitchAHoldOnlyHomeEntryIsRemoteKeysOwn() {
        assertFalse(HomeKeyService.holdOnlyHome(false, KeyEvent.KEYCODE_HOME, null, "notifications"));
    }

    @Test public void homeWithNoHoldEntryIsNotHoldOnly() {
        assertFalse(HomeKeyService.holdOnlyHome(true, KeyEvent.KEYCODE_HOME, null, null));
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

    @Test public void aPaneOfTheAppBeingLeftKeepsTheSecondLook() {
        // Moonfin's FrameLayout, 0.8 s after Home: no activity, of a package the launcher can read.
        assertFalse(HomeKeyService.movedOn(false, true));
    }

    @Test public void anotherScreenOrAHiddenPackageCancelsIt() {
        assertTrue(HomeKeyService.movedOn(true, true));
        // Hidden by package visibility: "not found" says nothing about whether it is an activity.
        assertTrue(HomeKeyService.movedOn(false, false));
        assertTrue(HomeKeyService.movedOn(true, false));
    }

    @Test public void voiceSearchResultsInTheStockHomeStay() {
        String stock = "com.google.android.apps.tv.launcherx";
        assertTrue(HomeKeyService.opensStockHome(HomeKeyService.ASSISTANT_PACKAGE, "com.google.android.apps.tvsearch.results.activity.SearchResultActivity", stock));
        assertTrue(HomeKeyService.opensStockHome(stock, "com.google.android.apps.tv.launcherx.gateway.LauncherDeepLink", stock));
        assertTrue(HomeKeyService.opensStockHome(stock, "com.google.apps.tiktok.nav.gateway.GatewayActivity", stock));
        assertTrue(HomeKeyService.opensStockHome(stock, "com.google.apps.tiktok.nav.gateway.AnimatedGatewayActivity", stock));
        assertFalse(HomeKeyService.opensStockHome(stock, stock, stock));
        assertFalse(HomeKeyService.opensStockHome("com.google.android.youtube.tv", "com.google.android.youtube.tv.MainActivity", stock));
        assertTrue(HomeKeyService.deepLinked(SOON, SOON + HomeKeyService.DEEP_LINK_WINDOW_MS));
    }

    @Test public void theStockLaunchersWakeDispatchIsNotADeepLink() {
        String stock = "com.google.android.apps.tv.launcherx";
        String dispatch = "com.google.android.apps.tv.launcherx.coreservices.bootmode.DispatchActivity";
        String home = "com.google.android.apps.tv.launcherx.home.HomeActivity";
        assertFalse(HomeKeyService.isStockDeepLink(dispatch));
        assertFalse(HomeKeyService.isStockDeepLink(home));
        assertFalse(HomeKeyService.opensStockHome(stock, dispatch, stock));
        assertFalse(HomeKeyService.opensStockHome(stock, home, stock));
    }

    @Test public void otherStockHomesKeepTheirDeepLinkGrace() {
        String fire = "com.amazon.tv.launcher";
        String search = "com.amazon.tv.launcher.deeplink.activity.SearchResultsDeepLinkActivityDI";
        assertFalse(HomeKeyService.isStockDeepLink(search));
        assertTrue(HomeKeyService.opensStockHome(fire, search, fire));
        assertTrue(HomeKeyService.opensStockHome(HomeKeyService.ASSISTANT_PACKAGE, "anything", fire));
        assertFalse(HomeKeyService.opensStockHome("com.amazon.firebat", "com.amazon.firebat.MainActivity", fire));
    }

    @Test public void aStockHomeLongAfterADeepLinkIsSentBack() {
        assertFalse(HomeKeyService.deepLinked(SOON + HomeKeyService.DEEP_LINK_WINDOW_MS, SOON + HomeKeyService.DEEP_LINK_WINDOW_MS));
        assertFalse(HomeKeyService.deepLinked(SOON, 0));
    }

    @Test public void theBurstIsShorterThanTheDeepLinkWindow() {
        assertTrue(HomeKeyService.DEEP_LINK_BURST_MS < HomeKeyService.DEEP_LINK_WINDOW_MS);
        assertTrue(HomeKeyService.STOCK_HOME_DELAY_MS < 500);
    }

    @Test public void aStockHomeWindowClassAliasCountsAsTheStockHome() {
        assertTrue(HomeKeyService.stockHomeAlias(JUUI, "com.ju.homepage.launcher.LauncherActivity", JUUI, JUUI_HOME, false));
    }

    @Test public void anAliasNeedsTheSimpleNameOfADeclaredStockHome() {
        assertFalse(HomeKeyService.stockHomeAlias(JUUI, "com.ju.homepage.launcher.HomeActivity", JUUI, JUUI_HOME, false));
        assertFalse(HomeKeyService.stockHomeAlias(JUUI, "com.ju.homepage.SettingsActivity", JUUI, JUUI_HOME, false));
    }

    @Test public void aDeclaredActivityOrAnotherPackageIsNoAlias() {
        assertFalse(HomeKeyService.stockHomeAlias(JUUI, "com.ju.homepage.launcher.LauncherActivity", JUUI, JUUI_HOME, true));
        assertFalse(HomeKeyService.stockHomeAlias("com.other.launcher", "com.ju.homepage.launcher.LauncherActivity", JUUI, JUUI_HOME, false));
        assertFalse(HomeKeyService.stockHomeAlias(JUUI, "com.ju.homepage.launcher.LauncherActivity", "com.other.launcher", JUUI_HOME, false));
    }

    @Test public void theDeclaredStockHomeIsNoAliasAndNoStockHomeMeansNoAlias() {
        assertFalse(HomeKeyService.stockHomeAlias(JUUI, "com.ju.main.launcher.LauncherActivity", JUUI, JUUI_HOME, false));
        assertFalse(HomeKeyService.stockHomeAlias(JUUI, "com.ju.homepage.launcher.LauncherActivity", JUUI, Collections.<String>emptySet(), false));
    }
}

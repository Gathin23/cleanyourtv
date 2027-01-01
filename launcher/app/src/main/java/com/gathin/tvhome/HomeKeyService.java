package com.gathin.tvhome;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.app.ActivityManager;
import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.os.UserManager;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.provider.Settings;
import android.view.KeyEvent;
import android.view.ViewConfiguration;
import android.view.accessibility.AccessibilityEvent;
import android.widget.Toast;

import java.util.Collections;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Sends the remote's Home button to this launcher on remotes that emit KEYCODE_ALL_APPS for Home
 * (Xiaomi sticks and boxes). Android TV 9 routes that key only to the system-image launcher, so once
 * the stock launcher is disabled the button does nothing. Every other key passes through untouched.
 *
 * With stock_home_redirect set, it also sends the stock launcher's home screen back here, for firmware that turns
 * that launcher on again after it was disabled (XGIMI's xrmservice does, on its own remote keys), or that cannot be
 * disabled at all, and a short press of Home opens this launcher even when the stock home is already on screen.
 *
 * With power_on_home set, a Live TV window (live_tv_package) that the firmware opens by itself at power-on is sent
 * back here too, until the first key press after boot or after the screen turns on (Changhong / Homwee boards).
 * With power_on_home_always set, Home comes up at every power-on whatever is in front, for TVs that resume their
 * last source: a Philips back on an HDMI input sends no window event until the input has a picture.
 *
 * With home_long_press_home set, it takes every Home press, so one held past the long-press timeout opens this launcher
 * instead of Android's ALL_APPS action, which nothing answers once the stock launcher is disabled (Philips TPM191E).
 * An app_keys hold entry for Home (hold:KEYCODE_HOME:notifications) then runs on a held press, and a tap still opens Home
 * (or runs Home's own tap entry, when app_keys has one).
 *
 * Enable over adb:
 *   settings put secure enabled_accessibility_services com.gathin.tvhome/.HomeKeyService
 *   settings put secure accessibility_enabled 1
 */
public class HomeKeyService extends AccessibilityService {

    /** restore_key_services was on when the config was read: this helper is noted for ServiceRepair. */
    private boolean repairRecord;
    /** Remote buttons that should open Settings (config.xml, settings_key_scancodes and settings_key_keycodes). */
    private int[] settingsScancodes = new int[0];
    private int[] settingsKeycodes = new int[0];
    private boolean settingsPanel;
    private boolean settingsClearTask;
    /** consume_volume_keys: Volume Up/Down go to VolumeKeys instead of on to the firmware. */
    private boolean consumeVolumeKeys;
    /** app_keys, the same maps InputKeyService reads, for setups that run only this service. */
    private Map<Integer, String> appKeys = Collections.emptyMap();
    private Map<Integer, String> appScancodes = Collections.emptyMap();
    private Map<Integer, String> holdAppKeys = Collections.emptyMap();
    private Map<Integer, String> holdAppScancodes = Collections.emptyMap();

    /** Waits for the user to unlock when Android binds this service at boot; null once the config is read. */
    private BroadcastReceiver unlockReceiver;
    /** The stock launcher's HOME activities (stock_home_redirect), disabled ones included. */
    private final Set<String> stockHome = new HashSet<>();
    /** Categories a vendor home may declare instead of CATEGORY_HOME; Coocaa OS uses the last two (#1351). */
    static final String[] STOCK_HOME_CATEGORIES = {
            Intent.CATEGORY_HOME,
            "android.intent.category.HOME.CC",
            "android.intent.category.HOME.CC_MAIN",
    };
    /** stock_home_redirect, the stock launcher's package. */
    private String stockHomePackage = "";
    /** Until this uptime a stock home window is one opened on purpose (voice search results), not a revived home. */
    private long stockDeepLinkUntil;
    /** power_on_home: the Live TV package to send back to Home, empty when off; armed until this uptime or a key. */
    private String powerOnLiveTv = "";
    private long powerOnUntil;
    /** home_long_press_home: this service takes every Home press, held ones included. */
    private boolean homeLongPressHome;
    /** No key is filtered here, so Home is brought forward instead of started: see bringHomeForward. */
    private boolean forwardHome;
    /** The Home intent still to deliver once bringHomeForward has this launcher in front; null when none is. */
    private Intent homeAfterForward;
    /** app_keys "front:" entries; the package in front goes to RemoteKeys.frontPackage, for both helpers. */
    private Map<Integer, String> frontAppKeys = Collections.emptyMap();
    private Map<Integer, String> frontAppScancodes = Collections.emptyMap();
    /** power_on_home_always: Home at every power-on, not only over Live TV. */
    private boolean powerOnAlways;
    /** power_on_home: re-arms after the screen turns on; null unless the key is on. */
    private BroadcastReceiver screenOnReceiver;
    /** Stops key filtering while a game controller is connected or after a volume change; null unless gamepad_passthrough or volume_pauses_filter, and key_filter, or before the unlock. */
    private GamepadPassthrough gamepads;
    /** Screen-off receiver while guard_off_in_standby is set; null otherwise. */
    private BroadcastReceiver standbyExit;
    /** disableSelf is how this service leaves for standby, not the user turning it off. */
    private boolean steppingOut;
    /** The bound helper, so the opt-in broadcast can arm it without waiting for a new connection. */
    static HomeKeyService running;
    /** true: Restart row opens com.android.tv.settings About page instead of GLOBAL_ACTION_POWER_DIALOG (#4932). */
    static boolean powerMenuViaSettings;

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        running = this;
        settingsScancodes = getResources().getIntArray(R.array.settings_key_scancodes);
        // The service is directBootAware: Android 11 skips a service that is not while the user is still
        // locked at boot, writes accessibility_enabled=0 and, on TCL G03 firmware, never binds it after the
        // unlock. Config.load reads credential-protected storage, so wait for the unlock before reading it.
        UserManager users = getSystemService(UserManager.class);
        if (users.isUserUnlocked()) {
            loadConfig();
            return;
        }
        unlockReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                stopWaitingForUnlock();
                loadConfig();
            }
        };
        registerReceiver(unlockReceiver, new IntentFilter(Intent.ACTION_USER_UNLOCKED));
        // The unlock may have happened between the check and the registration.
        if (users.isUserUnlocked()) {
            stopWaitingForUnlock();
            loadConfig();
        }
    }

    private void stopWaitingForUnlock() {
        if (unlockReceiver == null) return;
        unregisterReceiver(unlockReceiver);
        unlockReceiver = null;
    }

    /** The opt-in broadcast: arm this binding now, or drop the receiver if the opt-in was turned off. */
    static void applyStandbyOptIn() {
        HomeKeyService service = running;
        if (service == null) return;
        if (GuardKeep.offInStandby(service)) service.armStandbyExit();
        else service.disarmStandbyExit();
    }

    @Override
    public void onDestroy() {
        if (running == this) running = null;
        handler.removeCallbacks(recheckRedirect);
        handler.removeCallbacks(stockHomeBack);
        RemoteKeys.frontPackage = "";
        RemoteKeys.release(this);
        stopWaitingForUnlock();
        if (screenOnReceiver != null) unregisterReceiver(screenOnReceiver);
        if (standbyExit != null) {
            try {
                unregisterReceiver(standbyExit);
            } catch (RuntimeException ignored) {
            }
            standbyExit = null;
        }
        if (gamepads != null) gamepads.stop();
        if (consumeVolumeKeys) VolumeKeys.stop();
        super.onDestroy();
    }

    /** Some TCL boards never wake from the remote while this helper stays bound with the screen off. */
    private void armStandbyExit() {
        if (standbyExit != null || !GuardKeep.offInStandby(this)) return;
        standbyExit = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                if (!Intent.ACTION_SCREEN_OFF.equals(intent.getAction())) return;
                leaveForStandby();
            }
        };
        registerReceiver(standbyExit, new IntentFilter(Intent.ACTION_SCREEN_OFF));
        PowerManager power = getSystemService(PowerManager.class);
        if (power != null && !power.isInteractive()) leaveForStandby();
    }

    private void disarmStandbyExit() {
        if (standbyExit == null) return;
        try {
            unregisterReceiver(standbyExit);
        } catch (RuntimeException ignored) {
        }
        standbyExit = null;
    }

    private void leaveForStandby() {
        steppingOut = true;
        GuardKeep.stepOut(this);
    }

    private void loadConfig() {
        // Keycodes and the panel choice can also come from a theme; theme.sh restarts this service.
        Config config = Config.load(this);
        // restore_key_services: note that this helper runs, so Home can put it back after a force stop. Here, not
        // in onServiceConnected: the note is in credential-protected storage too, readable only after the unlock.
        repairRecord = config.restoreKeyServices;
        if (repairRecord) ServiceRepair.connected(this, getClass());
        settingsKeycodes = config.settingsKeycodes;
        settingsPanel = config.settingsKeyPanel;
        settingsClearTask = config.settingsKeyClearTask;
        consumeVolumeKeys = config.consumeVolumeKeys;
        appKeys = RemoteKeys.parseAppKeys(config.appKeys);
        appScancodes = RemoteKeys.parseAppScancodes(config.appKeys);
        RemoteKeys.applyKeyFilter(this, config.keyFilter);
        forwardHome = forwardsHome(Build.VERSION.SDK_INT, config.keyFilter, config.stockHomeRedirect);
        homeAfterForward = null;
        homeLongPressHome = config.homeLongPressHome;
        frontAppKeys = RemoteKeys.parseFrontAppKeys(config.appKeys);
        frontAppScancodes = RemoteKeys.parseFrontAppScancodes(config.appKeys);
        boolean watchFront = !frontAppKeys.isEmpty() || !frontAppScancodes.isEmpty();
        stockHome.clear();
        stockHomePackage = config.stockHomeRedirect;
        if (!config.stockHomeRedirect.isEmpty()) {
            // Coocaa OS declares its home under HOME.CC / HOME.CC_MAIN and never under CATEGORY_HOME, so a
            // CATEGORY_HOME-only lookup comes back empty and the whole redirect silently does nothing (#1351).
            for (String category : STOCK_HOME_CATEGORIES) {
                Intent home = new Intent(Intent.ACTION_MAIN).addCategory(category).setPackage(config.stockHomeRedirect);
                for (ResolveInfo ri : getPackageManager().queryIntentActivities(home, PackageManager.MATCH_DISABLED_COMPONENTS)) {
                    stockHome.add(ri.activityInfo.name);
                }
            }
            // The activity the firmware actually shows at boot may declare no home category at all; on Coocaa
            // it is named only by persist.service.homepage.cls, paired with persist.service.homepage.pkg
            // (#1351). Add it only when that package is the stock package: the class itself
            // (com.coocaa.homepage.vast.HomePageActivity) does not start with the stock package
            // (com.tianci.movieplatform), so a class-prefix check would miss it.
            String bootHome = bootHomeActivity(
                    systemProperty("persist.service.homepage.pkg"),
                    systemProperty("persist.service.homepage.cls"),
                    config.stockHomeRedirect);
            if (!bootHome.isEmpty()) stockHome.add(bootHome);
        }
        // power_on_home, off by default. Not with boot_to_live_tv, or with Live TV picked as the Open on start app:
        // those open Live TV on purpose at boot.
        String openOnStart = config.openOnStartChoice
                ? getSharedPreferences(Config.SETTINGS_NAME, MODE_PRIVATE).getString(OpenOnStart.KEY, "") : "";
        powerOnLiveTv = config.powerOnHome && !config.bootToLiveTv && !config.liveTvPackage.equals(openOnStart)
                ? config.liveTvPackage : "";
        powerOnAlways = config.powerOnHomeAlways && !config.bootToLiveTv && openOnStart.isEmpty();
        if (!powerOnLiveTv.isEmpty() || powerOnAlways) {
            armPowerOnHome();
        } else if (screenOnReceiver != null) {
            unregisterReceiver(screenOnReceiver);
            screenOnReceiver = null;
            powerOnUntil = 0;
        }
        // home_key_service.xml subscribes to no events, so the redirects ask for window changes only when one is on.
        AccessibilityServiceInfo info = getServiceInfo();
        if (info != null && (!stockHome.isEmpty() || !powerOnLiveTv.isEmpty() || watchFront)) {
            info.eventTypes |= AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED;
            // setServiceInfo() rewrites flags and drops the XML's flagRequestFilterKeyEvents, so a
            // key_filter build that also uses a window-watching redirect loses key filtering (gear/app
            // keys stop reaching the helper). Re-assert the filter flag here when key_filter is on.
            if (config.keyFilter) info.flags |= AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS;
            setServiceInfo(info);
        }
        if (!stockHome.isEmpty() || !powerOnLiveTv.isEmpty()) probeAtBoot();
        armStandbyExit();
        holdAppKeys = RemoteKeys.parseHoldAppKeys(config.appKeys);
        holdAppScancodes = RemoteKeys.parseHoldAppScancodes(config.appKeys);
        // gamepad_passthrough and volume_pauses_filter, off by default.
        if (gamepads == null) gamepads = GamepadPassthrough.start(this, config);
    }

    /** A tap's target: the "front:" entry while the button's own app is already in front, else the usual one. */
    private String inFront(Map<Integer, String> keys, Map<Integer, String> front, int code) {
        return RemoteKeys.tap(keys.get(code), front.get(code));
    }

    private boolean isSettingsScancode(KeyEvent event) {
        for (int code : settingsScancodes) if (event.getScanCode() == code) return true;
        return false;
    }

    private boolean isSettingsKey(KeyEvent event) {
        if (event.getKeyCode() == KeyEvent.KEYCODE_SETTINGS) return true;
        if (isSettingsScancode(event)) return true;
        for (int code : settingsKeycodes) if (event.getKeyCode() == code) return true;
        return false;
    }

    @Override
    protected boolean onKeyEvent(KeyEvent event) {
        // power_on_home: the first key after power-on hands the TV to the user (power and wake keys don't count).
        if (powerOnUntil != 0 && event.getAction() == KeyEvent.ACTION_DOWN
                && event.getKeyCode() != KeyEvent.KEYCODE_POWER && event.getKeyCode() != KeyEvent.KEYCODE_WAKEUP) {
            powerOnUntil = 0;
        }
        if (consumeVolumeKeys && VolumeKeys.handle(this, event)) return true;
        // A scancode entry is more specific than any keycode, so it goes first.
        if (RemoteKeys.handle(this, event, inFront(appScancodes, frontAppScancodes, event.getScanCode()),
                holdAppScancodes.get(event.getScanCode()))) return true;
        // A keycode app_keys entry with a tap target wins over the Settings keycodes (InputKeyService opens it too, and
        // RemoteKeys answers a press once), but not over a button named in settings_key_scancodes. A hold-only entry
        // leaves the tap to Settings and still runs its hold, and with home_long_press_home one on Home leaves the tap to Home.
        boolean settingsKey = isSettingsKey(event);
        String tap = inFront(appKeys, frontAppKeys, event.getKeyCode());
        String hold = holdAppKeys.get(event.getKeyCode());
        boolean homeHold = holdOnlyHome(homeLongPressHome, event.getKeyCode(), tap, hold);
        if (!homeHold && (!settingsKey || (tap != null && !isSettingsScancode(event)))
                && RemoteKeys.handle(this, event, tap, hold)) {
            return true;
        }
        // The stock launcher handled the remote's Settings button; with it disabled the button does nothing.
        if (settingsKey) {
            RemoteKeys.handle(this, event, null, hold);
            boolean held = hold != null && event.getEventTime() - event.getDownTime() >= RemoteKeys.HOLD_MS;
            if (event.getAction() == KeyEvent.ACTION_UP && !event.isCanceled() && !held) {
                Intent open = settingsPanel ? new Intent(this, QuickSettingsActivity.class)
                        : SystemSettings.intent(this, Settings.ACTION_SETTINGS);
                // settings_key_clear_task: on MediaTek boards KEYCODE_SETTINGS is also a global key that opens Display &
                // Sound in the Settings task before this helper sees it; cleared, Back from Settings goes Home, not there.
                if (settingsClearTask && !settingsPanel) open.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK);
                try {
                    startActivity(open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                } catch (ActivityNotFoundException | SecurityException unavailable) {
                    Toast.makeText(this, R.string.not_available, Toast.LENGTH_SHORT).show();
                }
            }
            return true;
        }
        // home_long_press_home: Android never sees the Home key, so a held press cannot turn into ALL_APPS. A hold-only
        // app_keys entry runs on a held press instead (the system's panel, say), and a tap opens Home as before. Which
        // of the two a press was is RemoteKeys' answer: the event's own down time can be another key's, and an UP sent
        // before HOLD_MS can arrive after the hold ran.
        if (homeLongPressHome && event.getKeyCode() == KeyEvent.KEYCODE_HOME) {
            if (homeHold) {
                RemoteKeys.handle(this, event, null, hold);
                if (RemoteKeys.held(event)) return true;
            }
            if (event.getAction() == KeyEvent.ACTION_UP && !event.isCanceled()) openHome();
            return true;
        }
        if (event.getKeyCode() == KeyEvent.KEYCODE_HOME && !stockHome.isEmpty()) {
            redirectHomeKey(event);
            return false;
        }
        if (event.getKeyCode() != KeyEvent.KEYCODE_ALL_APPS) return false;
        if (event.getAction() == KeyEvent.ACTION_UP && !event.isCanceled()) openHome();
        return true;
    }

    /** Unbound by Android: the user turned the helper off, so Home doesn't put it back (ServiceRepair). */
    @Override
    public boolean onUnbind(Intent intent) {
        RemoteKeys.release(this);
        if (repairRecord && !steppingOut) ServiceRepair.disconnected(this, getClass());
        return super.onUnbind(intent);
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return;
        // app_keys "front:" entries: only activities count, so a toast or the volume bar doesn't change the app in front.
        if ((!frontAppKeys.isEmpty() || !frontAppScancodes.isEmpty())
                && event.getPackageName() != null && event.getClassName() != null) {
            try {
                ComponentName window = new ComponentName(event.getPackageName().toString(), event.getClassName().toString());
                getPackageManager().getActivityInfo(window, 0);
                RemoteKeys.frontPackage = window.getPackageName();
            } catch (PackageManager.NameNotFoundException notAnActivity) {
                // a dialog, panel or overlay: the app under it is still in front
            }
        }
        // power_on_home: the firmware opened Live TV by itself at power-on, before anyone pressed a key.
        if (powerOnRedirect(powerOnLiveTv, event.getPackageName(), SystemClock.elapsedRealtime(), powerOnUntil)) {
            openHome();
            return;
        }
        // stock_home_redirect: the firmware turned the stock launcher back on and its home screen came up.
        CharSequence pkg = event.getPackageName(), cls = event.getClassName();
        if (stockHome.isEmpty() || pkg == null || cls == null) return;
        long now = SystemClock.elapsedRealtime();
        String window = pkg.toString();
        if (homeAfterForward != null && getPackageName().equals(window)) {
            // This launcher is in front now, and Android never holds back a start from the app in front.
            Intent home = homeAfterForward;
            homeAfterForward = null;
            startActivity(home);
        }
        if (stockHome.contains(cls.toString()) || isStockHomeAlias(pkg, cls)) {
            // Google TV shows voice search results in launcherx's HomeActivity, reached through the Assistant and
            // launcherx's own LauncherDeepLink; sending that back here lost the results. Such a window stays.
            boolean onPurpose = deepLinked(now, stockDeepLinkUntil);
            // launcherx reports HomeActivity two or three times as the results page settles; the whole burst stays,
            // and a later one (Home pressed on the results page) is sent back as usual.
            if (onPurpose) stockDeepLinkUntil = Math.min(stockDeepLinkUntil, now + DEEP_LINK_BURST_MS);
            handler.removeCallbacks(stockHomeBack);
            if (onPurpose) {
                // The results page is what the person asked for: no second look either.
                otherWindowSinceRedirect = true;
            } else {
                // Not at once: the Assistant can bring the stock home up a few ms before the app it was asked to
                // open (YouTube), and Home started then would cover that app. Another app's screen in between
                // cancels it.
                handler.postDelayed(stockHomeBack, STOCK_HOME_DELAY_MS);
            }
        } else if (opensStockHome(window, cls.toString(), stockHomePackage)
                && (ASSISTANT_PACKAGE.equals(window) || isActivity(pkg, cls))) {
            stockDeepLinkUntil = now + DEEP_LINK_WINDOW_MS;
            handler.removeCallbacks(stockHomeBack);
            otherWindowSinceRedirect = true;
        } else if (!isOwnHome(pkg, cls) && !isStockHomePanel(pkg, cls)) {
            // Any other window (an app, a panel, the quick panel): the person moved on, so no second look.
            otherWindowSinceRedirect = true;
            // Only another app's screen cancels a pending redirect. Panels closing do not: TV Settings sends a
            // window event for its last pane about 100 ms after the stock home is already up.
            if (!stockHomePackage.equals(window) && isActivity(pkg, cls)) {
                handler.removeCallbacks(stockHomeBack);
                homeAfterForward = null;
            }
        }
    }

    /** stock_home_redirect after STOCK_HOME_DELAY_MS, unless another app's screen came up meanwhile. */
    private final Runnable stockHomeBack = this::redirectFromStockHome;
    static final long STOCK_HOME_DELAY_MS = 150L;
    /** The Google TV Assistant (voice search), which hands its results to the stock launcher. */
    static final String ASSISTANT_PACKAGE = "com.google.android.katniss";
    /** How long after the Assistant or a stock launcher deep link its home window still counts as opened on purpose. */
    static final long DEEP_LINK_WINDOW_MS = 5_000L;
    /** After the first stock home window opened on purpose, how long its repeats still count as the same opening. */
    static final long DEEP_LINK_BURST_MS = 1_500L;

    /** Google TV's stock launcher, the one whose boot-mode DispatchActivity starts on wake. */
    static final String LAUNCHERX_PACKAGE = "com.google.android.apps.tv.launcherx";

    /**
     * A window from the Assistant, or from the stock launcher on its way to a deep link (voice search results).
     * Only launcherx is narrowed to its gateway classes; other stock homes keep the package check, since their
     * deep-link classes are named differently (Fire OS 8: ...deeplink.activity.SearchResultsDeepLinkActivityDI).
     */
    static boolean opensStockHome(String pkg, String cls, String stockHomePackage) {
        if (ASSISTANT_PACKAGE.equals(pkg)) return true;
        if (!stockHomePackage.equals(pkg)) return false;
        return !LAUNCHERX_PACKAGE.equals(pkg) || isStockDeepLink(cls);
    }

    /**
     * launcherx's deep-link gateway activities: its activity aliases (LauncherDeepLink and siblings) and their
     * target com.google.apps.tiktok.nav.gateway.GatewayActivity. Its boot-mode DispatchActivity is not one: it
     * starts on SCREEN_OFF and on power wake, and counting it as an on-purpose deep link kept the home screen it
     * opens on wake from being sent back here.
     */
    static boolean isStockDeepLink(String cls) {
        return cls != null && (cls.endsWith("DeepLink") || cls.startsWith("com.google.apps.tiktok.nav.gateway."));
    }

    static boolean deepLinked(long now, long deepLinkUntil) {
        return now < deepLinkUntil;
    }

    private boolean isActivity(CharSequence pkg, CharSequence cls) {
        try {
            getPackageManager().getActivityInfo(new ComponentName(pkg.toString(), cls.toString()), 0);
            return true;
        } catch (PackageManager.NameNotFoundException notAnActivity) {
            return false;
        }
    }

    /** A view or dialog of the stock launcher, not one of its activities: its home screen is still what is in front. */
    private boolean isStockHomePanel(CharSequence pkg, CharSequence cls) {
        return pkg != null && cls != null && stockHomePackage.contentEquals(pkg) && !isActivity(pkg, cls);
    }

    /**
     * Hisense JuUI 9 (Android 11) shows its stock home in a silo window whose class name is not the declared HOME
     * activity: the window reports com.ju.homepage.launcher.LauncherActivity while com.jamdeo.tv.vod declares
     * com.ju.main.launcher.LauncherActivity in its manifest (same simple class name; the reported class is not an
     * activity of the package, so getActivityInfo throws NameNotFoundException). Such a window counts as the
     * stock home too.
     */
    private boolean isStockHomeAlias(CharSequence pkg, CharSequence cls) {
        if (pkg == null || cls == null || !stockHomePackage.contentEquals(pkg)) return false;
        return stockHomeAlias(pkg.toString(), cls.toString(), stockHomePackage, stockHome, isActivity(pkg, cls));
    }

    /**
     * The pure half of isStockHomeAlias: a window of the stock home package whose class is not in stockHome and
     * not an activity of the package (declaredActivity), but has the simple class name of one of stockHome.
     */
    static boolean stockHomeAlias(String pkg, String cls, String stockHomePackage, Set<String> stockHome,
            boolean declaredActivity) {
        if (stockHome.isEmpty() || !stockHomePackage.equals(pkg)) return false;
        if (stockHome.contains(cls) || declaredActivity) return false;
        String simple = cls.substring(cls.lastIndexOf('.') + 1);
        for (String stock : stockHome) {
            if (simple.equals(stock.substring(stock.lastIndexOf('.') + 1))) return true;
        }
        return false;
    }

    private boolean isOwnHome(CharSequence pkg, CharSequence cls) {
        return pkg != null && cls != null && getPackageName().contentEquals(pkg)
                && MainActivity.class.getName().contentEquals(cls);
    }

    /** stock_home_redirect: how long after a redirect the helper looks again, and how many times at most. */
    static final long REDIRECT_RECHECK_MS = 1200L;
    static final int REDIRECT_RECHECKS = 2;
    private int rechecksLeft;
    private boolean otherWindowSinceRedirect;
    private final Runnable recheckRedirect = this::recheckRedirect;

    /** stock_home_redirect: open this launcher, then look again shortly after. Google TV's launcherx restarts its
     *  own home screen when it has been in the background for a while ("Background timeout reached, starting home
     *  intent"), a few milliseconds after the Home key brought it up; that start can land just after the redirect
     *  and before this launcher's window is active, and then no window event comes for it (Sony XR-55X90K). */
    private void redirectFromStockHome() {
        if (running != this) return; // the Home key's delayed post, after onDestroy
        otherWindowSinceRedirect = false;
        rechecksLeft = REDIRECT_RECHECKS;
        openHome();
        handler.removeCallbacks(recheckRedirect);
        handler.postDelayed(recheckRedirect, REDIRECT_RECHECK_MS);
    }

    private void recheckRedirect() {
        if (!redirectAgain(MainActivity.inFront, otherWindowSinceRedirect, rechecksLeft)) return;
        rechecksLeft--;
        openHome();
        handler.postDelayed(recheckRedirect, REDIRECT_RECHECK_MS);
    }

    /** Again only while Home is not in front and nothing but the stock home or Home itself came up meanwhile. */
    static boolean redirectAgain(boolean homeInFront, boolean otherWindowSince, int rechecksLeft) {
        return !homeInFront && !otherWindowSince && rechecksLeft > 0;
    }

    /** How long power_on_home stays armed after the screen turns on without a reboot. */
    static final long SCREEN_ON_WINDOW_MS = 60 * 1000L;

    /** power_on_home: armed for the boot window (if this bind is part of the boot) and after every screen-on. */
    private void armPowerOnHome() {
        if (SystemClock.elapsedRealtime() < BOOT_WINDOW_MS) {
            powerOnUntil = BOOT_WINDOW_MS;
            if (powerOnAlways) handler.postDelayed(this::homeAtPowerOn, POWER_ON_ALWAYS_DELAY_MS);
        }
        if (screenOnReceiver != null) return;
        screenOnReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                powerOnUntil = SystemClock.elapsedRealtime() + SCREEN_ON_WINDOW_MS;
                if (powerOnAlways) handler.postDelayed(HomeKeyService.this::homeAtPowerOn, POWER_ON_ALWAYS_DELAY_MS);
            }
        };
        registerReceiver(screenOnReceiver, new IntentFilter(Intent.ACTION_SCREEN_ON));
    }

    /** power_on_home_always: after the firmware has brought its last source back (Philips: within 0.5 s). */
    static final long POWER_ON_ALWAYS_DELAY_MS = 800L;

    /** power_on_home_always: Home, unless a key was pressed since the screen came on (the user has the TV). */
    private void homeAtPowerOn() {
        if (stillArmed(SystemClock.elapsedRealtime(), powerOnUntil)) openHome();
    }

    static boolean stillArmed(long now, long armedUntil) {
        return now < armedUntil;
    }

    /** power_on_home: a key on Home hands the TV to the user too. With key_filter false this service sees no keys,
     *  so an input picked from the Inputs menu was sent back to Home until the window ran out. */
    static void keyOnHome() {
        HomeKeyService service = running;
        if (service == null) return;
        service.powerOnUntil = 0;
        // Home has the keys, so the redirect worked; what the key opens may send its window event late (an HDMI input).
        service.handler.removeCallbacks(service.recheckRedirect);
    }

    /** The settings menu offers Restart only while this helper is bound: it opens the system power menu. */
    static boolean canOpenPowerMenu() {
        return running != null;
    }

    /** The system power menu (Restart, and Power off where the firmware has it); the TV asks before it acts.
     *  On firmware where GLOBAL_ACTION_POWER_DIALOG crashes SystemUI (e.g. SHIELD Android TV 11, #4932),
     *  power_menu_via_settings opens com.android.tv.settings About page instead. */
    static void openPowerMenu() {
        HomeKeyService service = running;
        if (service == null) return;
        if (powerMenuViaSettings) {
            try {
                service.startActivity(new Intent()
                        .setClassName("com.android.tv.settings", "com.android.tv.settings.about.AboutActivity")
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            } catch (ActivityNotFoundException ignored) {
                service.performGlobalAction(GLOBAL_ACTION_POWER_DIALOG);
            }
        } else {
            service.performGlobalAction(GLOBAL_ACTION_POWER_DIALOG);
        }
    }

    static boolean powerOnRedirect(String liveTv, CharSequence pkg, long now, long armedUntil) {
        return !liveTv.isEmpty() && pkg != null && liveTv.contentEquals(pkg) && now < armedUntil;
    }

    /** How long after boot the first bind still counts as "at boot" for probeAtBoot. */
    static final long BOOT_WINDOW_MS = 3 * 60 * 1000L;

    /** stock_home_redirect at boot: the stock home is often on screen before Android binds this service, so no
     *  window event for it arrives (#1116). Once per boot, open ProbeActivity: when it closes, whatever was in
     *  front comes back and sends a window event, and onAccessibilityEvent covers it only if it is the stock home.
     *  An HDMI input or an app that the TV resumed at boot is left alone. */
    private void probeAtBoot() {
        int boot = Settings.Global.getInt(getContentResolver(), Settings.Global.BOOT_COUNT, -1);
        SharedPreferences prefs = getSharedPreferences("boot", MODE_PRIVATE);
        if (!firstBindAfterBoot(boot, prefs.getInt("probe_boot", -1), SystemClock.elapsedRealtime())) return;
        prefs.edit().putInt("probe_boot", boot).apply();
        try {
            startActivity(new Intent(this, ProbeActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION));
        } catch (ActivityNotFoundException | SecurityException ignored) {
        }
    }

    static boolean firstBindAfterBoot(int boot, int lastBoot, long uptimeMs) {
        return boot >= 0 && boot != lastBoot && uptimeMs < BOOT_WINDOW_MS;
    }

    /** The boot home activity named by the firmware's persist.service.homepage pair, or "" when it names
     *  none for this stock package. The package property is the check, not the class prefix: a vendor
     *  home class need not live under its package (Coocaa: com.coocaa.homepage.vast.HomePageActivity vs
     *  com.tianci.movieplatform, #1351). */
    static String bootHomeActivity(String homepagePkg, String homepageCls, String stockPackage) {
        if (homepagePkg == null || homepageCls == null || stockPackage == null) return "";
        if (homepagePkg.isEmpty() || homepageCls.isEmpty()) return "";
        return homepagePkg.equals(stockPackage) ? homepageCls : "";
    }

    /** android.os.SystemProperties is hidden but readable; empty when this firmware refuses it. */
    private static String systemProperty(String key) {
        try {
            Object value = Class.forName("android.os.SystemProperties")
                    .getMethod("get", String.class).invoke(null, key);
            return value == null ? "" : value.toString();
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return "";
        }
    }

    /** Lets the system see the key, so a long press still does what the firmware gives it. */
    private static final long HOME_KEY_DELAY_MS = 250;
    private final Handler handler = new Handler(Looper.getMainLooper());

    /** stock_home_redirect on the Home key: when the stock home is already on screen (it came up at boot, before
     *  Android bound this service), Home brings it up again with no window change, so the redirect above never
     *  fires and the TV stays on the stock home until another app opens (#1116). A short press opens this
     *  launcher shortly after the system has handled the key; a long press (Google TV's quick settings) is left
     *  alone. Held time, not repeats: key repeats are made after accessibility filtering, so none arrive here. */
    private void redirectHomeKey(KeyEvent event) {
        if (event.getAction() == KeyEvent.ACTION_UP && !event.isCanceled()
                && isShortPress(event.getDownTime(), event.getEventTime(), ViewConfiguration.getLongPressTimeout())) {
            handler.postDelayed(this::redirectFromStockHome, HOME_KEY_DELAY_MS);
        }
    }

    static boolean isShortPress(long downTime, long upTime, long longPressTimeout) {
        return upTime - downTime < longPressTimeout;
    }

    /**
     * home_long_press_home with an app_keys hold entry on Home and no tap entry, as "hold:KEYCODE_HOME:notifications":
     * this helper keeps the tap, so it still opens Home, as a hold-only entry on the Settings key leaves the tap to
     * Settings. Without the switch, or with a tap entry, the press is RemoteKeys' own.
     */
    static boolean holdOnlyHome(boolean homeLongPressHome, int keyCode, String tap, String hold) {
        return homeLongPressHome && keyCode == KeyEvent.KEYCODE_HOME && tap == null && hold != null;
    }

    private void openHome() {
        Intent open = stockHomeStays() ? new Intent(this, MainActivity.class)
                : new Intent(Intent.ACTION_MAIN).setPackage(getPackageName());
        open.addCategory(Intent.CATEGORY_HOME)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        if (forwardHome && !MainActivity.inFront && bringHomeForward()) {
            homeAfterForward = open;
            return;
        }
        startActivity(open);
    }

    /** With key_filter off the Home key goes to Android, which then holds back every activity start of an app for
     *  5 s. Bringing an app's own task forward is not held back on Android 9 and older: AppTaskImpl.moveToFront
     *  clears the caller's identity first, so the check sees the system. It needs no permission and no setting on
     *  the TV. The Home intent follows from onAccessibilityEvent, to go back to the first tile and to close
     *  Launcher settings. False without a task yet (the first Home after a boot, which nothing holds back). */
    private boolean bringHomeForward() {
        String home = MainActivity.class.getName();
        for (ActivityManager.AppTask task : getSystemService(ActivityManager.class).getAppTasks()) {
            try {
                ComponentName root = task.getTaskInfo().baseIntent.getComponent();
                if (root == null || !home.equals(root.getClassName())) continue;
                task.moveToFront();
                return true;
            } catch (IllegalArgumentException gone) {
                // The task ended between the list and here.
            }
        }
        return false;
    }

    /** bringHomeForward is only for a stock_home_redirect that filters no keys, and Android 10 limits it anew. */
    static boolean forwardsHome(int sdk, boolean keyFilter, String stockHomeRedirect) {
        return sdk < Build.VERSION_CODES.Q && !keyFilter && !stockHomeRedirect.isEmpty();
    }

    /** stock_home_redirect while Android's Home is still the stock launcher (launcherx on Google TV outranks this
     *  one). A Home intent would then put this launcher in the home task and make it the home process, and from
     *  Android 10 the stock launcher, no longer exempt from the limits on background activity starts, can't open
     *  apps for the remote's YouTube and Netflix buttons (#1274). openHome starts it like an app instead:
     *  CATEGORY_HOME without ACTION_MAIN is not a Home intent, but still sends MainActivity back to the first tile.
     *  A MainActivity already in the home task, as the install scripts' first start leaves it, is reused as it is
     *  until that task goes (a restart or a reinstall). With this launcher or Android's chooser as Home, openHome
     *  keeps the Home intent. */
    private boolean stockHomeStays() {
        if (stockHome.isEmpty() || Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false;
        ResolveInfo home = getPackageManager().resolveActivity(
                new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), PackageManager.MATCH_DEFAULT_ONLY);
        return home != null && stockHomePackage.equals(home.activityInfo.packageName);
    }

    @Override
    public void onInterrupt() {
    }
}

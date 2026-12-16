package com.gathin.tvhome;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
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

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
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
 *
 * Enable over adb:
 *   settings put secure enabled_accessibility_services com.gathin.tvhome/.HomeKeyService
 *   settings put secure accessibility_enabled 1
 */
public class HomeKeyService extends AccessibilityService {

    /** True while LauncherSettingsActivity's key-capture dialog is awaiting a physical remote button. */
    static volatile boolean capturingRemoteKey;

    static boolean shouldBypassForKeyCapture(boolean capturing) {
        return capturing;
    }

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

    static final String ACTION_RELOAD_PRO = "com.gathin.tvhome.ACTION_RELOAD_PRO";
    private static final String SYSTEM_UI_PACKAGE = "com.android.systemui";
    private static final Set<String> PROTECTED_SETTINGS_PACKAGES = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList(
                    "com.android.tv.settings",
                    "com.android.settings",
                    "com.xiaomi.mitv.settings",
                    "com.tcl.settings"
            )));

    private PinLockOverlay pinOverlay;
    private AutoLaunchOverlay autoLaunchOverlay;
    private BroadcastReceiver proReceiver;
    private String unlockedAppSessionPkg = "";
    private String currentForegroundPkg = "";
    private String lastMediaPkg = "";
    private boolean keyFilterEnabled = true;

    static final class MediaTrackTransition {
        final String nextLastMediaPkg;
        final String killMediaPkg;

        MediaTrackTransition(String nextLastMediaPkg, String killMediaPkg) {
            this.nextLastMediaPkg = nextLastMediaPkg;
            this.killMediaPkg = killMediaPkg;
        }
    }

    static String activeMediaPackage() {
        return running != null ? running.lastMediaPkg : "";
    }

    enum AutoLaunchDecision {
        DEFER_PIN_LOCK,
        NOT_DUE,
        SKIP_ALREADY_ACTIVE,
        LAUNCH_IMMEDIATELY,
        SHOW_COUNTDOWN
    }

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        running = this;
        settingsScancodes = getResources().getIntArray(R.array.settings_key_scancodes);
        keyFilterEnabled = getResources().getBoolean(R.bool.key_filter);
        pinOverlay = new PinLockOverlay(this);
        autoLaunchOverlay = new AutoLaunchOverlay(this);
        registerProReceiver();
        applyWindowWatch();
        ProAlarmReceiver.scheduleAll(this);
        evaluateProSchedules();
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
        lastMediaPkg = "";
        handler.removeCallbacks(recheckRedirect);
        handler.removeCallbacks(stockHomeBack);
        RemoteKeys.frontPackage = "";
        RemoteKeys.release(this);
        stopWaitingForUnlock();
        unregisterProReceiver();
        if (pinOverlay != null) pinOverlay.hide();
        if (autoLaunchOverlay != null) autoLaunchOverlay.hide();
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
        applyHotkeyConfig(config);
        RemoteKeys.applyKeyFilter(this, config.keyFilter);
        homeLongPressHome = config.homeLongPressHome;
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
        // home_key_service.xml subscribes to no events, so the redirects and Pro guards ask for window changes when on.
        keyFilterEnabled = config.keyFilter;
        applyWindowWatch();
        if (!stockHome.isEmpty() || !powerOnLiveTv.isEmpty()) probeAtBoot();
        armStandbyExit();
        // gamepad_passthrough and volume_pauses_filter, off by default.
        if (gamepads == null) gamepads = GamepadPassthrough.start(this, config);
        ProAlarmReceiver.scheduleAll(this);
        evaluateProSchedules();
    }

    private void registerProReceiver() {
        if (proReceiver != null) return;
        proReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                String action = intent != null ? intent.getAction() : null;
                if (Intent.ACTION_SCREEN_OFF.equals(action)) {
                    unlockedAppSessionPkg = "";
                    if (autoLaunchOverlay != null) autoLaunchOverlay.hide();
                    if (ProPrefs.sleepUntilMs(HomeKeyService.this) > 0L) {
                        ProPrefs.setSleepUntilMs(HomeKeyService.this, 0L);
                        ProAlarmReceiver.scheduleAll(HomeKeyService.this);
                    }
                    if (pinOverlay != null && !pinOverlay.isWindowLockShowing()) {
                        pinOverlay.hide();
                    }
                } else if (Intent.ACTION_SCREEN_ON.equals(action)) {
                    evaluateProSchedules();
                    ProAlarmReceiver.scheduleAll(HomeKeyService.this);
                } else if (Intent.ACTION_TIME_TICK.equals(action)) {
                    evaluateProSchedules();
                } else if (ACTION_RELOAD_PRO.equals(action)) {
                    reloadProConfig();
                }
            }
        };
        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_SCREEN_ON);
        filter.addAction(Intent.ACTION_SCREEN_OFF);
        filter.addAction(Intent.ACTION_TIME_TICK);
        filter.addAction(ACTION_RELOAD_PRO);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(proReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(proReceiver, filter);
        }
    }

    private void unregisterProReceiver() {
        if (proReceiver == null) return;
        try {
            unregisterReceiver(proReceiver);
        } catch (RuntimeException ignored) {
        }
        proReceiver = null;
    }

    private void applyHotkeyConfig(Config config) {
        List<String> mergedKeys = RemoteKeys.mergeHotkeyEntries(
                config != null ? config.appKeys : Collections.emptyList(),
                ProPrefs.remoteHotkeyEntries(this));
        appKeys = RemoteKeys.parseAppKeys(mergedKeys);
        appScancodes = RemoteKeys.parseAppScancodes(mergedKeys);
        frontAppKeys = RemoteKeys.parseFrontAppKeys(mergedKeys);
        frontAppScancodes = RemoteKeys.parseFrontAppScancodes(mergedKeys);
        holdAppKeys = RemoteKeys.parseHoldAppKeys(mergedKeys);
        holdAppScancodes = RemoteKeys.parseHoldAppScancodes(mergedKeys);
    }

    void reloadProConfig() {
        unlockedAppSessionPkg = "";
        if (ProPrefs.isUserUnlocked(this)) {
            Config config = Config.load(this);
            keyFilterEnabled = config.keyFilter;
            applyHotkeyConfig(config);
            RemoteKeys.applyKeyFilter(this, config.keyFilter);
        } else {
            applyHotkeyConfig(null);
        }
        applyWindowWatch();
        ProAlarmReceiver.scheduleAll(this);
        evaluateProSchedules();
    }

    static boolean shouldLockScreenForSleep(long deadlineMs, long nowMs, boolean interactive) {
        return interactive && SleepTimer.isExpired(deadlineMs, nowMs);
    }

    void evaluateProSchedules() {
        if (pinOverlay == null) return;
        long nowMs = System.currentTimeMillis();
        long sleepUntilMs = ProPrefs.sleepUntilMs(this);
        if (SleepTimer.isExpired(sleepUntilMs, nowMs)) {
            PowerManager power = getSystemService(PowerManager.class);
            boolean interactive = power == null || power.isInteractive();
            ProPrefs.setSleepUntilMs(this, 0L);
            ProAlarmReceiver.scheduleAll(this);
            if (shouldLockScreenForSleep(sleepUntilMs, nowMs, interactive)) {
                if (autoLaunchOverlay != null) autoLaunchOverlay.hide();
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN);
                }
                return;
            }
        }

        boolean enabled = ProPrefs.isPinLockEnabled(this);
        String pin = ProPrefs.pinLockCode(this);
        int startMin = ProPrefs.pinLockStartMin(this);
        int endMin = ProPrefs.pinLockEndMin(this);
        String unlockedKey = ProPrefs.unlockedWindowKey(this);
        LocalDateTime now = LocalDateTime.now();
        int nowMin = now.getHour() * 60 + now.getMinute();
        if (PinLockSchedule.shouldLock(enabled, pin, now.toLocalDate(), nowMin, startMin, endMin, unlockedKey)) {
            unlockedAppSessionPkg = "";
            if (autoLaunchOverlay != null) autoLaunchOverlay.hide();
            String windowKey = PinLockSchedule.windowKey(now.toLocalDate(), nowMin, startMin, endMin);
            String subtitle = getString(R.string.pin_lock_window_subtitle,
                    PinLockOverlay.formatWindowRange(startMin, endMin));
            pinOverlay.showWindowLock(pin, subtitle, () -> {
                ProPrefs.markUnlockedForWindow(this, windowKey);
                ProAlarmReceiver.scheduleAll(this);
                pinOverlay.hide();
                handler.post(this::evaluateProSchedules);
            });
        } else if (pinOverlay.isWindowLockShowing()) {
            pinOverlay.hide();
        }

        evaluateAutoLaunchSchedule(now, nowMin);
    }

    private void evaluateAutoLaunchSchedule(LocalDateTime now, int nowMin) {
        boolean autoEnabled = ProPrefs.isAutoLaunchEnabled(this);
        String targetPkg = ProPrefs.autoLaunchPackage(this);
        int targetMin = ProPrefs.autoLaunchTimeMin(this);
        String todayKey = now.toLocalDate().toString();
        String doneDate = ProPrefs.autoLaunchDoneDate(this);

        AutoLaunchDecision decision = evaluateAutoLaunch(
                pinOverlay != null && pinOverlay.isShowing(),
                autoEnabled,
                targetPkg,
                nowMin,
                targetMin,
                todayKey,
                doneDate,
                currentForegroundPkg,
                getPackageName());

        switch (decision) {
            case DEFER_PIN_LOCK:
                if (autoLaunchOverlay != null && autoLaunchOverlay.isShowing()) {
                    autoLaunchOverlay.hide();
                }
                break;
            case NOT_DUE:
                if (autoLaunchOverlay != null && autoLaunchOverlay.isShowing()
                        && (!autoEnabled || targetPkg.isEmpty() || todayKey.equals(doneDate))) {
                    autoLaunchOverlay.hide();
                }
                break;
            case SKIP_ALREADY_ACTIVE:
                if (autoLaunchOverlay != null) autoLaunchOverlay.hide();
                ProPrefs.markAutoLaunchDone(this, todayKey);
                break;
            case LAUNCH_IMMEDIATELY:
                if (autoLaunchOverlay != null) autoLaunchOverlay.hide();
                ProPrefs.markAutoLaunchDone(this, todayKey);
                launchAutoLaunchTarget(targetPkg);
                break;
            case SHOW_COUNTDOWN:
                if (autoLaunchOverlay != null && !autoLaunchOverlay.isShowingFor(targetPkg, todayKey)) {
                    autoLaunchOverlay.show(targetPkg, targetMin, todayKey, () -> {
                        ProPrefs.markAutoLaunchDone(this, todayKey);
                        launchAutoLaunchTarget(targetPkg);
                    });
                }
                break;
        }
    }

    private void launchAutoLaunchTarget(String targetPkg) {
        Intent intent = OpenOnStart.intent(getPackageManager(), targetPkg);
        if (intent == null) return;
        String previousPkg = currentForegroundPkg;
        try {
            startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (ActivityNotFoundException | SecurityException ignored) {
            return;
        }
        if (ProPrefs.isSingleAppEnabled(this)) {
            String prevMedia = SingleAppPolicy.isMediaPackage(lastMediaPkg) ? lastMediaPkg : previousPkg;
            RamBoost.killPreviousMediaDelayed(this, prevMedia, targetPkg);
        }
    }

    static AutoLaunchDecision evaluateAutoLaunch(
            boolean pinOverlayShowing,
            boolean enabled,
            String targetPkg,
            int nowMin,
            int targetMin,
            String todayKey,
            String doneDateKey,
            String foregroundPkg,
            String launcherPkg) {
        if (pinOverlayShowing) return AutoLaunchDecision.DEFER_PIN_LOCK;
        if (!AutoLaunchSchedule.isDueNow(enabled, targetPkg, nowMin, targetMin, todayKey, doneDateKey)) {
            return AutoLaunchDecision.NOT_DUE;
        }
        switch (AutoLaunchSchedule.decide(foregroundPkg, launcherPkg, targetPkg)) {
            case SKIP_ALREADY_ACTIVE:
                return AutoLaunchDecision.SKIP_ALREADY_ACTIVE;
            case LAUNCH_IMMEDIATELY:
                return AutoLaunchDecision.LAUNCH_IMMEDIATELY;
            case SHOW_COUNTDOWN:
            default:
                return AutoLaunchDecision.SHOW_COUNTDOWN;
        }
    }

    static String nextForegroundPackage(String currentPkg, String windowPkg, boolean isActivity) {
        if (isActivity && windowPkg != null && !windowPkg.isEmpty()) {
            return windowPkg;
        }
        return currentPkg == null ? "" : currentPkg;
    }

    static MediaTrackTransition nextMediaTrackingState(
            String lastMediaPkg,
            String windowPkg,
            boolean windowIsActivity,
            boolean isTransientOverlay,
            String launcherPkg) {
        String current = lastMediaPkg == null ? "" : lastMediaPkg;
        if (!windowIsActivity || windowPkg == null || windowPkg.isEmpty()
                || SYSTEM_UI_PACKAGE.equals(windowPkg) || isTransientOverlay) {
            return new MediaTrackTransition(current, "");
        }
        if (SingleAppPolicy.isMediaPackage(windowPkg)) {
            if (!current.isEmpty() && !current.equals(windowPkg)) {
                return new MediaTrackTransition(windowPkg, current);
            }
            return new MediaTrackTransition(windowPkg, "");
        }
        if (SingleAppPolicy.isMyTvShortcut(windowPkg)) {
            List<String> targets = SingleAppPolicy.targetsToKillOnOpen(current, windowPkg, launcherPkg);
            String kill = targets.isEmpty() ? "" : targets.get(0);
            return new MediaTrackTransition(kill.isEmpty() && !current.isEmpty() ? current : "", kill);
        }
        if (!current.isEmpty() && !current.equals(windowPkg)) {
            List<String> targets = SingleAppPolicy.targetsToKillOnOpen(current, windowPkg, launcherPkg);
            String kill = targets.isEmpty() ? "" : targets.get(0);
            return new MediaTrackTransition("", kill);
        }
        return new MediaTrackTransition("", "");
    }

    private boolean isTransientOverlayWindow(CharSequence pkg, CharSequence cls) {
        if (pkg == null || cls == null || !getPackageName().contentEquals(pkg)) return false;
        return QuickSettingsActivity.class.getName().contentEquals(cls)
                || ProbeActivity.class.getName().contentEquals(cls);
    }

    private void applyWindowWatch() {
        AccessibilityServiceInfo info = getServiceInfo();
        if (info == null) return;
        boolean watchFront = !frontAppKeys.isEmpty() || !frontAppScancodes.isEmpty();
        boolean pinEnabled = ProPrefs.isPinLockEnabled(this);
        boolean singleApp = ProPrefs.isSingleAppEnabled(this);
        boolean hasLockedApps = !ProPrefs.lockedApps(this).isEmpty();
        boolean autoLaunchEnabled = ProPrefs.isAutoLaunchEnabled(this);
        if (shouldWatchWindowChanges(!stockHome.isEmpty(), !powerOnLiveTv.isEmpty(), watchFront,
                pinEnabled, singleApp, hasLockedApps, autoLaunchEnabled)) {
            info.eventTypes |= AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED;
        }
        // setServiceInfo() rewrites flags and drops the XML's flagRequestFilterKeyEvents, so re-assert it.
        if (keyFilterEnabled || pinEnabled || hasLockedApps || autoLaunchEnabled) {
            info.flags |= AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS;
        }
        setServiceInfo(info);
    }

    static boolean shouldWatchWindowChanges(
            boolean hasStockHome,
            boolean hasPowerOnLiveTv,
            boolean watchFront,
            boolean pinLockEnabled,
            boolean singleAppEnabled,
            boolean hasLockedApps) {
        return shouldWatchWindowChanges(
                hasStockHome, hasPowerOnLiveTv, watchFront, pinLockEnabled, singleAppEnabled, hasLockedApps, false);
    }

    static boolean shouldWatchWindowChanges(
            boolean hasStockHome,
            boolean hasPowerOnLiveTv,
            boolean watchFront,
            boolean pinLockEnabled,
            boolean singleAppEnabled,
            boolean hasLockedApps,
            boolean autoLaunchEnabled) {
        return hasStockHome || hasPowerOnLiveTv || watchFront
                || pinLockEnabled || singleAppEnabled || hasLockedApps || autoLaunchEnabled;
    }

    static boolean isProtectedSettingsPackage(String pkg) {
        return pkg != null && PROTECTED_SETTINGS_PACKAGES.contains(pkg);
    }

    static boolean shouldClearSessionUnlock(String unlockedPkg, String newPkg, boolean newIsActivity) {
        if (unlockedPkg == null || unlockedPkg.isEmpty()) return false;
        if (newPkg == null || newPkg.isEmpty() || unlockedPkg.equals(newPkg)) return false;
        if (SYSTEM_UI_PACKAGE.equals(newPkg)) return false;
        return newIsActivity || isProtectedSettingsPackage(newPkg);
    }

    static boolean shouldPromptAppLock(
            boolean windowLockActive,
            String ownPkg,
            String unlockedPkg,
            String pkg,
            boolean isActivity,
            Set<String> lockedApps,
            boolean protectSettings) {
        if (windowLockActive || pkg == null || pkg.isEmpty()) return false;
        if (ownPkg != null && ownPkg.equals(pkg)) return false;
        if (pkg.equals(unlockedPkg)) return false;
        if (protectSettings && isProtectedSettingsPackage(pkg)) return true;
        return isActivity && lockedApps != null && lockedApps.contains(pkg);
    }

    private String appDisplayLabel(String pkg) {
        if (isProtectedSettingsPackage(pkg)) return getString(R.string.settings);
        return PinLockOverlay.resolveAppLabel(this, pkg);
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
        if (pinOverlay != null && pinOverlay.isShowing()) {
            return pinOverlay.onKeyEvent(event);
        }
        if (shouldBypassForKeyCapture(capturingRemoteKey)) {
            return false;
        }
        if (autoLaunchOverlay != null && autoLaunchOverlay.isShowing()
                && event.getKeyCode() == KeyEvent.KEYCODE_BACK) {
            if (event.getAction() == KeyEvent.ACTION_UP && !event.isCanceled()) {
                String dateKey = autoLaunchOverlay.activeDateKey();
                if (dateKey.isEmpty()) dateKey = LocalDate.now().toString();
                autoLaunchOverlay.cancelByUser();
                ProPrefs.markAutoLaunchDone(this, dateKey);
            }
            return true;
        }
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
        // leaves the tap to Settings and still runs its hold.
        boolean settingsKey = isSettingsKey(event);
        String tap = inFront(appKeys, frontAppKeys, event.getKeyCode());
        String hold = holdAppKeys.get(event.getKeyCode());
        if ((!settingsKey || (tap != null && !isSettingsScancode(event))) && RemoteKeys.handle(this, event, tap, hold)) {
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
        // home_long_press_home: Android never sees the Home key, so a held press cannot turn into ALL_APPS.
        if (homeLongPressHome && event.getKeyCode() == KeyEvent.KEYCODE_HOME) {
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
        if (pinOverlay != null) pinOverlay.hide();
        if (autoLaunchOverlay != null) autoLaunchOverlay.hide();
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
        if (pinOverlay != null && pinOverlay.isWindowLockShowing()) {
            evaluateProSchedules();
            if (pinOverlay.isWindowLockShowing()) {
                pinOverlay.ensureFocused();
                return;
            }
        }
        CharSequence pkg = event.getPackageName(), cls = event.getClassName();
        if (pkg != null) {
            String windowPkg = pkg.toString();
            boolean windowIsActivity = cls != null && isActivity(pkg, cls);
            currentForegroundPkg = nextForegroundPackage(currentForegroundPkg, windowPkg, windowIsActivity);
            MediaTrackTransition mediaTransition = nextMediaTrackingState(
                    lastMediaPkg,
                    windowPkg,
                    windowIsActivity,
                    isTransientOverlayWindow(pkg, cls),
                    getPackageName());
            lastMediaPkg = mediaTransition.nextLastMediaPkg;
            if (!mediaTransition.killMediaPkg.isEmpty() && ProPrefs.isSingleAppEnabled(this)) {
                RamBoost.killPreviousMediaDelayed(this, mediaTransition.killMediaPkg, windowPkg);
            }
            if (shouldClearSessionUnlock(unlockedAppSessionPkg, windowPkg, windowIsActivity)) {
                unlockedAppSessionPkg = "";
            }
            if (pinOverlay != null && pinOverlay.isShowing() && !pinOverlay.isWindowLockShowing()
                    && !pinOverlay.isAppLockShowingFor(windowPkg)
                    && windowIsActivity && getPackageName().equals(windowPkg)) {
                pinOverlay.hide();
            }
            boolean pinEnabled = ProPrefs.isPinLockEnabled(this);
            Set<String> lockedApps = ProPrefs.lockedApps(this);
            boolean protectSettings = pinEnabled || !lockedApps.isEmpty();
            if (pinOverlay != null && shouldPromptAppLock(
                    pinOverlay.isWindowLockShowing(), getPackageName(), unlockedAppSessionPkg,
                    windowPkg, windowIsActivity, lockedApps, protectSettings)) {
                if (autoLaunchOverlay != null) autoLaunchOverlay.hide();
                String title = getString(R.string.pin_lock_app_title);
                String subtitle = isProtectedSettingsPackage(windowPkg)
                        ? getString(R.string.pin_lock_settings_subtitle)
                        : getString(R.string.pin_lock_app_subtitle, appDisplayLabel(windowPkg));
                pinOverlay.showAppLock(
                        windowPkg,
                        ProPrefs.pinLockCode(this),
                        title,
                        subtitle,
                        () -> {
                            unlockedAppSessionPkg = windowPkg;
                            pinOverlay.hide();
                            handler.post(this::evaluateProSchedules);
                        },
                        () -> {
                            pinOverlay.hide();
                            performGlobalAction(GLOBAL_ACTION_HOME);
                            handler.post(this::evaluateProSchedules);
                        });
                return;
            }
            if (autoLaunchOverlay != null && autoLaunchOverlay.isShowing() && windowIsActivity) {
                evaluateProSchedules();
            }
        }
        // stock_home_redirect: the firmware turned the stock launcher back on and its home screen came up.
        if (stockHome.isEmpty() || pkg == null || cls == null) return;
        long now = SystemClock.elapsedRealtime();
        String window = pkg.toString();
        if (stockHome.contains(cls.toString())) {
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
        } else if (opensStockHome(window, stockHomePackage) && (ASSISTANT_PACKAGE.equals(window) || isActivity(pkg, cls))) {
            stockDeepLinkUntil = now + DEEP_LINK_WINDOW_MS;
            handler.removeCallbacks(stockHomeBack);
            otherWindowSinceRedirect = true;
        } else if (!isOwnHome(pkg, cls) && !isStockHomePanel(pkg, cls)) {
            // Any other window (an app, a panel, the quick panel): the person moved on, so no second look.
            otherWindowSinceRedirect = true;
            // Only another app's screen cancels a pending redirect. Panels closing do not: TV Settings sends a
            // window event for its last pane about 100 ms after the stock home is already up.
            if (!stockHomePackage.equals(window) && isActivity(pkg, cls)) handler.removeCallbacks(stockHomeBack);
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

    /** A window from the Assistant, or from the stock launcher itself (its deep link trampoline). */
    static boolean opensStockHome(String pkg, String stockHomePackage) {
        return ASSISTANT_PACKAGE.equals(pkg) || stockHomePackage.equals(pkg);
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

    /** The system power menu (Restart, and Power off where the firmware has it); the TV asks before it acts. */
    static void openPowerMenu() {
        HomeKeyService service = running;
        if (service != null) service.performGlobalAction(GLOBAL_ACTION_POWER_DIALOG);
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

    private void openHome() {
        Intent open = stockHomeStays() ? new Intent(this, MainActivity.class)
                : new Intent(Intent.ACTION_MAIN).setPackage(getPackageName());
        startActivity(open.addCategory(Intent.CATEGORY_HOME)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED));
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

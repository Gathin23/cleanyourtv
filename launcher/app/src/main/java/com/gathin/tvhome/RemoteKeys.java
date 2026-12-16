package com.gathin.tvhome;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.media.AudioManager;
import android.media.tv.TvContract;
import android.os.Build;
import android.provider.Settings;
import android.os.Handler;
import android.os.Looper;
import android.view.KeyEvent;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.ToIntFunction;
import java.util.regex.Pattern;

/**
 * Remote buttons that only the stock launcher answered, for InputKeyService and HomeKeyService: app_keys
 * (config.xml or a theme) maps a keycode to the app it opens, as "190:com.google.android.youtube.tv" or
 * "KEYCODE_BUTTON_3:com.google.android.youtube.tv", or a scancode as "scan:490:com.wbd.hbomax". A "hold:"
 * prefix makes an entry the long-press action instead: "hold:KEYCODE_BUTTON_8:org.xbmc.kodi" opens Kodi when
 * that button is held for HOLD_MS, while the unprefixed entry still opens on a tap; "hold:scan:490:..." does
 * the same for a scancode. One set of maps for both services; Android hands a key to every service that filters,
 * so both may call handle() for one event, and it answers each press once.
 * A target of "input:<input id>" switches to that TV input (an HDMI port) instead of opening an app, a target
 * of "inputs" opens the input switcher, for a remote whose source button sends a key Android does not map,
 * one of the action words (back, home, recents, mute, sleep, screensaver, settings, wifi, library) does that action, and
 * "package/.Activity" opens that activity rather than the app's launcher entry (an add-on's quick bar, say), and
 * "action:<intent action>" starts that action (TCL's picture panel: action:android.settings.DISPLAY_SETTINGS).
 */
final class RemoteKeys {

    /** How long a button is held before its "hold:" entry wins (Android's long-press timeout). */
    static final long HOLD_MS = 500;

    /** The app_keys target that opens the input switcher, as "scan:365:inputs". */
    static final String INPUTS = "inputs";

    /** Pre-compiled regex patterns to avoid re-compiling Patterns on every entry during key parsing. */
    private static final Pattern NUMERIC_KEY = Pattern.compile("[0-9]{1,6}");
    private static final Pattern KEYCODE_KEY = Pattern.compile("KEYCODE_[A-Z0-9_]+");

    private RemoteKeys() { }

    /**
     * Merges theme/config {@code app_keys} entries with user hotkey overrides. User overrides are
     * appended last because {@code parseAppKeys} and its siblings let the last entry win.
     */
    static List<String> mergeHotkeyEntries(List<String> configEntries, List<String> userEntries) {
        int cap = (configEntries != null ? configEntries.size() : 0)
                + (userEntries != null ? userEntries.size() : 0);
        if (cap == 0) return Collections.emptyList();
        List<String> merged = new ArrayList<>(cap);
        appendNonBlank(merged, configEntries);
        appendNonBlank(merged, userEntries);
        return merged.isEmpty() ? Collections.emptyList() : Collections.unmodifiableList(merged);
    }

    private static void appendNonBlank(List<String> out, List<String> entries) {
        if (entries == null) return;
        for (String entry : entries) {
            if (entry != null && !entry.trim().isEmpty()) out.add(entry.trim());
        }
    }

    /** True for the remote's Red, Green, Yellow, and Blue programmable color keys. */
    static boolean isColorKey(int keyCode) {
        return keyCode == KeyEvent.KEYCODE_PROG_RED
                || keyCode == KeyEvent.KEYCODE_PROG_GREEN
                || keyCode == KeyEvent.KEYCODE_PROG_YELLOW
                || keyCode == KeyEvent.KEYCODE_PROG_BLUE;
    }

    /** Returns true when a key event on Home should invoke the fallback hotkey handler (supports <1000 & scan). */
    static boolean shouldDispatchHomeFallbackHotkey(
            int keyCode, int scanCode, boolean hasMappedKey, boolean hasMappedScancode) {
        if (hasMappedScancode) return true;
        return hasMappedKey && ProSettingsHelper.isCapturableRemoteKey(keyCode, scanCode);
    }

    /** keycode -> package, with key names resolved by Android. */
    static Map<Integer, String> parseAppKeys(String[] entries) {
        return parseAppKeys(Arrays.asList(entries), KeyEvent::keyCodeFromString);
    }

    static Map<Integer, String> parseAppKeys(Iterable<String> entries) {
        return parseAppKeys(entries, KeyEvent::keyCodeFromString);
    }

    /**
     * keycode -> package. The key is a number or a KEYCODE_ name (resolved by {@code names}; 0, KEYCODE_UNKNOWN,
     * means it isn't one). Entries without a colon, with an unknown key or with no package are skipped; for a
     * keycode listed twice the last entry wins.
     */
    static Map<Integer, String> parseAppKeys(Iterable<String> entries, ToIntFunction<String> names) {
        Map<Integer, String> keys = new HashMap<>();
        for (String entry : entries) {
            if (entry == null) continue;
            String[] parts = entry.split(":", 2);
            if (parts.length != 2 || parts[1].trim().isEmpty()) continue;
            String key = parts[0].trim();
            int code;
            if (NUMERIC_KEY.matcher(key).matches()) {
                code = Integer.parseInt(key);
            } else if (KEYCODE_KEY.matcher(key).matches()) {
                code = names.applyAsInt(key);   // keyCodeFromString takes digits only from API 29, names always
            } else {
                continue;
            }
            if (code > 0) keys.put(code, parts[1].trim());
        }
        return keys;
    }

    /** keycode -> package from the "hold:" entries; the rest of each entry reads as it does in parseAppKeys. */
    static Map<Integer, String> parseHoldAppKeys(String[] entries) {
        return parseHoldAppKeys(Arrays.asList(entries), KeyEvent::keyCodeFromString);
    }

    static Map<Integer, String> parseHoldAppKeys(Iterable<String> entries) {
        return parseHoldAppKeys(entries, KeyEvent::keyCodeFromString);
    }

    static Map<Integer, String> parseHoldAppKeys(Iterable<String> entries, ToIntFunction<String> names) {
        return parseAppKeys(prefixed(entries, "hold:"), names);
    }

    /** keycode -> target from the "front:" entries, used while the button's own app is already in front. */
    static Map<Integer, String> parseFrontAppKeys(Iterable<String> entries) {
        return parseFrontAppKeys(entries, KeyEvent::keyCodeFromString);
    }

    static Map<Integer, String> parseFrontAppKeys(Iterable<String> entries, ToIntFunction<String> names) {
        return parseAppKeys(prefixed(entries, "front:"), names);
    }

    static Map<Integer, String> parseFrontAppScancodes(Iterable<String> entries) {
        return parseAppScancodes(prefixed(entries, "front:"));
    }

    /**
     * Applies the key_filter choice (config.xml or a theme): when false the service drops
     * FLAG_REQUEST_FILTER_KEY_EVENTS at runtime, so it stays enabled for nothing but stops filtering.
     * Some firmware (TCL Google TV on Android 12) drops key auto-repeat once ANY service filters keys:
     * long-pressing volume then steps once per press. Filtering can only be skipped while the service
     * runs, since the flag is also declared in the manifest metadata.
     */
    static void applyKeyFilter(AccessibilityService service, boolean keyFilter) {
        if (keyFilter) return;
        AccessibilityServiceInfo info = service.getServiceInfo();
        if (info == null) return;
        info.flags &= ~AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS;
        service.setServiceInfo(info);
    }

    /**
     * scancode -> package, from the "scan:490:com.wbd.hbomax" entries of the same list. For remotes that send
     * several app buttons as one keycode and tell them apart by scancode (Sony BRAVIA: YouTube, Prime Video and
     * Disney+ are all keycode 196, scancodes 485, 490 and 491). Find it with `getevent -t` while pressing the
     * button: the EV_KEY code, the hex number after 0001 on its line, which this list takes in decimal (01ea is 490).
     * Other entries are skipped; for a scancode listed twice the last entry wins.
     */
    static Map<Integer, String> parseAppScancodes(Iterable<String> entries) {
        Map<Integer, String> keys = new HashMap<>();
        for (String entry : entries) {
            if (entry == null) continue;
            String[] parts = entry.split(":", 3);
            if (parts.length != 3 || !parts[0].trim().equals("scan") || parts[2].trim().isEmpty()) continue;
            String code = parts[1].trim();
            if (!NUMERIC_KEY.matcher(code).matches()) continue;
            int scan = Integer.parseInt(code);
            if (scan > 0) keys.put(scan, parts[2].trim());
        }
        return keys;
    }

    /** scancode -> package from the "hold:scan:..." entries; the rest reads as it does in parseAppScancodes. */
    static Map<Integer, String> parseHoldAppScancodes(Iterable<String> entries) {
        return parseAppScancodes(prefixed(entries, "hold:"));
    }

    /** The entries with this prefix ("hold:", "front:"), the prefix removed, so the normal parsers can read them. */
    private static Iterable<String> prefixed(Iterable<String> entries, String prefix) {
        List<String> found = new ArrayList<>();
        for (String entry : entries) {
            if (entry == null) continue;
            String text = entry.trim();
            if (text.startsWith(prefix)) found.add(text.substring(prefix.length()).trim());
        }
        return found;
    }

    /** The package of a "guide:<package>" target, or null for any other target. */
    static String guidePackage(String target) {
        if (target == null || !target.startsWith("guide:")) return null;
        String pkg = target.substring(6).trim();
        return pkg.isEmpty() ? null : pkg;
    }

    /**
     * True when a tap's target is the app already in front ("package" or "package/.Activity"), so its "front:"
     * entry applies instead. Inputs and action words never match.
     */
    static boolean inFront(String target, String front) {
        if (target == null || front == null || front.isEmpty()) return false;
        int slash = target.indexOf('/');
        return (slash < 0 ? target : target.substring(0, slash)).equals(front);
    }

    /** The app in front, from HomeKeyService's window changes while app_keys has "front:" entries; "" otherwise. */
    static String frontPackage = "";

    /** A tap's target for both helpers: its "front:" entry while the button's own app is in front, else the usual one. */
    static String tap(String target, String alt) {
        return alt != null && inFront(target, frontPackage) ? alt : target;
    }

    /** Created on first use: building a Handler while the class loads breaks the JVM tests. */
    private static Presses presses;

    /**
     * Consumes a key mapped by either list: the hold app opens once the button has been down for HOLD_MS, the
     * normal one on an earlier release. False means neither list has this key, so the caller can pass it on.
     */
    static boolean handle(Context ctx, KeyEvent event, String app, String holdApp) {
        if (app == null && holdApp == null) return false;
        if (presses == null) {
            Handler handler = new Handler(Looper.getMainLooper());
            presses = new Presses(new Presses.Timer() {
                @Override public void post(Runnable hold, long delayMs) { handler.postDelayed(hold, delayMs); }
                @Override public void cancel(Runnable hold) { handler.removeCallbacks(hold); }
            });
        }
        String button = event.getDeviceId() + ":" + event.getKeyCode() + ":" + event.getScanCode();
        if (event.getAction() == KeyEvent.ACTION_DOWN) {
            presses.down(button, event.getEventTime(), event.getRepeatCount(), holdApp, ctx,
                    target -> launch(ctx, target));
        } else if (event.getAction() == KeyEvent.ACTION_UP) {
            presses.up(button, event.getEventTime(), event.getDownTime(), event.isCanceled(), app, holdApp,
                    target -> launch(ctx, target));
        }
        return true;
    }

    /**
     * For a helper that stops receiving keys (unbound, destroyed, or no longer filtering): no UP will reach it to
     * cancel a hold it saw go down, so the hold goes to the other helper if that one saw the DOWN too, and is
     * cancelled otherwise. Safe to call more than once.
     */
    static void release(Context helper) {
        if (presses != null) presses.release(helper);
    }

    /**
     * Each button's presses, kept per device, keycode and scancode: KeyEvent.getDownTime() can't tell presses apart,
     * since a key pressed together with another can report the other's. Both services get every event, so a DOWN
     * or UP whose event time was already seen for that button is the other service's copy and is skipped. One small
     * record per mapped button that has been pressed, not a history.
     */
    static final class Presses {
        interface Timer {
            void post(Runnable hold, long delayMs);
            void cancel(Runnable hold);
        }

        private static final class Press {
            long downAt = -1, upAt = -1;
            boolean fired;
            Runnable hold;
            /** The helpers that saw this DOWN while its hold is pending, each with the way it opens a target. */
            final Map<Object, Consumer<String>> owners = new LinkedHashMap<>();
        }

        private final Map<String, Press> buttons = new HashMap<>();
        private final Timer timer;

        Presses(Timer timer) {
            this.timer = timer;
        }

        void down(String button, long eventTime, int repeatCount, String holdApp, Object owner,
                Consumer<String> open) {
            if (repeatCount != 0) return;
            Press press = buttons.computeIfAbsent(button, b -> new Press());
            if (press.downAt == eventTime) {
                // The other helper's copy: it can answer the hold too, should the first one leave.
                if (press.hold != null) press.owners.putIfAbsent(owner, open);
                return;
            }
            if (press.hold != null) timer.cancel(press.hold);   // its UP never came
            press.downAt = eventTime;
            press.fired = false;
            press.hold = null;
            press.owners.clear();
            if (holdApp == null) return;
            press.owners.put(owner, open);
            press.hold = () -> {
                Consumer<String> first = press.owners.values().iterator().next();
                press.hold = null;
                press.owners.clear();
                press.fired = true;
                first.accept(holdApp);
            };
            timer.post(press.hold, HOLD_MS);
        }

        /** Drops this helper from every pending hold, cancelling a hold it was the last to own. */
        void release(Object owner) {
            for (Press press : buttons.values()) {
                if (press.hold == null || press.owners.remove(owner) == null || !press.owners.isEmpty()) continue;
                timer.cancel(press.hold);
                press.hold = null;
                press.fired = true;   // the press is over: an UP that still comes later opens nothing
            }
        }

        void up(String button, long eventTime, long downTime, boolean canceled, String app, String holdApp,
                Consumer<String> open) {
            Press press = buttons.computeIfAbsent(button, b -> new Press());
            if (press.upAt == eventTime) return;
            boolean sawDown = press.downAt > press.upAt;
            press.upAt = eventTime;
            if (press.hold != null) {
                timer.cancel(press.hold);
                press.hold = null;
                press.owners.clear();
            }
            if (canceled || (sawDown && press.fired)) return;
            // Without its DOWN (the service started while the button was held), the event's own down time will do.
            open.accept(target(app, holdApp, eventTime - (sawDown ? press.downAt : downTime)));
        }
    }

    /**
     * The flags on the KEYCODE_MENU pair that Xiaomi's China firmware (MiTV-MFTR0, Android 11) injects for a short
     * press of the remote's Menu key, after keeping the real press for itself (#1637). They include FLAG_CANCELED,
     * so the pair reads as a cancelled press, and the undocumented 0x1000, 0x2000 and 0x4000, which no real
     * cancelled press carries.
     */
    static final int XIAOMI_SHORT_MENU_FLAGS = 0x7531;

    /** Channel Up or Down, for home_ignore_channel_keys. */
    static boolean isChannelKey(int keyCode) {
        return keyCode == KeyEvent.KEYCODE_CHANNEL_UP || keyCode == KeyEvent.KEYCODE_CHANNEL_DOWN;
    }

    /** True for the UP that ends a Menu press: not cancelled, or cancelled only as Xiaomi's injected short press is. */
    static boolean menuReleased(int action, int flags) {
        if (action != KeyEvent.ACTION_UP) return false;
        return (flags & KeyEvent.FLAG_CANCELED) == 0
                || (flags & XIAOMI_SHORT_MENU_FLAGS) == XIAOMI_SHORT_MENU_FLAGS;
    }

    /** The app a mapped key opens: its hold entry after HOLD_MS, otherwise its normal one. */
    static String target(String app, String holdApp, long heldMs) {
        return heldMs >= HOLD_MS && holdApp != null ? holdApp : app;
    }

    /** The TV input id of an "input:<id>" target, e.g. "input:com.tcl.tvinput/.passthroughinput.TvPassThroughService/HW1413743104"; null for a package. */
    static String inputId(String target) {
        if (target == null || !target.startsWith("input:")) return null;
        String id = target.substring("input:".length()).trim();
        return id.isEmpty() ? null : id;
    }

    /**
     * The accessibility global action for an action word, or 0 when the target is something else. "sleep" is
     * GLOBAL_ACTION_LOCK_SCREEN, which puts a TV in standby (as the Sleep Timer add-on does); Android has it from 28.
     */
    static int globalAction(String target, int sdk) {
        switch (target) {
            case "back": return AccessibilityService.GLOBAL_ACTION_BACK;
            case "home": return AccessibilityService.GLOBAL_ACTION_HOME;
            case "recents": return AccessibilityService.GLOBAL_ACTION_RECENTS;
            case "sleep": return sdk >= 28 ? AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN : 0;
            default: return 0;
        }
    }

    /**
     * Whether a target is an action word rather than an app or an input. A package name always has a dot.
     * "ignore" does nothing on purpose: the button is swallowed, for a remote shortcut that is pressed by accident.
     */
    static boolean isAction(String target) {
        switch (target) {
            case "back": case "home": case "recents": case "mute": case "sleep":
            case "screensaver": case "settings": case "wifi": case "library": case "boost": case "ignore":
                return true;
            default:
                return false;
        }
    }

    /**
     * Extracts the target package (or {@code "input:..."} identifier) from a launch target for
     * single-app media tracking, or null for actions and non-app targets.
     */
    static String launchTargetPackage(String target) {
        if (target == null) return null;
        String trimmed = target.trim();
        if (trimmed.isEmpty() || isAction(trimmed) || INPUTS.equals(trimmed)
                || trimmed.startsWith("action:")) {
            return null;
        }
        String guide = guidePackage(trimmed);
        if (guide != null) return guide;
        if (inputId(trimmed) != null) return trimmed;
        int slash = trimmed.indexOf('/');
        if (slash > 0) return trimmed.substring(0, slash);
        return trimmed;
    }

    /** Runs an action word; false for an app or an input. Needs no permission the launcher does not already have. */
    private static boolean runAction(Context ctx, String target) {
        if (!isAction(target)) return false;
        int global = globalAction(target, Build.VERSION.SDK_INT);
        if (global != 0) {
            // Home's own fallback path (vendor keys only the focused window gets) has no global actions: a bound helper
            // performs them, so back, home, recents and sleep mapped to such a key are not swallowed.
            AccessibilityService service = ctx instanceof AccessibilityService ? (AccessibilityService) ctx
                    : HomeKeyService.running != null ? HomeKeyService.running : InputKeyService.running;
            if (service != null) service.performGlobalAction(global);
            return true;
        }
        switch (target) {
            case "mute":
                // The media stream a TV plays everything on, with its own volume bar, as a remote's mute button would.
                AudioManager audio = ctx.getSystemService(AudioManager.class);
                if (audio != null) audio.adjustStreamVolume(AudioManager.STREAM_MUSIC,
                        AudioManager.ADJUST_TOGGLE_MUTE, AudioManager.FLAG_SHOW_UI);
                break;
            case "screensaver":
                // The screensaver chosen in the TV's settings, through the system's "start now" shortcut; the
                // launcher's own clock where the firmware has no such shortcut.
                Intent dream = new Intent(Intent.ACTION_MAIN)
                        .setClassName("com.android.systemui", "com.android.systemui.Somnambulator");
                // Some Google TV 14 devices expose the native screensaver through the SLEEP action.
                if (!start(ctx, dream)
                        && !start(ctx, new Intent("com.google.android.pano.action.SLEEP"))) {
                    start(ctx, new Intent(ctx, ClockActivity.class));
                }
                break;
            case "settings":
                start(ctx, SystemSettings.intent(ctx, Settings.ACTION_SETTINGS));
                break;
            case "wifi":
                start(ctx, SystemSettings.intent(ctx, Settings.ACTION_WIFI_SETTINGS));
                break;
            case "library":
                // Home with the App library open on top; Home does nothing when app_library is off.
                start(ctx, new Intent(ctx, MainActivity.class).setAction(MainActivity.ACTION_APP_LIBRARY));
                break;
            case "boost":
                RamBoost.boostAndToast(ctx, "");
                break;
            default:
                break;   // "ignore", or "sleep" below Android 9: consumed, nothing to do
        }
        return true;
    }

    private static boolean start(Context ctx, Intent intent) {
        try {
            ctx.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            return true;
        } catch (ActivityNotFoundException | SecurityException ignored) {
            return false;
        }
    }

    /**
     * True for a "package/.Activity" target. An input id has slashes too, and ComponentName.unflattenFromString()
     * would read "input:com.tcl.tvinput" as its package, so an "input:" target never counts.
     */
    static boolean isActivity(String target) {
        return target != null && inputId(target) == null && target.indexOf('/') > 0;
    }

    /** Opens an app from a remote button: its TV entry if it has one, else its phone entry. An "input:<id>" target
     *  switches to that TV input (an HDMI port) instead, an action word runs that action, and a
     *  "package/.Activity" target opens that activity. */
    static void launch(Context ctx, String pkg) {
        if (pkg == null || runAction(ctx, pkg)) return;
        if (INPUTS.equals(pkg)) {
            // This launcher's own Inputs menu, as InputsRequestActivity opens it: addressed to Home directly, so a
            // vendor input picker that also answers VIEW_INPUTS never turns it into a chooser.
            try {
                ctx.startActivity(new Intent(ctx, MainActivity.class).setAction(MainActivity.ACTION_VIEW_INPUTS)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            } catch (ActivityNotFoundException ignored) {
            }
            return;
        }
        if (pkg.startsWith("action:")) {
            // An intent action, for vendor screens that close themselves unless opened by action, e.g.
            // "action:android.settings.DISPLAY_SETTINGS" for TCL's picture panel (com.tcl.settings/.PictureActivity).
            String action = pkg.substring("action:".length()).trim();
            if (!action.isEmpty()) start(ctx, new Intent(action));
            return;
        }
        String guide = guidePackage(pkg);
        if (guide != null) {
            // The program guide, asked for the way Android TV's Live TV apps take it: the programs directory.
            if (start(ctx, new Intent(Intent.ACTION_VIEW)
                    .setDataAndType(TvContract.Programs.CONTENT_URI, "vnd.android.cursor.dir/program")
                    .setPackage(guide))) {
                killPreviousMediaIfSingleApp(ctx, pkg);
            }
            return;
        }
        String inputId = inputId(pkg);
        if (inputId != null) {
            // The same passthrough URI the Inputs menu opens, which the Live TV app handles.
            Intent view = new Intent(Intent.ACTION_VIEW)
                    .setDataAndType(TvContract.buildChannelUriForPassthroughInput(inputId),
                            "vnd.android.cursor.item/channel")
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            // Aimed at the Live TV app first, as the Inputs menu does: an app that also claims the channel URI
            // (the Fluffy file manager on a TCL G03) turned the press into a chooser.
            String liveTv = Config.load(ctx).liveTvPackage;
            if (liveTv != null && !liveTv.isEmpty() && start(ctx, new Intent(view).setPackage(liveTv))) {
                killPreviousMediaIfSingleApp(ctx, pkg);
                return;
            }
            if (start(ctx, view)) {
                killPreviousMediaIfSingleApp(ctx, pkg);
            }
            return;
        }
        ComponentName activity = isActivity(pkg) ? ComponentName.unflattenFromString(pkg) : null;
        if (activity != null) {
            if (start(ctx, new Intent().setComponent(activity))) {
                killPreviousMediaIfSingleApp(ctx, pkg);
            }
            return;
        }
        Intent open = ctx.getPackageManager().getLeanbackLaunchIntentForPackage(pkg);
        if (open == null) open = ctx.getPackageManager().getLaunchIntentForPackage(pkg);
        if (open == null) return;
        if (start(ctx, open)) {
            killPreviousMediaIfSingleApp(ctx, pkg);
        }
    }

    private static void killPreviousMediaIfSingleApp(Context ctx, String target) {
        if (!ProPrefs.isSingleAppEnabled(ctx) || SingleAppPolicy.isOverlayTarget(target)) return;
        String nextPkg = launchTargetPackage(target);
        if (nextPkg == null) return;
        String prevMedia = HomeKeyService.activeMediaPackage();
        if (prevMedia.isEmpty() && SingleAppPolicy.isMediaPackage(frontPackage)) {
            prevMedia = frontPackage;
        }
        RamBoost.killPreviousMediaDelayed(ctx, prevMedia, target);
    }
}

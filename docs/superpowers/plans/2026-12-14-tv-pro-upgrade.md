# TCL G13 TV Pro Upgrade, Channel Shortcuts Fix & Performance Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Upgrade the shared launcher (`com.gathin.tvhome` v3.8), fix the 5 broken MyTV Home channel shortcuts (`com.antigem.ch.*`), enforce TV `192.168.1.6` daily 16:00–17:00 PIN lock (`2301`), enable TV `192.168.1.2` daily 20:00 auto-launch MyTV, implement Single-App memory enforcement + 1-tap RAM/cache boost + Sleep Timer + Remote hotkeys + editable Settings UI, and eliminate lag on both 955 MB TCL G13 TVs.

**Architecture:** One shared `com.gathin.tvhome` APK serves both TVs, reading per-device defaults from theme `config.json` (`themes/vn-tv-1.6/` vs `themes/vn-tv-1.2/`) with persistent user overrides stored in `SharedPreferences("launcher_settings")` (`ProPrefs`) that survive `syncThemeChoices()` theme updates. Unbypassable lockscreen enforcement, daily countdown overlays, hotkey customization, and Single-App process reaping live inside `HomeKeyService` (`AccessibilityService` with `TYPE_ACCESSIBILITY_OVERLAY` + `FLAG_REQUEST_FILTER_KEY_EVENTS`) backed by pure, unit-tested Java scheduling/policy classes (`PinLockSchedule`, `AutoLaunchSchedule`, `SingleAppPolicy`, `SleepTimer`, `PlayRetryPolicy`).

**Tech Stack:** Java 17 (Android SDK 34, `minSdk 26`, zero extra Gradle runtime deps), JUnit 4.13.2 (pure JVM tests inside `adev`), Android `AccessibilityService` + `AlarmManager` + `ActivityManager`, ADB tuning/debloat scripts (`bash`, `pm`, `appops`, `am`).

**Spec:** User requirements & confirmed decisions A1–A7 from chat session (2026-12-14), grounded by live `dumpsys`/`ps`/`diskstats` diagnostics and REA + JADX decompilation of `vn.mytvnet.b2cott` (`4.104.0_571_20261203`), `com.tcl.ttvs`, and `com.tcl.browser` (`8.25.050`).

---

## Global Constraints
- **No destructive uninstalls:** Never run `pm uninstall`. Use `tools/disable.sh` (`pm disable-user --user 0`) and keep backups in `backup/tv-192.168.1.2/` and `backup/tv-192.168.1.6/` (refresh `packages-all.txt` on `1.6` if 0 bytes before mutating anything).
- **Never interrupt active TV viewing silently:** Do not run `am start`, `am force-stop` on active foreground playback, or `reboot` without explicit user permission during the live deployment window.
- **Keep logins & personal data intact:** Never run `pm clear` on `vn.mytvnet.b2cott`, `com.google.android.youtube.tv`, or `com.tcl.browser`. Only `pm clear` disabled `com.google.android.apps.tv.launcherx` and run `pm trim-caches`.
- **SmartTube APK deferred:** Downloading/sideloading a third-party SmartTube APK is excluded from automated execution here; `1.6` already has `app.revanced.android.gms`, and SmartTube remains an explicit follow-up prompt once the user confirms source/consent.
- **Voice Search trade-off (A4):** Disabling `com.google.android.katniss` reclaims ~46–77 MB PSS but disables hardware remote Voice Mic search; confirmed accepted by user.
- **Termux build & JVM test commands:** All Gradle builds must run with `adev './gradlew --no-daemon --max-workers=1 assembleRelease --console=plain'`. Because Gradle's test worker fork fails under proot, run JUnit tests directly inside `adev` against Android SDK stubs + cached JUnit jars:
  ```bash
  ANDROID_JAR=/root/android-sdk/platforms/android-34/android.jar
  JUNIT_JAR=/root/.gradle/caches/modules-2/files-2.1/junit/junit/4.13.2/8ac9e16d933b6fb43bc7f576336b8f4d7eb5ba12/junit-4.13.2.jar
  HAMCREST_JAR=/root/.gradle/caches/modules-2/files-2.1/org.hamcrest/hamcrest-core/1.3/42a25dc3219429f0e5d060061f71acb49bf010a0/hamcrest-core-1.3.jar
  ```

## Review Focus
1. **Unbypassable PIN lock across keys, Settings, STR standby, and cold boot:** Verify `HomeKeyService.onKeyEvent()` swallows `BACK`, `HOME`, `ALL_APPS`, `SETTINGS`, `TV_INPUT`, `VOICE_ASSIST`, and remote app hotkeys while locked, allowing only D-pad + digits + Enter + Del; verify `TYPE_WINDOW_STATE_CHANGED` stays enabled and covers Settings/other windows; verify STR `ACTION_SCREEN_ON`, `ACTION_BOOT_COMPLETED`, and today's `unlocked_window_date` check survive reboots (`PinLockScheduleTest` + ADB test on `1.6`).
2. **Schedule boundaries & clock anomalies:** Verify `[startMin, endMin)` handles normal (`960..1020`), cross-midnight (`1380..360`), disabled (`start == end`), mid-window unlock persistence for today only, and date/PIN changes (`PinLockScheduleTest`, `AutoLaunchScheduleTest`).
3. **20:00 Auto-Launch UX without disrupting active watching:** Verify `AutoLaunchOverlay` shows a 5-second dismissible corner banner (`BACK` cancels for today) when another app is foregrounded, launches immediately from Home, and skips if MyTV is already active (`AutoLaunchScheduleTest` + ADB trigger test).
4. **Single-App Guard safety:** Verify `SingleAppPolicy` never kills `com.gathin.tvhome`, `com.android.systemui`, `com.android.tv.settings`, the target app being opened, or channel shortcut receivers while reaping previous heavy media apps (`MyTV`, `YouTube`, `BrowseHere`, `FPT Play`, `Zing MP3`) (`SingleAppPolicyTest`).
5. **Channel Shortcuts (`com.antigem.ch.*`) delivery race & ID correctness:** Verify runtime `contentId` vs `sortOrder` via live `logcat` on `MyTV` before finalizing constants, set `.setPackage("vn.mytvnet.b2cott")`, populate `ContentModel` using `b2f.CHANNEL` (`1`), and wait/retry until `AccountProfileLoadingActivity` and Home promo popups settle (`PlayRetryPolicyTest` + live test of all 5 channel tiles).

---

### Task 1: Diagnose Live MyTV Broadcast & Fix 5 Channel Shortcuts (`AndroidProjects/channel-shortcuts`)

**Files:**
- Inspect (read-only trace on TV): `vn.mytvnet.b2cott` logs during `HTV7 HD` / `THVL1` click
- Create: `/data/user/0/ai.antigem/files/home/AndroidProjects/channel-shortcuts/app/src/main/java/com/antigem/channelshortcuts/PlayRetryPolicy.java`
- Create: `/data/user/0/ai.antigem/files/home/AndroidProjects/channel-shortcuts/app/src/test/java/com/antigem/channelshortcuts/PlayRetryPolicyTest.java`
- Modify: `/data/user/0/ai.antigem/files/home/AndroidProjects/channel-shortcuts/app/src/main/java/com/antigem/channelshortcuts/ChannelActivity.java`
- Modify: `/data/user/0/ai.antigem/files/home/AndroidProjects/channel-shortcuts/app/src/main/java/com/antigem/channelshortcuts/PlayChannelService.java`
- Modify (if `contentId` differs per channel): `/data/user/0/ai.antigem/files/home/AndroidProjects/channel-shortcuts/app/build.gradle`

**Context from REA + JADX:** MyTV `MainActivity` registers `G0` for `"b2c.play.channel"` (`RECEIVER_EXPORTED`) in `onStart()` and unregisters + cancels delay timer in `onStop()`. Currently `PlayChannelService` fires one bare implicit broadcast ~270–800 ms after `ACTIVITY_RESUMED` while `AccountProfileLoadingActivity` (`FLAG_ACTIVITY_CLEAR_TASK`) and `HomeNewFragment` promo/popup checks may still be switching windows (`WindowManager$BadTokenException` on `U2()` popup or `onStop()` tearing down `G0`), and passes without `.setPackage("vn.mytvnet.b2cott")`. Also `b2f.CHANNEL.getValue()` is `1`, while MyTV also supports `AppLinkActivity` deep link `tvrecommendation://app/playback/<contentId>/<module>/-1`.

- [ ] **Step 1: Live-verify MyTV `b2c.play.channel` & channel IDs on TV (when TV `1.6` or `1.2` is idle)**
Capture `logcat` while opening MyTV and manually tuning to `HTV7 HD`, `THVL1`, `THVL2`, `THVL4`, `HTV1` + testing one manual `am broadcast -a b2c.play.channel -p vn.mytvnet.b2cott` after Home settles:
```bash
adb -s 192.168.1.6:5555 logcat -c
adb -s 192.168.1.6:5555 shell "monkey -p vn.mytvnet.b2cott 1"
sleep 7
adb -s 192.168.1.6:5555 shell "am broadcast -a b2c.play.channel -p vn.mytvnet.b2cott --es channel_id 94"
adb -s 192.168.1.6:5555 logcat -d | grep -iE "play.channel|getChannelUrl|ChannelPlayer|BadToken|p81|b2c" | tail -n 80
```
Record whether `channel_id` uses `sortOrder` (`10, 24, 28, 57, 94`) or string ID / deep-link URI, and inspect how long `AccountProfileLoadingActivity` + Home promo dialogs take before `G0` stays stable.

- [ ] **Step 2: Write failing JUnit test for `PlayRetryPolicy`**
Create `PlayRetryPolicyTest.java` covering settled-window threshold, bounded retry delays (`[1800, 3800, 6200]`), early stop once player activity/settled condition succeeds, and max-timeout stop:
```java
package com.antigem.channelshortcuts;

import static org.junit.Assert.*;
import org.junit.Test;

public class PlayRetryPolicyTest {
    @Test
    public void waitsUntilForegroundSettledBeforeSending() {
        assertFalse(PlayRetryPolicy.isWindowSettled(0L, 1200L, 1800L));
        assertTrue(PlayRetryPolicy.isWindowSettled(0L, 1800L, 1800L));
        assertFalse(PlayRetryPolicy.isWindowSettled(-1L, 5000L, 1800L));
    }

    @Test
    public void retryScheduleStopsAfterMaxAttempts() {
        assertEquals(1800L, PlayRetryPolicy.nextDelayMs(0));
        assertEquals(3800L, PlayRetryPolicy.nextDelayMs(1));
        assertEquals(6200L, PlayRetryPolicy.nextDelayMs(2));
        assertEquals(-1L, PlayRetryPolicy.nextDelayMs(3));
    }
}
```
Run test inside `adev` to confirm compile failure (class missing).

- [ ] **Step 3: Implement `PlayRetryPolicy.java` and run test**
Create concise `PlayRetryPolicy.java` with `isWindowSettled(long resumedAtMs, long nowMs, long settleMs)` and `nextDelayMs(int attempt)`. Compile and run `PlayRetryPolicyTest`:
```bash
adev 'mkdir -p /data/user/0/ai.antigem/files/usr/tmp/cs_test && javac -cp /root/.gradle/caches/modules-2/files-2.1/junit/junit/4.13.2/8ac9e16d933b6fb43bc7f576336b8f4d7eb5ba12/junit-4.13.2.jar:/root/.gradle/caches/modules-2/files-2.1/org.hamcrest/hamcrest-core/1.3/42a25dc3219429f0e5d060061f71acb49bf010a0/hamcrest-core-1.3.jar -d /data/user/0/ai.antigem/files/usr/tmp/cs_test /data/user/0/ai.antigem/files/home/AndroidProjects/channel-shortcuts/app/src/main/java/com/antigem/channelshortcuts/PlayRetryPolicy.java /data/user/0/ai.antigem/files/home/AndroidProjects/channel-shortcuts/app/src/test/java/com/antigem/channelshortcuts/PlayRetryPolicyTest.java && java -cp /data/user/0/ai.antigem/files/usr/tmp/cs_test:/root/.gradle/caches/modules-2/files-2.1/junit/junit/4.13.2/8ac9e16d933b6fb43bc7f576336b8f4d7eb5ba12/junit-4.13.2.jar:/root/.gradle/caches/modules-2/files-2.1/org.hamcrest/hamcrest-core/1.3/42a25dc3219429f0e5d060061f71acb49bf010a0/hamcrest-core-1.3.jar org.junit.runner.JUnitCore com.antigem.channelshortcuts.PlayRetryPolicyTest'
```
Expected: `OK (2 tests)`.

- [ ] **Step 4: Update `ChannelActivity.java` and `PlayChannelService.java` (and `build.gradle` if Step 1 reveals updated channel IDs)**
In `PlayChannelService.java`:
1. Track continuous `MainActivity` foreground timestamp `mytvStableSinceMs` (reset when `AccountProfileLoadingActivity` or Splash pauses/replaces it).
2. Explicitly scope broadcast via `.setPackage("vn.mytvnet.b2cott")` and pass the Step 1 verified channel payload / extras (or `tvrecommendation://app/playback/...` deep link if Step 1 proves `AppLinkActivity` bypasses promo popups more cleanly).
3. Dismiss `HomeNewFragment` promo popup if needed or delay initial send until `PlayRetryPolicy.isWindowSettled(...)` (`1800 ms` continuous `MainActivity` focus), then retry using `PlayRetryPolicy.nextDelayMs(attempt)` (`+1.8s`, `+3.8s`, `+6.2s`) only if MyTV has not entered playback (`ChannelPlayerFragment` / log confirmation).
4. Stop any leftover YouTube/BrowseHere background processes via `ActivityManager.killBackgroundProcesses` before launching MyTV if `ChannelActivity` triggers a cold switch (permission optional, or handled cleanly by launcher `AppAdapter` / `HomeKeyService`).

- [ ] **Step 5: Build all 5 flavor release APKs, deploy (`deploy.sh`), and verify all 5 tiles**
```bash
cd /data/user/0/ai.antigem/files/home/AndroidProjects/channel-shortcuts
adev './gradlew --no-daemon --max-workers=1 assembleRelease --console=plain'
```
Deploy to `192.168.1.2` and `192.168.1.6` when TVs are ready, launch `htv7`, `thvl1`, `thvl2`, `thvl4`, `htv1` one by one and confirm `logcat` + screen playback opens each channel directly.

---

### Task 2: Pure-Java Schedule, Lockout & Single-App Policy Core (TDD)

**Files:**
- Create: `/data/user/0/ai.antigem/files/home/cleanyourtv/launcher/app/src/main/java/com/gathin/tvhome/PinLockSchedule.java`
- Create: `/data/user/0/ai.antigem/files/home/cleanyourtv/launcher/app/src/main/java/com/gathin/tvhome/AutoLaunchSchedule.java`
- Create: `/data/user/0/ai.antigem/files/home/cleanyourtv/launcher/app/src/main/java/com/gathin/tvhome/SingleAppPolicy.java`
- Create: `/data/user/0/ai.antigem/files/home/cleanyourtv/launcher/app/src/test/java/com/gathin/tvhome/PinLockScheduleTest.java`
- Create: `/data/user/0/ai.antigem/files/home/cleanyourtv/launcher/app/src/test/java/com/gathin/tvhome/AutoLaunchScheduleTest.java`
- Create: `/data/user/0/ai.antigem/files/home/cleanyourtv/launcher/app/src/test/java/com/gathin/tvhome/SingleAppPolicyTest.java`

- [ ] **Step 1: Write failing tests for all 3 policy helpers**
Cover:
- `PinLockScheduleTest`:
  - `isInWindow`: normal range (`960..1020`, i.e. 16:00 inclusive to 17:00 exclusive), boundary (`15:59` false, `16:00` true, `16:59` true, `17:00` false), cross-midnight (`1380..360`), degenerate `start == end` (false), clamping out-of-range minutes.
  - `shouldLock`: returns `false` when disabled or empty/invalid PIN; returns `true` inside `16:00–17:00` when `unlockedDateKey` != `todayKey`; returns `false` inside `16:00–17:00` once `todayKey` equals `unlockedDateKey` (Decision A1: stays unlocked for remainder of today's window even across STR/reboot); returns `true` again the next day (`todayKey` changes); supports cross-midnight window key (`windowKeyFor(localDate, nowMin, startMin, endMin)` keeps yesterday's key after `00:00` during `23:00–06:00`).
  - `verifyPin`: constant/clean 4-digit check returning false on null/non-4-digit.
  - `nextBoundaryMs`: next window start or end epoch ms for `AlarmManager`.
- `AutoLaunchScheduleTest`:
  - `shouldTrigger`: fires at/within tolerance of `20:00` (`1200`) once per `todayKey`; never re-fires same day once marked fired or cancelled via `Back`.
  - `decision`: `ALREADY_ACTIVE` when `foregroundPkg.equals(targetPkg)`, `LAUNCH_NOW` when `foregroundPkg` is launcher or empty/null, `SHOW_COUNTDOWN` when user is in YouTube/BrowseHere/other app (Decision A3).
  - `nextTriggerMs`: today at `20:00` if earlier than 20:00, else tomorrow at `20:00`.
- `SingleAppPolicyTest`:
  - Never includes `launcherPkg`, `com.android.systemui`, `com.android.tv.settings`, `com.android.settings`, or `nextPkg` in kill targets.
  - Kills previous tracked heavy media app when switching to Home or another media app (including `vn.mytvnet.b2cott`, `com.google.android.youtube.tv`, `com.tcl.browser`, `net.fptplay.ottbox`, `vng.zing.mp3`, `com.hisense.odinbrowser`, `com.internet.tvbrowser`).
  - Does NOT kill `vn.mytvnet.b2cott` when launching a `com.antigem.ch.*` shortcut (which hands off to MyTV).

Run compiler + `JUnitCore` in `adev` -> confirm expected compile failure (missing production classes).

- [ ] **Step 2: Implement `PinLockSchedule.java`, `AutoLaunchSchedule.java`, and `SingleAppPolicy.java`**
Keep methods pure static, zero Android dependencies (use `java.time.LocalDate`, `java.time.LocalDateTime`, `java.time.ZoneId`), well-documented with concise Javadocs:
- `PinLockSchedule`:
  - `static boolean isValidPin(String pin)` (`pin != null && pin.length() == 4 && allDigits`)
  - `static boolean isInWindow(int nowMin, int startMin, int endMin)`
  - `static String windowKey(LocalDate today, int nowMin, int startMin, int endMin)` (assigns post-midnight portion of cross-midnight window to the start date!)
  - `static boolean shouldLock(boolean enabled, String pin, LocalDate today, int nowMin, int startMin, int endMin, String unlockedWindowKey)`
  - `static long nextTransitionEpochMs(LocalDateTime now, int startMin, int endMin, ZoneId zone)`
- `AutoLaunchSchedule`:
  - `enum Action { SKIP_ALREADY_ACTIVE, LAUNCH_IMMEDIATELY, SHOW_COUNTDOWN }`
  - `static boolean isDueNow(boolean enabled, String pkg, int nowMin, int targetMin, String todayKey, String handledDateKey)` (5-minute catch-up tolerance `[targetMin, targetMin + 5)` after waking/booting near 20:00, once per day)
  - `static Action decide(String foregroundPkg, String launcherPkg, String targetPkg)`
  - `static long nextTriggerEpochMs(LocalDateTime now, int targetMin, ZoneId zone)`
- `SingleAppPolicy`:
  - `static final Set<String> DEFAULT_HEAVY_MEDIA` & `PROTECTED_SYSTEM`
  - `static List<String> targetsToKillOnOpen(String previousMediaPkg, String nextPkg, String launcherPkg)`
  - `static boolean isMediaPackage(String pkg)` / `static boolean isMyTvShortcut(String pkg)`

- [ ] **Step 3: Run all unit tests in `adev` and verify 100% pass**
```bash
adev 'mkdir -p /data/user/0/ai.antigem/files/usr/tmp/tvtest && javac -cp /root/android-sdk/platforms/android-34/android.jar:/root/.gradle/caches/modules-2/files-2.1/junit/junit/4.13.2/8ac9e16d933b6fb43bc7f576336b8f4d7eb5ba12/junit-4.13.2.jar:/root/.gradle/caches/modules-2/files-2.1/org.hamcrest/hamcrest-core/1.3/42a25dc3219429f0e5d060061f71acb49bf010a0/hamcrest-core-1.3.jar -d /data/user/0/ai.antigem/files/usr/tmp/tvtest /data/user/0/ai.antigem/files/home/cleanyourtv/launcher/app/src/main/java/com/gathin/tvhome/PinLockSchedule.java /data/user/0/ai.antigem/files/home/cleanyourtv/launcher/app/src/main/java/com/gathin/tvhome/AutoLaunchSchedule.java /data/user/0/ai.antigem/files/home/cleanyourtv/launcher/app/src/main/java/com/gathin/tvhome/SingleAppPolicy.java /data/user/0/ai.antigem/files/home/cleanyourtv/launcher/app/src/test/java/com/gathin/tvhome/PinLockScheduleTest.java /data/user/0/ai.antigem/files/home/cleanyourtv/launcher/app/src/test/java/com/gathin/tvhome/AutoLaunchScheduleTest.java /data/user/0/ai.antigem/files/home/cleanyourtv/launcher/app/src/test/java/com/gathin/tvhome/SingleAppPolicyTest.java && java -cp /data/user/0/ai.antigem/files/usr/tmp/tvtest:/root/.gradle/caches/modules-2/files-2.1/junit/junit/4.13.2/8ac9e16d933b6fb43bc7f576336b8f4d7eb5ba12/junit-4.13.2.jar:/root/.gradle/caches/modules-2/files-2.1/org.hamcrest/hamcrest-core/1.3/42a25dc3219429f0e5d060061f71acb49bf010a0/hamcrest-core-1.3.jar org.junit.runner.JUnitCore com.gathin.tvhome.PinLockScheduleTest com.gathin.tvhome.AutoLaunchScheduleTest com.gathin.tvhome.SingleAppPolicyTest'
```
Expected: `OK` with zero failures/skips.

---

### Task 3: Config Schema, Persistent `ProPrefs`, & Per-TV Themes

**Files:**
- Modify: `/data/user/0/ai.antigem/files/home/cleanyourtv/launcher/app/src/main/res/values/config.xml`
- Modify: `/data/user/0/ai.antigem/files/home/cleanyourtv/launcher/app/src/main/java/com/gathin/tvhome/Config.java`
- Create: `/data/user/0/ai.antigem/files/home/cleanyourtv/launcher/app/src/main/java/com/gathin/tvhome/ProPrefs.java`
- Create: `/data/user/0/ai.antigem/files/home/cleanyourtv/launcher/app/src/test/java/com/gathin/tvhome/ProPrefsTest.java`
- Create: `/data/user/0/ai.antigem/files/home/cleanyourtv/themes/vn-tv-1.6/config.json` (plus copy `wallpaper.jpg` or reference `vn-mytv-first/wallpaper.jpg`)
- Create: `/data/user/0/ai.antigem/files/home/cleanyourtv/themes/vn-tv-1.2/config.json`

- [ ] **Step 1: Add default resource keys in `res/values/config.xml` and fields/parsing in `Config.java`**
Add defaults in `res/values/config.xml`:
```xml
    <bool name="pin_lock_enabled">false</bool>
    <string name="pin_lock_code" translatable="false">2301</string>
    <integer name="pin_lock_start_min">960</integer>
    <integer name="pin_lock_end_min">1020</integer>
    <bool name="auto_launch_enabled">false</bool>
    <integer name="auto_launch_time_min">1200</integer>
    <string name="auto_launch_package" translatable="false">vn.mytvnet.b2cott</string>
    <bool name="single_app_mode">true</bool>
    <bool name="boost_pill">true</bool>
```
Expose corresponding JSON keys in `Config.java` (`pin_lock_enabled`, `pin_lock_code`, `pin_lock_start_min` [0..1439], `pin_lock_end_min` [0..1439], `auto_launch_enabled`, `auto_launch_time_min` [0..1439], `auto_launch_package`, `single_app_mode`, `boost_pill`).

- [ ] **Step 2: Write `ProPrefsTest.java` (failing test) then implement `ProPrefs.java`**
`ProPrefs` encapsulates precedence (`user-saved key in launcher_settings` > `Config theme value`) and state persistence so user changes to PIN, schedule windows, locked apps set (`pro_locked_apps`), hotkey overrides (`pro_hotkeys_json`), `pro_pin_unlocked_window`, `pro_auto_launch_done_date`, and `pro_sleep_until_ms` survive `Config.syncThemeChoices()` without touching any theme reset logic. Mirror schedule/PIN flags into Device-Protected Storage (`ctx.createDeviceProtectedStorageContext()`, guarding CE access on `UserManager.isUserUnlocked()`) so `ProAlarmReceiver` (`directBootAware="true"`) never throws `IllegalStateException` during `ACTION_LOCKED_BOOT_COMPLETED`.
Test pure resolution helpers (`effectiveBool`, `effectiveInt`, `effectivePin`, hotkey map serialization/deserialization) inside `adev`.

- [ ] **Step 3: Author per-TV theme configs (`themes/vn-tv-1.6/config.json` and `themes/vn-tv-1.2/config.json`)**
Base both on existing `themes/vn-mytv-first/config.json` (same 45 visual/dock/weather keys) and add:
- Both themes: `"reduced_motion": true`, `"single_app_mode": true`, `"boost_pill": true`, `"animations": false` (disables heavy window/glow fades on 955 MB MT5867 while keeping instant D-pad focus response).
- `themes/vn-tv-1.6/config.json`:
  ```json
  "pin_lock_enabled": true,
  "pin_lock_code": "2301",
  "pin_lock_start_min": 960,
  "pin_lock_end_min": 1020,
  "auto_launch_enabled": false
  ```
- `themes/vn-tv-1.2/config.json`:
  ```json
  "pin_lock_enabled": false,
  "auto_launch_enabled": true,
  "auto_launch_time_min": 1200,
  "auto_launch_package": "vn.mytvnet.b2cott"
  ```

---

### Task 4: Unbypassable PIN Lockscreen Overlay, Alarm Scheduling, & App/Settings Guard

**Files:**
- Create: `/data/user/0/ai.antigem/files/home/cleanyourtv/launcher/app/src/main/java/com/gathin/tvhome/PinLockOverlay.java`
- Create: `/data/user/0/ai.antigem/files/home/cleanyourtv/launcher/app/src/main/java/com/gathin/tvhome/ProAlarmReceiver.java`
- Modify: `/data/user/0/ai.antigem/files/home/cleanyourtv/launcher/app/src/main/java/com/gathin/tvhome/HomeKeyService.java`
- Modify: `/data/user/0/ai.antigem/files/home/cleanyourtv/launcher/app/src/main/java/com/gathin/tvhome/MainActivity.java`
- Modify: `/data/user/0/ai.antigem/files/home/cleanyourtv/launcher/app/src/main/AndroidManifest.xml`
- Modify: `/data/user/0/ai.antigem/files/home/cleanyourtv/launcher/app/src/main/res/values/strings.xml` & `values-vi/strings.xml`

- [ ] **Step 1: Add permissions & `ProAlarmReceiver` to `AndroidManifest.xml`**
Inspect and ensure `<uses-permission>`:
- `android.permission.RECEIVE_BOOT_COMPLETED`
- `android.permission.KILL_BACKGROUND_PROCESSES`
- `android.permission.SCHEDULE_EXACT_ALARM`
Register `<receiver android:name=".ProAlarmReceiver" android:exported="true" android:directBootAware="true">` with filters for `ACTION_BOOT_COMPLETED`, `ACTION_LOCKED_BOOT_COMPLETED`, `ACTION_TIME_CHANGED`, `ACTION_TIMEZONE_CHANGED`, and custom actions `com.gathin.tvhome.ACTION_SCHEDULE_TICK`.

- [ ] **Step 2: Build `PinLockOverlay.java`**
Builds a fullscreen dark backdrop (`#F2090D16`) View tree rendered on `WindowManager` via `TYPE_ACCESSIBILITY_OVERLAY`:
- Displays lock title (`"Màn hình đang khóa"` / configurable subtitle e.g. `"Khung giờ 16:00 - 17:00"` or `"Nhập mã PIN để mở ứng dụng"`), 4 PIN dot indicators (`• • • •`), error feedback text (`"Sai mã PIN, thử lại"`), and a 3×4 TV D-pad focusable button grid (`1..9`, `Xóa`, `0`, `OK`) with explicit `nextFocusUp/Down/Left/Right` wiring so D-pad navigation never stalls or escapes.
- Supports both:
  1. **Window Lock mode (`16:00–17:00`)**: Entering correct PIN (`2301`) calls `ProPrefs.markUnlockedForWindow(...)`, removes overlay, and notifies `HomeKeyService`.
  2. **Per-App / Settings Lock mode**: Prompts before entering Android Settings, `LauncherSettingsActivity`, or any app in `ProPrefs.lockedApps(ctx)`. On cancelable per-app prompts, `BACK` returns Home and closes the app cleanly; during `16:00–17:00` Window Lock, **NO key dismisses the overlay**.
- `handleKeyEvent(KeyEvent)` maps `KEYCODE_0..9` / `NUMPAD_0..9` for direct remote number entry, `KEYCODE_DEL` / `CLEAR` for backspace, D-pad/Enter to Focused button, and consumes **everything else** (`KEYCODE_BACK`, `KEYCODE_HOME`, `KEYCODE_ALL_APPS`, `KEYCODE_SETTINGS`, `KEYCODE_TV_INPUT`, `KEYCODE_VOICE_ASSIST`, remote vendor buttons) during Window Lock (`return true`).

- [ ] **Step 3: Wire `ProAlarmReceiver` & `HomeKeyService` schedule/STR/window monitoring**
In `HomeKeyService.java`:
1. Update `loadConfig()`: set `info.eventTypes |= AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED;` whenever **any** of `{!stockHome.isEmpty(), ProPrefs.isPinLockEnabled(this), ProPrefs.isSingleAppEnabled(this), !ProPrefs.lockedApps(this).isEmpty()}` is true; always preserve `FLAG_REQUEST_FILTER_KEY_EVENTS` unless explicitly disabled.
2. In `onServiceConnected()` and a local `BroadcastReceiver` for `Intent.ACTION_SCREEN_ON` & `Intent.ACTION_TIME_TICK` + `ProAlarmReceiver.scheduleAll(this)`: call `evaluateProSchedules()`:
   - Checks `PinLockSchedule.shouldLock(...)`: if `true`, immediately shows `PinLockOverlay` in Window Lock mode; if `false` (past `17:00`), hides Window Lock overlay cleanly.
   - Note TCL STR cold/warm wake: `ACTION_SCREEN_ON` fires on every STR power-on even when Android did not reboot, immediately locking the screen at `16:00–17:00` if not unlocked today (Decision A1).
3. In `onAccessibilityEvent(TYPE_WINDOW_STATE_CHANGED)`:
   - Always refresh `PinLockOverlay` visibility if Window Lock active (keeping overlay above any newly popped activity like HDMI input or MyTV auto-start).
   - If Window Lock is NOT active AND user opened a package in `ProPrefs.lockedApps(this)` (unless temporarily whitelisted for the current foreground session `unlockedAppSessionPkg`), immediately raise `PinLockOverlay` in Per-App mode (`performGlobalAction(GLOBAL_ACTION_HOME)` if user backs out). Also protect Android Settings (`com.android.tv.settings` / `com.android.settings`) when Accessibility/App-lock protection is enabled in `ProPrefs` so children cannot disable `HomeKeyService` inside Settings during active hours or app-lock!
4. Keep `MainActivity.onResume()` checking `HomeKeyService.running != null` (or fallback `PinLockActivity` / prompt dialog if `HomeKeyService` isn't bound yet) and requiring PIN before opening `LauncherSettingsActivity` when PIN lock is configured (Decision A2).

- [ ] **Step 4: Compile check with `adev './gradlew --no-daemon --max-workers=1 assembleRelease --console=plain'`**
Expected: `BUILD SUCCESSFUL`.

---

### Task 5: Daily `20:00` Auto-Launch MyTV & Quick Settings Sleep Timer

**Files:**
- Create: `/data/user/0/ai.antigem/files/home/cleanyourtv/launcher/app/src/main/java/com/gathin/tvhome/AutoLaunchOverlay.java`
- Create: `/data/user/0/ai.antigem/files/home/cleanyourtv/launcher/app/src/main/java/com/gathin/tvhome/SleepTimer.java`
- Create: `/data/user/0/ai.antigem/files/home/cleanyourtv/launcher/app/src/test/java/com/gathin/tvhome/SleepTimerTest.java`
- Modify: `/data/user/0/ai.antigem/files/home/cleanyourtv/launcher/app/src/main/java/com/gathin/tvhome/HomeKeyService.java`
- Modify: `/data/user/0/ai.antigem/files/home/cleanyourtv/launcher/app/src/main/java/com/gathin/tvhome/ProAlarmReceiver.java`
- Modify: `/data/user/0/ai.antigem/files/home/cleanyourtv/launcher/app/src/main/java/com/gathin/tvhome/QuickSettingsActivity.java`

- [ ] **Step 1: TDD `SleepTimerTest.java` -> `SleepTimer.java`**
Cover: `Presets` (`[0, 15, 30, 60, 90, 120]` min), `nextPreset(currentActiveMinutes)`, `remainingMinutes(deadlineMs, nowMs)`, and `isExpired(deadlineMs, nowMs)`. Run in `adev` via `JUnitCore`.

- [ ] **Step 2: Build `AutoLaunchOverlay.java`**
Compact corner glass toast card anchored top-right inside `HomeKeyService` (`TYPE_ACCESSIBILITY_OVERLAY`, `FLAG_NOT_FOCUSABLE | FLAG_NOT_TOUCHABLE` except letting `HomeKeyService.onKeyEvent()` sniff `KEYCODE_BACK` while countdown is active without stealing video focus!):
- Shows `"20:00 — Sắp mở MyTV trong 5s · Bấm Back để hủy"`.
- Ticks every `1000ms` down `5 -> 1`; pressing `KEYCODE_BACK` swallows that single Back or cancels countdown cleanly and records today's date in `ProPrefs.markAutoLaunchDone(...)`; reaching `0` triggers `SingleAppPolicy` cleanup of current media app and launches target app (`vn.mytvnet.b2cott`).
- If Window Lock (`PinLockOverlay`) is active, defer Auto-Launch until unlocked.
- If `AutoLaunchSchedule.decide(...) == LAUNCH_IMMEDIATELY` (already on Home), skips overlay and launches MyTV right away.

- [ ] **Step 3: Wire `SleepTimer` into `ProAlarmReceiver`, `HomeKeyService`, & `QuickSettingsActivity`**
- `QuickSettingsActivity`: add a `"Hẹn giờ tắt TV"` row before/after Wi-Fi/Settings (`Off` / `"Còn X phút"`); tapping cycles `0 -> 15 -> 30 -> 60 -> 90 -> 120 -> Off`, persists `sleep_deadline_ms` in `ProPrefs`, updates row subtitle immediately, and schedules `ProAlarmReceiver`. Add a `"Dọn RAM & Cache"` row too (`RamBoost.boostNow(this)`).
- When `sleep_deadline_ms` expires, `HomeKeyService` invokes `performGlobalAction(AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN)` (same standby mechanism proven in `RemoteKeys.java` line 349) and resets `sleep_deadline_ms = 0`.

---

### Task 6: Single-App Switcher, Remote Color Hotkeys, & 1-Tap RAM Boost

**Files:**
- Create: `/data/user/0/ai.antigem/files/home/cleanyourtv/launcher/app/src/main/java/com/gathin/tvhome/RamBoost.java`
- Modify: `/data/user/0/ai.antigem/files/home/cleanyourtv/launcher/app/src/main/java/com/gathin/tvhome/RemoteKeys.java`
- Modify: `/data/user/0/ai.antigem/files/home/cleanyourtv/launcher/app/src/main/java/com/gathin/tvhome/AppAdapter.java`
- Modify: `/data/user/0/ai.antigem/files/home/cleanyourtv/launcher/app/src/main/java/com/gathin/tvhome/HomeKeyService.java`
- Modify: `/data/user/0/ai.antigem/files/home/cleanyourtv/launcher/app/src/main/java/com/gathin/tvhome/MainActivity.java`
- Modify: `/data/user/0/ai.antigem/files/home/cleanyourtv/launcher/app/src/main/res/layout/activity_main.xml`

- [ ] **Step 1: Implement `RamBoost.java`**
- `static Result boost(Context ctx, String keepPkg)`:
  1. Reads before-free MB via `/proc/meminfo` (`MemInfo` helper extension `freeMb()`).
  2. Iterates `SingleAppPolicy.DEFAULT_HEAVY_MEDIA` (skipping `keepPkg`, launcher, and settings) and calls `am.killBackgroundProcesses(pkg)`.
  3. Clears Glide/Bitmap/package resource caches cleanly (`Runtime.getRuntime().gc()` gently or trim internal app cache dirs under `ctx.getCacheDir()`).
  4. Reads after-free MB and returns `Result(afterFreeMb, deltaMb, killedCount)`.
- `static void killPreviousMediaDelayed(Context ctx, String previousMediaPkg, String nextPkg)`: kills via `SingleAppPolicy.targetsToKillOnOpen(...)` immediately + once again at `+900ms` (after Android moves the outgoing activity past `onStop()` into `CACHED`, making `killBackgroundProcesses()` actually reclaim its PSS/ZRAM!).

- [ ] **Step 2: Hook Single-App Enforcement into `AppAdapter.java`, `RemoteKeys.java`, & `HomeKeyService.java`**
- In `HomeKeyService`: track `lastMediaPkg` on `TYPE_WINDOW_STATE_CHANGED`. When switching from `lastMediaPkg` (e.g. `vn.mytvnet.b2cott`) to a different app (`com.google.android.youtube.tv`, `com.tcl.browser`, etc.) AND `ProPrefs.isSingleAppEnabled(this)` is true, invoke `RamBoost.killPreviousMediaDelayed(this, lastMediaPkg, currentPkg)`. Also track `lastMediaPkg` back to `""` when Home is idle or kill delayed if returning Home so returning Home + opening YouTube is instant.
- In `AppAdapter.launch(Entry)` and `RemoteKeys.launch(...)`: invoke `RamBoost.killPreviousMediaDelayed` cleanly so clicking a tile or pressing YouTube button reaps MyTV synchronously as the new app launches!

- [ ] **Step 3: Add `"boost"` action & user hotkey overrides in `RemoteKeys.java`**
- Support action keyword `"boost"` in `isAction(...)` and `runAction(...)`, triggering `RamBoost.boost(ctx, "")` and showing a concise Toast (`R.string.ram_boost_done`).
- Merge user hotkey entries (`ProPrefs.remoteHotkeyEntries(ctx)` — covering `KEYCODE_PROG_RED`, `KEYCODE_PROG_GREEN`, `KEYCODE_PROG_YELLOW`, `KEYCODE_PROG_BLUE`, and custom keycodes) ahead of `Config.appKeys` inside `HomeKeyService.loadConfig()` and `MainActivity`.

- [ ] **Step 4: Add compact Top Bar Boost Pill (`btnBoost`) in `activity_main.xml` & `MainActivity.java`**
- Reuse exact `weatherPill` / glass styling right next to `btnWeather` inside `topButtons` (controlled by `ProPrefs.isBoostPillEnabled(...)`, focusable via D-pad, showing e.g. `⚡ <free>MB`). Clicking calls `RamBoost.boost(this, "")`, refreshes `btnBoost` + `stats` (`MemInfo`), and shows `"Đã dọn %1$d ứng dụng · Trống %2$d MB"`.

---

### Task 7: Expanded Pro Settings UI (`LauncherSettingsActivity` & Localization)

**Files:**
- Modify: `/data/user/0/ai.antigem/files/home/cleanyourtv/launcher/app/src/main/res/layout/activity_launcher_settings.xml`
- Modify: `/data/user/0/ai.antigem/files/home/cleanyourtv/launcher/app/src/main/java/com/gathin/tvhome/LauncherSettingsActivity.java`
- Modify: `/data/user/0/ai.antigem/files/home/cleanyourtv/launcher/app/src/main/java/com/gathin/tvhome/WeatherClient.java` (only if making city-picker dialog reusable via static helper instead of duplicating in `LauncherSettingsActivity`)
- Modify: `/data/user/0/ai.antigem/files/home/cleanyourtv/launcher/app/src/main/res/values/strings.xml`
- Modify: `/data/user/0/ai.antigem/files/home/cleanyourtv/launcher/app/src/main/res/values-vi/strings.xml`

- [ ] **Step 1: Add Pro settings rows to `activity_launcher_settings.xml`**
Following the exact `setting_row` focusable layout inside `LauncherSettingsActivity`, add rows:
1. **Khóa màn hình theo giờ (PIN)**: toggle ON/OFF, window time presets (`16:00–17:00`, `20:00–21:00`, `Tùy chỉnh HH:MM`), & `"Đổi mã PIN 4 số"`.
2. **Khóa từng ứng dụng**: multi-select list of installed launchable apps protected by PIN.
3. **Tự mở ứng dụng hàng ngày**: toggle ON/OFF, time selector (default `20:00`), target app picker (default `vn.mytvnet.b2cott`).
4. **Đơn nhiệm & Tăng tốc RAM**: Single-App Mode toggle, Boost Pill toggle, & `"Dọn RAM ngay"`.
5. **Tỉnh / Thành phố Thời tiết**: opens `WeatherClient.PRESET_CITIES` + Open-Meteo search directly from Settings (reusing a single shared `WeatherPicker` helper with `WeatherActivity`, zero duplicated logic!).
6. **Phím tắt Remote (Đỏ / Xanh lá / Vàng / Xanh dương)**: choose action per color key (`MyTV`, `HTV7`, `THVL1`, `YouTube`, `BrowseHere`, `Tăng tốc RAM`, `Ngủ TV`, `Mặc định`).

- [ ] **Step 2: Protect security rows & refresh `HomeKeyService` on every change**
- Require entering the current PIN via D-pad keypad dialog before opening `LauncherSettingsActivity` (or modifying PIN/schedule/locked apps) whenever `ProPrefs.isPinLockEnabled(this)` or `lockedApps` is non-empty (Decision A2).
- Call existing `changed()` + send local broadcast `HomeKeyService.ACTION_RELOAD_PRO` so `HomeKeyService` immediately picks up new PIN, schedule, locked apps, and remote hotkeys without reboot!

- [ ] **Step 3: Full Gradle release build & unit test run**
Run inside `adev`:
- Full JVM test suite (`ClockFormatTest`, `PinLockScheduleTest`, `AutoLaunchScheduleTest`, `SingleAppPolicyTest`, `ProPrefsTest`, `SleepTimerTest`, `LaunchActionsTest`, `HomeKeyServiceTest`, etc.)
- `adev './gradlew --no-daemon --max-workers=1 assembleRelease --console=plain'` -> verify `launcher/app/build/outputs/apk/release/app-release.apk` succeeds cleanly with R8 enabled.

---

### Task 8: Deep System Debloat, Cache Scrubbing, Performance Tuning & Dual-TV Verification

**Files:**
- Create: `/data/user/0/ai.antigem/files/home/cleanyourtv/work/debloat-pro.txt`
- Create: `/data/user/0/ai.antigem/files/home/cleanyourtv/work/debloat-1.6-browsers.txt`
- Modify: `/data/user/0/ai.antigem/files/home/cleanyourtv/work/deploy-tv.sh`

- [ ] **Step 1: Author debloat lists (Decision A4 & A5)**
`cleanyourtv/work/debloat-pro.txt`:
```text
# Verified TCL background daemon (Message Box + BI/XMPP push, 13-15 MB PSS FGS)
com.tcl.ttvs
# Google TV Assistant (46-77 MB PSS; disables remote Voice Mic as confirmed by user)
com.google.android.katniss
```
`cleanyourtv/work/debloat-1.6-browsers.txt` (applied only to `192.168.1.6` per A5):
```text
com.hisense.odinbrowser
com.internet.tvbrowser
```

- [ ] **Step 2: Upgrade `work/deploy-tv.sh` with per-TV themes, cache scrub, background caps, and tuning**
1. Back up `packages-all.txt` cleanly if missing OR 0 bytes (`[ ! -s "$BDIR/packages-all.txt" ]` — fixes the empty `1.6` file!).
2. Select theme directory automatically: `192.168.1.6` -> `themes/vn-tv-1.6`, `192.168.1.2` -> `themes/vn-tv-1.2` (using fallback `themes/vn-mytv-first/wallpaper.jpg` if the theme folder omits its own `wallpaper.jpg`).
3. Run `tools/disable.sh work/debloat-pro.txt` (+ `work/debloat-1.6-browsers.txt` on `192.168.1.6`).
4. Disable only YouTube's background recommendation receiver (`pm disable-user --user 0 com.google.android.youtube.tv/com.google.android.libraries.youtube.tv.recommendations.RecommendationsScheduler\$Receiver`) while keeping `com.google.android.youtube.tv` active.
5. Restrict background execution (checked only if installed via `pm list packages -e`):
   `cmd appops set <pkg> RUN_ANY_IN_BACKGROUND ignore` + `am set-standby-bucket <pkg> restricted` for `com.android.vending`, `com.esaba.FerrariDownloaderFerrari`, `vng.zing.mp3`, `net.fptplay.ottbox`.
6. Clear bloat caches while keeping user logins:
   - `pm clear com.google.android.apps.tv.launcherx` (reclaims 48.5 MB on `1.6`, 19 MB on `1.2`)
   - `pm trim-caches 2000M` (clears ~174 MB cached files on `1.6`, ~71 MB on `1.2` — including BrowseHere 64.1 MB cache without erasing bookmarks/cookies or MyTV/YouTube accounts)
7. System fluidity & ZRAM contention reduction (Decision A6):
   - `settings put global window_animation_scale 0.25`
   - `settings put global transition_animation_scale 0.25`
   - `settings put global animator_duration_scale 0.25`
   - `settings put global activity_manager_constants max_cached_processes=1`
   - `cmd package compile -m speed-profile -f vn.mytvnet.b2cott com.google.android.youtube.tv com.tcl.browser` (and `speed` on `com.gathin.tvhome`)
8. Grant `PACKAGE_USAGE_STATS` cleanly for all 5 `com.antigem.ch.*` packages and `ACCESS_FINE_LOCATION` + `WRITE_SECURE_SETTINGS` + `HomeKeyService` on `com.gathin.tvhome`.

- [ ] **Step 3: Deploy to `192.168.1.6` and `192.168.1.2` (with user confirmation for test window) & Verify End-to-End**
Verify on BOTH TVs after deployment:
1. **Memory & Cache proof**: `dumpsys diskstats` total cache dropped dramatically; `ps -A` shows ZERO `com.tcl.ttvs`, ZERO `com.google.android.katniss`, ZERO `youtube.tv.recommendations`; `free -m` / `dumpsys meminfo` shows improved free physical RAM + reduced ZRAM swap.
2. **TV `192.168.1.6` PIN Lock test**: Test time window (`16:00–17:00` or temporary 1-min verification window), verify `BACK`, `HOME`, `SETTINGS` are blocked by `PinLockOverlay`, enter wrong PIN -> rejected, enter `2301` -> unlocks, verify STR screen off/on stays unlocked for rest of window, verify Settings requires PIN.
3. **TV `192.168.1.2` Auto-Launch test**: Verify `AutoLaunchOverlay` shows 5s countdown + `Back` cancel when watching YouTube/BrowseHere, and auto-opens `vn.mytvnet.b2cott` when allowed/from Home.
4. **Single-App & Speed test**: Switch MyTV -> YouTube via remote/launcher -> `ps -A | grep mytvnet` confirms MyTV process is reaped; tap Top Bar Boost pill -> toast reports freed RAM.
5. **5 Channel Shortcuts test**: Tap `HTV1`, `HTV7`, `THVL1`, `THVL2`, `THVL4` on Home -> all 5 open MyTV and directly play their respective channel!

---

## Execution Handoff
Plan complete and saved to [2026-12-14-tv-pro-upgrade.md](file:///data/user/0/ai.antigem/files/home/cleanyourtv/docs/superpowers/plans/2026-12-14-tv-pro-upgrade.md). Ready to review and execute upon user confirmation.

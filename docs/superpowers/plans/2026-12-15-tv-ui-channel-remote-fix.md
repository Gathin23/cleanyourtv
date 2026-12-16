# TCL G13 TV UI/UX Polish, Channel ID Fix, Remote Capture & Serial Deploy Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Fix the MyTV channel-shortcut server error (`"Không tìm thấy dữ liệu chi tiết kênh"`), identify both TVs permanently by hardware serial instead of DHCP IP (`TV trong Phòng khách` Wi-Fi = PIN lock `16:10–17:00`; `TV 2 trong Phòng khách` Ethernet = Auto-MyTV `20:00`), restore smooth ~180–200ms animations + 1.18x focus zoom + bold brand-colored highlight + right-side hero logo, fix the Weather/Boost top-bar collision, add clock + temperature header to the Quick Settings popup, and add hardware remote key capture for the 6 physical shortcut keys (`Netflix`, `VTV`, `TCL`, `YouTube`, `Browser`, key #6).

**Architecture:** One shared `com.gathin.tvhome` v3.8 (`versionCode=17`) APK serves both TCL G13 TVs. `deploy-tv.sh` auto-discovers TVs over `192.168.1.0/24:5555`, reads `getprop ro.serialno` (`4C4929FCCEB4` vs `D065B3BC6F97`), and deploys `themes/vn-tv1-living/` vs `themes/vn-tv2-living/` plus per-serial backups. `BrandColors` + `AppAdapter` resolve accurate logo colors when Android TV banners have white/washed plates; `MainActivity` renders a clean top-bar pill row (`Weather` + compact `Boost`) and a right-aligned `heroLogo` above the dock; `GlassView` draws a bolder accented rim & sheen; `LauncherSettingsActivity` captures real remote keycodes/scancodes via `OnKeyListener`.

**Tech Stack:** Java 17 (`compileSdk 34`, `minSdk 26`), JUnit 4.13.2 (`adev './gradlew --no-daemon --max-workers=1 testDebugUnitTest assembleRelease --console=plain'`), Android `ViewPropertyAnimator` / `GlassView` / `WeatherClient`, Bash + ADB.

**Spec:** User feedback + screenshots (`Ảnh 1–3`) + confirmed answers A1–A4 (2026-12-15):
- **A1:** `TV trong Phòng khách` (`serial=4C4929FCCEB4`, `wlan0`, currently `192.168.1.5`) -> Daily PIN lock `16:10–17:00` (`start=970, end=1020`, PIN `2301`). `TV 2 trong Phòng khách` (`serial=D065B3BC6F97`, `eth0`, currently `192.168.1.6`) -> Daily Auto-MyTV at `20:00` (`1200`).
- **A2:** Re-enable smooth ~180–200ms animations + `1.18x` tile zoom + bold highlight + right-side hero logo + brand-matched background/highlight colors.
- **A3:** Keep Boost pill compact in top bar, separated cleanly from Weather (`TP.HCM 28°C`) with zero clipping or text overlap.
- **A4:** Add "Press any remote button to bind" in Launcher Settings + run brief guided log capture on `192.168.1.6` for the 6 physical remote buttons and 5 MyTV channels.

## Global Constraints
- **Never guess MyTV `contentId`s or remote keycodes:** Verify all 5 `contentId` values (`HTV1`, `HTV7`, `THVL1`, `THVL2`, `THVL4`) and 6 hardware keycodes/scancodes via live TV capture/inspection in Task 1 before finalizing APK defaults.
- **Serial-keyed deployment only:** Never map TV features/backups solely by volatile DHCP IP (`1.2`/`1.5`/`1.6`); always match `ro.serialno` (`4C4929FCCEB4` vs `D065B3BC6F97`).
- **Keep logins, backups & test discipline:** Never `pm uninstall` or `pm clear` MyTV/YouTube/Browser; keep unit tests RED->GREEN and run `testDebugUnitTest` + `assembleRelease` inside `adev`.
- **Single source of truth for TV config:** Re-enable animations (`animations: true`, `reduced_motion: false`, `advanced_effects: true`, `ambient_glow: true`, `app_glow: true`) cleanly in shared config/themes while preserving `max_cached_processes=1` and background debloat for fluid performance.

## Review Focus
1. **Top-Bar Overlap & RTL Parity:** Verify `leftBlock` (Clock, Date, Lunar, Stats) never collides with `topButtons` (`btnWeather`, `btnBoost`, `btnInputs`, `btnWifi`, `btnLibrary`, `btnSettings`) in both `layout/activity_main.xml` and `layout-iw/activity_main.xml`, even with long Vietnamese lunar dates (`7/11 ÂM LỊCH · BÍNH NGỌ`).
2. **Focus Scale & Clipping (`~1.18x`):** Verify zoomed `1.18x` tiles and `GlassView` halo/stroke do not clip inside `grid` or `dockBand` bounds (`clipChildren="false"`, `clipToPadding="false"`, cell spacing).
3. **Brand Color Extraction vs White Banners:** Verify `MyTV` (`vn.mytvnet.b2cott`) yields warm gold/amber (`#F59E0B`) instead of cyan/grey on both ambient glow and `GlassView` highlight (`BrandColorsTest` + `AppAdapter`).
4. **Remote Key Capture Safety:** Verify `KeyCaptureDialog` rejects `DPAD_UP/DOWN/LEFT/RIGHT/CENTER`, `ENTER`, `BACK`, `HOME`, `VOLUME_UP/DOWN/MUTE`, and `POWER` so users cannot soft-brick navigation while allowing `KEYCODE_BUTTON_*`, `EXPLORER`, `GUIDE`, `TV`, `PROG_*`, `F1..F12`, and vendor scancodes (`scan:<code >`).
5. **Channel ID Accuracy (`hcm_tqu`):** Verify all 5 channel shortcuts (`HTV1`, `HTV7`, `THVL1`, `THVL2`, `THVL4`) open MyTV and stream video without `"Không tìm thấy dữ liệu chi tiết kênh"`.

---

### Task 1: Live Capture of 5 MyTV Channel `contentId`s & 6 Remote Keycodes + Fix `channel-shortcuts`

**Files:**
- Modify: `/data/user/0/ai.antigem/files/home/AndroidProjects/channel-shortcuts/app/build.gradle`
- Modify: `/data/user/0/ai.antigem/files/home/AndroidProjects/channel-shortcuts/app/src/main/java/com/antigem/channelshortcuts/PlayChannelService.java`
- Inspect / Trace: Live `logcat` on `192.168.1.6:5555` (MyTV `getChannelUrl` / `OkHttp` / `MVPMainPresenter` + Android `InputReader` / `LauncherSettingsActivity` key logger)

**Diagnosis note:** Ảnh 1 proved `PlayChannelService` successfully reached MyTV (`HTV7` corner watermark appeared) and MyTV called `getChannelUrl`, which returned server error `"Không tìm thấy dữ liệu chi tiết kênh"` because `10, 24, 28, 57, 94` are remote channel numbers (`sortOrder`) rather than the true server `contentId`s for region `hcm_tqu` (or `ContentModel` lacked fields `getChannelUrl` expects).

- [ ] **Step 1: Capture real MyTV `contentId`s (`HTV1, HTV7, THVL1, THVL2, THVL4`) and 6 remote keycodes/scancodes**
With user confirmation while TV `192.168.1.6` is ready:
1. Run `adb -s 192.168.1.6:5555 logcat -c` and tail MyTV API/player logs (`getChannelUrl`, `OkHttp`, `MVPMainPresenter`, `ChannelPlayerFragment`) while the user opens each of the 5 channels inside MyTV's channel list (`HTV1`, `HTV7`, `THVL1`, `THVL2`, `THVL4`), recording the exact `contentId` (and `moduleServiceId` if non-empty) sent to `e39.getChannelUrl(str, str2, ruleId)`!
2. Record keycodes & scancodes for the 6 hardware remote buttons (`Netflix`, `VTV`, `TCL`, `YouTube`, `Browser`, button #6) via `adb -s 192.168.1.6:5555 shell "getevent -lt"` / launcher key capture log.

- [ ] **Step 2: Update `channel-shortcuts/app/build.gradle` & `PlayChannelService.java` (using verified IDs & extras)**
1. Update `productFlavors` `channelId` (and preserve `channelNum` separately if `ContentModel.sortOrder` / `channel_num` uses channel number while `contentId` uses server ID!) in `channel-shortcuts/app/build.gradle`, bump `versionCode 7`, `versionName '2.5'`.
2. In `PlayChannelService.java`: set `ContentModel.contentId` to verified server `channelId` (`${channelId}`), `sortOrder` / `channel_num` to channel display number (`${channelNum}`), `typeProcess = 1`, `moduleServiceId` if required, and keep `PlayRetryPolicy` (`{3200L, 4500L, 6500L}`) intact.

- [ ] **Step 3: Test & Build all 5 signed release APKs**
Run `PlayRetryPolicyTest` (`JUnitCore`) and `adev './gradlew --no-daemon --max-workers=1 assembleRelease --console=plain'` in `/data/user/0/ai.antigem/files/home/AndroidProjects/channel-shortcuts`. Verify all 5 APKs (`htv1`, `htv7`, `thvl1`, `thvl2`, `thvl4`) are built & signed with `apksigner`.

---

### Task 2: Hardware Serial TV Identification, Updated Themes (`16:10–17:00` on TV1, `20:00` on TV2), & `deploy-tv.sh`

**Files:**
- Create: `/data/user/0/ai.antigem/files/home/cleanyourtv/themes/vn-tv1-living/config.json` & `wallpaper.jpg`
- Create: `/data/user/0/ai.antigem/files/home/cleanyourtv/themes/vn-tv2-living/config.json` & `wallpaper.jpg`
- Modify: `/data/user/0/ai.antigem/files/home/cleanyourtv/launcher/app/build.gradle` (`versionCode 17`, `versionName '3.8'`)
- Modify: `/data/user/0/ai.antigem/files/home/cleanyourtv/work/deploy-tv.sh`

- [ ] **Step 1: Author hardware-mapped per-TV themes (`vn-tv1-living` and `vn-tv2-living`)**
Copy base visual keys + `wallpaper.jpg` from `vn-mytv-first`, enabling fluid animations & bold brand highlight in BOTH:
```json
"animations": true,
"reduced_motion": false,
"advanced_effects": true,
"ambient_glow": true,
"app_glow": true,
"cinematic_home": true,
"cinematic_white_focus": false,
"glow_style": "horizon",
"glass_style": "halo",
"focus_overshoot": false,
"hero_logo": true
```
Set per-TV schedules (Decision A1):
- `themes/vn-tv1-living/config.json` (**TV 1 — `TV trong Phòng khách`**, `serial=4C4929FCCEB4`):
  - `"pin_lock_enabled": true`, `"pin_lock_code": "2301"`, `"pin_lock_start_min": 970` (`16:10`), `"pin_lock_end_min": 1020` (`17:00`), `"auto_launch_enabled": false`
- `themes/vn-tv2-living/config.json` (**TV 2 — `TV 2 trong Phòng khách`**, `serial=D065B3BC6F97`):
  - `"pin_lock_enabled": false`, `"auto_launch_enabled": true`, `"auto_launch_time_min": 1200` (`20:00`), `"auto_launch_package": "vn.mytvnet.b2cott"`
*(Also include verified default remote hotkeys from Task 1 Step 1 if applicable.)*

- [ ] **Step 2: Upgrade `work/deploy-tv.sh` to match `ro.serialno` + support `all` auto-scan**
1. Accept `<ip | all | tv1 | tv2> [--dry-run]`:
   - `all` scans `192.168.1.1..254:5555` via Python (`0.3s` timeout) to find live ADB TVs dynamically even after DHCP changes!
2. Query `SERIAL_NO=$(adb -s "$SERIAL" shell getprop ro.serialno | tr -d '\r')` and map:
   - `4C4929FCCEB4` -> `themes/vn-tv1-living`, backup dir `backup/tv-4C4929FCCEB4`
   - `D065B3BC6F97` -> `themes/vn-tv2-living`, backup dir `backup/tv-D065B3BC6F97`
   - Unknown serial -> `themes/vn-mytv-first`, backup dir `backup/tv-${TV_IP}`
3. Note cleanup when pushing `vn-tv2-living` onto `192.168.1.6` (which previously received `vn-tv-1.6`!): ensure `syncThemeChoices` / theme push resets/updates default `pro_pin_lock_enabled=false` or push clears old `pro_pin_lock_enabled` override on `D065B3BC6F97` cleanly so TV 2 does NOT stay stuck with TV 1's 16:00–17:00 lock!
4. Keep `--dry-run`, `bash -n`, and all performance optimizations (`max_cached_processes=1`, `0.25x` anim scales — or `0.5x`? Keep `0.25x` window/transition or `0.5x` if in-app launcher transitions rely on `ValueAnimator`, note Android's `animator_duration_scale` scales `ViewPropertyAnimator`!! **CRITICAL CHECK**: Because `animations: true` uses `ViewPropertyAnimator` in `AppAdapter` & `GlassView` spring, `animator_duration_scale=0.5` keeps launcher animations crisp ~100ms AND responsive without shortening spring physics to awkward snaps — verify/tune in Task 4!).

---

### Task 3: Top Bar Weather/Boost No-Overlap Layout & Quick Settings Clock/Temperature Header

**Files:**
- Modify: `/data/user/0/ai.antigem/files/home/cleanyourtv/launcher/app/src/main/res/layout/activity_main.xml`
- Modify: `/data/user/0/ai.antigem/files/home/cleanyourtv/launcher/app/src/main/res/layout-iw/activity_main.xml`
- Modify: `/data/user/0/ai.antigem/files/home/cleanyourtv/launcher/app/src/main/java/com/gathin/tvhome/MainActivity.java`
- Modify: `/data/user/0/ai.antigem/files/home/cleanyourtv/launcher/app/src/main/java/com/gathin/tvhome/WeatherClient.java`
- Modify: `/data/user/0/ai.antigem/files/home/cleanyourtv/launcher/app/src/main/res/layout/activity_quick_settings.xml`
- Modify: `/data/user/0/ai.antigem/files/home/cleanyourtv/launcher/app/src/main/java/com/gathin/tvhome/QuickSettingsActivity.java`
- Modify: `/data/user/0/ai.antigem/files/home/cleanyourtv/launcher/app/src/main/res/values/strings.xml` & `values-vi/strings.xml`

- [ ] **Step 1: Fix Top Bar header overlap (`activity_main.xml`, `layout-iw/activity_main.xml`, `MainActivity.java`)**
1. Move `@id/btnWeather` out of the cramped `@id/leftBlock` clock row into `@id/topButtons` (first item on the left of `@id/btnBoost` in LTR, mirroring order in `layout-iw` RTL), using `@style/TopButton`, `maxWidth="170dp"`, compact badge text e.g. `"28°C · TP.HCM"` (or `"28°C"` when `icon_only_buttons` or compact mode).
2. Make `@id/btnBoost` ultra-compact (`"249M"` or `"249 MB"` with `ic_ram_boost`, concise `ram_boost_pill_short` `"%1$d MB"`) so `@id/topButtons` stays compact on the right and `@id/leftBlock` (`Clock` + `Date` + `Âm lịch` + `Stats`) always has wide open breathing room (`layout_toStartOf="@id/topButtons"`).
3. Update `MainActivity` `pillKeys` and `firstVisibleTopBarButton()` cleanly (`btnWeather` now shares `topButtons` right-side navigation identically to the other top pills, zero special edge-case!).

- [ ] **Step 2: Add Clock & Live Weather Header to `QuickSettingsActivity`**
1. At the top of `#panel` (above `#rows`) in `activity_quick_settings.xml`, add a compact translucent status bar (`@id/quickHeader`, not focusable so focus starts cleanly on row 0):
   - Left: `<TextClock>` respecting `ClockFormat.is24(this, config.clockFormat)` (same formatting pattern as `MainActivity`, size ~`22sp`, bold tabular numerals).
   - Right: Weather icon (`ImageView`) + `"28°C · Ít mây"` (`TextView`, using `WeatherClient.effectiveLocation`, `WeatherClient.readCached`, `WeatherClient.readOptions`, `WeatherClient.skyLabel` — falling back cleanly to `WeatherClient.DEFAULT_CITY` or hidden temperature if never cached yet!).
   - Subtle `1dp` divider (`#22FFFFFF`) below `@id/quickHeader`.

- [ ] **Step 3: Verify pure helper tests (`WeatherClientTest`, `ClockFormatTest`, etc.) + `testDebugUnitTest`**
Run `adev './gradlew --no-daemon --max-workers=1 testDebugUnitTest --console=plain'` and confirm all tests pass.

---

### Task 4: Home Visual Upgrade — Smooth Transitions, `1.18x` Focus Scale, Bold Accent Rim, Brand Color Match, & Right-Side Hero Logo

**Files:**
- Create: `/data/user/0/ai.antigem/files/home/cleanyourtv/launcher/app/src/main/java/com/gathin/tvhome/BrandColors.java`
- Create: `/data/user/0/ai.antigem/files/home/cleanyourtv/launcher/app/src/test/java/com/gathin/tvhome/BrandColorsTest.java`
- Modify: `/data/user/0/ai.antigem/files/home/cleanyourtv/launcher/app/src/main/java/com/gathin/tvhome/Config.java` & `res/values/config.xml` (`hero_logo` default `true`, `focus_scale` configurable if helpful)
- Modify: `/data/user/0/ai.antigem/files/home/cleanyourtv/launcher/app/src/main/java/com/gathin/tvhome/AppAdapter.java`
- Modify: `/data/user/0/ai.antigem/files/home/cleanyourtv/launcher/app/src/main/java/com/gathin/tvhome/GlassView.java`
- Modify: `/data/user/0/ai.antigem/files/home/cleanyourtv/launcher/app/src/main/res/layout/activity_main.xml` & `layout-iw/activity_main.xml`
- Modify: `/data/user/0/ai.antigem/files/home/cleanyourtv/launcher/app/src/main/java/com/gathin/tvhome/MainActivity.java`

- [ ] **Step 1: TDD `BrandColors.java` & `BrandColorsTest.java`**
1. Provide known vivid brand colors keyed by package (`vn.mytvnet.b2cott` -> `#F59E0B` warm gold/amber, `com.google.android.youtube.tv` -> `#EF4444` red, `com.tcl.browser` -> `#0EA5E9` sky blue, `com.antigem.ch.thvl1` -> `#2563EB` blue, `com.antigem.ch.thvl2` -> `#10B981` green, `com.antigem.ch.thvl4` -> `#8B5CF6` purple, `com.antigem.ch.htv7` -> `#E11D48` rose/crimson, `com.antigem.ch.htv1` -> `#EA580C` orange, `com.netflix.ninja` -> `#E50914`, `net.fptplay.ottbox` -> `#F97316`, `vng.zing.mp3` -> `#7C3AED`).
2. Add `static boolean isMostlyLightOrNeutral(int[] argbPixels)` + `static int resolveAccent(String pkg, int bannerColor, int iconColor, boolean bannerMostlyLight)` so when an app banner has a white/light background (like MyTV & YouTube), `AppAdapter.ambientColorAt` automatically falls back to `BrandColors` (or `dominantColor(e.icon)`) rather than picking an off-hue washed color from the banner border!
3. Write `BrandColorsTest.java` (RED -> GREEN) testing brand mapping and light-banner fallback.

- [ ] **Step 2: Larger Focus Zoom (`1.18x`), Smooth `180ms` Animation, & Bolder `GlassView` Highlight**
1. In `AppAdapter.java`:
   - Set focused tile scale to `1.18f` (or `1.16f` if narrow grid `columns >= 6`, `1.18f` for standard `columns <= 5`) with `DecelerateInterpolator(1.5f)` at `180ms` on focus gain / `140ms` on focus loss (keeping responsiveness snappy!).
   - Adjust `tileWidth` cell spacing or tile padding slightly in `AppAdapter` if needed so `1.18x` scaled tile + glow has generous margin inside `grid` and `dockBand` (`clipChildren="false"`, `clipToPadding="false"`).
2. In `GlassView.java`:
   - Increase colored accent rim width to `2.75f * density`, increase `glowAlpha` from `0x70` -> `0x9A` with saturated accent tint + subtle `fill` top-tint blend (`0x26 | glowRgb` when accented instead of flat grey-white), so the moving highlight slab clearly glows with the focused app's exact brand color (`MyTV` = glowing gold rim & ambient light!).

- [ ] **Step 3: Right-Side App Logo Display Above Dock 1 (`heroLogo`)**
1. In `activity_main.xml` (and `layout-iw/activity_main.xml`): inside the `@id/hero` shelf row (aligned to end/right opposite `heroName`/`heroMeta`), add `<ImageView android:id="@+id/heroLogo" ... />` (`170dp x 92dp` or `180dp x 96dp`, `scaleType="fitCenter"`, soft rounded card or transparent crisp display, `focusable="false"`).
2. In `MainActivity.java`: when a tile in `dock` / `cinematic` focuses (`showHero`), animate `heroLogo` (`alpha` + slight `translationX` over `180ms` when `animations` enabled) displaying `adapter.bannerAt(position)` (with fallback to `adapter.iconAt(position)`!). Also check `hero.setVisibility(View.VISIBLE)` and ensure `heroLogo` hides cleanly on `hideHero()`.

---

### Task 5: Live Remote Key Capture Mode ("Bấm nút bất kỳ trên remote để gán") + 6-Button Bindings & Final Dual-TV Deploy

**Files:**
- Modify: `/data/user/0/ai.antigem/files/home/cleanyourtv/launcher/app/src/main/java/com/gathin/tvhome/ProPrefs.java` & `ProPrefsTest.java`
- Modify: `/data/user/0/ai.antigem/files/home/cleanyourtv/launcher/app/src/main/java/com/gathin/tvhome/ProSettingsHelper.java` & `LauncherSettingsHelperTest.java`
- Modify: `/data/user/0/ai.antigem/files/home/cleanyourtv/launcher/app/src/main/java/com/gathin/tvhome/LauncherSettingsActivity.java`
- Modify: `/data/user/0/ai.antigem/files/home/cleanyourtv/launcher/app/src/main/res/values/strings.xml` & `values-vi/strings.xml`
- Modify (verified Task 1 keycodes): `/data/user/0/ai.antigem/files/home/cleanyourtv/themes/vn-tv1-living/config.json` & `themes/vn-tv2-living/config.json`

- [ ] **Step 1: TDD `ProSettingsHelper.isCapturableRemoteKey` + `formatCapturedKeyToken`**
1. Ensure navigation/essential TV keys (`DPAD_UP/DOWN/LEFT/RIGHT/CENTER`, `ENTER`, `BACK`, `ESCAPE`, `HOME`, `POWER`, `VOLUME_UP/DOWN/MUTE`, `CHANNEL_UP/DOWN`) are rejected by capture (`isCapturableRemoteKey(keyCode)` returns `false`), while app/vendor keys (`BUTTON_*`, `F1..F12`, `EXPLORER`, `GUIDE`, `TV`, `INFO`, `PROG_*`, `MEDIA_*`, or `KEYCODE_UNKNOWN` with `scanCode > 0` formatted as `"scan:" + scanCode`) are accepted cleanly.
2. Add friendly display label formatter for both color keys AND hardware buttons (`Netflix`, `VTV`, `TCL`, `YouTube`, `Browser`, `Scan #490`, `Key #190`).

- [ ] **Step 2: Build Interactive Remote Key Capture Dialog in `LauncherSettingsActivity.java`**
1. Replace the 4-color-only list in `showRemoteHotkeysMenu()` with:
   - **"+ Bấm nút trên remote để gán mới"** (opens `AlertDialog` with `setOnKeyListener` intercepting `ACTION_DOWN` of any capturable button -> shows detected Key Name/Scancode -> opens target app/action picker, including ALL installed launchable apps + `"boost"`, `"sleep"`, `"home"`, `"screensaver"`, `"settings"`!)
   - Plus list of **currently configured hotkeys** (preset + user-captured) so the user can edit or remove any button binding anytime!
2. Also wire the 6 verified physical remote buttons from Task 1 Step 1 as clean defaults inside `themes/vn-tv1-living/config.json` & `themes/vn-tv2-living/config.json` (`app_keys`)!

- [ ] **Step 3: Full Verification, Release Build & Dual-TV Serial Deploy + QA**
1. Run `adev './gradlew --no-daemon --max-workers=1 testDebugUnitTest assembleRelease --console=plain'` cleanly in `cleanyourtv/launcher` and `channel-shortcuts`.
2. Run `bash /data/user/0/ai.antigem/files/home/cleanyourtv/work/deploy-tv.sh all` (deploying `vn-tv1-living` to `TV trong Phòng khách` `4C4929FCCEB4` with `16:10–17:00` lock, and `vn-tv2-living` to `TV 2 trong Phòng khách` `D065B3BC6F97` with `20:00` Auto-MyTV, plus fixed `v2.5` channel shortcuts).
3. Verify live on BOTH TVs:
   - All 5 channels (`HTV1`, `HTV7`, `THVL1`, `THVL2`, `THVL4`) open MyTV and play streams directly with zero `"Không tìm thấy dữ liệu chi tiết kênh"` errors.
   - Home header shows full Weather + compact Boost with zero overlap; focused tile zooms `~1.18x` with smooth animation, brand-matched glow (`MyTV` gold), and right-side hero logo.
   - Quick Settings popup displays Clock + Temperature at top.
   - TV1 (`16:10–17:00` PIN `2301`) & TV2 (`20:00` Auto-MyTV) verified cleanly per serial, and physical remote shortcut buttons respond as bound!

---

## Execution Handoff
Plan complete and saved to [2026-12-15-tv-ui-channel-remote-fix.md](file:///data/user/0/ai.antigem/files/home/cleanyourtv/docs/superpowers/plans/2026-12-15-tv-ui-channel-remote-fix.md). Ready to start Task 1 live channel/remote capture & implementation upon your confirmation!

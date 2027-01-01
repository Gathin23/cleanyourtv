# The launcher

[Back to the README](../README.md#the-launcher)

A small native home screen for Android TV: **about 609 KB**, plain Java, built for TVs with 1 GB of RAM.
No blur, no video, no network permission, no background services. This page has the details the
README leaves out: settings, languages, remote keys and building it yourself. Every key a theme can
set is in [`themes/README.md`](../themes/README.md#keys), and the opt-in switches with their
screenshots are in [`docs/switches.md`](switches.md).

## Which TVs

The **TV** needs Android 8.0 (API 26) or newer: `minSdk` is a compile-time floor in
[`launcher/app/build.gradle`](../launcher/app/build.gradle), and the install script asks the TV for
`ro.build.version.sdk` before it builds, so an older set is told both numbers instead of failing at
`pm install` (see [Troubleshooting](TROUBLESHOOTING.md) for what is left on such a set).

## Build it yourself

It needs JDK 17 and Android SDK platform 34. On macOS: `brew install openjdk@17 android-commandlinetools`
and `sdkmanager "platforms;android-34" "build-tools;34.0.0"`. On Linux the install script finds
`~/Android/Sdk` and the `java` on your PATH.

The build reads three project properties. The first is `launcherApplicationId`
([`launcher/app/build.gradle`](../launcher/app/build.gradle)), and answers `com.gathin.tvhome` when it is
not passed. It exists because some firmware only accepts a package name it allowlists as Home, so those
sets are built under another id - `com.ts.launcher` on China-market Xiaomi, `com.coocaa.tvhome` on a
Coocaa. `launcher/build-and-install.sh` builds and installs the default id, and takes another one itself:
`LAUNCHER_APPLICATION_ID=com.ts.launcher launcher/build-and-install.sh` (the PowerShell twin's
`-LauncherApplicationId`) builds the APK under it and addresses it in the steps after - the start check,
the Home handover, the accessibility grants - instead of the default. It is opt-in with no detection: the
allowlist is a property of the installed launcher, so nothing tells a China set from a global one
beforehand. The classes do not follow the id, so the component reads
`com.ts.launcher/com.gathin.tvhome.MainActivity`, and the scripts spell the class out when the two names
differ. Building outside the script still works: `./gradlew assembleRelease -PlauncherApplicationId=<id>`
leaves the APK in `launcher/app/build/outputs/apk/release/app-release.apk`. The
[device notes](devices/) and [Troubleshooting](TROUBLESHOOTING.md) name the id each such set wants.

The second is `bootListing`, `false` unless passed. `BOOT_LISTING=1 launcher/build-and-install.sh` (the
PowerShell twin's `-BootListing`) builds the launcher's do-nothing `BOOT_COMPLETED` receiver enabled, so
Hisense's Launch Management lists the launcher and it can be switched on there. Hisense `songshan` sets on
Android 11 need it for the remote's helpers to bind after a restart; see [Troubleshooting](TROUBLESHOOTING.md).

The third is `launcherProcessName`, which defaults to `launcherApplicationId`. Its one use is Xiaomi
MFTP0 (Android 9): the firmware's standby handler force-stops every process whose name has no colon, so
`-PlauncherProcessName=:home` runs the launcher in a private `:home` process that survives standby
(#1434). On that set it is combined with the China-market id:
`./gradlew assembleRelease -PlauncherApplicationId=com.ts.launcher -PlauncherProcessName=:home`; the
[redmi-mitv-mftp0 note](../examples/redmi-mitv-mftp0/debloat.txt) has the details. The build scripts do
not pass it.

## Configure

[`config.xml`](../launcher/app/src/main/res/values/config.xml) sets:

- the dock order, hidden apps and the Live TV package;
- columns (tiles shrink from 5 up) and rows under the dock;
- an optional VPN app for the network pill;
- `reduced_motion`, for TVs whose GPU cannot keep up.

Themes set the same keys plus a background colour and a wallpaper.

## Launcher settings and the default home

Click **Settings** for the TV's own settings. Hold OK on it for its menu:

- **Launcher settings**. With `launcher_settings_button` a click opens those instead, and the menu
  leaves the row out.
- **Native settings**, where the TV ships a settings app of its own beside Android's - Xiaomi China,
  TCL/FFALCON and Fire OS are in `settings_fallback_components` - because that app holds pages
  Android's has no row for, such as Xiaomi's Account & Security with the ADB switch.
- **Module cards**, with `module_cards`.
- **Edit dock**, with `dock_row`.
- **Reorder apps**: OK picks an app up, the arrows move it, Back places it, and Back again finishes.
  With `tile_menu` (on by default since 3.3), holding OK on a tile offers **Move**, which picks that app up straight away.
- **Restart…** while `HomeKeyService` runs, which opens the system power menu (a launcher may not
  restart the TV itself).

**The tile menu.** With `tile_menu` (on by default since 3.3), holding OK on a tile - or pressing the
remote's Menu key - opens a small menu: **Add to dock** on a tile outside the dock, **Replace with
another app** on one already in it (both with `dock_row`), then **Move**, **Remove from Home** (with the
app library) and **App info** where the firmware has that page. Add to dock asks for a dock place and
swaps the app into it; Replace asks for the app instead, and the two swap places. Back goes a step back,
and from the first step it leaves the menu. An empty dock place has no menu.

**Edit dock** (the Settings menu row, with `dock_row`) starts the same mode from the other end: focus begins
on the dock, OK on a place dims the other places, and focus moves on to the grid, where OK on any tile swaps
that app into the chosen place and ends the mode. Arrows move focus as usual, and an app under OK is never
opened while the mode is on. Back goes one step back - from choosing the app to choosing the place, then out
of the mode - and leaving the mode is where the new order is saved, so Back twice is a way out without a swap.

The launcher's own page has these rows, top to bottom:

- **Reorder apps**, only with `launcher_settings_button`, the same as the menu's.
- **Apps per row** 4, 5, 6 or 7; **Rows below dock** 0 to 3, how many rows of tiles stay visible under the
  dock band; **Dock band opacity** 100%, 70%, 50% or 30%. The last two only do anything while the dock is
  its own row (`dock_row`, on by default).
- **Clock**: **System** follows the TV's 12- or 24-hour setting; **12-hour** or **24-hour** sets the launcher's
  clocks (Home and the clock screensaver) to that, whatever the TV uses (`clock_format` in a theme).
- **Wallpaper**: one picture from the theme's collection (or its `wallpaper.jpg`), **None**, or **Theme
  default**. A pick holds that picture and stops the rotation until you choose Theme default, press
  Follow theme, or push the theme again.
- **Animations** on or off, and **Advanced effects** (tile lift, icon zoom and smooth ambient-colour
  transitions; they may use more memory) once animations are on.
- **Open on start**, only with `open_on_start_choice`: Off, or an app that opens instead of Home the first
  time Home comes up after the TV starts. Once per boot, so Home and Back still reach the launcher.
- **Follow theme (reset on-TV choices)**, which clears every choice above. Pushing or resetting a theme
  clears them too.
- **Choose default home** opens Android's home picker, and **TV system settings** the TV's own settings
  page.

The launcher's page also carries the **Photos & screensaver** and **Clock** rows (top to bottom):

- **Screensaver images** and **Home screen images** set, separately, where each surface's pictures come
  from: your own photos, a built-in art set, or online images (Unsplash).
- **Start screensaver now** begins it immediately; **Screensaver start** is the idle delay before it
  begins on its own; **TV sleep after** turns the screen off after a while.
- **Home background** shows photos behind the app grid, with **Home background dim** to keep icons readable.
- **Photo interval**, **Photo order** (shuffle or in order), **Display mode** (Fit, Fill or Ken Burns),
  **Zoom depth** and **Motion speed** (for Ken Burns), the **Transition** between photos, and
  **Photo brightness**.
- **Remote arrows** choose whether the arrows skip photos or wake the TV.
- The screensaver clock: **Show clock**, **Clock position**, **Corner swap**, **Clock size**,
  **Seconds** and **Date line**.
- **Reset Photos &amp; Clock** clears just these photo and clock choices; **Reset all to theme defaults**
  clears every on-TV choice.

**Change the default home:** Launcher settings and the optional Default-home tile
(`show_home_settings_shortcut`) open Android's home picker. Choose the original launcher to stop using
CleanYourTV as Home, or CleanYourTV to return. The original launcher must be enabled; if the install
script disabled it, run the [restore script](../README.md#restoring-your-tv) first. Some TVs provide no
home picker.

## Languages

English, German, Danish, Spanish, Latin American Spanish, Catalan, French, Russian, Serbian (Latin), Slovenian, Polish, Czech, Italian, Portuguese,
Turkish, Arabic, Hebrew, Simplified Chinese, Traditional Chinese (Taiwan), Thai, Finnish, Vietnamese,
Bangla, Indonesian, Norwegian Bokmål, Swedish, Dutch, Uzbek (Latin), Ukrainian, Japanese, Korean, Asturian, Hungarian, Greek and Slovak. The launcher follows the TV's language. Android 13+ can set it for the launcher
alone: `tools/tv.py 'cmd locale set-app-locales com.gathin.tvhome --locales ca'`.

Hebrew mirrors the layout:

- menu buttons on the left, date and clock on the right with the greeting above;
- dock and app rows starting on the right, with matching remote navigation;
- the input selector's icons and labels on the right;
- dates with the month prefix ב (for example, 19 באוקטובר).

| ![Hebrew Home: the buttons on the left, the greeting, clock and date on the right](hebrew-home.png) | ![Dock and grid: both rows start on the right](hebrew-apps.png) |
|---|---|
| ![The Inputs menu: source names and icons on the right, what is not connected on the left](hebrew-inputs.png) | ![The Clock screensaver, the date under the time, right of centre](hebrew-screensaver.png) |

The Clock screensaver right-aligns its date and time. Russian covers every screen, including race
weekends, festival greetings and the Shamsi date. Other languages keep their original layouts.

## Module cards

Any TV app can declare its own tile (label, caption, glow). The launcher asks you once per app, keeps it
hidden by default, and remembers the answer for that app's signing key and card name. Hold OK on Settings
and choose Module cards to change your mind. How to make one: [`docs/modules.md`](modules.md); the
contract: [`docs/specs/card.md`](specs/card.md). Ready-made ones are in [`addons/`](../addons/), and
[cleanyour.tv/addons](https://cleanyour.tv/addons) shows the themes, switches and add-ons together.

## Clock screensaver

Pick "Clock" in the TV's screensaver settings, or over ADB:

```bash
tools/tv.py 'settings put secure screensaver_components com.gathin.tvhome/.ClockDream; settings put secure screensaver_enabled 1'
```

## Remote keys

- An optional accessibility service keeps the remote's **Input** button working on Google TV
  (`INPUT_KEY_SERVICE=1` at install). The installer looks for it as the whole component under the
  application id it is installing - `<id>/.InputKeyService` or `<id>/com.gathin.tvhome.InputKeyService` -
  so an entry another copy left in `enabled_accessibility_services` (a build under a different
  application id) does not count as this build's helper already being on: the requested package's
  component is added beside it.
- It can bring back other buttons only the stock launcher answered, such as the **YouTube** button
  (`app_keys` and `input_key_keycodes`, in config.xml or a theme; `HOME_KEY_SERVICE=1` reads `app_keys` too).
- A `hold:` prefix on an `app_keys` entry gives that button a second app: a normal press opens the
  unprefixed app, holding for half a second opens the hold one (by keycode or `hold:scan:...`). An entry can
  name an activity (`package/.Activity`), such as an add-on's quick bar, instead of the app's launcher entry.
  A `front:` prefix sets what a tap opens while that button's own app is already in front. It needs
  `HomeKeyService` bound (`HOME_KEY_SERVICE=1`); `InputKeyService` follows it then.
- In place of an app, an `app_keys` entry can name an action: `back`, `home`, `recents`, `mute`, `sleep`
  (standby, Android 9 and later), `screensaver`, `settings`, `wifi`, `library` (Home with the App library
  open, for a remote's Apps button; needs `app_library`), `ignore` (the button does nothing) or `notifications`
  (the system's notification panel: the Google TV dashboard with its audio output and Wi-Fi tiles), so a spare
  colour button can mute the TV or, held, put it in standby. `action:<intent action>` starts that intent
  action, for a vendor screen that closes itself unless opened by it, such as TCL's picture panel
  (`action:android.settings.DISPLAY_SETTINGS`).
- `HOME_KEY_SERVICE=1` also fixes sticks whose Home key sends ALL_APPS, and opens Settings from the remote's
  **gear** button, even one Android does not map (scancodes or keycodes in config.xml).
- With `settings_key_panel` the gear opens a [small quick settings panel](quick-settings-panel.jpg)
  over Home or any app: TV settings, Display, Network, Apps and Launcher settings.

The full `app_keys` format is in the [`themes/README.md` keys table](../themes/README.md#keys), and the step-by-step capture and setup walkthrough is in [Remote hotkeys guide](remote-keys.md).

### A shortcut to the TV's own backlight and brightness

On some TVs the intent action `android.settings.DISPLAY_SETTINGS` opens the picture panel, backlight and
brightness included. See what yours does with it:

```sh
TV_HOST=<tv ip> tools/tv.py 'am start -a android.settings.DISPLAY_SETTINGS'
```

If the picture panel opens, there are three ways to keep it at hand:

- **The quick settings panel**: its Display row starts this action. `settings_key_panel` opens the panel from
  the remote's gear, `settings_button_panel` from the Settings button on Home.
- **A spare remote button**: `action:android.settings.DISPLAY_SETTINGS` in `app_keys`, as above.
- **A tile on Home**: a very small app of your own, with no permissions. Its one activity has the
  `LEANBACK_LAUNCHER` category and the theme `@android:style/Theme.NoDisplay`, the app has an `android:banner`
  for the tile, and `onCreate` is:

  ```java
  super.onCreate(state);
  startActivity(new Intent(Settings.ACTION_DISPLAY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
  finish();
  ```

The tile was tried on a CHIMEI 4K Smart TV (KTC `elliniko`, Google TV 14, `UKN4.250714.142`): OK opens the panel
over Home and Back returns to Home. The other two were not tried on that set. The action differs by firmware: on
some Xiaomi TVs it opens an empty screen. To dim below the TV's own minimum, or on a schedule, use the
[Brightness add-on](../addons/brightness/README.md) instead.

## Navigation and artwork

Up and Down move one row. The top buttons never fall through to tiles, and Down from them returns to the
dock tile you came from. The last focused app is remembered, and installing or removing an app refreshes
the tiles while Home is open. App banners load at xhdpi or better, so low-density TV UIs do not downsample
them before the focus zoom.

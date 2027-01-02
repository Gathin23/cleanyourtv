# Philips 32E1S5900

China-market 32-inch Android TV, sold in China as 飞利浦 32E1S5900. Same board family as the
[50PUF7099/T3](philips-50puf7099-t3.md) already listed, with a much smaller software image.
The tested list for this model is [`examples/philips-32e1s5900/`](../../examples/philips-32e1s5900/debloat.txt).

| | |
|---|---|
| Model property | `V560V2_CPDP1_0_5900` |
| Device / manufacturer | `EBONY_V560` / `TPV` |
| SoC | HiSilicon Hi3751V560 (`Hi3751V560_TPV_EBONY`), armeabi-v7a, no 64-bit |
| OS | Android TV 9, API 28, build `PPR1.180610.011` |
| Build | `Hi3751V560_TPV_EBONY-userdebug 9 PPR1.180610.011 eng.crossr.20251023.083343 dev-keys` (2025-10-23) |
| Fingerprint | `PHILIPS/Hi3751V560_TPV_EBONY/EBONY_V560:9/PPR1.180610.011/10230833:userdebug/dev-keys` |
| RAM / storage | 2 GB / 32 GB (11 GB `/data`) |
| Google services | none, no `com.google.*` package installed |
| Stock home | `com.bestv.ott` (BestV / 百视通) |
| Packages | 116 total, 0 disabled before the work |
| ADB | `ro.adb.secure` empty, `service.adb.tcp.port=5555`, single user |

## What worked

Everything went through the repo's own scripts; nothing was done by hand except reading state.

1. `tools/disable.ps1` for the debloat batches (Windows, PowerShell 5.1, native `adb` through
   `TV_ADB_BINARY`; `adb-shell` intermittently dropped very short outputs, the native binary did not).
2. `launcher/build-and-install.ps1 -TvHost <ip> -StockLauncher com.bestv.ott`, built from source with
   JDK 17 + Android SDK platform 34 + Gradle 8.9. The script's own verification passed: pushed APK
   md5 matched, `pm install -r` returned `Success`, a separate `am start -W` returned `Status: ok`,
   `cmd package compile -m speed` succeeded, `com.bestv.ott` was disabled, and
   `cmd package set-home-activity` left Home resolving to `com.gathin.tvhome/.MainActivity`.
3. One reboot with the launcher as Home: it booted straight into the new launcher,
   `mResumedActivity = com.gathin.tvhome/.MainActivity`, Wi-Fi reconnected on its own, and
   `logcat -b crash` stayed empty.

The owner then used the physical remote: Home, Settings, Back and Inputs all worked, so no key
helper (`InputKeyService` / `HomeKeyService`) is needed on this set.

## Quirks

1. **`com.bestv.ott` is not in `KNOWN_STOCK_LAUNCHERS`**, exactly as on the 50PUF7099/T3. The install
   needs `-StockLauncher com.bestv.ott` (`STOCK_LAUNCHER=com.bestv.ott` on the shell twin), otherwise the
   stock launcher stays enabled and can come back.
2. **A third home was already installed**: `com.glasstv.tvhome` v4.0.7, in `/data/app`, which is the
   cleanyourtv launcher under an older application id (the repo's current one is `com.gathin.tvhome`
   v3.8). It was uninstalled with `pm uninstall --user 0 com.glasstv.tvhome` (returned `Success`) before
   the new launcher was installed, so the HOME chooser never appeared.
3. **`com.dfm` claims HOME** (`/system/app/DFM`, v2.04, `ACCESS_SUPERUSER`, `CAMERA`, `RECORD_AUDIO`).
   It is factory-class: it was only ever read with `dumpsys package`, never started. It did not take Home
   over after the handover, but anyone disabling this set's stock launcher should expect it in the HOME
   chooser.
4. 4. **ES File Explorer is the input opener here.** The debloat script refuses to disable ES File
   Explorer (`com.estrongs.android.pop`) by default, and its own message says why: "the TV opens its
   HDMI/AV inputs and channels with it, so with it disabled the launcher's input tiles do nothing".
   Confirmed on this unit: with it left enabled the launcher's
   Inputs pill lists HDMI 1, HDMI 2 and HDMI 3. `HANDLERS_ALLOW=1` disables it anyway; expect a dead
   Inputs pill.
5. **`power_on_home` and `boot_to_live_tv` do not exist** as settings on this firmware
   (`settings get global power_on_home` returns `null`, same for `boot_to_live_tv` and
   `hdmi_one_touch_play`). There is no "boot to Live TV" switch to fight; the set boots to Home.
6. **The build is `userdebug` with `dev-keys` and `ro.adb.secure` empty**, so 5555 is a shell for
   anything on the LAN with no prompt. Turning network ADB off at the end is not optional here.
7. **The Settings pill opens the Philips menu, not Android's.** `android.settings.SETTINGS` resolves to
   `org.droidtv.settings/.setupmenu.SetupMenuActivity` (Picture / Sound / Connection / ECO / General /
   About), and `com.android.settings` declares only `MAIN` + `LAUNCHER`, no `LEANBACK_LAUNCHER`, so the
   launcher's grid can never list it. Device settings (Developers options, language, date/time, apps)
   are reachable with `adb shell am start -n com.android.settings/.Settings`, or from a 19 KB shortcut
   app that declares `LEANBACK_LAUNCHER` and forwards to it; that is what this unit ended up with, so the
   native settings are a tile on Home. Nothing in the repo has to change for it.
8. **当贝市场 (`com.dangbeimarket`) uninstalled the launcher from its own app manager.** At 20:54 it sent
   `ACTION_DELETE` for `com.gathin.tvhome` (uid 10050), which left the set with no Home: `FallbackHome`,
   black screen, `User unlocked but no home`, and every `adb install` / `pm install` hung on the commit
   step (the install session never completed) until the TV was rebooted. Recovery that worked:
   `pm enable --user 0 com.bestv.ott` to get a usable picture back, `adb reboot`, `adb install -r` the
   launcher (it returns `Success` immediately after the reboot), `cmd package set-home-activity`, then
   `pm disable-user --user 0 com.bestv.ott` again. The theme files live under
   `/sdcard/Android/data/com.gathin.tvhome/` and go with the uninstall, so a theme has to be pushed again.
   If a set of this model keeps 当贝市场 for installing APKs, stay out of its 应用管理 / 卸载 / 一键清理
   pages.

## Limits of what was checked

- One reboot only, and the three store/grid packages (`tv.fun.appstore`, `tv.fun.children`,
  `com.shafa.market`) were disabled after that reboot: they are screenshot-checked, not reboot-checked.
- The set has not been lived with for days. Nothing was re-enabled because nothing broke.
- Two upgrade paths were given up on purpose (`tv.fun.tvupgrade`, `com.tpv.xmic.ota`); firmware updates
  now have to be sideloaded, and `tv.fun.tvupgrade` is what would put the BestV home back.
- Themes: a wallpaper theme was pushed with `tools/theme.ps1` and removed the same way, so the
  theme path is confirmed on this set too. A four-key theme of the owner's own (wallpaper collection,
  frosted dock, icon-only buttons, library on) was pushed on top of it and applied (`md5` MATCH,
  `applied`); pushing a theme also clears the on-TV columns/motion choices, which is expected.
- The App library was turned on late the same evening (`app_library: true` in the theme) and checked:
  the "App library" pill appears after the last grid row, holding OK (or the remote's Menu key) on a
  tile now offers **Add to dock / Move / Remove from Home / App info**. Removing and re-adding an app
  through it was not exercised on this unit; only the menu itself was.
- Not tried: the key helpers (`HOME_KEY_SERVICE` / `INPUT_KEY_SERVICE`), `power_on_home_always`, and
  anything that needs root. No `com.google.*` package exists here, so Play-related switches are moot.

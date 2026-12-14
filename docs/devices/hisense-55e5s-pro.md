# Hisense 55E5S-PRO (China, VIDAA on Android 14): signal-search boot screen and JuUI before Home

Owner report for a China-market Hisense 55E5S-PRO. There is **no tested debloat list** for this
unit yet: nothing beyond temporary enable/disable experiments was left disabled. What is here is
the cold-boot path that shows a Chinese "信号搜索中" (searching for signal) screen, then the stock
JuUI Home (`com.jamdeo.tv.vod`), before a third-party launcher can take over — and the props and
launcher shape that skip both.

Same SoC family as [`hisense-85e7q`](hisense-85e7q.md) and
[`examples/vidda-vl7r-pro/`](../../examples/vidda-vl7r-pro/) (MT9655 / `VIDAA_TV` / Android 14).
Retail name and board differ; tell them apart by `ro.build.description` / fingerprint. Unlike
[`examples/vidda-vl7r-pro/`](../../examples/vidda-vl7r-pro/), this set must keep `com.jamdeo.tv.vod`
enabled (disabling it left a black screen when no direct-boot Home was available). The conservative
[`examples/hisense-e5q-pro/`](../../examples/hisense-e5q-pro/) list on MT9653 / Android 11 also keeps
vod and livetv.

## Observed firmware

| Field | Observed value |
|---|---|
| Retail model | Hisense 55E5S-PRO (`Product.Name` / `ro.product.hisense.model`) |
| Manufacturer / brand | `Hisense` |
| `ro.product.model` / `.name` / `.device` | `VIDAA_TV` / `VIDAA_TV` / `MT9655` |
| Board | `E5SPROSPH` / `mt5877` (MediaTek MT9655; `ro.hardware` `mt9952`) |
| Android / API | `14` / `34` |
| Build display id | `UQ1A.240105.004.A1 release-keys` |
| Build fingerprint | `Hisense/VIDAA_TV/MT9655:14/UQ1A.240105.004.A1/07.02.70.202610280911:user/release-keys` |
| Build description | `E5SPROSPH-user 14 UQ1A.240105.004.A1 07.02.70.202610280911 release-keys` |
| Security patch | `2024-08-05` |
| ABI | `arm64-v8a` |
| Notes | Modded ROM on this unit: Settings cannot open Developer options / ADB directly; no Device Assistant / self-launch UI; no `com.hisense.tv.protector` package |

`ro.product.model` is only `VIDAA_TV` on this family; the retail name survives in
`Product.Name` / `ro.product.hisense.model` and in `ro.build.description`.

## ADB access on this modded ROM

Stock Android Settings on this unit are **modded**: there is no usable path to Developer options
or USB / Wireless debugging from the TV's own menus. Guides that work on other Hisense / VIDAA
sets — including opening a factory menu and flipping **ToFac** (as on
[`examples/hisense-e5q-pro/`](../../examples/hisense-e5q-pro/README.md)) — **do not match** this
firmware: factory-mode steps tried here did not expose ADB either.

**Do not start factory or test packages** (`com.cvte.tv.hkcfac`, `mediatek.factorymenu.ui`, and the
like) over the shell to hunt for a switch. On some boards that sets a factory-mode flag the shell
cannot undo ([PROMPT.md](../../PROMPT.md)).

### LM Ultimate does **not** turn ADB on

An early guess on this unit was that the third-party **LM Ultimate** app
(`com.wolf.lmu`, checked as **v1.0.1**) opened ADB when its **Enable Stock Launcher** button was
used. Decompiling that APK shows the opposite:

- The button starts `AdbShell`, which is a **local ADB client**: it connects to
  `127.0.0.1:5555` over the ADB protocol and opens a `shell:` stream.
- While connecting it shows *"Please make sure USB Debugging is turned on"*. If the connect
  fails, it offers **"Open ADB Settings"**
  (`android.settings.APPLICATION_DEVELOPMENT_SETTINGS`) and the string
  *"Try re-enabling ADB Debugging in Settings…"*.
- Manifest permissions are only `INTERNET` and `PACKAGE_USAGE_STATS` — nothing that can write
  `adb_enabled` or open the debug port by itself.
- After a successful connect, **Enable Stock Launcher** runs shell commands equivalent to
  `pm enable <pkg>` for HOME packages previously recorded when **Disable Stock Launcher** ran
  `pm disable-user --user 0 <pkg>` (command strings are Base64-wrapped in the APK). Disable also
  grants appwidget bind to `com.wolf.firelauncher` / `com.wolf.gtvlauncher`.

So LM Ultimate **requires ADB (port 5555) to be listening already**; it only uses that shell to
enable or disable stock Home packages. It does not explain how debugging first became available on
this modded build. How ADB was opened here is still unknown; close it when the work is done
(`tools/adb-closed.py <tv ip>` after switching debugging off and rebooting).

## Do not do these

- **Do not disable `com.jamdeo.tv.vod`.** With no direct-boot-aware Home candidate from the new
  launcher, a cold boot had no usable Home and stayed black. Keep 聚好看 enabled as a fallback.
- **Do not disable `com.jamdeo.tv.livetv` to remove "信号搜索中".** That screen is not Live TV's
  channel scan UI. Re-enable livetv if it was turned off for that reason.
- **Do not mark `MainActivity` `android:directBootAware="true"`.** On this build,
  `attachBaseContext` → `LauncherLocale.wrap` → `Config.load` reads credential-encrypted
  SharedPreferences while the user is still locked, and the TV shows a "Home keeps stopping"
  crash loop. A separate direct-boot-aware Home entry that touches no storage is the safe shape
  (see the sibling note on [`hisense-85e7q`](hisense-85e7q.md), which put the flag on the main
  activity on that unit — verify before copying that onto current `MainActivity`).

Shell `pm disable-user` of individual components inside `com.jamdeo.tv.service` / livetv is refused
(`SecurityException: Shell cannot change component state`). `settings put global systemstate …` is
refused too. `logd` is often stopped on the user build, so cold-boot diagnosis is mostly
`dumpsys` plus `screencap` timing.

## "信号搜索中" is the vendor boot animation, not an app

The Chinese "searching for signal" full-screen image is drawn by the vendor boot animation
`/system/bin/bootad` (init service `bootanim`), asset `bootanim_assets_phy.png`, when the chosen
boot source is not a Home-type source. It is not `com.jamdeo.tv.livetv`.

Relevant props (TileTransition / SiloConstants-style source ids on this board):

| `persist.sys.start_source` | Observed meaning on this unit |
|---|---|
| `0` | Last source — phy "信号搜索中" still shown |
| `1` | Invalid — phy screen still shown |
| `2561` | Live TV |
| `2562` | APP / Home-type — phy screen gone, but cold boot often stayed on JuUI |
| `2304` | Home-type — phy screen gone; with a direct-boot Home entry, cold boot reached the new launcher |

```sh
tools/tv.py 'getprop persist.sys.start_source'
tools/tv.py 'setprop persist.sys.start_source 2304'
tools/tv.py 'setprop persist.vt.user_set_startsource 1'
```

Source ids are board-specific; confirm with a cold boot (`dumpsys activity starter` /
screenshots) before treating `2304` as universal. Factory backups on this unit had
`persist.sys.start_source` at `0`.

## `persist.vt.use_home_pkg` does not pick the first Home at boot

```sh
tools/tv.py 'setprop persist.vt.use_home_pkg com.gathin.tvhome'
```

Hisense honors that prop in `ResolveIntentHelper.chooseBestActivity` **after** the user is
unlocked. The early `ActivityTaskManagerService` / `RootWindowContainer.startHomeOnTaskDisplayArea("systemReady")`
path runs while user 0 is still locked, so only **direct-boot-aware** HOME activities are
candidates. `com.jamdeo.tv.vod`'s application is `directBootAware`; this repo's `MainActivity` is
not. Setting `use_home_pkg` to another package and rebooting still started vod first on this unit.

## Cold-boot path that worked here

1. `persist.sys.start_source=2304` so `bootad` does not draw the phy "信号搜索中" asset.
2. Keep `com.jamdeo.tv.vod` and `com.jamdeo.tv.livetv` enabled.
3. Install a launcher build that exposes a **direct-boot-aware** HOME activity which does not
   read CE storage, then forwards to `MainActivity` after unlock (see the `boot_direct_home`
   launcher switch once merged; until then the local shape is a separate `BootHomeActivity`).
4. `cmd package set-home-activity --user 0 com.gathin.tvhome/.MainActivity`.
5. Confirm after a cold boot:

```sh
tools/tv.py 'dumpsys activity starter | grep -A2 mLastHomeActivityStartRecord'
tools/tv.py 'getprop persist.sys.start_source'
```

On this unit the boot animation then ended around 17–18 s on the new launcher, with no phy
screen and no JuUI window on top.

## Config overrides used on this TV (not defaults)

Dock, Live TV package, Hisense Inputs panel, `handle_view_inputs`, `stock_home_redirect` to
`com.jamdeo.tv.vod`, and `power_on_home` / `power_on_home_always` were set for this board only —
push them with a theme or a future `examples/` `config.json`, never by changing the repo default
`config.xml`. Example fragment:

```xml
<string name="live_tv_package" translatable="false">com.jamdeo.tv.livetv</string>
<string name="source_panel_service" translatable="false">com.hisense.tv.inputs/com.hisense.tv.InputsUIService</string>
<string name="source_panel_action" translatable="false">com.hisense.tv.start_inputs</string>
<bool name="handle_view_inputs">true</bool>
<string name="stock_home_redirect" translatable="false">com.jamdeo.tv.vod</string>
<bool name="power_on_home">true</bool>
<bool name="power_on_home_always">true</bool>
```

## Self-launch allow-list on a modded ROM

This unit has no `com.hisense.tv.protector` and no on-TV "Device Assistant" self-launch screen.
`settings put global allowed_self_launch_3rd_packages com.gathin.tvhome` survived a reboot here.
That **conflicts** with the 55A53FUA / Android 11 observation in
[`docs/TROUBLESHOOTING.md`](../TROUBLESHOOTING.md) (#3304), where protector rewrites the list every
boot — treat this as a modded-ROM counter-example, not a replacement for that entry.

Build with `BOOT_LISTING=1` / `-PbootListing=true` when the set still lists third-party apps for
auto-start.

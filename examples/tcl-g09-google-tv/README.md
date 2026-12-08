# TCL Smart TV Pro G09 (Google TV, Android 12)

UK firmware `G09_4K_GB` (STT2.230203.001 AS24, Amlogic T5M, 2 GB RAM), set up in Brazil. Both halves
work on this set: the debloat list and the Clean Your TV launcher as Home. Tested on 19 October 2026,
including a reboot.

For the **55P7L on AS23**, see [the stock-home redirect route below](#tcl-55p7l-g09-as23-stock-home-redirect).
That unit keeps Google TV's home and setup wizard enabled; its tested package choices differ from
the AS24 list and install sequence that follow.

| File | What it is |
|---|---|
| `debloat.txt` | The 35 packages that were disabled, grouped and commented |
| `config.json` | Dock order, hidden apps, Live TV app, columns; push it with `tools/theme.sh` |
| `debloat-50p7k.txt` | A TCL 50P7K on AS23 with its owner's choices: see [below](#tcl-50p7k-g09-as23) |

All commands run from the repo root, with the TV's IP in `TV_HOST`. USB debugging must be on while you
run them (Settings → System → Developer options).

## Install, from scratch or again

The order matters: the setup wizard (setupwraith) is disabled while Google TV's home still owns Home,
then `build-and-install.sh` starts the new launcher and only then disables launcherx.

```bash
TV_HOST=<tv-ip> tools/disable.sh examples/tcl-g09-google-tv/debloat.txt
INPUT_KEY_SERVICE=1 TV_HOST=<tv-ip> launcher/build-and-install.sh
TV_HOST=<tv-ip> tools/theme.sh examples/tcl-g09-google-tv
TV_HOST=<tv-ip> tools/venv/bin/python -I tools/tv.py 'settings put secure screensaver_components com.gathin.tvhome/.ClockDream'
```

The last line swaps the Ambient screensaver (`dreamx`, disabled by the list) for the launcher's Clock.

## Undo everything

```bash
TV_HOST=<tv-ip> tools/restore.sh examples/tcl-g09-google-tv/debloat.txt com.google.android.apps.tv.launcherx
TV_HOST=<tv-ip> tools/venv/bin/python -I tools/tv.py 'settings put secure screensaver_components com.google.android.apps.tv.dreamx/.service.Backdrop'
```

The launcher stays installed but is no longer Home. Never re-enable just
`com.google.android.tungsten.setupwraith` on its own while the new launcher is Home; `restore.sh` brings
Google TV's home back first.

## Re-enable one app

```bash
TV_HOST=<tv-ip> tools/venv/bin/python -I tools/tv.py 'pm enable com.tcl.ui_mediaCenter'
```

Comment its line out in `debloat.txt` so the next run leaves it alone. Without a computer: Settings →
Apps → See all apps → Show system apps → pick the app → Enable. The two off by choice are
`com.google.android.apps.mediashell` (Chromecast built-in) and `com.tcl.ui_mediaCenter` (USB media
player).

## Change the dock order

Edit `dock_apps` in `config.json`: package names, left to right; an app that isn't installed is skipped.
`tools/tv.py 'pm list packages -3'` lists the installed ones. Push it again with the `theme.sh` line
above, no rebuild needed. `com.tcl.tv` and `com.tcl.suspension` are in `hidden_apps` because the Inputs
pill already covers Live TV and the inputs. All keys: [`themes/README.md`](../../themes/README.md).

## Remote app buttons

With Google TV's home disabled, the Netflix, Prime Video and YouTube buttons on the TCL remote do nothing:
they send TCL's own keycodes, which TCL's shortcut manager hands to the stock home. `config.json` maps them
back through the launcher's `InputKeyService`, which is why the install line above passes
`INPUT_KEY_SERVICE=1`. Re-pass it on every reinstall; a reinstall drops the service from the accessibility list.

**Ask for that only if you want the buttons more than a ramping volume.** Once a key-filtering service is
bound, holding volume up/down moves one step instead of repeating, on the whole TV, and one helper or both
makes no difference - see [the G09 key-repeat note](../../docs/devices/tcl-55p71b-g09-key-repeat.md) for the
bisect and for the third option (leave launcherx enabled). On one AS24 unit `"consume_volume_keys": true`
in `config.json` kept both; see [below](#input_key_service1-and-volume-repeat). The Input button below needs
no helper.

| Button | Keycode | Scancode | Note |
|---|---|---|---|
| Netflix | 4062 | 472 | `app_keys` |
| Prime Video | 4099 | 473 | `app_keys` |
| YouTube | 4065 | 569 | `app_keys` |
| Sony LIV | 4166 | 641 | `app_keys`; on the India remote |
| Disney+ | | | keeps working on its own |
| TCL Channel | 4020 | 456 | opens `com.tcl.waterfall.overseas`, which the list disables; map it to any app you like |
| Shield (TCL Guard) | 4140 | 660 | opens TGuard, which the list disables; free to map |
| TV | 4001 | 365 | `app_keys`; Chile remote (50C6KS); the firmware also sends a Guide key with it |
| WEB | 4159 | 651 | `app_keys`; Chile remote (50C6KS); opens TCL's browser where it is installed |

Found with `logcat` while pressing each button: TCL logs every press as `handleKeyBeforeQueueing event=KeyEvent
{ ... keyCode=..., scanCode=... }` from `WindowManager`. Keys injected over ADB never reach `InputKeyService`,
so check with the real remote.

## `INPUT_KEY_SERVICE=1` and volume repeat

On a second unit (55P71B Pro, same `G09_4K_GB` product, firmware `STT2.230203.001.AS23`, India) any bound
key-filtering accessibility service breaks key auto-repeat: long-pressing volume steps once per press,
with either helper alone or both. It is all-or-nothing on this build — either the app buttons above work,
or volume repeat does. `key_filter` in the launcher (`"key_filter": false` in `config.json`) lets the
service stay bound with filtering off, which is the repeat-keeping half of that choice; see
[docs/TROUBLESHOOTING.md](../../docs/TROUBLESHOOTING.md) and
[the unit's note](../../docs/devices/tcl-55p71b-pro-g09.md). The same unit also lost the volume beep for
good when launcherx was disabled — re-enabling every debloated package did not bring it back.

On a unit with firmware `STT2.230203.001.AS24` (`G09_4K_GB`, India, measured on 3 November 2026), the
launcher's `consume_volume_keys` switch gave both. launcherx and setupwraith were disabled with this launcher as
Home, `InputKeyService` was the only service bound, with key filtering on and `app_keys` mapping Netflix, Prime
Video, YouTube and Sony LIV (table above) plus `83:settings` for the gear. That setup stepped once per press.
With `"consume_volume_keys": true` added to `config.json` and pushed with `theme.sh`, the owner held Volume Up
and Down on the real remote and both ramped, one tap still moved one step, and Netflix still opened. The
helper swallows the volume keys and repeats a held one itself, so it needs `key_filter` left on. One unit:
a reboot after the switch and a soundbar or eARC setup were not checked, and it was not tried on AS23. Details
in [the key-repeat note](../../docs/devices/tcl-55p71b-g09-key-repeat.md#choices).

## TCL 55P7L (G09, AS23): stock-home redirect

An additional unit reported in [#2268](https://github.com/Gathin23/cleanyourtv/issues/2268): owner-reported
TCL 55P7L, system model `Smart TV Pro`, device `G09`, Google TV / Android 12 (SDK 31), firmware
`STT2.230203.001.AS23`. Tested on 27 October 2026 with launcher 3.1 built from
`6ffa7fa5df7c38714cd89fd77fe636c53e759083`, including a reboot and physical remote checks.

This unit uses the redirect route rather than disabling the stock home:

- Keep `com.google.android.apps.tv.launcherx` and `com.google.android.tungsten.setupwraith` enabled.
- Enable and bind CleanYourTV's `HomeKeyService`. No Projectivy accessibility service remained active.
- Set `stock_home_redirect` to `com.google.android.apps.tv.launcherx` in `config.xml`.
- Set `home_long_press_home=true` and `power_on_home_always=true` in the theme.
- `APP_AUTO_START=allow` was also persisted for `com.gathin.tvhome` on this firmware.

With `stock_home_redirect` alone, the helper stayed bound but Google TV's home remained on screen
after reboot until CleanYourTV was opened manually. With both theme options added, CleanYourTV's
`MainActivity` became the focused window after reboot without opening it manually. The two options
were added together, not bisected separately; this records the working combination, not a claim
about which option was necessary.

The owner confirmed physical Home, Netflix, Prime Video, YouTube, TCL Channel, Settings and channels
working. **Keep `com.tcl.waterfall.overseas` enabled if the dedicated TCL Channel button is wanted**:
it was initially disabled, then re-enabled to recover that button. Disabling
`com.google.android.videos` did not mean disabling the distinct Google TV home package `launcherx`.

Volume repeat remains a tradeoff on this unit too. With key filtering active, holding Volume Up or
Down changed one step per press. An earlier comparison with the stock home/setup wizard disabled
and no accessibility helper restored repeat but lost several vendor shortcuts. The owner chose
working shortcuts with stepwise volume and restored the stock packages. This is not a volume-repeat
fix; see [the G09 key-repeat note](../../docs/devices/tcl-55p71b-g09-key-repeat.md).

The 55P7L report recorded the following packages still disabled after reboot, using the project's
guarded disable/restore tools. These are this owner's choices, not validation of the shared
`debloat.txt` above for this unit:

```text
com.tcl.logkit
com.google.android.feedback
com.tcl.interactive
com.tcl.tv.tclhome_passive
com.tcl.messagebox
com.google.android.videos
com.google.android.play.games
com.tcl.ocean.instructions
com.tcl.exhibit
com.tcl.hotelmenu
```

Voice assistants, casting, HDMI, tuner, keyboard, remote/Bluetooth, Play Store/Services and updates
were preserved. The owner kept Netflix, YouTube, UniTV, Prime Video, F1 TV, Globoplay, YouTube Music,
Moonlight and Downloader. No measured performance improvement is claimed.

## TCL 50P7K (G09, AS23)

A **TCL 50P7K** in Brazil: system model `Smart TV Pro`, device `G09`, product `G09_4K_GB`, Google TV /
Android 12 (SDK 31), firmware `STT2.230203.001.AS23`, on Wi-Fi. Set up on 19 November 2026 with
[`debloat-50p7k.txt`](debloat-50p7k.txt) and the Clean Your TV launcher as Home (launcherx and setupwraith
disabled), through two reboots, with every remote button below pressed on the real remote.

```bash
TV_HOST=<tv ip> tools/disable.sh examples/tcl-g09-google-tv/debloat-50p7k.txt
INPUT_KEY_SERVICE=1 TV_HOST=<tv ip> launcher/build-and-install.sh
TV_HOST=<tv ip> tools/theme.sh examples/tcl-g09-google-tv
TV_HOST=<tv ip> tools/venv/bin/python -I tools/tv.py 'settings put secure screensaver_components com.gathin.tvhome/.ClockDream'
```

Undo: `TV_HOST=<tv ip> tools/restore.sh examples/tcl-g09-google-tv/debloat-50p7k.txt com.google.android.apps.tv.launcherx`.

- **setupwraith owned the saved Wi-Fi network** (`cname=com.google.android.tungsten.setupwraith`), and
  `tools/disable.sh` refused it until the network was forgotten and joined again in Settings, which moved it to
  `com.android.tv.settings`. The TV came back on a new DHCP address after the re-join, so look the address up
  again before reconnecting. setupwraith was then disabled while launcherx was still Home, and
  `launcher/build-and-install.sh` handed Home over at the first run.
- **`com.tcl.ttvs` is kept**: on this unit it holds `SystemUpdateActivity`, so it is the firmware updater as
  well as TCL's analytics.
- **Remote:** Netflix (4062, scan 472), Prime Video (4099, scan 473) and YouTube (4065, scan 569) work through
  `InputKeyService` with the `app_keys` in this folder's `config.json`. The gear sends `KEYCODE_NOTIFICATION`
  (83, scan 561) and does nothing until `"83:settings"` is added to `app_keys`; then it opens Settings. Input
  opens TCL's own source panel with no entry.
- **Volume:** with `InputKeyService` bound, a held Volume Up reached the window manager as one key down with
  `repeatCount=0` and its key up only at release, 3.7 s later: one step. `"consume_volume_keys": true` did not
  change that on AS23. `"volume_pauses_filter": true` did: the first press still moves one step, and a press or
  hold within the next 4 s ramps, both directions, with Netflix and the gear still working. This unit's config
  was this folder's `config.json` with its own dock and these two changes:

  ```json
  "app_keys": [
    "4062:com.netflix.ninja",
    "4099:com.amazon.amazonvideo.livingroom",
    "4065:com.google.android.youtube.tv",
    "83:settings"
  ],
  "volume_pauses_filter": true
  ```
- **Power-on:** after a full reboot the launcher was Home and `com.tcl.tv` did not come to the front by itself
  (`logcat -b events | grep wm_set_resumed_activity`), so neither `power_on_home` nor `boot_to_live_tv` is set.
- With Location off (the default here), the Wi-Fi pill says "Wi-Fi" rather than the network name.

## Smart TV Pro (G09, AS23, Brazil): HDMI-only, no key helper

Another AS23 unit: system model `Smart TV Pro`, product `G09_4K_GB`, Google TV / Android 12 (SDK 31), firmware
`STT2.230203.001.AS23`, TCL software version `V8-0013T02-LF1V144` (Settings → About), on Wi-Fi. Set up on
4 December 2026 with this folder's `debloat.txt` minus `com.tcl.ttvs` (the firmware updater here, as on the
50P7K above) and the Clean Your TV launcher as Home, through two reboots, with Home, Input, the gear and a held
volume checked on the real remote. Used for HDMI only, so the owner had no use for the app buttons and chose the
volume ramp: `launcher/build-and-install.sh` ran without `INPUT_KEY_SERVICE` or `HOME_KEY_SERVICE`, and
`enabled_accessibility_services` stayed empty.

- **The gear works with no helper bound.** `"settings_key_keycodes": [83]` in the theme lets the launcher's own
  window take the gear (`KEYCODE_NOTIFICATION`, scan 561) on Home and open Settings, while holding Volume Up or
  Down still ramps, since no key-filtering service is bound. Only on Home: inside an HDMI input the press goes to
  `com.tcl.tv`. The app buttons (Netflix, Prime Video, YouTube) stay dead on this route.
- **`com.tcl.channelplus` came back enabled after each of the two reboots**; nothing else did. The 50P7K above
  saw nothing come back on the same firmware, so it differs between units. Leave it rather than
  disabling it after every boot.
- **HDMI tiles in the dock.** `launch_actions` turns a tile into an input switch, one input per package, so three
  TCL packages that are on screen anyway carry the three HDMI ports, renamed with `app_labels`. On this board
  `HW15`, `HW16` and `HW17` are HDMI 1, 2 and 3: `com.tcl.tv` logs `label='HDMI 3'` for `HW17` when switching.
  The `com.tcl.suspension` and `com.tcl.dashboard` tiles are given up for it; the Input button still opens the
  source panel.

  ```json
  "dock_apps": ["com.tcl.tv", "com.tcl.suspension", "com.tcl.dashboard", "com.android.tv.settings"],
  "launch_actions": [
    "com.tcl.tv=input:com.tcl.tvinput/.TvPassThroughService/HW15",
    "com.tcl.suspension=input:com.tcl.tvinput/.TvPassThroughService/HW16",
    "com.tcl.dashboard=input:com.tcl.tvinput/.TvPassThroughService/HW17"
  ],
  "app_labels": ["com.tcl.tv=HDMI 1", "com.tcl.suspension=HDMI 2", "com.tcl.dashboard=HDMI 3"],
  "app_banners": ["com.tcl.tv=banner_tv", "com.tcl.suspension=banner_tv", "com.tcl.dashboard=banner_tv"],
  "hidden_apps": [],
  "settings_key_keycodes": [83]
  ```
- **Usage & Diagnostics is blank with setupwraith disabled** (Settings → Privacy): the page is a slice from
  setupwraith's `com.google.android.settings.usage` provider, like the Accounts panel on the Chile units below.
  To reach it, `pm enable com.google.android.tungsten.setupwraith`, change the setting without pressing Home,
  then disable the wizard again. The Wi-Fi network has to belong to `com.android.tv.settings` first, as above.
- **"Microphone ... enabled" at power-on** is the TV's built-in far-field mic: TCL's `TclMicStatusManager` in
  system_server reads the hardware slide switch (`tcl_speech_switch`, kept in `persist.tcl.far_field_mic_status`)
  at boot. No package controls it and the shell cannot change it; sliding the switch on the set to off does, and
  the property reads `0` afterwards.
- Also off on this unit, the owner's choices and not in `debloat.txt`: `com.tcl.miracast`, `com.tcl.airplay2`,
  `com.amlogic.airplay`, `com.netflix.tokenmanager` (Netflix itself unused), `com.android.printspooler`,
  `com.google.android.syncadapters.calendar`, `com.android.dreams.basic` and `com.droidlogic.imageplayer`
  (a full-screen image viewer only). HDMI and Settings worked afterwards; checked over one evening, not several days.

## TCL 50C6KS and 50P7L (G09, AS24, Chile)

Two more units, set up on 13 and 14 November 2026 and reboot-checked: a **TCL 50C6KS** (product `G09_4K_GB`)
and a **TCL 50P7L** (product `G09_4K_GB_32BIT`), both board `TC8000`, SoC `AMLT963D4`, Google TV 12, firmware
`STT2.230203.001.AS24` (the build fingerprint ends in AS25 on the 50C6KS and AS10 on the 50P7L). Both took the
same route as the install above: this list applied with these lines kept enabled, launcherx disabled once the
new Home was confirmed, nothing re-enabled by the firmware after a reboot. Unlike the AS23 55P7L above, the 50P7L
on AS24 needed no stock-home redirect.

Kept enabled by the owner: `com.tcl.initsetup` (channel scan), `com.google.android.tv.remote.service` (phone
remote and mic), `com.tcl.gamebar`, `com.google.android.apps.tv.dreamx` (Ambient screensaver kept),
`com.google.android.apps.mediashell` (Chromecast), `com.tcl.ui_mediaCenter` and
`com.mirakulo.astrotv.service`. Alexa (`com.tcl.smartalexa`) was disabled because TCL does not offer it in
Chile: `sys.showalexa` was already `false` before any change, the app reads country `CL` and says it is not
available in the current country, and re-enabling `com.tcl.ttvs` did not change that.

Home was the owner's own launcher, a port of this repo's launcher with `InputKeyService` and `VolumeKeys`
carried over, not `com.gathin.tvhome` itself. What they found:

- **Chromecast still works with setupwraith disabled** on the 50C6KS, as on [the G08 EU unit](../tcl-g08-eu-android12/README.md);
  [the TCL 65C6K](../tcl-65c6k-google-tv/README.md) lost casting with it.
- **Wi-Fi:** on the 50C6KS one saved network belonged to setupwraith (`dumpsys wifi`), and it was forgotten
  before the wizard was disabled; the network in use already belonged to `android.uid.system`. On the 50P7L
  it did too, so setupwraith went with no re-join.
- **Volume repeat on the 50C6KS:** with the key-filtering service bound, holding Volume Up sent one DOWN and,
  2.7 s later, one UP in `handleKeyBeforeQueueing`, with no repeats, and the volume keys never reached the
  accessibility service. So `consume_volume_keys` could not help on this unit, unlike the India AS24 unit
  [above](#input_key_service1-and-volume-repeat). Measured with the port, not with `com.gathin.tvhome`.
  `volume_pauses_filter`, which gave the [50P7K above](#tcl-50p7k-g09-as23) a ramp on AS23, was not tried on
  these units. The owner kept the app buttons (both units) and stepwise volume.
- **Live TV with an HDMI-CEC device:** `com.tcl.tv` opened on its own resumes the last source, so with a
  CEC player switched on it lands on that HDMI input, not the antenna. Opening
  `TvContract.buildChannelUriForPassthroughInput()` for the system tuner input (`TunerInputService/HW2`)
  lands on the tuner. Match only a `TYPE_TUNER` input of a system app: VLC registers a `TYPE_TUNER` input of its own.
- With setupwraith disabled, Settings → Accounts & sign-in is empty: that panel is drawn by the wizard.

## Notes for this set

- The remote's Input button keeps working without Google TV's home: TCL draws that panel itself.
  `INPUT_KEY_SERVICE` is only needed for the app buttons above.
- Also verified on `G09_4K_GB` with firmware `STT2.230203.001.AS24` in India with the same debloat list.
- Same lists and buttons on a second unit with firmware STT2.230203.001 AS10 (G09_4K_GB_32BIT).
- Also verified on a TCL 55V6C (product `G09_4K_GB_NF`, firmware `STT2.230203.001.AS24`) in Colombia,
  including a reboot. This unit also ships `com.tcl.magiconnectfree` (MagiConnect, TCL's phone companion
  app), which the list disables. If a TCL soundbar is connected over HDMI eARC, keep
  `com.tcl.UpdatePeripheral` enabled so the soundbar gets firmware updates.
- AS24 also loses volume repeat. On the 55V6C, with `HomeKeyService` and `InputKeyService` bound, the gear
  and app buttons work, but holding volume up moves one step. Unbinding both restores the repeat.
- On the 55V6C, the gear button does nothing after `build-and-install.sh` and works after the first restart,
  with no helper bound. The Netflix, Prime Video, and YouTube buttons stay unmapped.
- The 55V6C Wi-Fi is a MediaTek module on an internal USB 2.0 bus (`btmtk_usb`). Expect about 100 to
  125 Mbps in both directions, which is enough for 4K. Speed tests in the TV's browser read lower because
  the CPU limits them.
- Firmware updates come through Play Services and are untouched.
- Screenshots come out black while HDMI or Live TV is on screen; press Home first.
- Switch USB debugging off when you're done; the launcher keeps working without it.
- With `com.tcl.ttvs` disabled, TvSettings falls back to TCL's own app tracker: a foreground service
  (`com.tcl.awareness.component.services.LoopTaskService`) that reads the open app every 2 s and keeps
  TvSettings (77-90 MB) pinned in memory for good. Enabling ttvs again is no cure, since it runs the same
  polling and turns its BI reporting back on. Instead, take the foreground away from TvSettings:
  `adb shell appops set com.android.tv.settings START_FOREGROUND ignore`. The service then runs as a plain
  one, TvSettings drops to cached and Android can reclaim it; TCL's quick menu (the remote's Menu key)
  still opens. Undo with `allow` instead of `ignore`. Details in #887.

### UI animation scaling (0.5x)

On this 2 GB Amlogic T5M chipset, navigation and app-switching latency can be noticeably reduced by halving the default 1.0x animation scales:

```bash
TV_HOST=<tv-ip> tools/venv/bin/python -I tools/tv.py 'settings put global window_animation_scale 0.5'
TV_HOST=<tv-ip> tools/venv/bin/python -I tools/tv.py 'settings put global transition_animation_scale 0.5'
TV_HOST=<tv-ip> tools/venv/bin/python -I tools/tv.py 'settings put global animator_duration_scale 0.5'
```

To reset to default 1.0x:

```bash
TV_HOST=<tv-ip> tools/venv/bin/python -I tools/tv.py 'settings put global window_animation_scale 1.0'
TV_HOST=<tv-ip> tools/venv/bin/python -I tools/tv.py 'settings put global transition_animation_scale 1.0'
TV_HOST=<tv-ip> tools/venv/bin/python -I tools/tv.py 'settings put global animator_duration_scale 1.0'
```

### Stock YouTube RAM reclamation

If you replace the stock YouTube app with an alternative client like SmartTube (`org.smarttube.stable`, ~75 MB RAM), disabling stock `com.google.android.youtube.tv` reclaims nearly ~500 MB of RAM (~395 MB app process + ~100 MB recommendation worker) on this 2 GB set:

```bash
TV_HOST=<tv-ip> tools/venv/bin/python -I tools/tv.py 'pm disable-user --user 0 com.google.android.youtube.tv'
```

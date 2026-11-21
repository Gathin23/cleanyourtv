# Xiaomi MiTV-MOSR1: Android TV 11

Firmware `RTT8.210119.001.1239`, Android 11 / SDK 30. One unit, initial setup on
26 October 2026 and an owner follow-up on 27 October. These are short-session observations
from that unit, not a several-day debloat list or a recommendation to apply another model's
list: the list for this model is
[`examples/xiaomi-mitv-mosr1/debloat.txt`](../../examples/xiaomi-mitv-mosr1/debloat.txt), six
packages that a different unit on build `.1453` still had off after seven days. This page records
the Xiaomi packages, the PatchWall behaviour and the key-helper trade-off that list leaves out.

## Home handover

The stock Home component was `com.google.android.tvlauncher/.MainActivity`. The reference launcher,
`com.gathin.tvhome/.MainActivity`, installed and started successfully. It was checked with a TV
screenshot and `mFocusedApp` while the stock launcher was still enabled.

With stock Home enabled, `cmd package set-home-activity` printed `Success`, but resolving Home
still returned `com.google.android.tvlauncher/.MainActivity`. After the stock launcher was
disabled through `tools/disable.sh` and the preference set again, a Home key press brought up
the reference launcher and `mFocusedApp` confirmed it.

Other Home candidates included `com.duokan.factorytest/.FactoryLauncher` and
`com.android.tv.settings/.system.FallbackHome`. Neither is a replacement launcher; the factory
activity was never started. `com.google.android.tungsten.setupwraith` was installed but did not
appear among the Home candidates, so it was left enabled.

## Package changes and reboot

The original disabled-package list was empty. These nine packages were disabled for user 0,
in small batches with screenshots between them, and all nine remained disabled after one reboot:

| Package | Reason in this session |
| --- | --- |
| `com.miui.tv.analytics` | Xiaomi analytics |
| `com.xiaomi.statistic` | Xiaomi statistics / log upload |
| `com.mitv.tvhome.michannel` | Xiaomi recommendation rows |
| `com.xm.webcontent` | Xiaomi promo WebView |
| `com.xiaomi.mitv.tvmanager` | TV Manager cleaner |
| `com.google.android.tvlauncher` | Only after the replacement Home was installed and running |
| `com.google.android.videos` | Google Play Movies, off by owner choice |
| `com.jio.media.stb.ondemand` | JioCinema, off by owner choice |
| `com.google.android.play.games` | Play Games, off by owner choice |

Netflix, Prime Video, Hotstar, Crunchyroll and YouTube were kept. The owner reported working
streaming playback and normal controls after setup. Voice, Chromecast, Miracast, firmware
updates, the keyboard, Play Store, Play Services, Bluetooth and the TV/input services were kept.
No system packages were uninstalled.

Home still resolved to the reference launcher after reboot, but the foreground activity was
`com.mitv.tvhome.atv/.app.BannerLogoA`: the TV had opened PatchWall. A screenshot confirmed
PatchWall on screen. Home ownership alone therefore did not establish the power-on screen.

## PatchWall and inputs

`com.mitv.livetv` was kept and used as the launcher's `live_tv_package`.
The Inputs dropdown listed HDMI 1, HDMI 2, AV and Live TV. The MediaTek input services stayed
enabled. This report does not establish a separate picture test on every physical input.

PatchWall, `com.mitv.tvhome.atv`, was kept enabled because package inspection found
`.app.tv.InputSourcePopupActivity`, and its input-source intent still resolved to that activity.
The package was hidden from the replacement launcher's tiles with `hidden_apps` instead.
Disabling the whole package was not tested, so this is a precaution rather than evidence that
PatchWall is required for every input path on this model.

An attempt to disable only `com.mitv.tvhome.atv/.app.BannerLogoA` was refused with
`SecurityException: Shell cannot change component state`; it changed no component state.
`com.mitv.tvhome.mitvplus` was also retained because it registered a `LiveTVInputService`.

## Key helper and held volume

The owner initially reported that the available Home, input/settings and streaming shortcut
buttons worked, and holding volume repeated normally. To address PatchWall appearing at startup,
`power_on_home_always` was enabled with `HOME_KEY_SERVICE=1`.

`dumpsys accessibility` showed `HomeKeyService` enabled and bound, with `capabilities=8`.
With that service bound, the owner tested the real remote and holding volume up or down moved
only one step per press. The service was then disabled and `power_on_home_always` returned to
false. `dumpsys accessibility` showed no enabled or bound services, and the owner confirmed
held-volume operation worked again. No key helper was left enabled.

This is the same observed trade-off as the
[TCL G09 key-repeat report](tcl-55p71b-g09-key-repeat.md). Automatic power-on redirection was not
reboot-tested with the helper enabled, and `InputKeyService` was not tested on this unit.
The retained behavior is to press Home if PatchWall appears after a full reboot.

## Physical Apps button

The Apps button had no visible action after the stock launcher was disabled. A capture of that
button alone showed scancode `000c0199`, with Linux `EV_KEY KEY_CHAT` down/up events. That Linux
label is not a verified Android keycode; the remote's key-layout file was not readable by shell.
No working remap was established. The owner kept key helpers off to preserve held-volume repeat
and used Home, then Down from the dock, to reach the app grid.

## PatchWall back on after Xiaomi's app updater (build `.4499`)

A third unit, on firmware `RTT8.210119.001.4499`, ran a longer list than either set above: 33
packages disabled on 21 October 2026, PatchWall (`com.mitv.tvhome.atv`) and Mi TV+
(`com.mitv.tvhome.mitvplus`) among them, with the reference launcher as Home. A month later, on
21 November, the TV came up in PatchWall when it was switched on. `tools/check.py` on the list named
three packages back on: `com.mitv.tvhome.mitvplus`, `com.mitv.tvhome.atv` and
`ru.start.androidmobile` (START, a preinstalled app). Home itself had not moved and the stock
launcher was still off.

`dumpsys package` gives `installerPackageName=com.xiaomi.mitv.updateservice` for both Xiaomi apps,
with an update stamped after the list went on:

| Package | `versionName` now | `lastUpdateTime` |
| --- | --- | --- |
| `com.mitv.tvhome.mitvplus` | `100001` | 2026-10-26 02:26:11 |
| `com.mitv.tvhome.atv` | `4.21.148` | 2026-11-09 05:00:34 |

So Xiaomi's app updater replaced both apps in place, and they were enabled again afterwards. Which
step turned them on is not shown: the updater holds `CHANGE_COMPONENT_ENABLED_STATE`, and START came
back on without any update (its last one is from 2022, installed by `mitv.service`). A set that only
ever runs `tools/disable.sh` once will not notice; `tools/check.py` does, and
`tools/venv/bin/python -I tools/check.py --fix <list>` disabled the three again.

The owner then also disabled `com.xiaomi.mitv.updateservice` (21 November). On 26 December, 35 days
later, `tools/check.py` reported nothing drifted: all 34 packages, the updater included, were still
off and Home had not moved.

Turning the updater off is that owner's choice, not a recommendation for this model's list: it holds
`RECOVERY`, `REBOOT`, `INSTALL_PACKAGES` and `DELETE_PACKAGES`, the same system grants as the
firmware upgrader `com.mitv.upgrader`, which stayed on. Settings' *System update* opens
`com.google.android.gms/.update.SystemUpdatePanoActivity`. Whether firmware updates still arrive
with the app updater off was not tested; the
[`xiaomi-mitv-afmu1`](../../examples/xiaomi-mitv-afmu1/) list treats the same package as the firmware
updater on that stick. Apps from Google Play keep updating through Play.

### On by itself at 05:00

PatchWall's update stamp, 05:00:34, falls right after a timer this TV keeps. `dumpsys alarm` shows
`com.mediatek.tv.agent` with a waking alarm, `mtk.intent.rtctimer.set.bgm`: two wakes in the two
days since the last boot, the latest at 05:00:01 on 26 December with the screen staying off. The
owner has also found the TV on at night. `persist.sys.boot.reason.history` holds a start stamped 2026-12-21
05:00:14, which fits the same timer starting the TV from a full power-off, screen included. The log
of that night was gone, so this is a match of times, not a trace. `com.mediatek.tv.agent` is a
persistent platform package and was left alone.

## Limits

This is one short setup session and a next-day owner report, with one package-persistence reboot
check. It does not establish long-term stability, every HDMI/tuner path, a successful auto-Home
boot, or behavior on another firmware or remote. The list in
[`examples/xiaomi-mitv-mosr1/`](../../examples/xiaomi-mitv-mosr1/debloat.txt) is a later build's
seven-day set of six packages, so it says nothing about the Xiaomi packages, PatchWall or the key
helper this page describes; as [CONTRIBUTING.md](../../CONTRIBUTING.md) asks, a list for this
build's packages still waits on several days of ordinary use.
The `.4499` section is one unit and one return of PatchWall, and 35 days without another once the
updater was off; it does not show how often the updater brings packages back on other sets.

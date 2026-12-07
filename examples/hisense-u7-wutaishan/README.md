# Hisense U7 (55U7SG, wutaishan)

Google TV on Android 14, US. The lists are `debloat.txt` and `debloat-keep-airplay.txt`. This page covers
connecting, the remote and the launcher settings. New to this set? Start with the quick path.

## Quick path

The short version for a U7 or U7SG on this firmware (`wutaishan`; `ro.vt.product.model` 65U75SUA on the two
65U7SG units), in the order that worked. Four units are written up below; each step names the section with the
detail.

1. **Connect over Wireless debugging.** Port 5555 is closed. Pair with the code, connect to the port on the main
   Wireless debugging screen and point the tools at it ([Connecting](#connecting), `tools/native-adb.md`). The port
   changes at every restart.
2. **Check it is this firmware.** `tools/venv/bin/python -I tools/tv.py --probe` should report `wutaishan` and
   Android 14. The four units here ran build `UKN6.251123.001.049`.
3. **Choose where you want to end up.**

   | You want | Do | Home | Native AirPlay |
   |---|---|---|---|
   | Google TV's home, minus the Hisense tab and the trackers | step 4 only | Google TV | stays |
   | The launcher, and AirPlay if your unit keeps it | steps 4 to 7 | the launcher | stayed on 3 of 4 units |

   `debloat.txt` is the first unit's shorter list, written for the launcher. `debloat-keep-airplay.txt` is the
   longer one that leaves `setupwraith` and Google TV's home alone, and it is the one to start from either way.
   It keeps AirPlay, Cast, Assistant, DLNA, the streaming apps, firmware updates, Live TV and the inputs; its header
   says which packages those are.
4. **Apply `debloat-keep-airplay.txt` one batch at a time** (comment out the later batches), restarting after each
   and checking AirPlay, Cast, an HDMI input and the remote. If the Hisense tab is still drawn afterwards, clear
   Google TV home's data (`pm clear com.google.android.apps.tv.launcherx`). Stop here for the first row of the
   table.
5. **Forget the Wi-Fi network and join it again** before anything touches `setupwraith`: it owned the saved network
   on every unit that checked. `dumpsys wifi | grep -o 'cname=[^ ]*'` has to show `android.uid.system:1000`.
6. **Install the launcher**, then disable `setupwraith`: uncomment the last line of `debloat-keep-airplay.txt` and
   apply the list again. With no JDK on the computer, `tools/docker-build.sh` builds the launcher and
   `SKIP_BUILD=1 launcher/build-and-install.sh` installs it. Push `config.json` with
   `tools/theme.sh examples/hisense-u7-wutaishan`.
7. **Check AirPlay from an Apple device.** If your unit is the one in four that stops advertising, either go back
   (`tools/restore.sh` with the Undo line of the list) or use an AirPlay receiver app.
8. **Bring the remote's app buttons back.** Install with both key helpers on, and add `"key_filter": true` and
   your own `app_keys` to `config.json` before pushing it
   ([Remote buttons on the fourth unit](#remote-buttons-key-helpers-not-the-log-reader)). Held volume then moves one
   step per press; that is the trade. To keep the ramp instead, leave `config.json` as it is and skip the helpers:
   the app buttons other than Netflix stay dead.
9. **Switch Wireless debugging off** when you are done, and check the port with `tools/adb-closed.py`.

The same path as commands, with `TV_HOST` and `TV_ADB_BINARY` exported:

```bash
adb pair <tv ip>:<pairing port>                # 1, code from "Pair device with pairing code"
adb connect <tv ip>:<port>                     # the port on the main Wireless debugging screen
export TV_ADB_BINARY="$(command -v adb)" TV_HOST=<tv ip>:<port>
tools/venv/bin/python -I tools/tv.py --probe   # 2
tools/disable.sh examples/hisense-u7-wutaishan/debloat-keep-airplay.txt   # 4, once per batch
tools/docker-build.sh                          # 6, or build natively and drop SKIP_BUILD
INPUT_KEY_SERVICE=1 HOME_KEY_SERVICE=1 SKIP_BUILD=1 launcher/build-and-install.sh   # 6 and 8
tools/disable.sh examples/hisense-u7-wutaishan/debloat-keep-airplay.txt   # 6, with the last line uncommented
tools/theme.sh examples/hisense-u7-wutaishan   # 6 and 8
tools/adb-closed.py <tv ip> <port>             # 9, after the toggle is off
```

What to expect afterwards:

- Netflix, Input and the custom app button work with no helper. The other app buttons need step 8.
- The gear only works on Home. Inside an app Android takes it before any helper sees it.
- AirPlay and Cast take a while to come up after a restart.
- Apps you left a minute ago start from cold: the firmware kills background apps
  ([Also learned on this unit](#also-learned-on-this-unit)).
- Settings > Apps > Add more apps drops back to Home with Google TV's home disabled. Use the Play Store's tile.
- A theme push replaces the launcher settings changed on the TV (columns, dock opacity and the like), so keep
  yours in `config.json`.
- Leave `com.vt.tv.smartsense*` and `com.vt.tv.aiot*` enabled (Recovery on a related board), and Bluetooth on (the
  remote is Bluetooth).

## Connecting

USB debugging doesn't open port 5555 on this set. Use Wireless debugging: pair once with the code from
Pair device with pairing code, then connect to the port on the main Wireless debugging screen (`tools/native-adb.md`).
It turns itself off on every reboot or Wi-Fi drop and comes back on a new port.

## Remote (SmartRC, Bluetooth)

- Input sends `KEY_F14`. Hisense's own switcher (`com.vt.tv.input`) handles it, no helper needed. `config.json` sets
  `handle_view_inputs` to `false` so the TV doesn't ask which app to open.
- Gear sends scancode 598 (`0x256`) and no keycode. To use it, put 598 in `settings_key_scancodes` in
  `launcher/app/src/main/res/values/config.xml` and install with `HOME_KEY_SERVICE=1`. A theme can't set scancodes.
- Volume stops repeating while a key helper filters keys, same as hengshan. I kept the ramp, so `config.json` sets
  `key_filter` to `false`. The gear does nothing. The Settings button on Home opens the same panel.
- Mic is hold-to-talk, same as stock.

## Launcher settings

`config.json` hides the tiles the top bar already covers (Live TV, TV Settings) and two Hisense apps (MyMusic and the
USB media center). It also points the Inputs menu at the Live TV app. Push it with
`TV_HOST=<tv ip> tools/theme.sh examples/hisense-u7-wutaishan`.

Google's screensaver (`dreamx`) keeps working with launcherx disabled.

## Second unit: Hisense 65U88QG

A Hisense 65U88QG (`SmartTV 4K FFM`, `wutaishan`, Google TV 14, build `UKN6.251123.001.049`) got this list
unchanged over ADB on 2026-11-21: four batches with a screenshot between them, then three reboots. The disabled
list was identical after each reboot. It is a one-session report, not lived with for several days yet. Already
disabled at the factory on this unit: `com.google.android.partnersetup`, `com.google.android.feedback`,
`com.google.android.syncadapters.calendar` and `net.vidaatv.hisense.android.tv`.

Checked by the owner afterwards: Home after reboots, Live TV and HDMI 1 and 2 from the Inputs menu, Chromecast from
a phone, AirPlay, Gemini, YouTube and Netflix. At power-on the set opens `FallbackHome` and then the launcher.

What differed from the U7:

- **AirPlay kept working.** With `setupwraith` disabled, the set still advertised `_airplay._tcp` on the LAN and the
  owner played to it from an Apple device. On the U7 it stopped advertising. Same build, so the difference is not
  explained here; a third unit would tell which is usual.
- **Port 5555 was open** at the start (`service.adb.tcp.port` 5555, not persistent). After a reboot it was closed and
  the rest of the session ran over Wireless debugging. It came back on a new connect port once while the toggle
  stayed on, so re-read `adb mdns services` when a connection goes offline.
- **`setupwraith` owned the saved Wi-Fi network** here too. Re-selecting it in Settings was not enough (`cname` still
  `setupwraith`); it had to be forgotten and joined again with the password, after which
  `cname=android.uid.system:1000` and disabling the wizard left Wi-Fi up.

### Remote buttons

Read from `WindowManager: interceptKeyTq` lines in `logcat` while the owner pressed each button. "Dead" is with
`launcherx` disabled and no key helper:

| Button | keycode | scancode | Without a helper |
|---|---|---|---|
| Netflix | 265 | 470 | works (`NETFLIX_KEY_START`) |
| YouTube | 190 | 469 | dead |
| Prime Video | 1503 | 468 | dead |
| Disney+ | 1562 | 418 | dead |
| Tubi | 1561 | 419 | dead |
| Gear | 83 | 598 | dead |
| Profile | 288 | 600 | dead |
| Live TV | 172 | 362 | dead |
| Input | 1594 | 184 | works (`com.vt.tv.input`) |
| Custom app button | 1554 | 420 | works (Hisense's handler opens the assigned app) |

The firmware sends the dead ones to `launcherx` or `com.vt.tv.smartsense`. To bring them back, put one `app_keys`
entry per button in `launcher/app/src/main/res/values/config.xml` and install with `INPUT_KEY_SERVICE=1` (Android
drops the helper on every reinstall, so pass it each time). The owner's mapping:

```xml
<string-array name="app_keys" translatable="false">
    <item>190:com.google.android.youtube.tv</item>              <!-- YouTube -->
    <item>1503:com.amazon.amazonvideo.livingroom</item>         <!-- Prime Video -->
    <item>1562:com.disney.disneyplus</item>                     <!-- Disney+ -->
    <item>1561:com.google.android.youtube.tvmusic</item>        <!-- Tubi button, repurposed -->
    <item>83:settings</item>                                    <!-- gear -->
    <item>288:screensaver</item>                                <!-- profile, repurposed -->
    <item>scan:362:input:com.vt.source.external/.hdmi.HdmiTvInputService/HW2</item> <!-- Live TV -> HDMI 1 -->
</string-array>
```

Netflix, Input and the custom app button need no entry. Injected keys never reach the helper, so test with the real
remote.

Volume: with the helper bound, held volume moved one step per press (the trade in the
[key-repeat note](../../docs/devices/tcl-55p71b-g09-key-repeat.md)). `consume_volume_keys` did not help.
`volume_pauses_filter` did in part: tap once, then hold within 4 s and it ramps; a cold hold is one step. The owner
kept that. No soundbar was connected, so CEC volume is untested.

Not tested: a several-day run, CEC and an eARC soundbar, HDMI 3, AV.

## Third unit: Hisense 65U7SG (65U75SUA)

A Hisense 65U7SG (`ro.vt.product.model` 65U75SUA, `SmartTV 4K FFM`, `wutaishan`, Google TV 14, build
`UKN6.251123.001.049`, US) was debloated on 2026-10-28, a day before this list landed, with a list started from
hengshan's. The owner has used it daily since, through standby overnight, restarts from Settings and an unplug on
2026-11-26. Nothing was disabled at the factory on this unit.

What differed from the U7 and the 65U88QG:

- **AirPlay kept working**, as on the 65U88QG. The owner played to it from an iPhone after `setupwraith` was
  disabled, and after the unplug four weeks later the set still advertised `_airplay._tcp` (`manufacturer=HVCL`).
  Two of three units kept it.
- **Google TV's home stayed enabled.** `launcherx` stays behind the launcher with a theme that sets `"key_filter":
  false` and `"stock_home_redirect": "com.google.android.apps.tv.launcherx"`, installed with `HOME_KEY_SERVICE=1`.
  The gear opens Google TV's quick settings panel and held volume ramps. `cmd package set-home-activity` printed
  `Success` but Home stayed on launcherx, so the order that worked was: install with launcherx disabled (the default),
  push the theme, then `pm enable --user 0 com.google.android.apps.tv.launcherx`.
- **That costs a step after a real restart.** Hisense's HiPerf (`VtInterceptApp` in `services.jar`) refuses to start
  third-party processes for services and broadcasts while launcherx is in front:

  ```
  HiPerf  : [VtInterceptApp] intercept 3rd app.processName: com.gathin.tvhome(service) before boot_completed, topPkgName: com.google.android.apps.tv.launcherx
  ```

  After a restart or a power cut the Home helper sits under "Binding services" in `dumpsys accessibility` and Home
  stays on Google TV. HiPerf's allow-list (`settings put global allowed_self_launch_3rd_packages`) did not help, and
  on Android 14 the shell cannot disable launcherx's `HomeActivity` on its own. Opening the launcher once from Google
  TV's app row works, because HiPerf does not block activities, and Home then redirects until the next restart. The
  power button is standby here (uptime keeps counting), and standby never undid it, 12 hours overnight included. If
  the set restarts often, disable launcherx as this list does.
- **More is off than on the U7**, with no problems in four weeks: `com.vt.factory`, `tv.mopa.ginga` and `tv.mopa.tias`
  (all three under "Leave enabled" in `debloat.txt`), `com.vt.tv.calmanconnector`, `com.vt.tv.mediacenter`,
  `com.vt.tv.singlelisten`, Miracast (`com.vt.tv.mobiledeviceconnectiontips`), `com.android.printspooler`,
  `com.android.providers.calendar` and `com.android.providers.contacts`. `com.vt.tv.ai_sense` and
  `com.vt.udpserver` stayed on.
- **The owner also turned off** YouTube Music, Play Games, Instagram, the official YouTube app and Chromecast built-in
  (`com.google.android.apps.mediashell`). With mediashell off, a phone's Cast button no longer finds the TV. AirPlay
  and YouTube clients linked with a TV code still work.

As on the 65U88QG, the saved Wi-Fi network had to be forgotten and joined again before `setupwraith` could go.
Switch Wireless and USB debugging off when you are done.

Not tested: CEC, a soundbar, USB storage.

## Fourth unit: Hisense 65U7SG (65U75SUA)

A second 65U7SG (`ro.vt.product.model` 65U75SUA, `wutaishan`, Google TV 14, build `UKN6.251123.001.049`, US)
followed the quick path above on 2026-12-05. It is a three-day report, not lived with for a week yet: the list,
the key helpers and the button mapping were still as left on 2026-12-07.

After a restart at the end of the session: all 24 packages of `debloat-keep-airplay.txt` plus `setupwraith` and
launcherx were still disabled, Home was the launcher, Wi-Fi rejoined by itself and AirPlay came up again
(`airplay_sys` listening on TCP 7000).

What differed from the other three:

- **`debloat-keep-airplay.txt` went on first**, in its four batches with Google TV's home kept, and the Hisense tab
  went once launcherx's data was cleared. The launcher came second, with `setupwraith` and launcherx disabled.
- **AirPlay kept working** with `setupwraith` disabled, after the Wi-Fi network was forgotten and joined again.
  That makes three units of four.
- **The Live TV button logged keycode 297 here.** 172 (scancode 362), which the 65U88QG's table has as Live TV, is
  the Recent Apps button on this remote.
- **The launcher was built in Docker** (`tools/docker-build.sh`): the computer had no JDK.

### Remote buttons: key helpers, not the log reader

With launcherx disabled the app buttons are dead, as on the 65U88QG. Two ways bring them back, and only one held
on this board.

**The log reader was tried first.** [Remote buttons](https://github.com/Abner97/remote-buttons) (listed in
[SHOWCASE.md](../../SHOWCASE.md)) reads the window manager's key lines and filters no keys, so held volume keeps
ramping. Two things stopped it here:

- On Android 14 every start of its `logcat` needs a one-time "Allow access to all device logs" on the TV.
- Something on the firmware kills it, and the Live TV player (`com.vt.tv.tvcenter`) in the same second, about a
  minute after an HDMI input is left. That cancels the Allow. Both processes logged `WIN DEATH` and "has died", and
  `dumpsys activity exit-info` gives the same reason for both:

  ```
  reason=2 (SIGNALED) status=9
  ```

  Neither ActivityManager nor lmkd logged a "Killing" line, so the logs don't name the sender. It reached an app
  uid and uid 1000 at once, so it runs as root or inside the system server. `vendor.vt.ham@1.0-service` was the
  first suspect; Hisense's own app-killing rules in `services.jar` (under "Also learned", below) are the other,
  and neither is confirmed. The deviceidle whitelist did not keep the add-on alive, and nothing short of root would.

So every HDMI session ended with dead buttons until the owner allowed the log again.

**The launcher's key helpers are what stayed.** The killer leaves the launcher alone and nothing prompts. The owner
accepted the known cost: held volume moves one step per press.

- Both helpers have to be on (`INPUT_KEY_SERVICE=1 HOME_KEY_SERVICE=1 launcher/build-and-install.sh`), so that
  `enabled_accessibility_services` lists `com.gathin.tvhome/.HomeKeyService` and
  `com.gathin.tvhome/.InputKeyService`. `HomeKeyService` alone never turned on Android's key filter here
  (`dumpsys input` kept `InputFilterEnabled: false`); adding `InputKeyService` did. Why is not known.
- **It held through a restart**: both helpers were bound again with `InputFilterEnabled: true`, and nothing
  prompted.
- The owner's mapping, added to `config.json`:

  ```json
  "key_filter": true,
  "settings_key_panel": true,
  "settings_key_keycodes": [83],
  "app_keys": [
    "297:input:com.vt.source.external/.hdmi.HdmiTvInputService/HW4",
    "172:com.vt.tv.tvcenter",
    "190:com.google.android.youtube.tv",
    "1503:com.crunchyroll.crunchyroid",
    "1562:com.hulu.livingroomplus",
    "1593:com.wbd.stream",
    "284:home"
  ]
  ```

  297 is the Live TV button on this remote, sent to HDMI 3 (`HW4`; `tools/tv.py 'dumpsys tv_input'` lists the
  others: `HW2` is HDMI 1, and the firmware's own `current_source` setting counts one higher, 3 for HDMI 1 and 5
  for HDMI 3). 172 is the Recent Apps button, given to the Live TV app here. 1503 is the Prime Video button; 1562
  and 1593 are app buttons too, all three given to other apps. 284 is Apps. The codes were read from
  `interceptKeyTi ... action=0` lines.
- **The gear (83, `KEYCODE_NOTIFICATION`) opens the quick settings panel on Home only.** Inside an app the system
  takes it for its own notification panel before the accessibility filter, with either helper.
- **Don't run the log reader and the helpers together**: both would answer the same press. Going from one to the
  other, turn the add-on's accessibility service off, `pm disable-user` it, and put `persist.log.tag.WindowManager`
  and the deviceidle whitelist back.

Read your own keycodes with `logcat -s WindowManager:D` while pressing each button. Injected keys don't count.

### Also learned on this unit

- **No PS button from the TV remote.** Sony's remote sends it over Bluetooth, and the only CEC Root Menu the TV
  sends comes from Home, which Android keeps. Use the controller, the PS App, Sony's Media Remote or a universal
  remote that pairs with the console.
- **A Bluetooth toggle add-on is no use here.** Android 13 and later stop an app from switching Bluetooth, and with
  Bluetooth off the remote is gone.
- **A remote that seemed frozen was its Bluetooth link dropping.** Reseating the batteries brought it back.
- **With a soundbar on ARC** (absolute volume), Google TV's volume bar shows no number.
- **Settings > Apps > Add more apps drops back to Home.** It sends a link pinned to Google TV's home
  (`com.google.android.apps.tv.launcherx`), which is disabled, so nothing answers it and TV Settings closes. The
  Play Store itself is untouched: open it from its tile on Home.
- **Background apps are killed about a minute after you leave them**, so Netflix, YouTube and Spotify usually
  start cold. `dumpsys activity exit-info <package>` shows `SIGNALED`, status 9, for all of them at the same second.
  Hisense's code in `services.jar` (`com.android.server.am.Vt*`) reads its rules from `/vendor/etc/vt_perf.json`,
  which is read-only: it kills cached apps on an app switch when memory is short, and caps cached processes at 16.
  Which rule fires here is not confirmed, and the shell cannot change the file. To leave it more room the owner
  disabled Google's text-to-speech (`com.google.android.tts`, about 145 MB); voice search still worked. Whether
  that cut the kills is not known yet.
- **Netflix plays its opening animation twice** on a cold start. One tile press is one start in the log, so it is
  Netflix's own, not the launcher or the list.
- **The TV hides activity starts in `logcat`** (`persist.log.tag` is `E`). `setprop log.tag.ActivityTaskManager I`
  shows them until the next restart; set it back to empty afterwards.

Not tested: a week's run, antenna TV after batch 4, USB storage.

# TCL 55C765X1 (Google TV, Android 14)

TCL 55C765X1, device `G08`, model "Smart TV Pro", product `G08_4K_GB`, firmware `UTT2.250416.001 AU02`,
MediaTek `tcl9618`, about 2.4 GB RAM. The same board and firmware build as examples/tcl-55c745 and
examples/tcl-q7c-google-tv; the list here is a more conservative one, for a household that keeps the
mainstream apps (YouTube, Netflix, AirPlay, Chromecast, Miracast, Play Games). Set up on Ethernet. Both halves
work on this set: the debloat list and the Clean Your TV launcher as Home.

| File | What it is |
|---|---|
| `debloat.txt` | The 25 app packages disabled, grouped and commented (plus the stock launcher and setup wizard), with the optional ones commented out |
| `config.json` | Stock dock (Netflix, YouTube, YouTube Music), hidden tiles, the Live TV app, the gear key and the YouTube and Netflix buttons; push it with `tools/theme.sh` |

**How much testing is behind it:** one set, 29 November 2026, one afternoon of use. Applied with
`tools/disable.sh` in six batches with a screenshot and a Home check after each, then rebooted twice: once after
the debloat and once after the launcher. Both times every package stayed disabled and Home came back (the
second time on `com.gathin.tvhome`, with both key helpers bound). HDMI 1, Live TV, the Source key QuickPanel,
the launcher's Inputs menu, AirPlay, YouTube, Netflix, volume, a game controller and every remote button below
were checked with the real remote. This is not weeks of use.

## Opening ADB on Ethernet

Wireless debugging cannot be switched on while the set is on Ethernet: Android only offers it on Wi-Fi. It is
not needed. Developer options > USB debugging on its own opens port 5555 on this set, reachable over the
Ethernet address. Close it the same way when you are done: USB debugging off, revoke the authorisations, reboot,
and `tools/adb-closed.py <tv ip>` must report 5555 closed.

## Install

```bash
TV_HOST=<tv-ip> tools/disable.sh examples/tcl-55c765/debloat.txt
HOME_KEY_SERVICE=1 INPUT_KEY_SERVICE=1 TV_HOST=<tv-ip> launcher/build-and-install.sh
TV_HOST=<tv-ip> tools/theme.sh examples/tcl-55c765
```

`disable.sh` skips launcherx on the first run (its Home guard); `build-and-install.sh` starts the new launcher,
confirms it as Home and only then disables launcherx. On this set the saved Wi-Fi belonged to
`android.uid.system`, so `disable.sh` let setupwraith go without `FORCE_SETUPWRAITH`. Run
`tools/tv.py "dumpsys wifi | grep -o 'cname=[^ ]*'"` on your own set first: if the network belongs to
setupwraith, forget it and join it again in Settings before you disable the wizard.

`HOME_KEY_SERVICE=1` makes the gear button open Settings (`settings_key_keycodes` 83) and
`INPUT_KEY_SERVICE=1` handles the app buttons (`app_keys`). `build-and-install.sh` needs JDK 17 and an Android
SDK with platform 34 and build-tools 34.0.0.

## Undo everything

```bash
TV_HOST=<tv-ip> tools/restore.sh examples/tcl-55c765/debloat.txt com.google.android.apps.tv.launcherx
TV_HOST=<tv-ip> tools/theme.sh --reset
```

## Optional, and what not to touch

- **Can go if you don't use them**, tested off on this set through two reboots: `com.tcl.t_solo` (Bluetooth
  "listen alone") and `com.tcl.ui_mediaCenter` (the purple "Media Player" in the Source panel, for USB and
  DLNA). They are commented out in `debloat.txt`; uncomment them before you apply the list. The four streaming
  apps there (Google TV storefront, Prime Video, Rakuten TV, YouTube TV) are the same: off on this set, your
  choice on yours.
- **Do not disable `com.tcl.tv`**, even without a TV subscription. It is the only handler for the HDMI and
  channel intents (`com.tcl.player.TVActivity`), so the Inputs menu and the HDMI rows stop working without it.
  Hide its tile instead: add it to `hidden_apps` in your `config.json`.
- **Keep `com.mediatek.backgrounddetection`** (deep standby aborts without it, #4499) and `com.tcl.suspension`,
  `com.tcl.interactive` and `com.tcl.ttvs` (the Source key QuickPanel), as on examples/tcl-55c745.

## Remote buttons

Every button on this remote arrives as scancode 240 and is told apart by its keycode, so `app_keys` takes the
keycode. Read from `logcat` (`InputReader`) with the real remote:

| Button | keyCode | With the stock apps disabled |
|---|---|---|
| Gear | 83 | Opens the launcher's Settings with `settings_key_keycodes` [83] |
| YouTube | 190 | YouTube, with `app_keys` `190:` |
| Netflix | 4062 | Netflix, with `app_keys` `4062:` |
| TV icon | 4001 | Nothing |
| Prime Video | 4099 | Nothing (Prime Video disabled) |
| TCL Channel | 4020 | Nothing (it opened `com.tcl.waterfall.overseas`) |
| TCL Home | 4137 | Nothing (it opened `com.tcl.dashboard`) |
| Web | 4159 | Opens `com.tcl.partnercustomizer`, which sends you to the Play Store to install a browser |
| LIST | 174 | Nothing |
| Info | 165 | Nothing |

Any of these can open an app of your choice with an `app_keys` entry `"<keyCode>:<package>"`, and the Web button
can be switched off with `"4159:ignore"`; both were tested on this set.

## Accounts page

With launcherx disabled, Settings > Accounts & profiles comes up empty (docs/TROUBLESHOOTING.md). The stock
Settings page for accounts still works (list, add, remove) when it is opened directly. Two ways to reach it,
both tested here:

- A long press of the gear button: add `"hold:83:action:android.settings.USER_SETTINGS"` to `app_keys`.
- A tile: add `"com.android.tv.settings=android.settings.USER_SETTINGS"` to `launch_actions`, and an
  `app_labels` entry such as `"com.android.tv.settings=Accounts"`.

Switching Google TV profiles does not work without launcherx.

## Known limit: Google Assistant

With launcherx disabled the Assistant hears the request, then answers every one ("play a song", "open an app",
"what's the weather") with "Google Assistant is having trouble processing your request". `logcat` shows each
request failing within about 100 ms:

```text
katniss_interactor_AppClientOpHandler: Executing ClientOp: provider.OPEN
action_queue.cc:447 Failed to execute provider.OPEN with status: UNKNOWN_ERROR
```

and `katniss_search_PackageCache` reports launcherx `enabled=false`. This is the "Voice search ... having
trouble processing your request" entry in docs/TROUBLESHOOTING.md; on this set opening apps by voice fails as
well. The only fix is to keep launcherx enabled, and with it the Google TV home. This set went without voice
control.

# TCL 75T7 (G08, Google TV, Android 14), US firmware

TCL 75" T7 Series 4K 144Hz QLED (`75T7`), device `G08`, model "Smart TV Pro", product `G08_4K_US`, firmware
`UTT2.250416.001 AU16`, MediaTek `tcl9618` / `mt5896`, about 2.4 GB RAM. The same G08 board as the C755, QM6K
and 85RM7L lists, on the US build.

| File | What it is |
|---|---|
| `debloat.txt` | The 37 packages that were disabled, grouped and commented |

**How much testing is behind it:** one set, 20-21 October 2026. The first 35 packages were disabled and survived
a reboot; the stock launcher and the setup wizard were disabled afterwards for a custom launcher and have not been
through a reboot yet. It was done by hand with `pm disable-user`, not with `tools/disable.sh`, so the Apply and
Undo lines in the list header are the repo's standard ones, not something run on this set.

## What is different from the other G08 lists

- **US streaming preloads** (Disney+, Hulu, Tubi, Max, Prime Video, YouTube TV, Google TV, Play Games) are on
  the set and are off here by choice. Comment them out if you use them.
- **`com.tcl.dashboard`, `com.tcl.hearaid` and `com.tcl.t_solo`** are disabled here; the C755 list keeps them.
  No problem was noticed in light use (Home, YouTube, Netflix and other apps opening), but HDMI inputs, Live TV,
  voice, casting, TCL's wireless speakers and the hearing helper were not specifically retested afterwards.
  `com.tcl.channelplus` (the TCL Live FAST input) was disabled, so check that Live TV still opens for you.
- **Left alone:** `com.tcl.ttvs`, `com.tcl.partnercustomizer`, `com.tcl.interactive`, `com.tcl.smartlink.core`.
  The C755 list disables some of them; they were not tried on this set.

## Notes for this set

- The saved Wi-Fi network belongs to `com.google.android.tungsten.setupwraith` (`dumpsys wifi | grep cname`).
  Forget the network and join it again in Settings before disabling the wizard, or it disappears with it and ADB
  goes with it.
- Disabling just the wizard's `RecoveryActivity` is refused: `Shell cannot change component state`. With
  launcherx off and the wizard still on, Home falls to `setupwraith/.RecoveryActivity`.
- Wireless debugging switches itself off on every reboot and comes back on a new port: note the port from
  Developer options each time.
- The setup wizard, launcherx and the Ambient screensaver (`dreamx`, left enabled here) are the ones to look at
  first if Home or the screensaver misbehaves after a system update.

## Second unit: TCL 55Q77K

TCL 55Q77K, 55", model "Smart TV Pro", product `G08_4K_US`, client type `TCL-NA-MT9653-S1` (MediaTek MT9653),
the same firmware `UTT2.250416.001 AU16`. On the Ethernet port, TV speakers, nothing in USB. Set up on
23 October 2026: this list without the AirPlay packages, the TCL browser and the streaming apps (kept by that
owner), then launcherx and the setup wizard for a custom launcher. All of it came through a reboot the same day.

- **The setup wizard's saved Wi-Fi on an Ethernet set.** Four saved networks belonged to
  `com.google.android.tungsten.setupwraith` (`dumpsys wifi | grep cname`), though the set was on Ethernet.
  Disabling the wizard deleted them, as Android does, and nothing else: the address on `eth0` and ADB stayed. Join
  Wi-Fi again in Settings if the set ever goes back to it; a network saved there belongs to Settings and stays.
- **Apps only mode** (Settings > Accounts & Sign In > the account) lives in launcherx. With launcherx disabled the
  switch is gone; enable launcherx, change it, disable launcherx again. Google TV takes Home back the moment
  launcherx is enabled, `set-home-activity` or not, so make the new launcher Home again afterwards and check
  `mFocusedApp`.
- **Network debugging** on port 5555 came back on its own after the reboot on this unit.

### The remote's buttons with launcherx disabled

The remote is `BT_RC923A_B1` over Bluetooth (vendor `0x0417`, product `0x0304`). Its key layout has no entry for
the app buttons, so the kernel reports `KEY_UNKNOWN` (scancode 240) and TCL's input layer maps the HID usage
(`MSC_SCAN` in `getevent -lt`) to a keycode; `logcat` shows each as a `TIDD:` line.

| Button | HID usage | Keycode | With launcherx disabled |
| --- | --- | --- | --- |
| Settings | `0x000c0055` | `NOTIFICATION` (83) | reaches the focused window; the launcher's `settings_key_keycodes` answers it on Home |
| Netflix | `0x000c0051` | 4062 | reaches the focused window, nothing opens |
| Prime Video | `0x000c005f` | 4099 | reaches the focused window, nothing opens |
| YouTube | `0x000c0057` | `BUTTON_3` (190) | a global key: Android sends it to launcherx's `GlobalKeyListener_Receiver`, no window sees it |
| Apple TV | `0x000c0086` | 4160 | reaches the focused window, nothing opens |
| TCL tv+ | `0x000c0150` | 4184 | TCL's `TclShortCutKeyManager` starts `tcl://com.tcl.tvplus`, which fails with TCL TV+ disabled |
| Disney+ | `0x000c004d` | 4141 | still opens: TCL starts it itself (codes from the sixth unit) |

Input, Back, Home, the Assistant button and volume work as before. `dumpsys window policy` lists the global keys
that go to launcherx on this build: `GUIDE`, `BUTTON_3`, `PROFILE_SWITCH`, `FEATURED_APP_1` and `MACRO_1`.

Since four of the buttons reach the focused window, a Home screen can answer them while it is on screen without
any accessibility helper; inside another app they go to that app. YouTube needs a key-filtering helper
(`InputKeyService` with `app_keys` `190:com.google.android.youtube.tv`), and with only that helper bound a held
volume button stepped once per press here too, with TV speakers and no soundbar
([TROUBLESHOOTING](../../docs/TROUBLESHOOTING.md#a-key-helper-is-bound-and-a-held-remote-button-stopped-repeating)).
That owner kept the volume ramp and went without the YouTube button.
## Third unit: TCL 55Q77K on Wi-Fi

TCL 55Q77K, model "Smart TV Pro", the same firmware `UTT2.250416.001 AU16`, on Wi-Fi. Set up on 25 October 2026
with this list less the streaming apps, AirPlay and Alexa (kept by that owner), then the setup wizard and
launcherx for the reference launcher. All of it came through a reboot the same day.

- **A wizard-owned network that Settings does not list.** After forgetting and joining the current network again
  in Settings, `tools/disable.sh` still skipped the wizard: an older network saved during first setup also
  belonged to it, and Settings > Network & Internet lists only networks in range, so it could not be forgotten
  there. `tools/tv.py 'cmd wifi list-networks'` shows every saved network with its id;
  `tools/tv.py 'cmd wifi forget-network <id>'` removed the stale one, the current network stayed connected, and
  `tools/disable.sh` then disabled the wizard without `FORCE_SETUPWRAITH`.
- **Power-on** lands on the new Home (`logcat -b events -d | grep wm_set_resumed_activity`); the firmware does
  not open Live TV by itself, so neither `power_on_home` nor `boot_to_live_tv` is needed.
- **Every app button back with one helper.** With `INPUT_KEY_SERVICE=1` and these `app_keys`, Netflix, YouTube,
  Prime Video, Apple TV and the Settings button opened their targets again, pressed on the real remote. TCL TV+ is disabled by this list, so its button (4184) can open any other app;
  `83:settings` answers the Settings button through the same helper, without `HOME_KEY_SERVICE`. Disney+ needs
  no entry: TCL still opens it itself.

  ```xml
  <string-array name="app_keys" translatable="false">
      <item>4062:com.netflix.ninja</item>
      <item>190:com.google.android.youtube.tv</item>
      <item>4099:com.amazon.amazonvideo.livingroom</item>
      <item>4160:com.apple.atve.androidtv.appletv</item>
      <!-- the TCL TV+ button, free once TCL TV+ is disabled: 4184:<package of your choice> -->
      <item>83:settings</item>
  </string-array>
  ```

  The held-volume trade described above applies to this helper; it was not measured on this unit.

## Fourth unit: Cast and the freezer

Another `G08_4K_US` set on `UTT2.250416.001 AU16`, in Google TV basic mode with no account, launcherx and the setup
wizard disabled for a custom Home app. Seen 22 and 23 October 2026.

- **Cast froze.** With launcherx off, `com.google.android.apps.mediashell` sat in the cached state and Android 14's
  freezer stopped it every few minutes (`isFrozen=true`, `curProcState=19`, and `ActivityManager: freezing <pid>
  com.google.android.apps.mediashell` in `logcat`). Phones found the TV slowly or not at all, and once its 8009
  connections sat in `CLOSE_WAIT`. Having the Home app bind `.CastReceiverService` (action
  `com.google.cast.action.BIND`) kept it at `vis (service)` in `dumpsys activity oom`, and it has not frozen since.
  Details and the caveat in
  [TROUBLESHOOTING](../../docs/TROUBLESHOOTING.md#working-on-the-tv), under "Casting disappears although the Cast
  receiver is still running".
- **Reinstalling the Home app can switch the TV to an input.** While Home restarts, TCL's player `com.tcl.tv` is next
  in the back stack: it resumes, re-tunes its last input (here the AirPlay input) and stays in front.
  `am force-stop com.tcl.tv` before `pm install -r` avoids it.

## Fifth unit: a 98-inch set on AU14

A 98-inch `G08_4K_US` set, model "Smart TV Pro", client type `TCL-NA-MT9653-S1`, firmware `UTT2.250416.001 AU14`
(older than the AU16 above), on Wi-Fi, with a soundbar on HDMI eARC. Its firmware reports `ro.odm.tcl.panel_size`
55, so that property says nothing about the real size. Set up on 13 November 2026 with this list less AirPlay and
Prime Video (kept by the owner), plus `com.tcl.ttvs` and `com.tcl.UpdatePeripheral`, which the owner wanted off
(no firmware or soundbar updates); then launcherx and the setup wizard for the reference launcher. Two days of use,
several reboots.

- **`com.tcl.ttvs` turned off cleanly.** `dumpsys package` shows what it carries: TCL's firmware updater
  (`versionUpdateApp`, the System update screens), BI telemetry, the Samba TV ACR service (`SambaVideoService`),
  T-Cast and Alexa hooks. With it disabled, Home, the Input menu, Live TV, HDMI switching from an app, Settings,
  Cast and AirPlay all kept working. The cost: Settings > System > About > System update needs it, so the TV takes
  no firmware updates until it is enabled again.
- **AirPlay never showed up, and the debloat was not why.** `logcat` repeated
  `FAIRPLAY_CA: ... Failed to call MTTZ_MFI_CopyCertFromTEE()` and `FairplayKey status = false`: the set had no Apple
  AirPlay key installed. Re-enabling every package from this list and rebooting changed nothing. Opening Settings >
  System > AirPlay and HomeKit Settings > Apple AirPlay and HomeKit made `com.tcl.airplay2` download the key from TCL
  and write it into the TEE (SELinux denials on `/dev/tee0` are logged during the write, but it succeeds). The TV
  then advertised `_airplay._tcp`, and the key stayed through reboots with `com.tcl.ttvs` disabled. Details in
  [TROUBLESHOOTING](../../docs/TROUBLESHOOTING.md#working-on-the-tv).
- **Energy Modes > Increased ("Always connected") leaves Low Power Standby on.** `low_power_standby_enabled` stays
  1 and the firmware sets it back to 1 at every boot, so apps lose the network while the TV sleeps
  (`blocked=LOW_POWER_STANDBY` in `dumpsys netpolicy`). Only the system and the shell can write that setting.
## Sixth unit: TCL 55Q77K with Google TV's home kept

TCL 55Q77K, model "Smart TV Pro", product `G08_4K_US`, the same firmware `UTT2.250416.001 AU16`, on Wi-Fi with
the TV speakers, remote `BT_RC923A_B1`, a Google account signed in. Set up on 14 November 2026 with
`tools/disable.sh`: this list without AirPlay (kept by that owner) and with launcherx left enabled, plus Pluto TV
and the Roku app, which this set had in /data/app (commented out in the list). The saved Wi-Fi network belonged to
the setup wizard, so it was forgotten and joined again in Settings before the wizard was disabled, as in the notes
above. Everything came through a reboot the same day, and each button below was pressed on the real remote.
### Why launcherx stayed enabled
With launcherx disabled and the new launcher as Home, the mic showed its listening icon in the corner and nothing
else. The Assistant ends the session a few milliseconds after it starts, and `logcat` has:
```
I/katniss_search_KatnissVoiceInteractionSession: #onHandleAssist
I/katniss_search_KatnissVoiceInteractionSession: AccountIdMissing
```
It looks like a third form of the voice failures in
[TROUBLESHOOTING](../../docs/TROUBLESHOOTING.md#working-on-the-tv) ("Sorry, not available in this profile yet"
and the voice results that never open): the account was signed in, and enabling launcherx again fixed it. The
Settings, Netflix and YouTube buttons did nothing in the same state. What kept all of them:
- launcherx enabled, and `stock_home_redirect` set to `com.google.android.apps.tv.launcherx` in
  `launcher/app/src/main/res/values/config.xml`.
- `launcher/build-and-install.sh` run in `launcher/` with `STOCK_LAUNCHER=none HOME_KEY_SERVICE=1`. The script
  checks that Home resolves to the new launcher, so it was run while launcherx was still disabled, and launcherx
  was enabled afterwards with `pm enable --user 0 com.google.android.apps.tv.launcherx`.
- Home and power-on land on the new launcher. Google TV shows for a moment at boot before the redirect.
- The mic, Netflix, YouTube, Settings and Apple TV buttons then work as on a stock set. Unlike the Philips TA5 in
  [App buttons stopped working after launcherx was re-enabled for the redirect](../../docs/TROUBLESHOOTING.md#app-buttons-stopped-working-after-launcherx-was-re-enabled-for-the-redirect),
  no `appops` step was needed.
- The same helper answers `app_keys` for the buttons whose apps the list disables. These were the owner's
  picks; any package works:
  ```xml
  <item>4099:com.stremio.one</item>          <!-- Prime Video button -->
  <item>4141:com.spotify.tv.android</item>   <!-- Disney+ button, free once Disney+ is disabled -->
  <item>4184:com.cbs.ott</item>              <!-- TCL TV+ button, free once TCL TV+ is disabled -->
  ```
### Held volume with the remapped buttons
The trade the third unit did not measure, measured here with `key_filter` on:
- While the helper filters keys, a held Volume button moves one step and stops.
- `consume_volume_keys` changed nothing: the helper never receives the volume keys on this board, as on the Xiaomi
  MOEU0 and Sony VU3 in
  [TROUBLESHOOTING](../../docs/TROUBLESHOOTING.md#a-key-helper-is-bound-and-a-held-remote-button-stopped-repeating).
- `"volume_pauses_filter": true` in the theme's `config.json`, pushed with `tools/theme.sh`, brings the ramp back
  as tap-then-hold: tap Volume once, then hold it within 4 s. A hold from cold still moves one step. During those
  4 s a remapped button goes to TCL instead and nothing opens; press it again after the pause.
- It is a theme key, so a theme pushed later needs it in its own `config.json` too.
### More remote buttons
Read from `getevent -lt` and the `TIDD:` lines in `logcat`, as for the second unit, with launcherx enabled:
| Button | HID usage | Keycode | Does |
| --- | --- | --- | --- |
| Input | `0x000c0049` | `TV_INPUT` (178) | TCL's input bar along the bottom (`com.tcl.suspension`) |
| ☰ | `0x000c0050` | 4514 | TCL's quick settings panel |
| 123 | `0x000c0052` | 4056 | away from Live TV, TCL shows "This page does not support virtual remote" |
| ⓘ | `0x000c0076` | `INFO` (165) | nothing on Home |
| Channel + / - | `0x000c009c` / `0x000c009d` | `CHANNEL_UP` (166) / `CHANNEL_DOWN` (167) | nothing on Home |
### Privacy settings
- **TCL:** Settings > Privacy > Terms & Privacy (`com.tcl.useragreement`). Unticking "Terms of User Experience
  Improvement Program" and "Share Diagnostics Data" and pressing Agree moves `settings get global tcl_uxp_status`
  from 1 to 0. `com.tcl.ttvs` still starts `BIService`, `UsagestService` and `TrackDataService` after a reboot, so
  whether they send less cannot be seen from the shell. Its `SambaVideoService` (Samba TV ACR) was not running.
- **Google:** Usage & Diagnostics (Settings > Privacy) is a slice from the setup wizard
  (`com.google.android.settings.usage.UsageDiagnosticsPreferenceProvider` in setupwraith), so with the wizard
  disabled OK on it opens nothing. Switch it off before applying the list, or enable setupwraith, change it, and
  apply the list again.

## Seventh unit: TCL 75QM8K in Canada, no key helper

TCL 75" QM8K, model "Smart TV Pro", device `G08`, product `G08_4K_US`, firmware `UTT2.250416.001 AU14` (as on
the fifth unit), Android 14, on Wi-Fi, nothing in USB, audio through a soundbar. Set up on 11 November 2026 with
`tools/disable.sh` in three batches, then launcherx and the setup wizard disabled for the reference launcher with
`launcher/build-and-install.sh`. Seen 11 to 29 November 2026, in daily use with several reboots.

- **What was applied:** this list less Disney+, Prime Video, Play Games and the three AirPlay packages (kept by
  the owner). The Assistant and Chromecast were kept as the list already does. `com.tcl.repairguide`,
  `com.hulu.livingroomplus`, `com.wbd.stream`, `com.google.android.videos` and
  `com.google.android.youtube.tvunplugged` are not on this set; the Canadian streaming apps it had were the
  owner's own installs and were left alone.
- **Setup wizard and Wi-Fi:** as in "Notes for this set". The saved network belonged to setupwraith; forgetting it
  and joining again in Settings was enough here (no stale network as on the third unit). The first
  `launcher/build-and-install.sh` run, made before the wizard was disabled, stopped with Home on
  `setupwraith/.RecoveryActivity` and put launcherx back; after the wizard was disabled, the second run made the
  new launcher Home.
- **Reboots:** the same disabled packages before and after the first reboot, and power-on lands on the new Home,
  as on the third unit. In nearly three weeks nothing came back on by itself.
- **The remote's buttons worked without a key helper.** With launcherx disabled and neither `INPUT_KEY_SERVICE`
  nor `HOME_KEY_SERVICE` used, the app buttons, Input and Settings opened their targets on the real remote, on
  the day and still on 29 November. This differs from the third unit (app buttons back only through the helper)
  and the sixth (buttons did nothing until launcherx was enabled again). The apps behind the app buttons were all
  left enabled here. Voice was not tried. Held volume was not checked: the soundbar's own remote does the volume.
- **Cast from a phone worked** with launcherx disabled and nothing binding the Cast receiver, in normal use over
  these weeks. `mediashell`'s freezer state (fourth unit) was not checked.
- **Live TV and the HDMI inputs** still switch from the Input menu.
- **Wireless debugging after a reboot:** as in the notes, it turns itself off. It also showed "IP address
  unavailable" while the set was on Wi-Fi, until it was switched off and on again. Pairing with a code worked.
- **Private DNS** (`dns.adguard-dns.com`) works on this set; YouTube and the other apps play with it on.

## Eighth unit: TCL 65Q750G with the key helper

TCL 65" Q750G, model "Smart TV Pro", device `G08`, product `G08_4K_US`, firmware `UTT2.250416.001 AU14` (as on
the fifth and seventh units), Android 14, on Wi-Fi. Set up on 5 December 2026 with `tools/disable.sh` in four
batches with a screenshot after each, then launcherx and the setup wizard for the reference launcher. All 26
disabled packages were still disabled after a reboot. One day of use so far.

- **What was applied:** this list less the streaming preloads, AirPlay, the TCL browser,
  `com.google.android.onetimeinitializer` and `com.google.android.syncadapters.calendar` (kept by the owner, as
  were the Assistant, Chromecast, the game bar, the soundbar updater and TCL's firmware updater).
  `com.tcl.repairguide` is not on this set. On top of the list: `com.tcl.smartlink.core` (TCL's silent app
  installer) and the spare webviews `com.tcl.android.webview` and `com.mediatek.support.webview`, which are
  commented out at the end of the extras group until they have more than a day behind them.
  `com.mediatek.backgrounddetection` was left on for deep standby, as the
  [AU Android 14 list](../tcl-g08-au-android14/) explains.
- **Setup wizard and Wi-Fi:** the saved network belonged to setupwraith, as in "Notes for this set".
- **The app buttons needed the helper, as on the third unit.** With launcherx disabled, Netflix, YouTube, Prime
  Video, Apple TV and Settings did nothing; the seventh unit, on the same AU14 firmware, did not see this. The
  launcher's `InputKeyService` with the third unit's `app_keys` (`4062`, `190`, `4099`, `4160`, `83:settings`)
  answers them again: each was pressed on the real remote and opened its target. Input and the mic work as before.
- **Held volume:** with the helper on, a hold from cold moves one step. `volume_pauses_filter` set to `true` in
  `launcher/app/src/main/res/values/config.xml` gives tap-then-hold, as measured on the sixth unit. A theme
  pushed later overrides `config.xml`, so it needs `"volume_pauses_filter": true` in its own `config.json`.
- **Hidden tiles:** `com.tcl.tv` (Inputs > Live TV covers it) and `com.tcl.partnercustomizer` ("TCL Channel"),
  through `hidden_apps`; `live_tv_package` is `com.tcl.tv`.
- **Power-on** lands on the new Home; the firmware does not open Live TV by itself.
- **Display:** `wm size` reports 3840x2160 physical with a 1920x1080 override. The override was there before
  anything was changed and is TCL's own setting; leave it.
- **Not checked yet:** Cast from a phone over several days (the fourth unit's freezer problem), Live TV with an
  aerial, and the HDMI inputs beyond the Input panel opening.
## Eighth unit: TCL 55A400U, a custom Home with the Assistant role handed over
TCL 55A400U (A400 series, 55"), device `G08`, product `G08_4K_US`, firmware `UTT2.250416.001 AU16` (as on the
first unit), Android 14, security patch 2025-12-05, MediaTek MT9653, about 2.4 GB RAM, on Wi-Fi with the TV
speakers. Set up from 3 December 2026 by hand with `pm disable-user --user 0`, one package per call, and seen
until 7 December 2026. The packages stayed disabled through reboots and power-on lands on the new Home. That is
days of use, not weeks. YouTube, Netflix, Prime Video and Peacock play, and the Input key and the HDMI inputs work.
- **Same firmware, so no new list.** This set disabled these lines of `debloat.txt`: the TCL messages, e-sticker,
  dashboard, `tclhome_passive`, log capture, feedback and feedback consent, the Android 14 ad and privacy services,
  the manual and repair guide, the TCL account and browser, Channel+, Alexa, Tubi, YouTube TV, Play Games, Calendar
  sync, launcherx and the setup wizard. It kept TCL TV+, the demo and hotel apps, hearing helper, T-Solo,
  AirPlay and `ttvs` on purpose. Also off here, and not in `debloat.txt`: `com.tcl.smartlink.core` (it also took
  the "TCL" ad tab off Home), `com.tcl.gamebar`, `com.tcl.ui_mediaCenter` (the USB player),
  `android.autoinstalls.config.google.gtvpai` (partner auto-installer), `com.android.settings.intelligence`
  (settings suggestions; Settings itself works), `com.google.android.youtube.tvmusic`, `com.haystack.android`,
  `com.instagram.airwave` and `com.google.android.apps.mediashell` (Chromecast). Turn those off at your own choice.
- **The saved Wi-Fi network** belonged to the setup wizard here too. Disabling the wizard deleted it; joining the
  network again in Settings fixed it for good, as in "Notes for this set".
- **Setting Home: what did not work.** While launcherx (priority 2) and the wizard's `RecoveryActivity` (priority 1)
  are enabled, a third-party launcher (priority 0) does not get Home from `cmd package set-home-activity` or from
  `cmd role add-role-holder android.app.role.HOME <package> 0`: Android ranks the intent-filter priority before
  the user's choice. Disabling only the wizard's `RecoveryActivity` is refused (`Shell cannot change component
  state`). An accessibility helper that overrides Home was no way out: TCL's `TalkbackManager` strips accessibility
  services that are not TalkBack ones, and `TclAppBoot` blocks the app's service from starting until TCL's
  auto-start app op is allowed (below).
- **Setting Home: what did.** With the wizard and launcherx both disabled, every candidate sits at priority 0 and
  the role decides:
  ```
  cmd role add-role-holder android.app.role.HOME <launcher package> 0
  ```
  It survived reboots and the Home key opens the new launcher. `launcher/build-and-install.sh` does this for you; the
  note is for a launcher installed some other way.
- **TCL's auto-start app op is `AUTO_START` on this Android 14 build** (the Android 11 G03 note,
  [`docs/devices/tcl-55s450g.md`](../../docs/devices/tcl-55s450g.md), has `APP_AUTO_START`):
  `cmd appops set <package> AUTO_START allow; appops write-settings`, before enabling an accessibility key helper.
- **Remote app buttons:** the codes are the ones in the second and sixth unit tables above (Netflix 4062, Prime
  Video 4099, YouTube `BUTTON_3` 190, Disney+ 4141 opened by TCL itself). With launcherx off, YouTube needs a key
  helper, and the Settings button is sent only to launcherx (it turns the gear into "open the notification panel").
- **The mic button without Google's Assistant.** The remote's mic sends `KEYCODE_ASSIST`, which Android gives to
  whoever holds the Assistant role. A launcher that ships its own voice-search activity can hold it:
  `cmd role add-role-holder android.app.role.ASSISTANT <launcher package>`. The mic key then opened that activity with
  no key helper, and a spoken request was recognised on the TV. After that `com.google.android.katniss` and
  `com.google.android.tts` were disabled and the mic key still worked. Undo: make `com.google.android.katniss`
  the Assistant role holder again and enable both packages.
- **No built-in microphone.** Android reported no microphone on the TV itself, only the remote's. With Google's
  Assistant active, `top` showed it using about 19% of a CPU at idle on 4 December (a hotword session that cannot
  hear anything); this was not measured again after katniss was disabled.
- **A custom screensaver.** Google's `dreamx` took over after the idle timeout and left the launcher's picture.
  `settings put secure screensaver_components <package>/<DreamService class>` pointed Android at the launcher's own
  `DreamService`, and a 30 second timeout test showed it. `dreamx` was disabled afterwards; it also hosts Ambient
  mode, so keep it if you use that (see TROUBLESHOOTING).
- **HDMI from a launcher.** The inputs are listed from `TvInputManager`, and switching sends
  `android.intent.action.VIEW` on the input's passthrough channel URI to
  `com.tcl.tv/com.tcl.player.TVActivity`, the intent TCL's own input bar uses (read from `logcat`).
- **Play Store and Play Services off.** This owner turned both off on 4 December (the repo's rules keep them on, so
  neither is in the list). With `com.google.android.gms` off, YouTube, Netflix, Prime Video and Peacock each
  started playback and the on-screen keyboard worked; YouTube had no account signed in with it on either. What
  stops: Play Store updates, Google sign-in inside apps, and Chromecast. Apps Android had auto-archived because they
  were never opened (Disney+, Hulu, HBO Max here) cannot come back without the store. Undo: `pm enable --user 0
  com.android.vending` and `pm enable --user 0 com.google.android.gms`.

# Philips Google TV TA1 (65PUS8729/60)

Philips 65PUS8729/60 (TPV, PH1M_WW_9972, MediaTek), Google TV 14, build UKN2.241117.001, about 2.8 GB RAM.
Debloated on 2026-10-25 and given a custom launcher.

| File | What it is |
|---|---|
| `debloat.txt` | The packages that were disabled, in the two batches they were applied, with what each one is |

All commands run from the repository root and need the Python client once:
`python3 -m venv tools/venv && tools/venv/bin/pip install -r tools/requirements.txt`.
They also need network ADB: Settings > System > About > press Build 7 times, then Developer options >
USB debugging on, and accept the "Allow USB debugging?" prompt the first time a command connects.

## What changed

- **Disabled** (never uninstalled): TP Vision analytics (`candeebug`, `gel`), partner attribution and
  auto-installs, the retail demo, Samba TV, Control4, AirPlay, HbbTV, Google text-to-speech, Play Games,
  calendar sync, Netflix, Prime Video, the Google TV films app, YouTube Music, ivi, the built-in browser,
  the Philips PlayFi and NFT gallery apps, the setup wizard and the stock Google TV launcher.
- **Kept**: everything that plays HDMI and the tuner, the input menu, remote pairing, keyboards, Play Store
  and Play Services, Assistant, Chromecast (phone casting may stop after a reboot with setupwraith off), firmware updates.
- **Wi-Fi first**: the saved network was owned by `setupwraith`, and disabling it while it did would take the
  TV off Wi-Fi and ADB. The network was forgotten and added again before the list ran; check
  `dumpsys wifi | grep -o 'cname=[^ ]*'` on yours before applying the last two lines.
- **Memory**: about 100 MB more free after batch 2 (used PSS 1.62 GB to 1.52 GB), launcher frames 0.28 % janky.

## Check

A cold reboot after the list brings the TV back to Home with ADB and Wi-Fi, no crashes in the crash log.
HDMI and Live TV were not exercised on this unit.

## Second set: Philips Google TV TA5

Same device (`PH1M_WW_9972`) and build (`UKN2.241117.001/3000669`, patch 2026-07-05), Netherlands, sound over
HDMI eARC to a soundbar, no tuner in use. Batch 3 of `debloat.txt` is this set's; its header says what was kept.
Free memory on Home went from about 0.71 GB to 0.98 GB after a reboot (`MemAvailable`).

### Remote buttons with launcherx disabled

`org.droidtv.GlobalKey` routes the remote. Logged on this set with the stock launcher disabled:

| Button | Scancode / keycode | What GlobalKey does | Without launcherx |
|---|---|---|---|
| Gear | 141 / `KEYCODE_GLOBAL_FUNCTION` | starts `launcherx/.dashboard.DashboardActivity` by component | nothing (result code -92) |
| Apps (3x3 grid) | 801 / `KEYCODE_LOCAL_OTT1` | starts `android.intent.action.ALL_APPS` | nothing (-91: no handler) |
| Netflix, YouTube, Prime Video | - | starts the app itself | works |
| Volume | - | - | works, and keeps repeating when held |

`HomeKeyService` or `InputKeyService` bound with key filtering on cost the volume ramp here (one step per press),
as on the other sets in `docs/devices/tcl-55p71b-g09-key-repeat.md`.

### All buttons and the volume ramp together

The owner wanted every button and the ramp, which took the Sony VU3 setup from `docs/TROUBLESHOOTING.md`:

1. `pm enable com.google.android.apps.tv.launcherx`, and in the theme's `config.json`
   `"stock_home_redirect": "com.google.android.apps.tv.launcherx"` and `"key_filter": false`.
2. `HomeKeyService` enabled (`HOME_KEY_SERVICE=1`). Home now opens launcherx for a moment and lands on this
   launcher; the gear opens the Google TV dashboard again; holding volume still ramps.
3. With launcherx enabled, GlobalKey hands the Netflix, YouTube and Prime Video launches to launcherx, and
   Android blocks them as background starts (`BAL_BLOCK`, result code 102) while this launcher is in front.
   `appops set com.google.android.apps.tv.launcherx SYSTEM_ALERT_WINDOW allow` brought all three back.
4. The apps button sends `ALL_APPS`, which launcherx now answers too, so Android showed a chooser on the first
   press; choosing this launcher and "Always" once settled it.

### "Switching to audio system" at every power-on

With a soundbar on eARC, every power-on showed a two-second toast from `org.droidtv.tv.tpvaudiomanager`:
"Switching to audio system. We recommend using an Ultra High Speed HDMI cable." The cable was fine. The
package's notification importance is fixed, Do Not Disturb does not stop it, and taking launcherx out of
`android.app.role.SYSTEM_TELEVISION_NOTIFICATION_HANDLER` (`cmd role remove-role-holder`) only lasts until
the next boot. What stayed off across reboots is launcherx's notification listener, which draws these toasts:

```bash
TV_HOST=<tv ip> tools/venv/bin/python -I tools/tv.py 'cmd notification disallow_listener com.google.android.apps.tv.launcherx/com.google.android.apps.tv.launcherx.coreservices.notificationlistener.TvNotificationListenerService'
```

No other notification pops up on screen after that. Undo with `allow_listener` and the same component.

## Third set: 55OLED718/12

A Philips 55OLED718/12 (OLED, Bulgaria) reports the same model, board and build. Debloated on 2026-10-27,
wired Ethernet, lived with for six days. The details are at the end of `debloat.txt`; what differed:

- **`demome` stayed**: `tools/disable.sh` skipped it on that unit because it requests `TV_INPUT_HARDWARE`.
- **setupwraith and launcherx stayed enabled**, for Chromecast (setupwraith holds the Cast credentials) and the
  saved Wi-Fi networks setupwraith owned. With launcherx disabled, setupwraith's `RecoveryActivity` took Home,
  and `pm disable-user` on that one activity, or on launcherx's `.home.HomeActivity`, is refused
  (`Shell cannot change component state`). The launcher went on with `STOCK_LAUNCHER=none HOME_KEY_SERVICE=1`.
- **Home without the Google TV flash**: GlobalKey starts `launcherx/.home.HomeActivity` by component, so
  `stock_home_redirect` alone showed Google TV for about 0.1 s on every Home press. With `"key_filter": true` and
  `"home_long_press_home": true` in the theme, `HomeKeyService` takes the Home key first and Google TV never
  starts (`ActivityTaskManager: START` shows only this launcher). The gear still opens the Philips quick panel
  (`org.droidtv.philipstvdrawer`), and Apps opens this launcher.
- **Volume**: the price of that is the volume ramp, as on the TA5 set: a held key moves one step. Firmware
  applies only volume changes that come from a key; `media volume --adj` and `--set` from the shell changed
  nothing, so `consume_volume_keys` cannot repeat it either. The owner chose no flicker over the ramp.
- **Screensaver**: with `dreamx` disabled and still the selected screensaver, the TV went to sleep after the
  10-minute screensaver timeout instead. Selecting the launcher's clock screensaver fixed it:
  `settings put secure screensaver_components com.gathin.tvhome/.ClockDream`.
- **Mimi kept**: with `io.mimi.sdk.service` and `io.mimi.tvapp` disabled, HBO Max dropped 33 to 46 % of its
  frames in some playback sessions (`dumpsys media.metrics`; MediaTek's tunneled A/V sync failed at the start,
  `DVB_DECCMD_AVSYNC`), with the CPU far from busy. After both were enabled again it played smoothly for the two days since.
  One set and one app, so not proven, but worth keeping Mimi if a streaming app stutters.
- **Second profile**: a second Google TV profile is Android user 10 with about 70 packages; the matching ones were
  disabled with `pm disable-user --user 10`, which `tools/disable.sh` and `restore.sh` do not cover.
- **Memory**: about 920 to 960 MB available with the launcher, a Home Assistant add-on and YouTube running.

## Fourth set: 65OLED818/12

A Philips 65OLED818/12 (OLED, Italy) reports the same model, board and build. On Wi-Fi with no tuner in use.
Debloated on 2026-11-24 in four batches with a screenshot after each and two reboots; not yet lived with for days.
The end of `debloat.txt` lists what differed.

- **Home as on the third set**: the saved Wi-Fi network belonged to setupwraith, so it and launcherx stayed
  enabled. The launcher went on with
  `TV_HOST=<tv ip> STOCK_LAUNCHER=none HOME_KEY_SERVICE=1 launcher/build-and-install.sh`, with
  `home_long_press_home` true and `stock_home_redirect` set to `com.google.android.apps.tv.launcherx` in
  `launcher/app/src/main/res/values/config.xml`. At boot launcherx comes up for a moment and hands over to this
  launcher. The owner pressed every remote button (Home short and held, gear, Apps, YouTube, Prime Video,
  Source, mic) and all worked; a held volume key moves one step, as on the other sets.
- **Home at every power-on**: Philips comes back to the last source. With `power_on_home_always` true and
  `HOME_KEY_SERVICE=1`, HDMI 2 followed by sleep and wake came back to this launcher.
- **DVB tuner input**: `pm disable-user` took it without `TVINPUT_ALLOW`, and the firmware enabled it again at
  every boot. The retail demo was skipped by `tools/disable.sh`'s input-driver check, as on the third set.
- **Inputs**: HDMI 1 to 4, Component and Composite listed in the launcher's Inputs menu after both reboots.

## Fifth set: 55OLED849/12

A Philips 55OLED849/12 (OLED, France) reports itself as Philips Google TV TA5, with the same board and build
(`UKN2.241117.001/3000669`, patch 2026-07-05). On Wi-Fi, with broadcast TV watched through the tuner. Debloated
on 2026-12-01 in six batches with a screenshot after each and two cold reboots; not yet lived with for days. The
end of `debloat.txt` lists what differed.

- **Wi-Fi owned by the system**: `dumpsys wifi | grep -o 'cname=[^ ]*'` showed only `android.uid.system:1000`, so
  setupwraith went off on its own first, while launcherx was still Home, and `launcher/build-and-install.sh` then
  took Home and disabled launcherx. No network had to be forgotten. Chromecast was off by choice.
- **No key helper**: the launcher went on without `HOME_KEY_SERVICE`, so a held volume key still ramps. The owner
  pressed Home, Source, the app buttons and a held volume key on the real remote, and all worked.
- **Power-on**: after a cold reboot the TV went from FallbackHome to this launcher in about 6 s and did not open
  Live TV by itself. From standby it comes back to the last source, Live TV included; the owner kept that, so
  `power_on_home_always` stays off.
- **Launcher config**, in `launcher/app/src/main/res/values/config.xml`: `live_tv_package` `org.droidtv.playtv`,
  also the first of four dock slots, and `hidden_apps` `org.droidtv.demome`, `org.droidtv.eum` and
  `com.omni.ssutv.eu` (`/product/app/SSUTV`, purpose not checked; hidden only, still enabled).
  `org.droidtv.channels` shows as a "Guide TV" tile. The Inputs menu listed HDMI 1 to 4, Component, Composite and
  Live TV, and Live TV opened from the dock.
- **Screensaver**: dreamx went off after `settings put secure screensaver_components com.gathin.tvhome/.ClockDream`,
  as on the third set.
- **Second profile**: a second Google TV profile (Android user 10) exists on this set and was left as it was.
- **Closing ADB**: Wireless debugging was on as well as USB debugging. It turned itself off at the first reboot,
  and `tools/adb-closed.py <tv ip> <port>` reported its old port closed. USB debugging off, authorisations revoked
  and a restart from Settings left port 5555 refused (`tools/adb-closed.py <tv ip>`).

## Seventh set: 65OLED718/12

A Philips 65OLED718/12 (OLED, Spain) reports the same model, board and build (`UKN2.241117.001/3000518`, security
patch 2026-01-05, Philips SW TPM231WW_R.201.100.228.212). On Wi-Fi, no tuner in use, a console on HDMI 2.
Debloated on 2026-12-16 in five batches with a screenshot after each and several cold reboots; every package
stayed disabled each time. Not yet lived with for days. The end of `debloat.txt` lists what differed.

- **Home as on the third, fourth and sixth sets**: Chromecast was kept, so setupwraith and launcherx stayed
  enabled (four of the saved Wi-Fi networks belonged to setupwraith, the one in use to `android.uid.system`).
  The launcher went on with `STOCK_LAUNCHER=none HOME_KEY_SERVICE=1`, `home_long_press_home` true,
  `stock_home_redirect` set to launcherx and `volume_pauses_filter` true. The owner pressed every remote button
  and all worked.
- **Two Google TV profiles are one Android user here**: picking the second profile in launcherx's chooser logs
  `Switch Account` and `am get-current-user` stays 0, so the list and the launcher apply to both profiles alike;
  only the Google account changes. The separate Android user 10 (type `com.android.tv.profile`, about 73 system
  packages) is not a profile anyone picks, and was left alone. After a profile is picked, launcherx brings its
  home up a few seconds after its own chooser window, which the key helper's deep-link exception (meant for
  Assistant results) took as opened on purpose, so Google TV stayed on screen instead of being sent back to
  this launcher. Reported to the maintainer as an issue rather than changed here.
- **Chromecast vanished from phones the same day, and it was not the list**: the owner's Google account was in
  the Google Play services beta, and beta 26.50.31, installed by itself that morning, had no Cast module for TV
  (`Unknown dynamite feature cast_tv_dynamite`). The receiver stopped at `Attempting to connect to CastAuth
  gmscore module...` and never opened 8008/8009. With every package of the list enabled again, without the key
  helper and without Private DNS it failed the same way. Leaving the beta and Play Store > Google Play services >
  Uninstall (updates only, back to 25.22.34) brought Cast back, and it stayed up with the whole list applied
  again. The entry is in `docs/TROUBLESHOOTING.md`.
- **Do not force-stop or clear the Cast receiver while looking**: on this set both left
  `com.google.android.apps.mediashell` stopped (`stopped=true`), and a stopped package gets no boot broadcast,
  so it did not come back even after a reboot. Opening its settings screen once
  (`am start -n com.google.android.apps.mediashell/.settings.CastSettingsActivity`) cleared that.
- **Philips extras**: `org.droidtv.m7opapp` went off without `TVINPUT_ALLOW`; `org.droidtv.demome` was skipped
  by `tools/disable.sh`'s input-driver check, as on the other sets. The Aurora ambient screen was hidden with
  `hidden_apps` rather than disabled (the 50PUS8517 notes say xtv retries it forever when it is off). Philips
  Moments (phone photos by QR code or PIN) was disabled, and nothing retried it in 30 s of log.
- **Screensaver**: set to `com.gathin.tvhome/.ClockDream` before dreamx went off, as on the third set.
- **Closing ADB**: no Wireless debugging on this set. Port 5555 kept answering until the USB debugging toggle
  really stayed off; after that and a restart from Settings, `tools/adb-closed.py` reported it refused.

## Eighth set: 55OLED819/12

A Philips 55OLED819/12 (OLED) reports itself as Philips Google TV TA5, with the same board and build
(`PH1M_WW_9972`, `UKN2.241117.001/3000518`, security patch 2026-01-05, Philips SW TPM231WW_R.201.100.228.212).
On Wi-Fi, no tuner in use, HDMI inputs in use, nothing on USB. Debloated on 2026-12-27 in four batches with a
screenshot after each and one cold reboot; every disabled package stayed disabled, Home came back on this
launcher and Wi-Fi came back on its own. Lived with for three days (2026-12-27 to 2026-12-30) with no issues
reported. The end of `debloat.txt` lists what differed.

- **Wi-Fi and setupwraith**: the active saved network belonged to `android.uid.system`; an unused saved network
  belonged to setupwraith. That unused network was removed first (`cmd wifi forget-network <id>`), then
  setupwraith was disabled while launcherx was still Home; no network had to be re-added.
- **Home**: setupwraith and launcherx went off for a custom launcher, as on the first and fifth sets. The
  launcher was installed and set as Home with `launcher/build-and-install.sh`, which disabled launcherx. After
  the cold reboot FallbackHome handed over to the launcher in about 7 s, and the disabled packages stayed off.
- **Settings key and volume**: the remote's Settings/gear key sends `KEY_SETUP` (scancode 141); GlobalKey hands
  it to launcherx's DashboardActivity, so it does nothing once launcherx is off. HomeKeyService with
  `settings_key_scancodes` 141 brings it back. With `volume_pauses_filter` true the owner confirmed Settings
  opens and a held Volume key still ramps.
- **Inputs**: `input_sources` `HW6=-` and `HW8=-` hide Component and Composite, leaving HDMI 1 to 4 in the
  Inputs menu. `live_tv_package` is empty; `org.droidtv.playtv`, `org.droidtv.channels`, `org.droidtv.demome`,
  `org.droidtv.eum`, `com.omni.ssutv.eu`, `org.droidtv.aurora`, `org.droidtv.contentexplorer`,
  `com.vewd.core.browser` and `com.android.tv.settings` are hidden with `hidden_apps`, all still enabled.
  `org.droidtv.demome` was skipped by `tools/disable.sh`'s input-driver check, as on the other sets.
- **Screensaver and Location**: `com.gathin.tvhome/.ClockDream` was set before dreamx went off, as on the third
  set. Location was turned on so the Wi-Fi pill could show the network name on Android 14 (Play Services can
  reset it after a reboot; turn it on in Settings if the pill reads "Wi-Fi").
- **Kept by choice**: AirPlay (all three packages), Google TTS and TalkBack with Assistant, Control4 (four
  packages), Matter, IP control, print spooler, Vewd browser, USB player and DLNA, Ambilight + Hue and firmware
  updates. Netflix, Prime Video and ivi were already disabled from the factory. Android user 10 exists and was
  left as it was; `com.google.android.videos` was installed only for that user and not for user 0.
- **Closing ADB**: Wireless debugging was switched off first and `tools/adb-closed.py <tv ip> <port>` reported
  its port closed; authorisations were revoked and the TV was restarted from Settings, after which
  `tools/adb-closed.py <tv ip>` reported 5555 closed.

## Re-enable an app

On the TV: Settings > Apps > See all apps > Show system apps (or "Disabled apps"), pick the app, Enable.
Over ADB:

```bash
TV_HOST=<tv ip> tools/venv/bin/python -I tools/tv.py 'pm enable --user 0 com.netflix.ninja'
```

Then delete or comment out its line in `debloat.txt`, so a later run does not disable it again. To undo the
whole list: `TV_HOST=<tv ip> tools/restore.sh examples/philips-google-tv-ta1/debloat.txt com.google.android.apps.tv.launcherx`.

# Xiaomi MiTV-MSSP3 (machuca): a second unit on the older Android 9 firmware PI.4663

`debloat.txt` in this folder was written on PI.7524, and its header carries notes for the older PI.4663 build
from one unit. This page is a second PI.4663 unit: the EU retail **Mi TV 4S 55" (L55M5-5ASP)**, which
`tools/tv.py --probe` reports as `ro.product.model = MiTV-MSSP3`, `ro.product.device = machuca`, Android 9
(SDK 28), `ro.build.display.id = PI.4663 release-keys`, `ro.adb.secure = 1`, 1.8 GB RAM, on Wi-Fi.

**Status:** applied 2026-10-28 in four batches (telemetry; PatchWall and content rows; TV Manager, the voice
assistant and preloads; the old leanback home once `launcher/` owned Home), with a screenshot of Home after
each batch, two reboots with `pm list packages -d` unchanged, HDMI 1, Live TV and every button on the real
remote checked the same day. Updated 2026-11-02 after five days of daily use: no problems, nothing re-enabled;
Home, HDMI, Live TV, Chromecast and the remote work as on the first day.

## What this unit runs

The set below is `debloat.txt` minus the updater, the Ambient screensaver and the packages this build does not
have, plus the old leanback home. To use it, copy it into a file of your own and apply that with `tools/disable.sh`
(`tools\disable.ps1` on Windows), or comment out the lines of `debloat.txt` that are not here.

```
# Xiaomi + Google telemetry
com.miui.tv.analytics
com.xiaomi.statistic
com.google.android.feedback
# PatchWall, content rows, sponsored rows
com.mitv.tvhome.atv                         # PatchWall app and its home-screen rows
com.xm.webcontent
com.xiaomi.floatingframe
com.google.android.tvrecommendations
android.autoinstalls.config.xiaomi.amelie   # Play auto-install of partner apps
# Xiaomi background services and voice assistant
com.xiaomi.mitv.tvmanager                   # "TV Manager" cleaner
com.google.android.katniss                  # voice assistant, by the owner's choice; stayed off across both reboots
# Preloaded apps
com.xiaomi.mimusic2
com.google.android.play.games
com.mitv.gallery                            # Media Player still opens USB photos
# The older Android TV home, disabled only once launcher/ was confirmed as Home
com.google.android.leanbacklauncher
com.google.android.leanbacklauncher.recommendations
```

`com.google.android.tvlauncher` was disabled by `launcher/build-and-install.sh` after `com.gathin.tvhome` was
confirmed as Home.

## Differences from `debloat.txt` and the first PI.4663 notes

- Not installed on this unit: `com.mitv.tvhome.michannel`, `com.mitv.dream` (as the header says for PI.4663),
  and also `com.mitv.tvhome.mitvplus`, `com.google.android.youtube.tvmusic`, `com.xiaomi.mitv.smartshare`,
  `com.mitv.milinkservice` and Alexa. `com.google.android.music` and `com.google.android.videos` were already
  disabled from the factory, so they are not in the set above.
- Kept by the owner's choice: the firmware updater (`com.xiaomi.mitv.updateservice`), the Ambient screensaver
  (`com.google.android.backdrop`, the active screensaver on this build), Chromecast built-in
  (`com.google.android.apps.mediashell`), Netflix, Prime Video and YouTube. `com.mstar.netflixobserver` stays
  with Netflix: it is the remote's Netflix button.
- `com.google.android.katniss` stayed disabled across both reboots, as the header already reports for PI.4663.
  `voice_interaction_service` still names it, which has done no harm.
- Only `com.google.android.tvlauncher` and `com.android.tv.settings/.system.FallbackHome` claim HOME; the setup
  wizard (`setupwraith`) does not, but it owns the saved Wi-Fi network (`dumpsys wifi` shows
  `cname=com.google.android.tungsten.setupwraith`), so it must stay enabled, which `tools/disable.sh` enforces.
- At power-on the TV shows FallbackHome for a few seconds and then the new Home by itself
  (`logcat -b events`: `am_set_resumed_activity` FallbackHome, then `com.gathin.tvhome/.MainActivity`).
- `android.autoinstalls.config.xiaomi.amelie` and `com.google.android.leanbacklauncher.recommendations` have no
  permission block in `dumpsys package`, so `tools/disable.sh` skips both with its input-driver warning. They
  were disabled with `TVINPUT_ALLOW=1` only after HDMI 1 and Live TV had been opened from the new launcher and
  worked.

## Kept deliberately, checked with `dumpsys package`

| Package | Why |
|---|---|
| `com.mediatek.wwtv.tvcenter`, `com.mediatek.tvinput`, `com.mediatek.tvinputservice.arbitratorservice`, `mitv.service`, `com.mediatek.tv.agent`, `com.mediatek.wwtv.setupwizard` | HDMI 1-3, AV, the tuners and the channel setup |
| `com.xiaomi.android.tvsetup.partnercustomizer` | `GlobalKeyReceiver` for the remote's Settings, Input and app buttons (`dumpsys window policy`, `mKeyMapping`), Bluetooth remote pairing |
| `com.mediatek.hotkey.dispatcher`, `com.mstar.netflixobserver` | the other global remote keys |
| `com.mitv.tvlock`, `com.xiaomo.tv.milegal` | parental lock; the legal-notice web view (`mitv.action.VIEW_WEB`) |
| `com.xiaomi.mitv.mediaexplorer`, `com.mitv.videoplayer` | Media Player and the video player it uses for USB files |
| `com.mediatek.androidbox` | `WFDSinkTest`, a MediaTek Miracast test app: neither launched nor disabled |
| `mediatek.factorymenu.ui`, `com.mediatek.tv.factory` | factory menus: never launched, never disabled |
| `com.google.android.tv.remote.service`, `com.google.android.apps.mediashell` | the phone remote app and Chromecast |
| `com.google.android.marvin.talkback`, `com.google.android.tts`, `com.google.android.speech.pumpkin` | accessibility and speech; not touched |

## Launcher and remote buttons

The launcher was installed with `handle_view_inputs` on, as the header's Input-button section recommends, and
without `INPUT_KEY_SERVICE` or `HOME_KEY_SERVICE`. Its Inputs pill lists HDMI 1, HDMI 2 (ARC), HDMI 3, AV and
Live TV; HDMI 1 and Live TV open `com.mediatek.wwtv.tvcenter` (`TurnkeyUiMainActivity`), and HDMI screenshots
come back empty as on every MediaTek set. D-pad from every edge was checked over ADB.

On the real Bluetooth remote with the new Home, the owner reports that Netflix, Prime Video, Home, Back and the
Settings button all do what they should and that a held Volume Up keeps repeating, so no accessibility helper and
no `app_keys` entry were needed on this unit: the app buttons go through
`com.xiaomi.android.tvsetup.partnercustomizer/.GlobalKeyReceiver` and `com.mstar.netflixobserver`, which stay
enabled. The microphone does nothing by design, since the voice assistant is disabled. An injected `KEYCODE_TV`
over ADB does not open Live TV here, which says nothing about the remote; the Inputs pill opens it.

---

## Indian retail unit on older Android 9 firmware PI.3591

A third `MiTV-MSSP3` (`machuca`) unit on the older Indian retail Android 9 build:
`ro.product.model = MiTV-MSSP3`, `ro.product.device = machuca`, Android 9 (SDK 28),
`ro.build.display.id = PI.3591 release-keys`, `ro.build.version.security_patch = 2020-01-05`, 1.8 GB RAM, on Wi-Fi.

**Status:** applied 2026-11-05 in batches; provisional, no reboot or multi-day follow-up reported yet.
`com.google.android.tungsten.setupwraith`, `mitv.service`, `com.xiaomi.android.tvsetup.partnercustomizer`,
`com.xiaomo.tv.milegal` and `com.mitv.videoplayer` stay enabled as in the table above.

### What the PI.3591 unit runs

```
# Xiaomi + Google telemetry
com.miui.tv.analytics
com.xiaomi.statistic
com.google.android.feedback
com.google.android.tv.bugreportsender
# PatchWall, Sensara EPG and content rows
com.mitv.tvhome.atv                         # PatchWall
com.mitv.tvhome.mitvplus                    # Xiaomi TV+
co.sensara.tv.mitv                          # Sensara Live TV / EPG daemon (_sensy-remote._tcp on port 7367)
co.sensara.tv.mitv.res                      # Sensara resources
com.xm.webcontent
com.xiaomi.floatingframe
com.google.android.tvrecommendations
android.autoinstalls.config.xiaomi.amelie   # Play auto-install of partner apps
# Xiaomi background services
com.xiaomi.mitv.tvmanager                   # "TV Manager" cleaner
# Ambient screensaver
com.google.android.backdrop
# Preloaded apps
com.xiaomi.mimusic2
com.google.android.music                    # Play Music (enabled from factory on PI.3591)
com.google.android.videos                   # Play Movies & TV (enabled from factory on PI.3591)
com.google.android.play.games
com.mitv.gallery                            # Media Player still opens USB photos
# The older Android TV home, disabled only once the new Home is set
com.google.android.leanbacklauncher
com.google.android.leanbacklauncher.recommendations
```

### Differences on PI.3591 (India)

- Like `PI.4663`, `com.mitv.tvhome.michannel` and `com.mitv.dream` are not installed on `PI.3591`, and both
  `com.google.android.leanbacklauncher` and `com.google.android.leanbacklauncher.recommendations` are present and
  enabled alongside `com.google.android.tvlauncher`.
- Unlike `PI.4663`, `com.mitv.tvhome.mitvplus`, `com.google.android.music` and `com.google.android.videos` are
  installed and enabled from the factory on `PI.3591`, alongside `com.google.android.tv.bugreportsender`.
- Indian retail builds include **Sensara** (`co.sensara.tv.mitv` and `co.sensara.tv.mitv.res`) for PatchWall Live
  TV guide integration; it keeps a background process resident (~13 MB PSS) and listens on TCP port 7367
  (`_sensy-remote._tcp` mDNS). Both packages disable cleanly with `tools/disable.sh`.
- System-preloaded regional streaming apps on this build (`com.fancode.tv`, `com.graymatrix.did` [ZEE5],
  `com.sonyliv`, `tv.airtel.xstream.tvapp`, `com.lionsgateplay.videoapp`, `in.startv.hotstar`,
  `com.apple.atve.androidtv.appletv`) are kept by choice or can be added to the list if unused.
- On `PI.3591`, `dumpsys wifi` records `cname=android.uid.system:1000` (and
  `com.google.android.apps.nbu.smartconnect.tv`) on saved networks rather than
  `com.google.android.tungsten.setupwraith`; `setupwraith` is still left enabled.

**PI.7274 unit (@cetrulin, #3434):** the list ran on firmware PI.7274 too; `com.google.android.tv.bugreportsender` was added from that unit.

---

## NL unit on PI.4663, with the mlg-fx launcher

A fourth `MiTV-MSSP3` (`machuca`) on Android 9 `PI.4663`, 1.8 GB RAM, on Wi-Fi, Netherlands. Its set is
[`debloat-pi4663-nl.txt`](debloat-pi4663-nl.txt): `debloat.txt`'s groups minus the firmware updater (kept), plus
Play Music, Media Player and its video player, the legal-notice view, TalkBack and Prime Video, which this owner
does not use. Voice search, Chromecast, YouTube, Netflix, Spotify and Stremio stay.

Most of the set was removed with `pm uninstall --user 0` before the list was written, so `tools/restore.sh` only
brings back the five that were disabled; the rest come back with
`adb shell cmd package install-existing --user 0 <package>`.

### Launcher and settings

- Built in Docker and installed with `SKIP_BUILD=1 STOCK_LAUNCHER=none INPUT_KEY_SERVICE=1 TV_HOST=<tv ip>
  launcher/build-and-install.sh`. Unlike the EU unit above, the remote's Input button did nothing with
  `handle_view_inputs` alone: `logcat` showed `GlobalKeyReceiver` starting
  `com.google.android.tvlauncher/.inputs.InputsPanelActivity` by name and failing with `ActivityNotFound`.
  `INPUT_KEY_SERVICE=1` fixed it; holding Volume Up still repeats.
- Seven themes are stored on the TV for Launcher settings' Theme row (afterglow, glass, cinematic, ridgelines,
  onyx, minimal and the owner's mlg with its sounds), each with this unit's keys from
  [`nl-unit.json`](nl-unit.json) laid over it: the dock, `handle_view_inputs`, `launcher_settings_button` so
  Home's Settings button opens Launcher settings, and the remote's blue button opening the Visualizer tile:
  `THEME_LIBRARY=1 THEME_EXTRA=examples/xiaomi-mitv-mssp3-android9/nl-unit.json TV_HOST=<tv ip> tools/theme.sh themes/glass`.
  The four colour buttons send KEYCODE_PROG_RED to KEYCODE_PROG_BLUE (183 to 186) and nothing on this
  firmware handles them; with `INPUT_KEY_SERVICE=1` the blue one works inside apps too.
- Launcher settings, Music visualizer, is set to Ambience on this unit, so it stays on across themes.
- Screensaver: `adb shell settings put secure screensaver_components com.gathin.tvhome/.ClockDream`. With
  Ambient off and no screensaver set, the TV goes straight to sleep after the screen timeout.
- The visualizer needs `adb shell pm grant com.gathin.tvhome android.permission.RECORD_AUDIO`, which
  `build-and-install.sh` gives; music has to play on the TV itself (Spotify Connect to the TV, not phone to
  soundbar over Bluetooth).
- Updating the launcher while the screensaver runs stops the screensaver, and the TV then goes to sleep on
  the screen timeout. Wake it first (`adb shell input keyevent WAKEUP`), then `adb install -r` the APK and
  `adb shell am start -n com.gathin.tvhome/.MainActivity`.

# TCL Smart TV Pro (G08, Android 14), Australian firmware

TCL `G08` set, model "Smart TV Pro", product `G08_4K_GB`, firmware `UTT2.250416.001 AU02`, Android 14 with the
Google TV home (`launcherx`), 32-bit userspace. It is the same model as [`tcl-g08-au-android12`](../tcl-g08-au-android12/)
after TCL's Android 14 update, which brings Android's ad and personalisation services, TCL's Alexa client, a TCL
account, and Google's voice assistant and Cast.

| File | What it is |
|---|---|
| `debloat.txt` | The 25 packages to disable (MagiConnect is a comment), grouped and commented |

**How much testing is behind it:** one set, from 30 October 2026, lived with for two weeks with nothing broken
and nothing re-enabled. The list was applied with `tools/disable.sh` in four batches with a screenshot after each,
then the launcher with `launcher/build-and-install.sh`. Checked afterwards: the remote's Input key panel, HDMI 1
and HDMI 2, the app and Settings buttons with the real remote, the streaming apps, and Private DNS on AdGuard.
Not checked: Live TV (no aerial), Chromecast, AirPlay and Miracast sessions.

```sh
TV_HOST=<tv ip> tools/disable.sh examples/tcl-g08-au-android14/debloat.txt
TV_HOST=<tv ip> launcher/build-and-install.sh
```

## Notes

- **Wi-Fi and the setup wizard.** On this set the saved network belonged to `setupwraith`
  (`tools/tv.py "dumpsys wifi" | grep -o 'cname=[^ ]*'`). It was forgotten and joined again from Settings before
  the wizard was disabled; `disable.sh` skips the wizard by itself while it owns the network.
- **Remote buttons.** Unlike the Android 12 firmware, the app buttons and the Settings button kept working with
  `launcherx` off, and the Input key still opens TCL's own panel, so no key helper (`HOME_KEY_SERVICE`) is needed
  and holding volume keeps ramping.
- **Game bar.** `com.tcl.gamebar` was disabled with the extras and turned back on for a console on HDMI 2; it is
  commented out in the list.
- **Live TV.** With no aerial, TCL Live and TCL Channel are the only live channels, so both were kept.
- **Deep standby.** `com.mediatek.backgrounddetection` is commented out in the list since
  [#4499](https://github.com/Gathin23/cleanyourtv/issues/4499): its `QhbReceiver` is part of TCL's standby
  path on this firmware, and with the package disabled every suspend aborts (`dumpsys batterystats`:
  *One or more tasks refusing to freeze*, `Device alarmtimer.0.auto failed to suspend: error -16`), so the
  set stays half awake and Bluetooth headphones never disconnect. With it enabled, and after a reboot with
  about 40 s between `pm enable` and the power press, `dumpsys alarm`'s elapsed clock again runs ahead of
  uptime while the set is in standby.
- **SmartTube** needs the 32-bit (`armeabi-v7a`) build. The F-Droid build (`app.smarttube.fdroid`) installs and
  plays; install a large APK with the SDK's `adb install`, as `tools/tv.py --push` is meant for small files.
- Live TV and HDMI pictures come back as empty screenshots: the TV protects video.

## Second unit: a 55" set in Portugal

A 55" 2023 set (`ro.odm.tcl.panel_size` 55, `ro.odm.tcl.model.year` 2023), product `G08_4K_GB`, client type
`TCL-EU-MT9653-S1`, SoC MT9689, the same fingerprint and `UTT2.250416.001 AU02` build as the first unit, sold in
Portugal and on Wi-Fi. Set up on 5 December 2026: `debloat.txt` with MagiConnect uncommented (`com.tcl.hotelmenu`
is not on this set), applied with `tools/disable.sh` in four batches with a screenshot after each, then
`launcher/build-and-install.sh`. 25 packages disabled. Rebooted twice: all 25 stayed disabled, Home came back on
the launcher, Wi-Fi came back on its own. One day of use, not weeks. Kept by that owner: every streaming app,
the voice assistant, Google Cast, AirPlay, Miracast, TCL Live and TCL Channel, the game bar and `com.tcl.gallery`.

- **Wi-Fi.** The saved network belonged to `setupwraith`, as on the first unit. After it was forgotten and joined
  again in Settings it belonged to `com.android.tv.settings`, but `setupwraith` still owned a phone hotspot saved
  during first setup, so `disable.sh` kept skipping it. With the network in use checked
  (`tools/tv.py "dumpsys wifi"`, the `cname=` in its block), the list ran with `FORCE_SETUPWRAITH=1`; the unused
  hotspot was deleted with it, and the TV stayed on Wi-Fi.
- **Casting.** A YouTube cast from a phone played with `setupwraith` disabled, after two reboots, and the set
  kept advertising `_googlecast._tcp` (ports 8008 and 8009). Only YouTube was tried.
- **Remote buttons.** Unlike the first unit, Netflix, YouTube, Prime Video and the Settings (gear) button did
  nothing once `launcherx` was off. Input (TCL's own panel), the mic, Disney+, TCL Channel and the media
  player button kept working with no helper. Every app button on this remote reports **scanCode 240**
  (`TclKeyLayoutMap: mapKey: scanCode=240, usageCode=...`), so `scan:` entries never match; the keycodes tell
  them apart. Read from `logcat` (`handleKeyBeforeQueueing`) while pressing the real buttons:

  | Button | Keycode | Mapped to |
  |---|---|---|
  | Netflix | 4062 | `app_keys`: `4062:com.netflix.ninja` |
  | Prime Video | 4099 | `app_keys`: `4099:com.amazon.amazonvideo.livingroom` |
  | YouTube | 190 (`KEYCODE_BUTTON_3`, not 4065 as on the Android 12 G08 sets) | `app_keys`: `190:com.google.android.youtube.tv` |
  | Settings (gear) | 83 (`KEYCODE_NOTIFICATION`) | `app_keys`: `83:settings` |
  | Mic | 4514 | nothing needed |
  | Input | `KEYCODE_TV_INPUT` | nothing needed |

  Installed with `INPUT_KEY_SERVICE=1`; all four mapped buttons then opened their targets.
- **Volume.** With `InputKeyService` bound, a held volume key moved one step per press, as on the 75Q7CXB and
  55QM8B in [the key-repeat note](../../docs/devices/tcl-55p71b-g09-key-repeat.md). `volume_pauses_filter`
  true gave the same partial fix as on the 55QM8B: a tap and then a hold within 4 s ramps, a cold hold steps
  once, and the mapped buttons keep working. The owner kept that.

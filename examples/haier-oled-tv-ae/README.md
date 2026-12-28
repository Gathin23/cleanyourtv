# Haier OLED TV AE (Google TV 14, irvine)

Product `HRT51EUOL`, device `irvine`, firmware `UKNV.260720.004`, MediaTek mt5889, about 2.7 GB of RAM. Both halves
work on this set: the debloat list and the CleanYourTV launcher as Home. Tested on 8 December 2026 on one set, with
one reboot, the real remote and a 4K playback check. Same-day test, not a multi-day soak. The Russian-market sibling
of the [MatrixTV BE](../haier-matrixtv-be/): same UKNV firmware family, with Haier's Evo app added.

| File | What it is |
|---|---|
| `debloat.txt` | The list disables 12 packages; five owner-choice apps are in it commented out |
| `config.json` | The gear and TV buttons, the volume setting below, and the Evo tile hidden; add your own `dock_apps` |

All commands run from the repo root.

## Connecting

Wireless debugging is the way in. Turn on Developer options > Wireless debugging, pair once with the code from
"Pair device with pairing code", connect to the port shown on that screen, and point the tools at Google's adb
(`tools/native-adb.md`):

```bash
adb pair <tv ip>:<pairing port>
adb connect <tv ip>:<port>
export TV_ADB_BINARY=adb TV_HOST=<tv ip>:<port>
```

While Wireless debugging is on, adbd also answers on 5555 (the firmware sets `service.adb.tcp.port` to 5555).
Switching Wireless debugging off closed both ports; `tools/adb-closed.py` reported them refused before and after a
reboot. Wireless debugging also switches itself off at every reboot, so each session needs it turned on again.

## Install, from scratch or again

Check the Wi-Fi note below first, then apply the list while Google TV's home still owns Home, then the launcher:

```bash
tools/disable.sh examples/haier-oled-tv-ae/debloat.txt
HOME_KEY_SERVICE=1 launcher/build-and-install.sh
tools/theme.sh examples/haier-oled-tv-ae
```

The last line pushes `config.json`; a pushed theme replaces the previous one, so to keep a theme such as
`themes/aerial`, copy it outside the repo and add these keys to its `config.json` instead.

## Undo everything

Switch the launcher's helper off first (Settings > Accessibility), then:

```bash
tools/restore.sh examples/haier-oled-tv-ae/debloat.txt com.google.android.apps.tv.launcherx
```

## Quirks on this firmware, all checked on the TV

- **setupwraith owned the only saved Wi-Fi network**, so disabling it would have taken the TV off Wi-Fi and ADB. The
  network was forgotten and joined again in Settings (it then belongs to `android.uid.system`), Wireless debugging
  was turned on again, and only then was setupwraith disabled.
- **Casting still works with setupwraith off.** The Cast receiver signs with MediaDRM credentials
  (`jni_client_auth_creds_mediadrm` in logcat), not through setupwraith's `CastInfoProvider`; a phone cast to the set
  after the handover. If yours says "Untrusted device", `docs/TROUBLESHOOTING.md` has the way back.
- **Three packages come back at every boot**: `ru.haier.evo`, `com.haier.apps.evoSmart` and `com.haier.oemtabprovider`,
  much as the MatrixTV BE's firmware brought Haier TV+ back. `tools/disable.sh` with the list turns them off again; `config.json` hides the
  Evo tile, and `cmd appops set ru.haier.evo RUN_ANY_IN_BACKGROUND ignore` (undo: `allow`) keeps it from running in the
  background when the firmware brings it back. The Haier tab only feeds the stock home, which is off.
- **`com.at.factory.factorymanager` flashes on screen for under a second at boot.** That is the firmware's own boot
  step, also seen on the [H75S5UG](../haier-h75s5ug/). Nothing was opened by hand.
- **No Live TV at power-on**: the set came back to the new Home after the reboot, so neither `boot_to_live_tv` nor
  `power_on_home` is needed.

## Remote buttons

Traced with `getevent -lt` and logcat while the real remote was pressed. Without launcherx, the gear and TV buttons do
nothing; `config.json` brings them back through `HomeKeyService` (`HOME_KEY_SERVICE=1`).

| Button | What the TV sees | Handled by | After the cleanup |
|---|---|---|---|
| Gear | `MSC_SCAN 000c009f`, `KEY_UNKNOWN`, keycode 83 | launcherx's global key listener | Quick settings panel (`settings_key_keycodes` `[83]`, `settings_key_panel`) |
| TV | `MSC_SCAN 000c008d`, `KEY_PROGRAM`, scan 362 | launcherx | Live TV (`app_keys` `scan:362:...`) |
| YouTube | `MSC_SCAN 000c00b7`, `KEY_STOPCD`, scan 166 | the firmware | YouTube, unchanged; `scan:166:<package>` points it elsewhere |
| Netflix | `MSC_SCAN 000c00b6`, keycode 265 | `com.mediatek.tv.service` (NetflixKeyReceiver) | Netflix, unchanged; `265:<package>` points it elsewhere |
| Kinopoisk | - | `com.haier.apps` | Kinopoisk, unchanged |
| Evo / house | `KEYCODE_MEDIA_EJECT` | `com.haier.apps/.EvoSmartActivity` | Nothing while Evo is disabled |
| Wink | `KEYCODE_BUTTON_13` | `com.haier.apps/.WinkActivity` | Wink, or its Play Store page |

The YouTube button is not keycode 190 on this remote: an `app_keys` entry `190:...` left it opening YouTube, and
`scan:166:...` took it. The gear arrives as `KEY_UNKNOWN` (scan 240), and so does another button (`MSC_SCAN
000c00a8`), so match the gear by keycode 83, never by scan 240.

With `HomeKeyService` filtering keys, a held volume key moved one step per press, and `consume_volume_keys` did not
change that. `volume_pauses_filter` did: the first press moves one step, and a hold right after it ramps as usual.
Turning the helper off brings plain held-volume repeat back and takes the gear and TV mappings with it.

## Performance

SmartTube played YouTube in VP9 at 1440p and then 2160p (3840x1920, 25 fps, about 41 Mbit/s) for about ten minutes
after the cleanup: no crash, ANR or low-memory kill, and no dropped frames after the switch to 4K settled (the skips
logged at each quality switch are the player catching up). Available memory stayed between 667 and 971 MB, with
741 MB of it cached. The launcher drew 4.4% janky frames (90th percentile 20 ms, GPU 8 ms) and used 35 to 48 MB
with the themes tried. A load average around 60 is normal here: it counts MediaTek kernel driver threads waiting in
state D while the CPU is about 75% idle.

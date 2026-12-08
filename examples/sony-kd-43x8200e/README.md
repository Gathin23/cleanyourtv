# Sony BRAVIA KD-43X8200E

- **Model:** Sony BRAVIA KD-43X8200E (2017), APAC region
- **Board / SoC:** MediaTek MT5891
- **Device / product:** `BRAVIA_ATV2` / `BRAVIA_ATV2_PA` (reports model `BRAVIA_4K_GB`)
- **Firmware build:** `Sony/BRAVIA_ATV2_PA/BRAVIA_ATV2:9/PTT1.190515.001.S54/672201:user/release-keys`
- **Android version:** Android TV 9 (API 28, Pie)

## Status

**Applied on 2026-12-06 and rebooted twice on this unit.** The 23 lines below were applied in two
batches with a screenshot between them, then `launcher/build-and-install.ps1` installed CleanYourTV
3.6 and disabled the stock launcher last. After both reboots the disabled set was unchanged (26
packages off on the TV: these 23, the two the factory had already disabled, and
`com.google.android.tvlauncher`), Home came back on `com.gathin.tvhome`, Wi-Fi re-joined on its own,
and the Inputs menu, Action Menu and Settings still worked. Nothing was re-enabled.

The package set is the 2017 `BRAVIA_ATV2` one from [`sony-bravia-4k-gb`](../sony-bravia-4k-gb/),
[`sony-bravia-4k-gb-us`](../sony-bravia-4k-gb-us/) and [`sony-xbr-x900e`](../sony-xbr-x900e/), which
report the same `S54` build, checked name by name against `pm list packages` on this set. Not yet lived
with for weeks: add here anything that turns out to be missed.

## What matches the existing lists

The union of the six Sony Android TV 9 folders in `examples/` names 59 packages. Every one of them is
installed on this set except `com.sony.dtv.promos` ("My BRAVIA" promos, absent on PA firmware),
`com.google.android.music` and `com.google.android.inputmethod.japanese`. So the package set is the
same one the European, US and Brazilian 2017 sets report; only the region extras differ.

## Notes from this unit

- **Stock launcher:** `com.google.android.tvlauncher`, `HOME` filter priority 2.
- **Fallback:** `com.sony.dtv.settings.system.FallbackHome` in `com.android.tv.settings`, priority -1000.
  A third-party launcher that fails to start lands in Sony's settings, not in a boot loop.
- **Home handover order:** `cmd package set-home-activity` reports success while the stock launcher still
  wins on priority, so it is disabled only after the new launcher has been launched and seen on screen.
  `launcher/build-and-install.ps1` does that last. This list never names the stock launcher, so nothing
  needs re-applying after the handover.
- **Wi-Fi ownership:** `dumpsys wifi` shows `cname=android.uid.system:1000`, so no listed package owns the
  saved network and disabling one cannot take the TV off Wi-Fi.
- **TV inputs:** `android.permission.TV_INPUT_HARDWARE` is held by `com.sony.dtv.tvinput.external`,
  `com.sony.dtv.tvinput.tuner` and `com.sony.dtv.smarthomesettings`. The last is the known false positive
  (the "Works with Alexa" setup app), which `tools/disable.sh` skips on that permission alone.
- **Live TV / HDMI:** `com.sony.dtv.tvx` opens every input, so `live_tv_package` is set to it and it stays
  enabled. Hide `com.sony.dtv.tvx` and `com.sony.dtv.tvxlauncher.programguide` in `config.xml` if you have
  no antenna.
- **Already disabled at the factory:** `com.sony.dtv.kenhchonloc`, `com.sony.dtv.notifybravia`. Neither is
  in the list, so `tools/restore.sh` leaves them off.
- **Storage:** 5.8 GB free of 8.2 GB on `/data`, so `pm trim-caches` is not needed before the build.
- **Screenshots:** 1920x1080 by design, and empty while an HDMI input or Live TV is on screen. Press Home
  before `screencap`.
- **Remote:** `com.sony.dtv.scrums.action` handles the physical ACTION MENU button and stays enabled.
  Disabling `com.google.android.tv.remote.service` costs the remote's microphone button as well as the
  phone-app remote, so that line is left off by default here.

## Launcher on this unit

CleanYourTV 3.6 (`com.gathin.tvhome`) built from `launcher/`, installed with
`launcher\build-and-install.ps1`, and verified as Home across two reboots. The folder's `config.json`
carries this unit's layout and can be pushed without a rebuild:

```powershell
powershell -ExecutionPolicy Bypass -File tools\theme.ps1 -TvHost <tv ip> examples\sony-kd-43x8200e
```

- `dock_apps`: YouTube, Netflix, Prime Video, JioHotstar, in that order.
- `app_library`: `true`, so every installed app stays reachable (VLC, File Manager, Send Files to TV,
  the Bluetooth scanner and the preloads are all in the library).
- `hidden_apps`: `com.sony.dtv.tvx` and `com.sony.dtv.tvxlauncher.programguide` stay out of the Home
  grid but remain in the library.
- `live_tv_package`: `com.sony.dtv.tvx`.

Home, the Inputs menu, the Action Menu button and Settings were checked on the real remote after the
handover.

## Applying it

```powershell
powershell -ExecutionPolicy Bypass -File tools\disable.ps1 -TvHost <tv ip> examples\sony-kd-43x8200e\debloat.txt
powershell -ExecutionPolicy Bypass -File launcher\build-and-install.ps1 -TvHost <tv ip>
```

Undo:

```powershell
powershell -ExecutionPolicy Bypass -File tools\restore.ps1 -TvHost <tv ip> examples\sony-kd-43x8200e\debloat.txt
```

When finished, close network ADB on the TV: **Developer options → ADB debugging off**, revoke the USB
debugging authorisations, reboot, and confirm the port refuses connections:

```powershell
tools\venv\Scripts\python.exe -I tools\adb-closed.py <tv ip>
```

Only the tool saying "closed" counts. Port 5555 is plaintext; `docs/DOS-AND-DONTS.md` requires it to be
closed when the job ends.

## Public mirror

The same folder, plus the setup notes for this set, is mirrored at
<https://github.com/nrv-96/cleanyourtv-sony-kd-43x8200e> — useful while this list is not merged yet.

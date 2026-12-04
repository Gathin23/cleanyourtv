# Dangbei Atom (DBOD02)

Laser projector, Google TV on Android 11, SDMC board (`himalaya`, MediaTek m7332), the same board as the
[BenQ GV32](../benq-gv32/debloat.txt). `debloat.txt` has the list and everything found on this unit;
`config.json` has the owner's dock and remote buttons.

Commands below are for Windows PowerShell from the repo root; on Linux or macOS use the `.sh` twins with
`TV_HOST=<projector ip>` in front. Every one of them needs ADB, which is switched off after setup: first turn on
USB debugging (and Network/ADB debugging) in Developer options, and accept the "Allow USB debugging?" prompt.
Switch it off again afterwards.

## What was kept on purpose

Autofocus and keystone (`com.sdmc.kt`), the remote's projector-menu and focus buttons (`com.sdmc.service`), Bluetooth
pairing, the HDMI input services, the projector menu inside `com.android.tv.settings`, Play Store and Play services.
After every change in the lists, trigger autofocus and keystone once from the remote or the side button.

## Apply, build, undo

```powershell
tools\disable.ps1 -TvHost <projector ip> examples\dangbei-atom\debloat.txt
launcher\build-and-install.ps1 -TvHost <projector ip> -InputKeyService -RestoreKeyServices
tools\restore.ps1 -TvHost <projector ip> examples\dangbei-atom\debloat.txt -Stock com.google.android.apps.tv.launcherx
```

`build-and-install.ps1` needs JDK 17 and the Android SDK (platform 34, build-tools 34.0.0). It stops at its Home check
while setupwraith is enabled; apply the list first (see the header about who owns the saved Wi-Fi). Pass
both switches on every install. `-InputKeyService` turns on the helper behind the remapped YouTube, Netflix and
Prime buttons; `-RestoreKeyServices` lets Home switch it back on after Dangbei's memory cleaner (`com.sdmc.service`)
force-stops every third-party app, which it does without warning. Without it the buttons go dead after the first
sweep. Restore puts the stock Google TV home back; the launcher stays installed.

The christmas theme is pushed on top with `tools\theme.ps1 -TvHost <projector ip> themes\christmas`; the dock, labels
and buttons above stay, since the theme sets none of them.

## Re-enable one app

Netflix, Prime Video, YouTube, YouTube Music, the Google TV app and Play Games are commented out in the list, so
they stay installed. To bring back one of the entries that is still active — Dangbei's video player, say —
enable it and comment out its line, so the next apply or `check.py --fix` leaves it alone:

```powershell
$env:TV_HOST = '<projector ip>'
tools\venv\Scripts\python.exe tools\tv.py "pm enable com.dangbei.lerad.videoposter"
```

## Change the dock order or the wallpaper

- On the projector: hold OK on the Settings pill for the launcher menu, which has Reorder.
- For good: edit `dock_apps` (and `columns` for 5 to 7 slots) in `launcher/app/src/main/res/values/config.xml` and run
  `build-and-install.ps1` again, or put the same keys in a theme's `config.json`.
- Wallpaper: make a folder with this `config.json` and a `wallpaper.jpg` next to it, then
  `tools\theme.ps1 -TvHost <projector ip> <folder>`. `tools\theme.ps1 -TvHost <projector ip> -Reset` goes back to the
  plain background. Keys are listed in [themes/README.md](../../themes/README.md).

## After a firmware update

```powershell
$env:TV_HOST = '<projector ip>'
tools\venv\Scripts\python.exe tools\check.py examples\dangbei-atom\debloat.txt com.gathin.tvhome
tools\venv\Scripts\python.exe tools\check.py --fix examples\dangbei-atom\debloat.txt com.gathin.tvhome
```

The first reports what the update re-enabled and whether Home is still the launcher (exit 1 on drift); `--fix`
disables those packages again and puts the launcher back on Home, with the same Wi-Fi and HDMI safety checks as the
first run. If the remote's YouTube, Netflix or Prime button stops working afterwards, run `build-and-install.ps1`
with `-InputKeyService -RestoreKeyServices` again. TalkBack and the phone remote service come back at every boot on this firmware; they
are commented out in the list, so they are not reported as drift.

## Speed tweaks on this unit

Applied on 15 November 2026 and still in place after a reboot. The load average of 60-70 that `uptime` shows is
not CPU load: it counts about 67 MediaTek kernel threads (`GPIO poll Task`, `mtk_stall_det/0-3` and others) sitting
in uninterruptible sleep, while `top` shows the CPU about 85% idle. What was worth changing was memory and motion:

```powershell
$env:TV_HOST = '<projector ip>'
# animations at half length (undo: 1.0, or tools\restore.ps1 puts the recorded values back)
tools\venv\Scripts\python.exe tools\tv.py "settings put global window_animation_scale 0.5; settings put global transition_animation_scale 0.5; settings put global animator_duration_scale 0.5"
# keep at most 8 cached apps instead of 32, so free memory dips less and com.sdmc.service sweeps less often
# (undo: device_config delete activity_manager max_cached_processes)
tools\venv\Scripts\python.exe tools\tv.py "device_config put activity_manager max_cached_processes 8"
# no background jobs or alarms for apps only used on screen (undo: the same with allow)
tools\venv\Scripts\python.exe tools\tv.py "cmd appops set be.vrt.vrtnu RUN_ANY_IN_BACKGROUND ignore"
```

The last line was run for Telenet TV, GoPlay, VTM GO, VRT MAX, F1 TV, Twitch, Stremio, Jellyfin, Downloader and TCL
Browser. Ruled out here: the cached-app freezer (the kernel has no `freezer.killable` and no cgroup v2), app compaction
(no `/proc/self/reclaim`), and a 720p UI (softer text on a projector). `cmd package compile -m speed` changed nothing
for TizenTube: most of it is a 60 MB native library, and ART left its small Java part at `quicken`.

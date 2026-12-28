# TCL 55S450G

Google TV 11, incremental AR24 (`G03_4K_US_NF_DB`, BeyondTV4). The list is
[debloat.txt](debloat.txt). The longer notes are in
[the device note](../../docs/devices/tcl-55s450g.md).

## Third unit: TCL 43S450G (US)

Tested on a US TCL 43S450G running the identical `G03_4K_US_NF_DB` / `BeyondTV4` (`RTD2851M`) Google TV 11 build (`RP1A.200622.001` incremental `AR24`, patch `2023-03-05`) on 2026-11-28 through 2026-11-29:

- **Wi-Fi ownership before disabling `setupwraith`:** Unlike the first two units, the saved setup Wi-Fi on this 43S450G belonged to `com.google.android.tungsten.setupwraith`. Forgetting and re-joining the Wi-Fi network in TV Settings moved ownership to `com.android.tv.settings` (`android.uid.system`), after which disabling `setupwraith` kept Wi-Fi across reboots.
- **Debloat & persistence:** All 25 active packages in [debloat.txt](debloat.txt) were present and stayed disabled across reboot; optional apps disabled by choice on this unit (`com.tcl.channelplus`, `com.google.android.youtube.tvmusic`, `com.sling`, `com.espn.score_center`, `com.hulu.livingroomplus`, plus `com.tcl.ui_mediaCenter`) are noted in `debloat.txt`.
- **Launcher & remote:** Installed `launcher/build-and-install.sh` with `HOME_KEY_SERVICE=1 INPUT_KEY_SERVICE=1` and the G03 key map from `examples/tcl-g03-google-tv/config.json`. Physical remote Home, Gear, Input, app buttons, and held volume ramp all worked after reboot.
- **Private DNS & closing ADB:** Private DNS worked. Afterwards, USB debugging was switched off in Developer options, USB debugging authorizations were revoked, the TV was restarted, and port 5555 was confirmed closed with `tools/adb-closed.py <tv ip>`.

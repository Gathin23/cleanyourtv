# Sony BRAVIA KD-55XE9005 (BRAVIA 4K GB)

A YouView-era Bravia on Android 9: the broadcaster catch-up apps are not store apps but HbbTV / YouView
portals inside the firmware, and the set ships a heap of demo, hotel, promo and data-collection packages.
This set disables that lot, hands Home to the launcher in `launcher/`, and puts the catch-up rows back with
a companion one-press tiles add-on, raised as its own pull request.

Tested on a Sony BRAVIA KD-55XE9005, Android TV 9, firmware `PTT1.190515.001.S54 672201`, Wi-Fi,
2026-12-19, and rebooted with the list applied: everything stayed disabled, Home came back on the installed
launcher and Wi-Fi reconnected on its own.

## Apply and undo

    TV_HOST=<tv ip> tools/disable.sh examples/sony-kd-55xe9005/debloat.txt
    TV_HOST=<tv ip> tools/restore.sh examples/sony-kd-55xe9005/debloat.txt

The list disables 23 packages. Everything is disabled, never uninstalled; the firmware updater
`com.sony.dtv.systemupdate` is kept enabled on purpose, and the two streaming apps at the foot of the list
sit commented out for each owner to tick. The stock launcher `com.google.android.tvlauncher` is not in the
list: `tools/disable.sh` takes it over only after the launcher is installed and confirmed as Home -
`launcher/build-and-install.sh` does both in one pass.

## This set's own settings

A few things live outside the list, in `launcher/app/src/main/res/values/config.xml`, and are set per TV
before building: the dock row and the column count (the build lets you choose how dense the dock is), and
`live_tv_package` - on this set the tuner app is `com.sony.dtv.tvx`, offered at the end of the Inputs menu.
The Sony title-list tiles go in `hidden_apps` so the grid stays clean. Keep the file as the repo ships it
unless this is your own TV; the values are yours, not the set's.

## Catch-up in one press

A companion add-on, raised as its own pull request, is a four-tile stub - BBC iPlayer, ITVX, Channel 4,
Channel 5 - that fires the firmware's portal intent directly. It is for this era of Sony Bravia only; on
other models the tiles do nothing. Install it after the debloat, and the catch-up rows are back without
the Sony Select store.

## Closing ADB

Switch Wireless and USB debugging off in settings when done, then check the port really is shut -
`tools/adb-closed.py <tv ip>` is what reports it closed, on this firmware the port can stay listening
until the toggle goes off.
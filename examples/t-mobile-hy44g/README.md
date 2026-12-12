# T-Mobile TV Box HY44G (Skyworth HY4403-DT-CZ-SK): Android TV 12

T-Mobile CZ/SK streaming set-top box, built by Skyworth (product `HY4403-DT-CZ-SK`, device `HY44G`,
board `HY44GX4`, Amlogic), Android TV 12 (SDK 31), firmware
`STTC.230104.002.C3.4.4_20250729` (build `STTC.230104.002`), 1.9 GB RAM and wired Ethernet (`eth0`).

It is a TV receiver without a screen or usable tuner input, not a TV: `dumpsys tv_input` is empty and
the only registered `android.media.tv.TvInputService` is the DVB service, with no hardware behind it.
That is why no input-driver package is disabled here. Chromecast, the Google TV phone remote, the
operator OTA path, the Bluetooth remote and the DVB input/provider services are kept.

## Debloat

The [debloat list](debloat.txt) disables 11 packages: Google partner/one-time setup, app-link
verification, the basic screensaver, wallpaper backup, work-profile provisioning, Wi-Fi hotspot
sign-in, calendar sync, recommendation rows, the operator's Play auto-install configuration and
Skyworth's partner customization layer.

```bash
TV_HOST=<box ip> TVINPUT_ALLOW=1 tools/disable.sh examples/t-mobile-hy44g/debloat.txt
TV_HOST=<box ip> tools/restore.sh examples/t-mobile-hy44g/debloat.txt
```

`TVINPUT_ALLOW=1` is needed because `tools/disable.sh` cannot read the input-driver permissions of two
shared-UID packages (`com.android.wallpaperbackup` and
`android.autoinstalls.config.dt.cz.sk.hy44g`). Both were checked by hand, and the box registers no
hardware input.

Streaming apps and Google Assistant are commented out in the list: they are choices each owner makes.
The stock launcher is handled by `launcher/build-and-install.sh`, which disables
`com.google.android.tvlauncher` only after the new launcher is confirmed as Home.

## Netflix

Netflix is **not disabled**. The firmware re-enables it at every boot
(`setNetflixApplicationEnabledOrDisableSetting SHOW_NETFLIX STATE_ENABLED`) and also resets the global
`show_netflix` setting to `1`, so `pm disable-user` only holds until the next restart. Hide or remove
its Home shortcut in the launcher instead.

## Launcher

The reference launcher runs as Home (`com.gathin.tvhome`), with a six-app dock and the stock
`com.google.android.tvlauncher` disabled. The launcher's App library can be
used as a Home visibility picker if wanted.

## ADB

ADB over the network is opened by USB debugging in Developer options. This firmware also opens port
5555 while that toggle is on. When finished, switch USB debugging off, revoke the saved debugging
authorisations on the TV's own Developer options screen, and check from the computer with
`tools/adb-closed.py <box ip>`; only a refused connection counts as closed.

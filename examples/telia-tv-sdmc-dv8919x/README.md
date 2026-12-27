# Telia TV box (SDMC DV8919X-LT)

Telia's Lithuanian TV box (shown as "Telia TV 984"): SDMC DV8919X-LT (`Telia-LT-STB`, board `ohm`, Amlogic
S905X4, 4 GB RAM, 32-bit `armeabi-v7a` userspace), 25 GB data, Google TV on Android 14 (SDK 34), build
`20260909 release-keys`. Wi-Fi. Used debloated for about a month, through December 2026.

## What it does

The [debloat list](debloat.txt) disables 20 packages: Google feedback and telemetry, partner setup, the
onetime initializer, calendar sync, the Android 14 Privacy Sandbox and Health Connect packages, printing,
the calendar/contacts/user-dictionary providers, stock recommendation rows, Play Games, and SDMC's device
data export, bug tracker, stock-launcher partner customiser and Play auto-install stub.

Left commented out in the list, because each owner decides (all were off on this unit): Google TV / Play
Movies, YouTube, YouTube Music, Disney+, Max/WBD, Netflix and its token manager, Assistant, TTS and
TalkBack, the DLNA renderer, the SDMC hardware-info receiver and the ABUpdater firmware updater.
`com.sdmc.autorunapp` is also commented out and was kept enabled here: it starts Telia TV at power-on. The
stock launcher line is commented too; the install script disables it once the new Home is verified.

## Apply

```sh
TV_HOST=<tv ip> tools/disable.sh examples/telia-tv-sdmc-dv8919x/debloat.txt
```

Undo:

```sh
TV_HOST=<tv ip> tools/restore.sh examples/telia-tv-sdmc-dv8919x/debloat.txt com.google.android.tvlauncher
```

Everything is disabled, never uninstalled.

## Launcher and config

`config.json` is a generic example dock for this box (Telia TV) with an empty `live_tv_package`; free
slots fill from the grid, so swap in your own apps. Push it with
`TV_HOST=<tv ip> tools/theme.sh examples/telia-tv-sdmc-dv8919x`, or edit
`launcher/app/src/main/res/values/config.xml` before building. The box has no tuner and no HDMI inputs.
`launcher/build-and-install.sh` stopped at its Home check on this firmware: `cmd package set-home-activity`
printed `Success` while `com.google.android.tvlauncher` was still enabled (priority 2), so the script rolled
back to the stock launcher. The handover completed after tvlauncher was disabled, with `HOME_KEY_SERVICE=1`
as on the previous 3.7 install (Home = `com.gathin.tvhome/.MainActivity`, HomeKeyService enabled,
WRITE_SECURE_SETTINGS revoked). `com.google.android.apps.tv.launcherx` is not installed, setupwraith does
not claim Home, and the saved Wi-Fi belongs to `com.google.uid.shared`, not setupwraith. This looks like the
priority quirk noted for other sets in `docs/TROUBLESHOOTING.md`; worth an issue so the script can handle it.

## Notes from this unit

- **ADB**: Developer options > USB debugging opens port 5555 directly over Wi-Fi (`ro.adb.secure=1`, accept
  the on-screen prompt). To close it, turn USB debugging and Network/ADB debugging off; after a reboot both
  `adb_enabled` and `adb_wifi_enabled` read 1. Set both to 0 and `tools/adb-closed.py <tv ip>` reports 5555
  refused.
- **Reboot-checked**: the 20 active lines stayed disabled, Home came back on the CleanYourTV launcher,
  Wi-Fi reconnected, and the boot log went FallbackHome -> `com.gathin.tvhome` -> `lt.telia.tv` (autorunapp)
  -> Home; crash buffer empty. Play Store updated Play Games during the session and re-enabled it once;
  disabling it again held across the reboot.
- **Chromecast kept**: `com.google.android.apps.mediashell` ran, setupwraith stayed (its `CastInfoProvider`
  holds the receiver credentials), the box advertised as a Cast receiver on port 8009. Phone casting was not
  re-tested.
- **Remote**: `com.google.android.tv.remote.service` is the physical remote/microphone/IME bridge on Google
  TV 14 and was kept. App buttons go through `com.sdmc.GlobalKey`; with YouTube disabled, GlobalKey can
  throw and kill every app button until a reboot on SDMC boxes (see
  `examples/turkcell-tv-plus-4k-box-dv6069y/debloat.txt`). Only injected Home and D-pad keys were checked;
  physical remote buttons were not.
- **SDMC middleware kept**: `com.sdmc.tms` and `com.sdmc.tms.daemon` (system uid, TR-069, UpgradeService,
  DTV update, GLOBAL_BUTTON receiver), every `com.sdmc.*` / `com.ref.*` hardware and remote service, and
  `com.droidlogic.*`. `com.sdmc.autorunapp` stays so Telia TV opens at power-on. `com.sdmc.hwinfo` (a
  `.FactoryReceiver`) is a commented choice and was never launched.
- **Private DNS**: AdGuard `dns.adguard-dns.com` did not validate on this box (`PrivateDnsBroken`, fresh
  domains answered `unknown host`, repeated resolver validation failures; tried twice with a mode toggle).
  The Mullvad adblock hostname failed the same way. Port 853 to AdGuard was open from the TV and the
  certificate chain checked out from a laptop. Cloudflare `one.one.one.one` validates and resolves fine;
  no ad-blocking Private DNS hostname was found to work on this unit.
- `wm size` showed an override of 1920x1080 on a 3840x2160 panel; left as found.
- `com.ref.devicedataexport` and `com.sdmc.bugtracker` had no precedent in the other lists here; both were
  disabled on this unit as data collection. `com.sdmc.leakbackcustomer` already appears on other SDMC
  lists; `com.sdmc.media.dlna` is a commented owner choice.

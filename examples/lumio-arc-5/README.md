# Lumio Arc 5 Projector (Google TV on MediaTek board)

Notes and debloat list for the **Lumio Arc 5 Projector** (SDMC himalaya, MediaTek MT9630), running Google TV on Android 14 (firmware build `UKNV.260904.001`). Tested on the real device; all 16 disabled packages survived a cold reboot with zero drift.

The [debloat list](debloat.txt) disables 16 packages: Google feedback and telemetry, background backup services, ad attribution, and unused preloads.

## Files in this folder

| File | What it is |
|---|---|
| `debloat.txt` | The 16 packages that were disabled, grouped and commented |
| `tv.json` | Model metadata for the TV list tables |
| `README.md` | This page |

## Critical Projector, Sideloaded Apps & USB Safeguards

1. **Projector Hardware & Sensors**:
   Do **not** disable packages managing optical engine settings, ToF (Time-of-Flight) distance sensors, autofocus steppers, STR8 auto-keystone correction, obstacle avoidance, screen fit, or picture calibration. Always inspect unfamiliar OEM/MediaTek packages using `dumpsys package` before changing them.
2. **Lumio Apps & System Updates**:
   Keep all official Lumio packages (including TLDR), system OTA update services, and user-installed or sideloaded apps (`pm list packages -3`) enabled.
3. **USB Storage & Media Playback**:
   To play local movies and video files from external flash drives or hard drives, preserve all USB storage, OTG, and media indexing components (`com.android.externalstorage`, `com.android.documentsui`, `com.android.providers.media`, `com.android.providers.downloads`, and MediaTek USB/file managers).
4. **Restoring Physical USB Power**:
   At the end of the debloating session, ensure both USB debugging and Wireless/Network ADB debugging are completely turned off and reboot. Some hardware cuts power or limits USB bus current while USB debugging is active, which can disable connected flash drives or external drives.

## Applying the debloat list

Connect over ADB and apply with `tools/disable.sh`:

```bash
TV_HOST=<tv ip> tools/disable.sh examples/lumio-arc-5/debloat.txt
```

To re-enable all packages disabled by this list:

```bash
TV_HOST=<tv ip> tools/restore.sh examples/lumio-arc-5/debloat.txt
```

## Installing the Launcher

Build and install `com.gathin.tvhome` with `launcher/build-and-install.sh`:

```bash
TV_HOST=<tv ip> launcher/build-and-install.sh
```

## Closing ADB Afterwards

After completing the setup, disable USB debugging and Wireless debugging in Developer Options, reboot the projector, and verify that port 5555 is closed using `tools/adb-closed.py`:

```bash
python3 tools/adb-closed.py <tv ip>
```

## An Arc 7 on build `UKNV.260603.001`

The owner of a Lumio Arc 7 (the same SDMC himalaya board, Google TV 14, build `UKNV.260603.001`,
older than the Arc 5 build above) disabled sixteen packages on his set in three batches with
`tools/disable.ps1`, a screenshot after each, and everything he sent was still disabled after several
reboots. Fourteen of them are the sixteen in this folder's list: he added two of his own
(`com.google.android.syncadapters.calendar`, `com.google.android.play.games`) and left
`com.android.printspooler` and `com.google.android.videos` on, which is what he uses rather than a
difference of board. Everything in the safeguards above held too - the SDMC packages, the HDMI input
player, TLDR and the Lumio updater stayed on, and the factory apps (`com.dangs.factorytest`,
`com.sdmc.sdmcfactory`, `mediatek.factorymenu.ui`) were never opened. His install is the soft takeover
this list assumes: `launcherx` and `setupwraith` enabled, `stock_home_redirect = launcherx`, installed
with `-StockLauncher none -HomeKeyService`.

**What a full takeover costs on this board.** He tried it - `FORCE_SETUPWRAITH=1` once the connected
Wi-Fi turned out to be system-owned, then `launcherx` - and it freed about 375 MB of RAM (used 69% to
56%), but with `launcherx` off the Settings, Guide and all-apps keys do nothing, the Google Home panel
is gone, and the ambient screensaver's Google Photos settings cannot be opened. The routing behind
that is in `dumpsys window policy` on this build: `KEYCODE_NOTIFICATION` (83), `KEYCODE_GUIDE` and
`KEYCODE_ALL_APPS` go to `launcherx`'s `GlobalKeyListener_Receiver`, `KEYCODE_SETTINGS` (176) goes to
`com.mediatek.tv.service`'s `GlobalKeyReceiver`, which ends in `launcherx`'s `DashboardHandler` as
well, and the screensaver's own page is unreachable because `dreamx`'s `.settings.SettingsActivity` is
not exported and `android.settings.DREAM_SETTINGS` does not resolve. He went back to the soft
takeover: on this board those keys are worth more than the memory.

**A held Volume button steps once.** `key_filter = true` steps once per press on this set, as it does
on the TCL G09 ([that note](../../docs/devices/tcl-55p71b-g09-key-repeat.md)); `key_filter = false`
brings the ramp back.

**Restart asks nothing.** Settings -> System -> Restart restarts at once on this build, so a script
that sends those keys has no way to stop it. The `com.android.tv.settings.REBOOT_DEVICE` broadcast does
nothing when an ordinary app sends it, and `GLOBAL_ACTION_POWER_DIALOG` shows a single unlabelled
button.

**Picture off has no handler here.** TV Settings asks for `com.google.android.tv.BACKLIGHT` for the
projector's picture-off mode (picture off, sound on) and nothing answers it on this board; he found no
package or intent that does it. Worth a line here if someone does.

His report, with the `dumpsys` readings this section quotes, is
[#4775](https://github.com/Gathin23/cleanyourtv/issues/4775).

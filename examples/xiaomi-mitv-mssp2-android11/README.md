# Xiaomi MiTV-MSSP2 (volver) on the Android 11 firmware

`tools/tv.py --probe` reports `ro.product.model = MiTV-MSSP2`, `ro.product.device = volver`, Android 11
(SDK 30), `ro.build.display.id = RTT2.211214.001.933 release-keys`, `ro.adb.secure = 1`, a low-RAM build, on
Wi-Fi. The list for the same model on Android 9 is in `examples/xiaomi-mitv-mssp2/debloat.txt`; this firmware
has a different set of Xiaomi packages, so it has its own folder.

**Status:** applied 2026-11-05 in three batches (telemetry; PatchWall and content rows; preloads), with a
screenshot of Home after each, then `launcher/build-and-install.sh` with the dock set to Netflix, Prime Video,
YouTube and Disney+. Two reboots: Home came up as `com.gathin.tvhome` straight after the boot screen, with no
Live TV in between. On the real remote: Home, the Netflix button, Input and an HDMI port, Settings and the
Google Assistant voice search all worked with the stock launcher disabled, with no key helper switched on.
Updated 2026-11-12: a week of daily use with no problems reported by the owner. ADB was closed after the
first day, so the list was not checked again over ADB.

Live TV channel keys on this firmware: see the notes in `examples/xiaomi-mitv-mssp2/README.md`, from another
unit on the same `RTT2.211214.001.933` build.

The debloat list disables 21 packages. Prime Video and YouTube Music are commented out because this owner uses
them.

## A second unit: the Input button needs `handle_view_inputs`

A second MiTV-MSSP2 on the same `RTT2.211214.001.933` build, set up on 2026-11-20 over Wi-Fi with nothing on
its USB ports. It had these packages from the list disabled: the telemetry and content-row sections as they
are, plus TV Manager, the print spooler, Play Games and Play Movies. Mi Music, Mi Gallery and the Mi video
player were kept because this owner uses them, and DocuBay was not installed. The reference launcher was
then installed with `launcher/build-and-install.sh`, which disabled `com.google.android.tvlauncher`.

On this unit, the remote's Input button did nothing anywhere: on Home, inside apps and in Live TV.
`dumpsys window policy` routes `KEYCODE_TV_INPUT` to
`com.xiaomi.android.tvsetup.partnercustomizer/.GlobalKeyReceiver`, and `logcat` showed each press as:

```
MiTVWindowPolicyInjector: mKeyHandlerManager.handleAction178
GlobalKey: receive KEYCODE_TV_INPUT start activity
ActivityTaskManager: START u0 {act=com.android.tv.action.VIEW_INPUTS flg=0x10000000} from uid 1000
GlobalKey: ActivityNotFound
```

The receiver starts a `VIEW_INPUTS` intent with no component in it, and nothing answered it once
`tvlauncher` was disabled. `handle_view_inputs` set to `true` in `config.xml` (or in a theme's
`config.json`) fixes it, with no key helper: `cmd package query-activities -a
com.android.tv.action.VIEW_INPUTS` then lists `com.gathin.tvhome/.InputsRequestActivity`. Checked on the real
remote: the Input button opened the launcher's Inputs menu on Home and inside an app, picking an HDMI port
switched to it, and holding Volume Up still ramped.

This report does not explain why the Input button worked on the first unit without the switch.
These are observations from one setup session, not several days of use.

## The updater re-enables PatchWall and Mi TV+

The Xiaomi updater (`com.xiaomi.mitv.updateservice`) was kept for firmware updates. In the first hour it
installed a new PatchWall (09:12) and a new Mi TV+ (09:20), and each update put the package back to enabled:
`dumpsys package com.mitv.tvhome.atv` showed a fresh `lastUpdateTime` and the updater as `lastDisabledCaller`.
Both stayed disabled after a check with `--fix` and a reboot. Run the check now and then:

```
TV_HOST=<tv ip> tools/venv/bin/python -I tools/check.py --fix examples/xiaomi-mitv-mssp2-android11/debloat.txt com.gathin.tvhome
```

## Undo

```
TV_HOST=<tv ip> tools/restore.sh examples/xiaomi-mitv-mssp2-android11/debloat.txt
```

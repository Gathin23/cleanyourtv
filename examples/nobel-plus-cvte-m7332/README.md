# NOBEL+ (CVTE board, MediaTek m7332)

A budget Android TV the firmware identifies only as `m7332_eu` (`ro.product.model` is `SMART_TV`, manufacturer
`MediaTek`) — nothing in `getprop` says the retail name "NOBEL+". **Android 9** (SDK 28), firmware
`m7332_eu-userdebug 9 PPR2.180905.006.A1 TVOS-04.16.031.01.12 dev-keys`, a **userdebug / test-keys** build,
1920×1080 @ 240 dpi, ~1.3 GB RAM. A CVTE board (the `com.cvte.*` family), the same software family as
`examples/xvision-50xyu765`; stock launcher `com.cvte.tv.launcher.drift`.

## ADB

Network ADB answers on port 5555. `ro.adb.secure` is **unset** on this userdebug build, so while debugging is on,
any device on the LAN can open a shell with no prompt. Switch USB debugging off when finished and check with
`tools/adb-closed.py <tv ip>`.

## Home (CVTE)

The stock launcher stays **enabled** (the CVTE rule). From the repo root:

```sh
TV_HOST=<tv ip> STOCK_LAUNCHER=none HOME_KEY_SERVICE=1 launcher/build-and-install.sh
TV_HOST=<tv ip> tools/theme.sh examples/nobel-plus-cvte-m7332
```

`set-home-activity` covers the plain HOME intent only; this board's Home key also sends `MAIN + HOME +
COMMON_HOME`, so press Home on the real remote once and pick **Home → Always** (an injected OK is intercepted by
CVTE's key handling). The set boots to the stock launcher; `stock_home_redirect` (in `config.json`) with
`HOME_KEY_SERVICE=1` hands boot back to the new launcher. `key_filter` stays false so held Volume Up still ramps.

## Settings

`android.settings.SETTINGS` resolves to the vendor `com.cvte.settings` (Wi-Fi, picture, sound). The AOSP TV
settings package has no top-level screen — only leaf activities — so hold OK on Settings → "Native settings" opens
Developer options. That needs a `config.xml`-only key: add this line inside `settings_fallback_components` in
`launcher/app/src/main/res/values/config.xml` before building.

```xml
<item>com.android.tv.settings/com.android.tv.settings.system.development.DevelopmentActivity</item>
```

## Inputs

HDMI 1–3 (`HW6`–`HW8`), AV and the tuner are registered with TvInputManager, but nothing on the set answers the
passthrough channel URI, so `config.json` sets `source_panel_service` to CVTE's own source picker
(`com.cvte.tv.globalui/.InputSourceActivity`).

## The list

`debloat.txt` disables the CVTE ad screensaver, the TV-Assistant cleaner, the retail demo, and the feedback,
timing-telemetry and customer-service screen-recorder packages. The casting, streaming, voice-search and
firmware-update packages stay commented out (each owner's choice). Apply and undo:

```sh
TV_HOST=<tv ip> tools/disable.sh examples/nobel-plus-cvte-m7332/debloat.txt
TV_HOST=<tv ip> tools/restore.sh examples/nobel-plus-cvte-m7332/debloat.txt
```

## Second unit: Nordmende SMART TV

Same build string as above, on board `TP.SK706S.PC822` (`ro.cvte.boardname`). `getprop` does not give the retail name
here either, and `ro.product.model` is `SMART TV`. Applied on 2027-01-01 and tested the same day only.

- **Stock launcher:** `com.cvte.tv.launcher.space`, not `.drift`. It stays enabled. In `config.json`, set
  `stock_home_redirect` to `com.cvte.tv.launcher.space` before pushing it.
- **The list:** five of the six packages were on this set; `com.cvte.tv.remotedebug` is not installed. After two reboots
  all five still read as disabled. `com.mediatek.TimeMeasurementAgent` is a persistent app, and its process is running
  again after each reboot anyway.
- **Home:** after the second reboot `stock_home_redirect` brought up the reference launcher without a key press. The
  Settings and Inputs buttons open the vendor settings and CVTE's source picker.
- **Reboot:** after the first `tools/tv.py --reboot` the set stayed dark and off the network until it was switched on with
  the remote.
- **`com.cvte.tvservice` crashes at boot:** six native crashes in its own plugin within about 20 seconds, then it stays
  down. The crash records from the boot before the list was applied show the same six, so the list is not the cause.

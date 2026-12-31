# Acer ATV R1 (Android TV 9): same-day notes

This India-market Acer TV reports SCBC device `R1`, model `ATV R1`, manufacturer `SCBC`,
Realtek `rtd284o`, Android TV 9 (SDK 28), build `PTT1.210114.001` (incremental `307`,
fingerprint `ACER/ACER/R1:9/PTT1.210114.001/307:user/release-keys`, security patch `2021-03-05`,
1.5 GB RAM with `ro.config.low_ram=true`, 1280×720 panel at 213 dpi). It shares the same
model, device code and build string as the [Thomson ATV R1 example](../../examples/thomson-atv-r1/debloat.txt),
but differs in one load-bearing package discovered during same-day testing on 2026-12-31.
This is a same-day note, not yet a several-day debloat list.

## `com.apps.puresound` draws the volume bar and mute icon

The [Thomson ATV R1 list](../../examples/thomson-atv-r1/debloat.txt) disables
`com.apps.puresound`. On this Acer ATV R1 unit, disabling `com.apps.puresound` leaves volume
changes and mute functional at the audio level, but **removes both the on-screen volume bar
and the mute icon overlay**:

- Pressing Volume Up/Down or Mute logs:
  `ActivityManager: Sending non-protected broadcast com.apps.puresound.createWindowManagerView from system ... com.android.systemui`
- `com.apps.puresound` runs as `userId=1000` (`android.uid.system`) from
  `/product/app/PureSound` and starts `com.apps.puresound/.WindowManagerService` from its
  `BOOT_COMPLETED` receiver (`com.apps.puresound/.BootReceiver`).
- **Fix:** `pm enable --user 0 com.apps.puresound`, followed by one reboot (shell uid `2000`
  cannot send `BOOT_COMPLETED` directly to start the overlay service). After reboot,
  `com.apps.puresound/.WindowManagerService` is active again and both the PureSound 2.0
  volume bar and mute icon return.

Keep `com.apps.puresound` enabled on Acer ATV R1 units.

## Power-on, Home handover and kept packages

- Stock launcher: `com.google.android.tvlauncher` (plain Android TV 9, not Google TV).
  `com.gathin.tvhome` took Home cleanly after `launcher/build-and-install.sh` (or
  `launcher/build-and-install.ps1`) disabled `com.google.android.tvlauncher`.
- Power-on behavior: after reboot, this firmware automatically starts
  `com.android.tv/.MainActivity` (Live TV) over Home. Enabling `power_on_home` (`true`) with
  `key_filter` set to `false` and `HOME_KEY_SERVICE=1` brought `com.gathin.tvhome` back to
  the front automatically on reboot with no key filtering side effects.
- Live TV package: `com.android.tv` (HDMI 1–3 and AV via `com.realtek.tv.passthrough`;
  tuners via `com.realtek.dtv`, `com.realtek.tv.atv`, `com.realtek.tv.atsc`, `com.realtek.tv.isdb`).
- `com.google.android.tungsten.setupwraith` owns the saved Wi-Fi network
  (`cname=com.google.android.tungsten.setupwraith`) and does not claim HOME on this build; it
  was left enabled.
- Factory packages (`com.apps.factory.ui`, `com.realtek.factorytools`, `com.rtk.engmenu`)
  were never launched and were excluded from Home and the App library via `hidden_apps` and
  `library_excluded_apps`.
- Voice Assistant (`com.google.android.katniss`, `com.google.android.speech.pumpkin`,
  `com.google.android.tts`, `com.google.android.tv.remote.service`) and Chromecast built-in
  (`com.google.android.apps.mediashell`) were kept enabled.
- FastCast (`com.creative.fastscreen.tv`, v`1.91.211025`) on this unit offers Chromecast,
  iPhone Share, Cast Local Media, QR Cast and HotSpot only — no Miracast/WFD sink activity.

## Same-day debloat and reboot check

Forty-nine packages from the `thomson-atv-r1` family plus owner-selected unused apps
(excluding `com.apps.puresound`, which was re-enabled) were disabled with
`pm disable-user --user 0` in four batches and persisted identically across multiple reboots:
available RAM rose from ~544 MB to ~625 MB right after reboot and free `/data` space rose from
~825 MB to ~927 MB.

## WebView and media notes

- Active WebView: `com.google.android.webview` `138.0.7204.179` (`Multiprocess enabled: false`,
  in-process on `ro.config.low_ram=true`). System fallback is `81.0.4044.111`.
- Hardware video decoding (`OMX.realtek.video.decoder`): H.264, HEVC, VP9, MPEG-2, MPEG-4,
  H.263, and Dolby Vision (no hardware AV1 decoder).
- Network ADB (`port 5555`) is active when USB debugging is enabled (`ro.adb.secure=1`).
  Close debugging and check with `tools/adb-closed.py <tv ip>` after finishing setup.
- Follow-up over several days of normal use is pending before adding an `examples/acer-atv-r1/`
  debloat list.

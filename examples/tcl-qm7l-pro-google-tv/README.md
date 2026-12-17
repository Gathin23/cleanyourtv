# TCL QM7L Pro Google TV (US)

Tested on a US QM7L Pro running Google TV 14, firmware `UTT2.250416.001 AU27`. It reports the
same `G17_4K_US` Android product as the [US QM8L](../tcl-65qm8l-google-tv/). Use the
[QM7L Pro debloat list](debloat.txt) and [launcher config](config.json) for the setup tested here.

## Debloat and set up Home

Connect using [paired Wireless debugging](../../tools/native-adb.md) and export `TV_HOST` with
its current connect address and port, along with `TV_ADB_BINARY`. The saved Wi-Fi network belongs
to the Google setup wizard, which stays enabled alongside the Google TV launcher.

Android reported success when setting CleanYourTV as Home, but pressing Home still opened Google
TV. Install CleanYourTV with the Home button service and push the model config. It redirects from
Google TV Home to CleanYourTV with key filtering off. Google TV Home can flash briefly during the
redirect.

```sh
STOCK_LAUNCHER=none HOME_KEY_SERVICE=1 launcher/build-and-install.sh
tools/theme.sh examples/tcl-qm7l-pro-google-tv
tools/disable.sh examples/tcl-qm7l-pro-google-tv/debloat.txt
```

To undo the package changes, use `tools/restore.sh examples/tcl-qm7l-pro-google-tv/debloat.txt com.google.android.apps.tv.launcherx`.
Switch Wireless debugging off when done and use `tools/adb-closed.py <tv ip> <connect port>` to
verify the port is closed.

## Verification

Home returned to CleanYourTV from HDMI 1. The launcher listed all four HDMI inputs and displayed
the configured names on connected ports. Wi-Fi reconnected after a reboot, all 16 packages stayed
disabled, and Home redirected to CleanYourTV after boot. The owner confirmed the setup worked in
use and observed the brief Google TV Home flash.

## Privacy audit

On this AU27 unit, `tools/privacy.py` confirmed that TCL Logkit and both Google TV feedback packages
were already disabled. Google Assistant and speech recognition remained enabled. A follow-up check
of package manifests, active services and scheduled jobs found the following:

- **TCL analytics.** `BIService`, `UsagestService`, `TrackDataService` and `IdentifierService` were
  running inside `com.tcl.ttvs` while `tcl_uxp_status` and `tcl_diagnostic_status` were both `0`.
  Its installed manifest also declares the `SystemUpdateActivity` and `NetworkUpdateActivity`
  firmware update screens. This unit keeps `com.tcl.ttvs` enabled.
- **Samba TV.** The installed manifests declare `SambaVideoService` in `com.tcl.ttvs` and a second
  `SambaTVService` in `com.tcl.initsetup`. Neither service appeared in the running-service dump.
  The package and feature lists showed neither `tv.samba.ssm` nor `tv.samba.ssm.ui`, and no
  `com.tcl.software.sambatv_acr` feature. The built-in audit reports the TTVS package as an ACR
  candidate based on its catalogue entry.
- **Google partner attribution.** `com.google.android.partnersetup/.RlzPingJobService` was scheduled
  in JobScheduler. The package remained enabled.

The checks establish what was installed, running or scheduled at the time. Network traffic was
outside the scope of this audit. The disabled-package list still matched the post-reboot list.

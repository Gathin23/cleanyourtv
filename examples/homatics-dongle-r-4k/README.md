# Homatics Dongle R 4K (Telly)

Telly bundles this dongle as "Dongle R 4K". It reports as Homatics / SEI Robotics `SEI700DHM`, device `YQB`,
Amlogic S905Y4, 2 GB RAM, Android TV 14 (SDK 34), build `UKG3.250826.001.7879`. The stock Home is
`com.google.android.tvlauncher/.MainActivity`; the only other HOME claimant is Settings' `FallbackHome`, and
the setup wizard does not claim HOME.

The [debloat list](debloat.txt) disables 14 packages: Google feedback and TV feedback consent, partner setup,
the three Privacy Sandbox modules, the NES bug report sender, stock-launcher recommendation rows, the SEI
Play auto-install config, the one-time initializer, print spooler, calendar sync adapter, Starz and Vudu.
Everything else installed stayed enabled: the other streaming apps, Google Assistant, Chromecast built-in,
AirCast/AirPlay, the phone remote, Backdrop ambient screensaver, Telly ECP Server, both firmware updaters,
Play Store/Services, Gboard, and the SEI/Amlogic remote, Bluetooth, HDMI and audio services.

`pm disable-user --user 0` works on this firmware. The list leaves the stock launcher out;
`launcher/build-and-install.sh` (or `launcher/build-and-install.ps1` on Windows) installs the CleanYourTV
launcher, verifies it, then disables `com.google.android.tvlauncher`. It was installed on 2026-12-19 and
used for five days with the reference launcher as Home, a six-app dock (Netflix, Disney+, YouTube, Prime
Video, Hulu, Max) and the Inputs pill hidden (the dongle has HDMI output only). After a reboot the packages
stayed disabled, the new Home came back, and Wi-Fi reconnected.

The working launcher layout is in [config.json](config.json): six columns and dock apps, an empty
`live_tv_package`, and `show_inputs_pill` false. Push it to the launcher with:

```text
TV_HOST=<tv ip> tools/theme.sh examples/homatics-dongle-r-4k
tools\theme.ps1 -TvHost <tv ip> examples\homatics-dongle-r-4k
```

**The NES core service does not remove this launcher.** `com.nes.coreservice` contains the
`EvoBlackListAppsFun` HOME-app uninstaller, but its gate (`i0()` / `o0()`) only runs for `Build.PRODUCT`
values `SEI500L`, `SEI700L`, `SEI700CAR`, `SEI700CR`, `SEI700PA`, `SEI700PR` or `SEI700CLARO`, or when a
TiVo retail/MSO property is set. This dongle is `SEI700DHM` with none of those properties, and
`com.gathin.tvhome` remained installed and Home across the reboot.

**ADB on this dongle.** Wireless debugging is encrypted and uses a changing port: pair once with Google's
`adb`, connect to the port on the main Wireless debugging screen, and point `TV_ADB_BINARY` at `adb.exe` with
`TV_HOST=<ip>:<port>`. After a reboot Wireless debugging was off and USB debugging alone opened port 5555.
Revoke the USB debugging authorizations, switch USB debugging off, reboot, and check from the computer with
`tools/venv/Scripts/python.exe -I tools/adb-closed.py <ip>` (exit 0 means closed).

Restore the list (the stock launcher is passed so it is re-enabled too):

```text
TV_HOST=<tv ip> tools/restore.sh examples/homatics-dongle-r-4k/debloat.txt com.google.android.tvlauncher
tools\restore.ps1 examples\homatics-dongle-r-4k\debloat.txt -Stock com.google.android.tvlauncher -TvHost <tv ip>
```

# TCL 43P7LS (Australia, G10, Google TV 12)

A **TCL 43P7LS** sold in Australia (2026): device `G10`, product `G10_4K_GB_NF_32BIT`, Realtek `rtd6748`,
1.8 GB RAM, Android 12 (Google TV, SDK 31), build `STT2.230203.001` (`AS50`), software `V8-R75PT01-LF1V545`,
`BT_RC833A_B2` Bluetooth + IR remote, on Wi-Fi with an HDMI ARC/eARC speaker.

`debloat.txt` disables **30 packages** and leaves `com.tcl.ttvs` (firmware updates and AirPlay key) and
streaming apps commented out for each owner to choose. Applied in small batches with screenshots between them
and lived with across multiple reboots and two days of use: all disabled packages, Home and Wi-Fi stayed
intact, and nothing was re-enabled by firmware. AdGuard Private DNS also worked on this set.

## Apply and undo

```sh
TV_HOST=<tv ip> tools/disable.sh examples/tcl-43p7ls-au/debloat.txt
TV_HOST=<tv ip> tools/restore.sh examples/tcl-43p7ls-au/debloat.txt com.google.android.apps.tv.launcherx
```

## Order that worked

1. **Forget and re-join Wi-Fi first.** On this unit `dumpsys wifi | grep -o 'cname=[^ ]*'` reported
   `cname=com.google.android.tungsten.setupwraith`. Forgetting the Wi-Fi network in **Settings > Network &
   Internet** and joining it again moved ownership to `com.android.tv.settings`, so disabling `setupwraith`
   kept Wi-Fi and ADB up across reboots.
2. **Switch the screensaver before disabling `dreamx`.** Set the launcher's clock screensaver first:
   ```sh
   TV_HOST=<tv ip> tools/venv/bin/python -I tools/tv.py 'settings put secure screensaver_components com.gathin.tvhome/.ClockDream'
   ```
3. **Install the launcher and disable the stock Home.** Build and install with `launcher/build-and-install.sh`
   (pass `HOME_KEY_SERVICE=1` if you want the Settings gear button to work inside other apps — see below).
4. **Close network ADB when done.** Switch Network debugging and USB debugging off in Developer options,
   revoke USB debugging authorizations, reboot, and confirm with `tools/venv/bin/python -I tools/adb-closed.py <tv ip>`.

## Remote buttons and HDMI eARC volume

Checked on the real remote and verified against `/system/usr/keylayout/Generic.kl`:

| Button | Keycode | Scancode | Notes |
|---|---|---|---|
| Netflix | `4062` | `242` | `TCL_NETFLIX` |
| YouTube | `4065` | `245` | `TCL_YOUTUBE` |
| Prime Video | `4099` | `752` | `TCL_PRIMEVIDEO` |
| Disney+ | `4141` | `762` | `TCL_DISNEY` |
| Stan | `4136` | `654` | `TCL_STAN` |
| TCL Channel | `4020` | `227` | `TCL_QUICK_MENU` (`startTChannel`) |
| Settings (gear) | `83` | — | `KEYCODE_NOTIFICATION` |

- **Without a key helper:** Home, Input (`com.tcl.suspension`), Back, mic (Assistant) and continuous
  held-volume ramping over HDMI eARC all work everywhere. The four app buttons and gear button work while
  the Clean Your TV Home screen is in front (via `app_keys` and `settings_key_keycodes`), and do nothing
  inside other apps.
- **With `HOME_KEY_SERVICE=1` + `volume_pauses_filter`:** Installing with `HOME_KEY_SERVICE=1` (which also
  writes `APP_AUTO_START` with `appops write-settings` so TclAppBoot keeps the service bound across reboots),
  `settings_key_keycodes: [83]`, `settings_key_panel: true` and `volume_pauses_filter: true` keeps the gear
  button opening the launcher's compact Quick Settings overlay inside every app. On this Android 12 build, a
  cold hold of Volume Up/Down still moves one step while the filter is active, but a quick tap followed by a
  hold within 4 seconds pauses filtering and ramps volume smoothly over HDMI eARC.
- **Power button (IR vs. Bluetooth):** On this Bluetooth + IR remote, holding the Power button to open the
  Restart / Power off dialog sends over IR rather than Bluetooth. Holding it off-axis does nothing even while
  D-pad and volume still work over Bluetooth; point the remote at the TV's IR receiver and hold Power.

## `show_stats` on Realtek `rtd6748`

With `show_stats: true`, Memory and Storage display normally, while CPU % is omitted: Android 12 SELinux
blocks `/proc/stat`, `/proc/loadavg` and `/proc/uptime` for non-root apps, `/sys/devices/system/cpu/cpu0/cpuidle/`
does not exist on this `rtd6748` kernel, and `scaling_governor` stays locked to `performance` at 1066 MHz.

# Xiaomi Mi 4K Laser Projector 150" (MiProjL1)

Tested on device `angleeUHD`, Android TV 9 (SDK 28), build `PQ3B.190705.003.3117`, with 2 GB RAM.
This is a different board from the MiProjM05 / `eva` in `examples/formovie-mprojm05`. It is also not the
Xiaomi Smart Projector L1 Pro (C045RGN / `tianshan`), a MediaTek Android 14 model in
`examples/xiaomi-smart-projector-l1-pro-tianshan`.

The debloat list was applied in small batches on 30 November 2026 and lived with afterwards; it was checked
again on 2 December 2026. Home, Wi-Fi, HDMI picture, autofocus, manual keystone and the physical remote's Home
and Back buttons worked, and nothing re-enabled itself across reboots.

A second unit, a Xiaomi Mijia 4K projector on the older build `PQ3B.190705.003.2978`, ran the list from
27 November 2026 for three weeks with nothing re-enabled. Its saved Wi-Fi belongs to `android.uid.system`, not
setupwraith. It also had Projectivy Launcher's accessibility service catching the Home key, which has to be
switched off before the launcher handover. The extra packages it disabled, `com.fengmi.autofocustest` among
them, are commented out at the end of `debloat.txt`.

## Apply, launcher handover and undo

Apply the packages first. The stock launcher is deliberately not an active line in the list:

```bash
TV_HOST=<projector ip> tools/disable.sh examples/xiaomi-mi-4k-laser-projector-150/debloat.txt
TV_HOST=<projector ip> launcher/build-and-install.sh
```

The install script discovers `com.google.android.tvlauncher` as stock Home, installs CleanYourTV and disables
stock Home only after the new launcher answers Home. Keep `com.google.android.tungsten.setupwraith` enabled:
the script checks whether it owns the saved Wi-Fi network before doing the handover.

Undo both the list and the stock-Launcher handover with:

```bash
TV_HOST=<projector ip> tools/restore.sh examples/xiaomi-mi-4k-laser-projector-150/debloat.txt com.google.android.tvlauncher
```

## Packages this projector needs

| Package | Why it stays |
|---|---|
| `com.google.android.tungsten.setupwraith` | On the tested unit it owns the active saved Wi-Fi network. Disabling it can forget the network and remove both Wi-Fi and ADB access. |
| `com.fengmi.projector.imaging` | Normal autofocus, automatic keystone and manual keystone activities. |
| `com.fengmi.projector176FGN` | A vendor overlay whose target is `com.fengmi.projector.imaging`, not a standalone app. |
| `com.fengmi.autofocustest` | Untested factory autofocus test; left enabled and never launched. Normal autofocus does not need it to be launched. |
| `com.fengmi.platform`, `com.fengmi.fmsettings` | Projector platform and settings. |
| `com.formovie.fmutils`, `com.formovie.launchboard` | Formovie utilities and app launcher board. |
| `com.fengos.fmexplorer` | Formovie file manager and USB media player. |
| `com.droidlogic.tvinput`, `com.android.tv`, `com.google.android.tv` | HDMI/input handling and Live Channels. |
| `com.google.android.tv.remote.service` | Phone-remote service; an owner choice, kept on the tested unit. |

No firmware updater was disabled, and the Android and projector settings packages were kept. Installing an
actual firmware update was not tested.

`com.fengmi.testsuite` is disabled by the list and was never launched. Factory or test activities can set flags
that ADB cannot undo; do not open them to see what they do. `com.google.android.leanbacklauncher` is also left
alone because this projector family can re-enable it at boot.

## Autofocus and keystone

The imaging app exports these activity aliases:

| Component | Result on MiProjL1 |
|---|---|
| `com.fengmi.projector.imaging/.alias.FocusActivity` | Normal autofocus; opened successfully after Camera2 was disabled and after reboot. |
| `com.fengmi.projector.imaging/.alias.KeystoneActivity` | Manual keystone; opened successfully after reboot. |
| `com.fengmi.projector.imaging/.alias.AutoKeystoneActivity` | Present, but not tried. |

They can be opened directly without a key helper:

```bash
TV_HOST=<projector ip> tools/tv.py 'am start -n com.fengmi.projector.imaging/.alias.FocusActivity'
TV_HOST=<projector ip> tools/tv.py 'am start -n com.fengmi.projector.imaging/.alias.KeystoneActivity'
```

The tested installation did **not** enable `HOME_KEY_SERVICE=1`. On the related MiProjM05, binding the key helper
makes a held Volume key move only one step instead of repeating. Until that trade-off is tested on MiProjL1,
prefer the normal installation and open the imaging activities without a helper. The related model's remote
findings are in `examples/formovie-mprojm05/README.md`.

## HDMI and Inputs

The launcher's standard Inputs menu listed the DroidLogic HDMI input and opened a real source successfully.
No device-specific `input_action`, source-panel fallback or input-number map was needed. Keep the DroidLogic
input service and both TV packages above. No broadcast tuner was tested.

## Network ADB comes back at boot with USB debugging

With USB debugging enabled, this build sets `service.adb.tcp.port=5555` and accepts network ADB connections,
including after a reboot. It is not enough to close the current connection or assume that a reboot closes it.

When finished, revoke USB debugging authorizations on the projector, switch USB debugging off, reboot, and check:

```bash
tools/adb-closed.py <projector ip>
```

Only its `closed` result counts. This check reported port 5555 closed after the final reboot on the tested unit.
No separate Wireless debugging endpoint was found on this Android 9 build.

## Launcher stats on this firmware

Setting `show_stats` to `true` in `launcher/app/src/main/res/values/config.xml` shows memory and storage here.
The CPU field is omitted because this firmware does not let the ordinary launcher app read either `/proc/stat`
or the cpuidle fallback counters. That is expected Android behavior, not a package removed by the debloat list.

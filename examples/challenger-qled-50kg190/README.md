# Challenger QLED 50KG190 BT T2 (KTC `elliniko`, MediaTek MT5896)

Hardware and debloat notes for the 50-inch QLED set Challenger sells in Colombia, built by KTC.

| Field | Observed value |
|---|---|
| Retail Brand / ODM Maker | `Challenger` (Colombia) / `KTC` |
| Model String | `4K SMART TV` (`ro.product.model`); sold as QLED 50KG190 BT T2 |
| Product Identifier | `KTC_CHALLENGER_4K_COL_24GV1` |
| Board / Codename | MediaTek MT5896 (`ro.board.platform=merak`, device `elliniko`) |
| Operating System | Google TV on Android 14 (API 34) |
| Firmware Build | `UKN6.260116.009` |
| Architecture | `armeabi-v7a` (32-bit runtime) |
| Live TV | `com.mediatek.tv.oneworld.tvcenter` |

## Notes

- **A third `elliniko` set.** Same KTC board as `examples/siragon-4k-smart-tv-elliniko` and
  `examples/jvc-4k-smart-tv-elliniko`, on its own firmware build, so the three lists differ: this owner
  keeps casting and the voice assistant, and turns the OEM factory tools off.
- **Factory tools off, remote still whole.** `com.ktc.serialport`, `com.ktc.tv.factory`,
  `ktc.factorymenu.ui` and `mediatek.factorymenu.ui` were never started, only disabled, and volume,
  input/TV and Settings kept answering. The Siragon list on the same board keeps them for the hardware
  hotkeys, so comment those four lines out first if a key goes quiet.
- **Wi-Fi and the setup wizard.** Check `dumpsys wifi` for the saved network's `cname=` before disabling
  `com.google.android.tungsten.setupwraith`: on some Google TV builds the network belongs to it. Here the
  TV stayed online through the disable and the reboot. Turning setupwraith back on hands it Home, so run
  `cmd package set-home-activity` for the launcher afterwards.
- **Settings key.** On this unit the remote's Settings button arrives as scancode 240; the launcher's own
  panel opens when `HOME_KEY_SERVICE=1` and that scancode is in `settings_key_scancodes` before
  `launcher/build-and-install.sh` installs it. The plan is in `docs/launcher.md`.
- **The launcher.** Installed with `launcher/build-and-install.sh`; the stock
  `com.google.android.apps.tv.launcherx` stayed disabled through the reboot.

`debloat.txt` is the list: 9 packages. Its Undo line is the way back:

```sh
TV_HOST=<tv ip> tools/restore.sh examples/challenger-qled-50kg190/debloat.txt com.google.android.apps.tv.launcherx
```

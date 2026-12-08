# TCL 43P7L (G10, Google TV 12)

A **TCL 43P7L** sold in Slovakia: device `G10`, product `G10_4K_GB_32BIT`, firmware `STT2.230203.001 AS50`,
software `V8-R75PT01-LF1V534`, IR remote, on Wi-Fi. It ran `debloat.txt` with the Clean Your TV launcher as Home
for two days, across three reboots and one power cut. The owner had ttvs, Netflix, Prime Video and the phone
remote off as well; those lines are commented out in the list because each owner decides them.

The list disables 20 packages.

## Order that worked

1. Install the launcher and confirm Home: `launcher/build-and-install.sh`, with no key helper (see Remote buttons).
2. `tools/disable.sh` with the list, in small batches, a screenshot after each.
3. Before the last block, check who owns the saved Wi-Fi: `tools/tv.py "dumpsys wifi | grep -o 'cname=[^ ]*'"`.
   On this unit it was setupwraith, so the network was forgotten and joined again in Settings first. After that
   setupwraith and launcherx went in one run, and Home and Wi-Fi came back on their own after each reboot.

## AirPlay and ttvs

This unit shipped without its Apple AirPlay key. `com.tcl.ttvs` downloads it from TCL through its provider
(`com.tcl.xian.StartandroidService.MyContentProvider`), so with ttvs disabled first, **Settings > System >
Apple AirPlay and HomeKit** shows error 903 and AirPlay stays off. What worked:

1. Re-enable ttvs: `TV_HOST=<tv ip> tools/tv.py 'pm enable com.tcl.ttvs'`.
2. Open the AirPlay page in Settings once and wait until it shows AirPlay on.
3. Disable ttvs again.

The key stayed through every reboot afterwards with ttvs disabled. A factory reset would need the same steps.
ttvs also holds TCL's firmware updater (`SystemUpdateActivity`), which is the other reason the list leaves it
commented out: with it off, re-enable it for an update and disable it again afterwards.

## Remote buttons

The launcher answers these itself while it is on screen, from `app_keys` and `settings_key_keycodes` in this
folder's `config.json` (push it with `tools/theme.sh`, or copy the keys into
`launcher/app/src/main/res/values/config.xml` before building). Checked with the real remote:

| Button | Keycode | What it does here |
|---|---|---|
| YouTube | 4065 | YouTube |
| Netflix | 4062 | HDMI 1 (Netflix is disabled on this set) |
| Prime Video | 4099 | HDMI 1 (Prime Video is disabled on this set) |
| Settings (gear) | 83 | TV Settings |

- **Only on Home.** Inside an app or on an HDMI input these four do nothing; Home first.
- **No key helper on this set.** With `INPUT_KEY_SERVICE=1` (and the same with `HOME_KEY_SERVICE=1`) the buttons
  would work everywhere, but held Volume Up/Down then moved one step per press instead of ramping, and the
  YouTube and gear buttons stopped working. The helper was removed and the accessibility settings put back,
  which brought the ramp back. The same trade-off is written up for the G09 in
  `docs/devices/tcl-55p71b-g09-key-repeat.md`.
- Pressing the gear several times quickly opens TCL's own "Contact us" dialog: that is the firmware.
- Home, Input (TCL's source panel, `com.tcl.suspension`), D-pad and volume work everywhere with no helper.

## Dock and power-on

- `config.json` puts **HDMI 1** first: `com.tcl.tv` with an `input:` launch action, so the tile switches straight
  to HDMI 1 (`HW15` on this set; find yours with `tools/tv.py 'dumpsys tv_input'`). TCL's dashboard, quick panel
  and MagiConnect tiles are hidden, not disabled: Input and T-Cast need them.
- HDMI-CEC on, with **CEC auto wake-up** on (`hdmi_control_auto_wakeup_enabled` 1): the set-top box on HDMI 1
  wakes the TV.
- From standby the TV comes back to the last input (HDMI 1). After a power cut it boots to Home;
  `boot_to_live_tv` with the HDMI 1 launch action would open HDMI 1 instead.
- AirPlay worked with the list applied, once the key was there. Miracast and T-Cast were kept; not tested.

## Second unit

A second **TCL 43P7L**, sold in Czechia (EPREL model `43P7LX1`), with the same product and firmware and
software `V8-R75PT01-LF1V558`, on Ethernet. Its owner kept the **stock Google TV launcher as Home** and installed
no key helper, so it ran the list without the last block (setupwraith and launcherx), plus the lines at the end of
`debloat.txt` marked for it. One reboot check: every package it disabled stayed off, Home stayed on launcherx and
HDMI 1 (`HW15`) still switched.

Remote buttons with the stock Home, after `com.tcl.partnercustomizer` was disabled (checked with the real remote):

| Button | Keycode / scancode | What it does here |
|---|---|---|
| YouTube | scancode 245 | YouTube, still |
| Netflix | 4062 / scancode 242 | nothing |
| Prime Video | 4099 / scancode 752 | nothing |
| TCL Channel | 4020 / scancode 227 | nothing |
| Disney+ | scancode 762 | nothing |
| Unlabelled media button | scancode 236 | nothing (it opens `com.tcl.ui_mediaCenter`, disabled here) |
| Input, mic, volume, Home | | unchanged |

- With partnercustomizer enabled, the Netflix, Prime Video, Disney+ and TCL Channel buttons open the app, or its
  Play Store page when the app is missing or disabled. This owner wanted them dead; re-enable partnercustomizer
  to get them back.
- On this unit the YouTube button kept working with partnercustomizer disabled, so on the stock Home it does not
  depend on it.
- The owner kept YouTube, the Assistant and `com.google.android.tv.remote.service` (mic button, phone remote),
  `com.tcl.ttvs` (firmware updates) and the ambient screensaver.


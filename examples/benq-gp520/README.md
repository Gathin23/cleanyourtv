# BenQ GP520 (Android TV 11 projector, Google TV launcher)

SDMC-built board (model `BenQGP01`, device `khandala`, MediaTek m7632), firmware RTMA.250416.017. The odm
layer is Dangbei DBOX02's, so [docs/devices/dangbei-dbox02.md](../../docs/devices/dangbei-dbox02.md) is a close
relative. `debloat.txt` has the six packages, what to keep and the quirks. This page is the remote.

## Remote buttons (RCI079, Bluetooth)

Android names the remote "RCI078/079" (Bluetooth `1d5a:c080`), the same name as on
[the GV32](../benq-gv32/README.md#remote-buttons-rci078079-bluetooth). It shows up as two input devices,
"RCI078/079 Keyboard" and "RCI078/079 Consumer Control". Their `/dev/input/eventN` numbers changed after the
remote reconnected, so match them by name. The key layout file
(`/vendor/usr/keylayout/Vendor_1d5a_Product_c080.kl`) can't be read without root.

Each button was pressed in turn and matched to the numbered remote diagram in the GP520 user manual with
`getevent -lt` and `logcat`, with launcherx disabled. The HID usage is what `getevent` prints as `MSC_SCAN`; the
number after the Linux key is the scancode Android reports, which `app_keys` takes as `scan:<n>`. The Android
key is shown where a handler logged one.

| # | Button | HID usage | Linux key (scancode) | Android key | What it does without launcherx |
|---|---|---|---|---|---|
| 1 | Power | `0x0C0030` | `KEY_POWER` (116) | | Standby (not a reboot) |
| 2 | Profiles | `0x0C019C` | `KEY_LOGOFF` (433) | | Nothing visible; the SDMC service logs it |
| 3 | Arrows | `0x0C0042`–`0x0C0045` | `KEY_UP` (103), `KEY_DOWN` (108), `KEY_LEFT` (105), `KEY_RIGHT` (106) | | D-pad |
| 4 | OK | `0x0C0041` | `KEY_SELECT` (353) | | OK |
| 5 | Back | `0x0C0224` | `KEY_BACK` (158) | | Back |
| 6 | Zoom in | `0x07006C` | `KEY_F17` (187) | `ZOOM_IN` (168) | `com.sdmc.kt`'s zoom screen |
| 7 | Zoom out | `0x07006D` | `KEY_F18` (188) | `ZOOM_OUT` (169) | Zoom out |
| 8 | YouTube | `0x0C0007` | `KEY_UNKNOWN` (240) | | MediaTek's hotkey service opens YouTube |
| 9 | Prime Video | `0x07003E` | `KEY_F5` (63) | | The hotkey service starts `com.amazon.amazonvideo.livingroom.AMAZON_BUTTON`; nothing appears with Prime Video disabled |
| 11 | Source | `0x070041` | `KEY_F8` (66) | `TV_INPUT` (178) | tvcenter's inputs panel |
| 12 | Dashboard (gear) | `0x07006E` | `KEY_F19` (189) | | Nothing: the hotkey service asks for `TOGGLE_NOTIFICATION_HANDLER_PANEL`, which only launcherx answers |
| 13 | Voice search | `0x0C0221` | `KEY_SEARCH` (217) | | `WEB_SEARCH` to katniss |
| 14 | Home | `0x0C0223` | `KEY_HOMEPAGE` (172) | `HOME` | Home |
| 15 | HDMI source | `0x0C008D` | `KEY_PROGRAM` (362) | `TV` (170) | Back to the HDMI input |
| 16, 17 | Volume up, down | `0x0C00E9`, `0x0C00EA` | `KEY_VOLUMEUP` (115), `KEY_VOLUMEDOWN` (114) | | Volume |
| 18 | Screen adjustment | `0x07006F` | `KEY_F20` (190) | `BUTTON_9` (196) | Auto focus and keystone |
| 19 | Netflix | `0x0C0008` | `KEY_UNKNOWN` (240) | `STEM_1` (265), logged by MediaTek's NetflixKeyReceiver | Opens Netflix |
| 20 | Projector Assistant | `0x070042` | `KEY_F9` (67) | `BUTTON_8` (195) | Short press: `com.benq.support_center`, or its Play Store page when it's missing. Long press: audio-only mode |

Number 10 on the diagram is the microphone hole and LED, not a button. YouTube and Netflix both arrive as
`KEY_UNKNOWN` (240), so a scancode map can't tell them apart; only their HID usages differ.

`dumpsys window` lists these global keys: `BUTTON_3`, `BUTTON_6`, `BUTTON_7`, `FOCUS` and `SETTINGS` go to
`com.mediatek.tv.service`, `BUTTON_4` to its NetflixKeyReceiver, `TV` and `TV_INPUT` to tvcenter, and `GUIDE`
and `NOTIFICATION` to launcherx.

The two dead buttons are the ones the GV32 maps with `app_keys` by scancode (gear `scan:189`, profile
`scan:433`), so its `config.json` should work here too. That wasn't tried on this unit.

## When you are done

Switch **USB debugging** off in Developer options, revoke the debugging authorisations there, restart, and check
that ADB is closed:

```bash
tools/venv/bin/python tools/adb-closed.py <projector-ip>
```

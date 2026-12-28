# CHIMEI 4K Smart TV (KTC, elliniko), Google TV 14: connecting and the gear key

One owner's set in Taiwan, set up on 2026-12-28 with the CleanYourTV launcher as Home. Same KTC board as the
[JVC](../../examples/jvc-4k-smart-tv-elliniko/README.md),
[Síragon](../../examples/siragon-4k-smart-tv-elliniko/README.md) and
[Challenger](../../examples/challenger-qled-50kg190/README.md) sets. These are notes on two things, not a tested
debloat list.

| Field | Observed value |
|---|---|
| Brand / maker | `CHIMEI` / `KTC` |
| Model | `4K SMART TV` (`ro.product.model`) |
| Product / device | `KTC_CHIMEI_4K_EU_24GV1` / `elliniko` (`merak`) |
| Android / API | `14` / `34` |
| Firmware build | `UKN4.250714.142` |
| Remote | `RC-39` (Bluetooth) |

## Connecting

Port 5555 never opened, with USB debugging on; Wireless debugging is the way in. In Developer options, turn on
USB debugging and Wireless debugging, then choose the pairing-code option inside Wireless debugging:

```sh
adb pair <tv ip>:<pairing port> <code>
adb connect <tv ip>:<connection port>
```

The two ports differ: the pairing port is in the pairing-code box, the connection port on the Wireless debugging
screen itself. The tools then run through the native backend, with `TV_ADB_BINARY` set to that `adb` and
`TV_HOST=<tv ip>:<connection port>` ([tools/native-adb.md](../../tools/native-adb.md)). Wireless debugging was off
again after each reboot, and came back on a new port when it was switched on.

## The gear key

With `com.google.android.apps.tv.launcherx` disabled, the remote's gear did nothing. `getevent -lt` shows a press
Android has no name for:

```text
EV_MSC       MSC_SCAN             000c009f
EV_KEY       KEY_UNKNOWN          DOWN
```

`000c009f` is not the number to use. What works is scancode **240**, in
`launcher/app/src/main/res/values/config.xml`, installed with `HOME_KEY_SERVICE=1`:

```xml
<integer-array name="settings_key_scancodes">
    <item>240</item>
</integer-array>
```

Tried first, without effect: scancode 397, which is the JVC's gear on the same board and firmware build, and
keycode 83 in `settings_key_keycodes`. The Challenger's gear is 240 too, so on an `elliniko` set try 240 and 397.

The owner pressed the real remote: the gear opens Settings and Home opens the launcher, also after a reboot with
both kinds of debugging off.

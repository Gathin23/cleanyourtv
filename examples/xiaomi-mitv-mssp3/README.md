# Xiaomi MiTV-MSSP3 (machuca): a second unit on the Android 11 firmware

`debloat.txt` in this folder was written on this firmware. This page is a second unit on the same build:
`tools/tv.py --probe` reports `ro.product.model = MiTV-MSSP3`, `ro.product.device = machuca`, Android 11
(SDK 30), `ro.build.display.id = RTT2.211214.001.1065 release-keys`, `ro.adb.secure = 1`, 1.8 GB RAM, on Ethernet.

**Status:** the launcher was installed on 2026-11-03 with the Windows twin of `launcher/build-and-install.sh`,
then checked the same day: Home after a reboot, the Inputs pill opening HDMI 1, an app and a video started from
Home, and the Input and Settings keys below, sent over ADB. Not yet several days of daily use.

## The remote's Input button needs `handle_view_inputs`

Once the stock launcher is disabled, the Input button does nothing until `handle_view_inputs` is on.

- `dumpsys window policy` (`mKeyMapping`) routes `KEYCODE_TV_INPUT` (178) and `KEYCODE_SETTINGS` to
  `com.xiaomi.android.tvsetup.partnercustomizer/.GlobalKeyReceiver`.
- On this build the receiver answers 178 with an implicit `com.android.tv.action.VIEW_INPUTS`: logcat shows
  `GlobalKey: receive KEYCODE_TV_INPUT start activity`, then `START u0 {act=com.android.tv.action.VIEW_INPUTS}`.
  The Android 9 build PI.7524 starts the stock launcher's input panel instead, see the Input button section in
  `examples/xiaomi-mitv-mssp3-android9/debloat.txt`.
- With `com.google.android.tvlauncher` disabled, nothing else on this firmware answers the action:
  `cmd package query-activities -a com.android.tv.action.VIEW_INPUTS` prints `No activities found`.
- With `handle_view_inputs` set to `true` in `launcher/app/src/main/res/values/config.xml` (or a theme), the
  launcher's `InputsRequestActivity` takes the action and the Inputs menu opens from any app. `INPUT_KEY_SERVICE`
  is not needed on this build, so the held Volume Up trade-off described for PI.7524 does not apply.
- Checked by sending `input keyevent 178` while another app was in front: `GlobalKeyReceiver` logged the key and
  Home came up with the Inputs menu open. The physical Input button was not pressed on this unit.
- The Settings button needs nothing: `input keyevent 176` (`KEYCODE_SETTINGS`) still opens TV Settings with the
  new Home.

## Other notes from this unit

- After a reboot the TV shows `FallbackHome` and then the Live TV app, not Home (`logcat -b events`,
  `wm_set_resumed_activity`: `com.mediatek.wwtv.tvcenter/com.mitv.livetv.nav.TurnkeyUiMainActivity`). Home is one
  press away. `boot_to_live_tv` and `power_on_home` were left off.
- Unlike what the header of `debloat.txt` reports, Netflix and Prime Video did not come back here: with
  `com.mstar.netflixobserver`, `com.netflix.ninja` and `com.amazon.amazonvideo.livingroom` all disabled, all three
  were still in `pm list packages -d` after a reboot. One reboot was checked.

## A third unit: what the remote's app buttons send

Another MiTV-MSSP3 (`machuca`) on the same build, `RTT2.211214.001.1065`, with a Bluetooth remote that
`getevent -pl` lists as `Xiaomi RC`. Scancodes were read with `getevent -lt` while pressing the real remote on
2026-12-22, and keycodes from the firmware's own `MiTVWindowPolicyInjector` and `GlobalKey` lines in logcat.

| Button | Scancodes, in order | Keycodes | With no key helper |
|---|---|---|---|
| Netflix | 393, then 416 | 190, then 193 | the Live TV app starts, then Netflix |
| Prime Video | 400, then 207 | 191, then 194 | the Live TV app starts, then Prime Video |
| Live TV | 580 | 192 | the Live TV app |

One press of Netflix or Prime Video is two keys: the first is released before the second goes down. With PatchWall
disabled, `GlobalKeyReceiver` answers the first one with the Live TV app. To give such a button another app, map the
second scancode and swallow the first, or Live TV still starts underneath. In a theme's `config.json`, with
`HOME_KEY_SERVICE=1` or `INPUT_KEY_SERVICE=1` at install:

```json
{
  "key_filter": true,
  "app_keys": [
    "scan:393:ignore",
    "scan:416:org.videolan.vlc",
    "scan:400:ignore",
    "scan:207:org.videolan.vlc",
    "scan:580:org.videolan.vlc"
  ]
}
```

Checked with the real remote and `HomeKeyService`: with entries of this form for an installed player, all three
buttons opened it, and logcat showed no Live TV, Netflix or Prime Video start behind it. The helper gets these keys
before `GlobalKeyReceiver` does. If a mapped button still does its old job, look at
`dumpsys input | grep InputFilterEnabled`: `false` means no helper is filtering keys.

Unlike the second unit above, this one was on Home, not the Live TV app, after each of two reboots. The first look was
68 seconds after the start, so what came up before that was not seen.

**Not checked:** held volume with `key_filter` on, power-on from standby, and the launcher on current `main`: these
runs used a personal build of it.

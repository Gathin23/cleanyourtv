# Redmi TV X65 (MiTV-NSOP0, furyroad), China, Android 9

From @jiabirc6's report in [#5408](https://github.com/Gathin23/cleanyourtv/issues/5408),
2027-01-01: a same-day session on one set, twelve packages disabled. Not a several-day list; the
reporter says multi-day and OTA persistence are not yet verified. This is **not** the
[`redmi-mitv-antl0`](../../examples/redmi-mitv-antl0/debloat.txt) (`starwars`, Android 5.1.1),
[`redmi-mitv-mftp0`](../../examples/redmi-mitv-mftp0/debloat.txt) (`alita`) or
[`redmi-mitv-mooq3`](../../examples/redmi-mitv-mooq3/debloat.txt) set.

Nothing on this page was measured here: the report is the only source, and no package state or
setting was read on a set by anyone but its owner.

| Field | Observed value |
| --- | --- |
| Retail model | Redmi TV X65 |
| System model / codename | `MiTV-NSOP0` / `furyroad` |
| Platform | Novatek (the reporter's own reading) |
| Android / API | Android 9 / 28, China-market firmware |
| Build | `22.7.26.1365`, MiTV OS `2.13.1365`, fingerprint `Xiaomi/furyroad/furyroad:9/PPR1.180610.011/1365:user/release-keys` |
| Display | `1920x1080` |
| Memory and storage | 1.3 GB RAM, 26 GB storage (16 GB free on `/data`) |
| ABI | `armeabi-v7a` only (32-bit) |
| ADB | `ro.adb.secure=1`, port 5555; closes again after every reboot |
| Stock Home | `com.mitv.tvhome/.MainActivityUserMode`, kept installed and enabled |

## Disabled

One `pm disable-user --user 0` per package, the twelve read back in the same session:

```text
com.miui.systemAdSolution
com.miui.tv.analytics
com.miui.analytics
com.xiaomi.statistic
com.xm.webcontent
com.mitv.cloudcontrol
com.mitv.shoplugin
com.xiaomi.mitv.shop
com.mipay.wallet.tv
com.xiaomi.mitv.tvpush.tvpushservice
com.xiaomi.mibox.gamecenter
com.xiaomi.gamecenter.sdk.service.mibox
```

`com.mitv.care` was already disabled before the session and is not part of this set. Kept: the stock
Home, voice control, casting, the app store, the firmware updater, `com.xiaomi.mitv.tvplayer` and the
streaming apps. `settings put system boot_ad_switch 0` was written in the same session and read back
`0`; the startup ad was not watched over a longer period. The same key is recorded for other China
Xiaomi builds in [`xiaomi-l43m7-ea-antl0.md`](xiaomi-l43m7-ea-antl0.md) and
[`redmi-l65r6-a-mttp0.md`](redmi-l65r6-a-mttp0.md).

## Inputs: `ExternalSourceActivity` needs `input`, and HDMI 3 is HW6 = 23 here

`input_action` set to `com.xiaomi.mitv.tvplayer/.ExternalSourceActivity` (the activity-valued form
PR #2573 added, the key's own row in
[`themes/README.md`](../../themes/README.md#keys) names this set as its example) with no
`input_sources` opened the vendor source picker with no `input` extra, and the set stayed on
`未知 / 搜索信号中 / 没有检测到视频信号`. Verified over ADB with:

```text
am start -a com.xiaomi.mitv.tvplayer.EXTSRC_PLAY -n com.xiaomi.mitv.tvplayer/.ExternalSourceActivity --ei input <N>
```

- No extra: the unknown-input screen above.
- `--ei input 25`: the same screen. The MediaTek MiTV-MFTR0 folders number HDMI 1 to 3 as `HW5` to
  `HW7` with `input=23`, `24`, `25`
  ([`xiaomi-mitv-mftr0-android14`](../../examples/xiaomi-mitv-mftr0-android14/README.md)); those
  numbers do not carry over to this Novatek build.
- `--ei input 23`: the live feed of the set-top box on HDMI 3 came up at once.

`dumpsys tv_input` on this unit (only the connected port was tried):

| Port | Input id | `state` | Result |
| --- | --- | --- | --- |
| AV (CVBS) | `com.novatek.cvbstvinput/.cvbsTvInputService/HW0` | `1` (disconnected) | not tested |
| DTMB | `com.novatek.DVBTTvInput/.DVBTTvInputService/HW1` | `0` | not tested |
| ATV | `com.novatek.ATVTVinput/.ATVTVInputService/HW3` | `0` | not tested |
| HDMI 1 | `com.novatek.hdmi1tvinput/.hdmi1TvInputService/HW4` | `1` (disconnected) | not tested |
| HDMI 2 | `com.novatek.hdmi2tvinput/.hdmi2TvInputService/HW5` | `1` (disconnected) | not tested |
| HDMI 3 | `com.novatek.hdmi3tvinput/.hdmi3TvInputService/HW6` | `0` (connected) | `--ei input 23` worked |

So HDMI 3 is `HW6` here rather than the `HW7` the MediaTek folders show, and the vendor number for it
is `23`. The reporter's `config.json`, checked by a cold reboot that came back on the HDMI 3 feed:

```json
{
  "wallpaper_true_color": false,
  "ambient_glow": false,
  "app_glow": false,
  "focus_overshoot": false,
  "input_action": "com.xiaomi.mitv.tvplayer/.ExternalSourceActivity",
  "input_sources": ["HW6=23"],
  "inputs_connected_only": true,
  "live_tv_package": "com.xiaomi.mitv.tvplayer",
  "boot_to_live_tv": true,
  "launch_actions": [
    "com.xiaomi.mitv.tvplayer=input:com.novatek.hdmi3tvinput/.hdmi3TvInputService/HW6"
  ]
}
```

`boot_to_live_tv` opens that input once per boot; Home afterwards returns to the launcher. The four
visual keys are the reporter's own choice for a 1.3 GB set, not a measurement. The
[`input-sources`](../workflows/input-sources.md) workflow has the general checklist.

## Home: the allowlist identity

The stock `com.mitv.tvhome/.MainActivityUserMode` stayed installed and enabled. The reporter built the
launcher under the `com.ts.launcher` application ID the other China Xiaomi notes use
([`xiaomi-mitv-aetp0-dofus.md`](xiaomi-mitv-aetp0-dofus.md),
[`xiaomi-mitv-mteq0-baymax.md`](xiaomi-mitv-mteq0-baymax.md),
[`redmi-l65r6-a-mttp0.md`](redmi-l65r6-a-mttp0.md)): `cmd package set-home-activity --user 0
com.ts.launcher/com.gathin.tvhome.MainActivity` printed `Success`, `resolve-activity` returned that
component with `isDefault=true` and a cold start took 1067 ms. Whether the default
`com.gathin.tvhome` ID is refused on this build was not recorded.

## ADB on this firmware

Four pitfalls the reporter hit:

- **Single-client `adbd`.** After an abrupt or stale disconnect port 5555 can stay open while
  ignoring new `CNXN` greetings (`offline` or timeout). Switching ADB debugging off and on in
  Xiaomi's Settings, or a reboot, clears it.
- **ADB closes after every reboot.** 5555 answers `Connection refused` and has to be switched on
  again by hand. Turn the toggle off when the session is done and check the port with
  `tools/adb-closed.py <tv ip>` ([`../DOS-AND-DONTS.md`](../DOS-AND-DONTS.md)).
- **Settings shortcut trap.** The Settings button in the launcher opens `com.android.tv.settings`,
  which on this build has no network-ADB toggle. ADB is switched on in Xiaomi's own Settings app
  (reachable through the App library) under Account & Security, ADB debugging.
- **32-bit only.** `ro.product.cpu.abilist` is `armeabi-v7a,armeabi`, so an `arm64-v8a`-only APK
  fails to install.

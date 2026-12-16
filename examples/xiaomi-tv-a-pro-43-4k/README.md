# Xiaomi TV A Pro 43" 4K (MiTV-MZTU0, river) — Google TV 14

Tested with `PROMPT.md` and `examples/xiaomi-tv-a-pro-43-4k/debloat.txt` on 2026-12-16.

- Model: `MiTV-MZTU0`, codename `river`, MediaTek, Google TV on Android 14 (SDK 34), 1.8 GB RAM.
- Firmware: `UKN1.240806.017.V816.0.26.6.4.7.URTMIXM`.
- Same product code as `examples/xiaomi-tv-a-pro-2026` (55"/75"), but this is the 43-inch 4K unit: its Live TV
  app is `com.mitv.livetv`, its remote has EPG, `*`, Exit and colour keys, and the key map below was checked on
  this set.

## What was done

- Applied the list (15 active entries; this unit also disabled the 10 commented optional entries). Rebooted once
  with CleanYourTV as Home: everything stayed disabled, Home resolved to `com.gathin.tvhome`, Wi-Fi reconnected
  on its own, both key helpers stayed bound, and Google Cast, AirPlay and Mi Connect were still running.
- **Wi-Fi ownership before setupwraith:** the saved network belonged to `com.google.android.tungsten.setupwraith`.
  Forgetting and re-joining it in Settings moved ownership to `android.uid.system:1000`
  (`dumpsys wifi | grep -o 'cname=[^ ]*'`), after which setupwraith could be disabled without losing Wi-Fi or ADB.
- **Launcher:** built the reference launcher and installed it with
  `STOCK_LAUNCHER=com.google.android.apps.tv.launcherx INPUT_KEY_SERVICE=1 HOME_KEY_SERVICE=1 launcher/build-and-install.sh`.
  `launcherx` is disabled by that script; `setupwraith` is on an active line of the list so Home never falls to
  its `RecoveryActivity` on Google TV 14.
- **Live TV:** `live_tv_package` is set to `com.mitv.livetv`; without it the Inputs menu has no Live TV row (the
  built-in default points at `com.mediatek.wwtv.tvcenter`, which this set does not have).

## Remote buttons (with launcherx disabled)

Push the folder's config with `TV_HOST=<tv ip> tools/theme.sh examples/xiaomi-tv-a-pro-43-4k` — the same key
values are in `examples/xiaomi-tv-a-pro-43-4k/config.json`.

| Button | Sends | Handled by |
| --- | --- | --- |
| YouTube | `KEYCODE_BUTTON_3` (190) | `190:com.google.android.youtube.tv` in `app_keys` |
| Input | `KEYCODE_TV_INPUT` | `KEYCODE_TV_INPUT:inputs` |
| EPG | `KEYCODE_GUIDE` (172) | `KEYCODE_GUIDE:guide:com.mitv.livetv` (Live TV program guide) |
| `*` | `KEYCODE_MACRO_1` (313) | `KEYCODE_MACRO_1:library` (App library) |
| G (green) | `KEYCODE_PROG_GREEN` (184) | `KEYCODE_PROG_GREEN:screensaver` (Clock screensaver) |
| Exit | `KEYCODE_BACK`, scancode 174 | `scan:174:home` |
| R / Y / B | `KEYCODE_PROG_RED` / `_YELLOW` / `_BLUE` | not mapped: the Live TV EPG uses them (Channels / -24H / +24H) |
| Ch+/Ch- | `KEYCODE_CHANNEL_UP` / `_DOWN` | not mapped: zapping works inside Live TV |
| Netflix / Prime Video / Live TV / Settings | stock keycodes | `mitv.service` (Prime Video kept enabled) |

`"volume_pauses_filter": true` is set for this remote: with both key helpers bound a held Volume key stepped once
per press without it. `"app_library": true` is needed for the `*` button's `library` target.

R and B are used by the EPG, and G is unused everywhere on this set (EPG, Live TV and Home), so only G is mapped.
Ch+/Ch- must stay unmapped or Live TV stops changing channels.

## Notes

- Casting: Google Cast (`com.google.android.apps.mediashell`), MediaTek AirPlay/Miracast and Mi Connect are
  enabled; Google Cast and AirPlay were confirmed working after the reboot, including from non-Xiaomi phones.
- USB media (`com.mitv.gallery`, `com.mitv.videoplayer`, `com.xiaomi.mitv.mediaexplorer`) is kept for USB
  playback; `com.mitv.overseaservice` is kept for the remote's app buttons and the Bluetooth remote.
- The three firmware updaters, Google Assistant, Gboard and Amazon Prime Video are enabled (Prime Video was
  re-enabled during the session after first being disabled).
- The Clock screensaver is `com.gathin.tvhome/.ClockDream`, enabled with a five-minute screen-off timer.
- ADB: switch ADB/Network debugging (or Wireless debugging) off when done and check `tools/adb-closed.py <tv ip>`.

# Toshiba 55M550 (India): Android 11, Hisense songshan, MediaTek m7632 — firmware findings

One unit, observed during a single setup session on 2026-12-28, including several software reboots.
This records firmware behaviour, not a several-day debloat list; the package list for this set is in
[`examples/toshiba-55m550/`](../../examples/toshiba-55m550/debloat.txt), and nothing here replaces it.

Android identifies the set as `Toshiba TV with MIC`, Android 11 / SDK 30, device `songshan`
(`songshan_emT_FFM`), SoC `m7632` (MediaTek MT9612, quad Cortex-A55, Mali-G52), kernel 4.19.116+,
firmware `RTT2.220118.001` / `01.03.05.04`, ~1.8 GB usable RAM. The
[Toshiba 55M550LP](../../examples/toshiba-55m550lp/) (Malaysia) and the Hisense FFM units share the
`songshan_emT_FFM` board on other firmware — treat the notes below as this build's behaviour, not the
board's.

The bootloader reads locked (`ro.boot.flash.locked=locked`, `ro.boot.verifiedbootstate=green`,
`ro.boot.veritymode=enforcing`), so this is a `pm disable-user` set only; there is no supported
elevation on this firmware.

## The background process limit is hard-set to "At most 4", and resets every boot

After a full debloat the set still cold-starts every app (2–4 s) instead of resuming it, and
`logcat -b events` shows `am_kill` for `com.google.android.gms` and `com.android.vending` every few
seconds. `dumpsys activity settings` reads `CUR_MAX_CACHED_PROCESSES=4` while `max_cached_processes=16`,
so Android keeps only ~2 cached apps.

The cause is in the vendor framework: `services.jar`'s `ActivityManagerConstants` defaults
`mOverrideMaxCachedProcesses` to `4` (AOSP uses `-1`). There is also a
`com.vt.hisensehook.BootVtImp.amsReady()` hook that calls `setProcessLimit(4)` and zeroes the animation
scales when `persist.sys.hi_perf_mode == 1`; on this unit that property was `0`, so the constructor
default of 4 is the active cause.

**Fix from the TV:** Settings → System → Developer options → **Background process limit → Standard
limit**. This sets the override back to −1 so the `device_config` value (16) applies; returning to an
app then became a ~0.2 s warm resume instead of a 2–4 s cold start.

**It does not persist, and an app cannot re-apply it.** The limit returns to 4 on every boot. A
third-party app calling `ActivityManager.setProcessLimit(-1)` fails:
`setProcessLimit` → `updateMaxCachedProcesses` reads `device_config` against the caller's uid and throws
`SecurityException: requires android.permission.READ_DEVICE_CONFIG`, which is `signature|preinstalled`
and not grantable with `pm grant`. Only the built-in Developer options (a system app) can change it, and
`device_config put activity_manager max_cached_processes <n>` does not move `CUR_MAX_CACHED_PROCESSES`
while the override is ≥ 0.

## The built-in microphone's hotword listener runs continuously (~28% idle CPU)

This set has a built-in far-field microphone (`getprop vendor.mtk.voc.mic_status` = 1), separate from
the remote's mic. With Google Assistant on, `com.google.android.katniss:interactor` keeps an
`AudioInputProcessor` thread recording for the "Hey Google" hotword: it measured ~43% of one core
continuously, and with the MediaTek audio HAL (`mstar.hardware.audio.service`) and `midaemon` it was
~60% of one core — most of the device's idle CPU.

**Fix:** Settings → Accounts & sign-in → (account) → Google Assistant → turn **Google Assistant off**.
Whole-device idle CPU dropped from ~28% to ~4% and held across a reboot. YouTube's own voice search
still works afterwards (the remote mic button and in-app mic use the same speech service); only
hands-free "Hey Google" is lost.

**What did not work:** the `am start -a com.google.android.assistant.HOTWORD_DISABLE` activity had no
effect, and there is no microphone toggle under Settings → Privacy on this Android 11 build. Only the
Google Assistant on/off switch stopped the recording.

## Settings and services that revert, or that a `pm disable-user` does not stop

- **Animation scales reset to 1.0 at every boot** (as already noted for other MediaTek boards such as
  `aipro4k` and `tornado`). The WRITE_SECURE_SETTINGS route can re-apply them from a system context, but
  not across a cold boot on its own.
- **`cached_apps_freezer` is a no-op here.** `settings put global cached_apps_freezer enabled` leaves
  `dumpsys activity settings` at `use_freezer=false` after a reboot: the 4.19 kernel exposes the
  cgroup-v1 `/dev/freezer` layout, not the path Android 11's `CachedAppOptimizer` checks.
- **AirPlay and DLNA respawn despite being disabled.** After a reboot, `com.mediatek.partner.airplay`
  and `com.hisense.tv.dlna` read `disabled-user` yet their processes are running again (the firmware
  starts them directly), so disabling them frees no memory. `com.mediatek.AirplayAPK` and
  `com.vt.miracast` do stay down.

## Health context (not I/O- or thermally-bound)

eMMC sequential read ~198 MB/s; `dumpsys thermalservice` status 0 (no throttling); 4× Cortex-A55 up to
1.5 GHz on the `ondemand` governor (the shell cannot write `scaling_governor` — SELinux denies it). The
set is not storage- or heat-limited; the responsiveness wins are all in cutting background CPU and RAM:
the two items above (process limit, hotword mic) plus the standard debloat.

## Launcher motion on the Mali-G52 (frame-time bench, `tools/venv/bin/python -I tools/bench.py --frame-time`, 24 keys ×2)

| Theme | janky frames | focus glide p50 | home cold start |
|---|---|---|---|
| glass (all effects) | 8.7% | 724 ms | 753 ms |
| glass-lite (effects off) | 0.31% | 406 ms | 736 ms |
| ambient-glass | 0.09% | 405 ms | 766 ms |
| minimal | 0.0% | 372 ms | 651 ms |
| pure-black | 0.08% | 723 ms | 646 ms |

On this GPU, `ambient_glow` plus the focus bounce account for almost all the jank; `ambient_glow:false`,
`focus_overshoot:false` and `glow_snap:true` take janky frames from ~8.7% to <0.3% at no memory cost.
Rotating-wallpaper themes added no measurable jank or startup cost over a static one.

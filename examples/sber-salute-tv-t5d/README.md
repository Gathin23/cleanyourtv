# Sber Salute TV (StarOS on Android 13, Amlogic t5d)

Sber's own Salute TV, model `SaluteTV`: a CVTE board with an Amlogic `t5d` and 1.5 GB RAM, Android 13
(SDK 33), build `TP1A.220905.004.A2.eng.tuz_st.20260922.200035` — an `eng` build. No Google services.
The two other Salute folders cover other boards: `examples/sber-salute-tv-at30a6` (CVTE, T962D4, 2 GB) and
`examples/sber-salute-tv-pb766` (MediaTek MT9256, 1 GB).

The list in this folder is the owner's, from issue #3550, not a run of ours. He disabled ten packages by
hand with `pm disable-user --user 0` — the TV and his PC were on different networks, so he did not run
`tools/disable.sh` — and lived with the result for a month before it was written up here. Nothing was
uninstalled. He did not install a replacement launcher: Home stayed on Sber's own launcher throughout, so
this folder is a debloat list only, and every line is undone by the restore command below.

His measured effect: swap 715 MB → 293 MB, free RAM 76 MB → 84–92 MB, and nine background processes that
no longer start at boot. After two reboots everything in the list was still disabled, Home, Settings, the
remote and HDMI came back, and his provider's IPTV app (HLS live, SD and HD) played without a single
buffering event afterwards.

| File | What it is |
|---|---|
| `debloat.txt` | The ten packages he disabled, grouped and commented, his own undo, and the content apps he left enabled as comments |

Run from the repo root, with the TV's IP in `TV_HOST`:

```bash
TV_HOST=<tv ip> tools/disable.sh examples/sber-salute-tv-t5d/debloat.txt
TV_HOST=<tv ip> tools/restore.sh examples/sber-salute-tv-t5d/debloat.txt ru.sberdevices.starlauncher
```

Network ADB is the way in on this set (port 5555, as on the other Sber boards in `examples/`). Switch that
toggle off again when you are done — on this firmware the port can stay listening across a reboot until you
do — and check it with `tools/adb-closed.py <tv ip>`: only its "closed" counts. `docs/TROUBLESHOOTING.md`
(Connecting) has the rest.

## 5 GHz Wi-Fi: power save on, one flow at a crawl

On this firmware the Wi-Fi driver keeps power save on while the TV is joined to the 5 GHz SSID of the
access point. A single TCP flow then falls to 57–72 KB/s with latency spikes up to 200 ms: HLS live at
around 3 Mbit/s stalls and the player logs `SocketTimeoutException`. On the 2.4 GHz SSID of the same access
point power save is off and one flow reaches 7 MB/s. `iw dev wlan0 get power_save` shows which state the
driver is in, so check it before blaming the app or the list.

The owner's fix was to join the 2.4 GHz SSID on this set; with the 5 GHz one there is nothing in this repo
to change, since the launcher is not involved and the driver setting is part of the firmware.

## A boot-time init abort in the crash buffer

Every boot on this `eng` build writes to the crash buffer:

```
init: cannot setexeccon('u:r:sys_ctl:s0') for ctl_wifi: Invalid argument
Fatal signal 6 (SIGABRT) ... name: init
```

The TV boots normally and the abort is unrelated to the disabled packages: it is a firmware/SELinux defect
of this `eng` build, and it was there before the list was applied. It is written down here so the next owner
of one of these sets does not spend an evening reading `logcat` looking for a package to re-enable.

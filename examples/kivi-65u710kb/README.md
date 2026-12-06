# KIVI 65U710KB

- **Model:** KIVI 65U710KB, sold as "KIVI 4K Android TV"; `MTCMSD6886EU_KIVI`, device
  `bangbae`, MediaTek m7322, 1.3 GB RAM.
- **OS:** Android TV 11 (SDK 30), firmware `RTO8.260427.001`, security patch 2025-11-01.
- **Tested:** debloated over ADB on 2026-10-26 and lived with for several weeks, including
  reboots. Fifty packages are disabled; nothing is uninstalled. The replacement launcher
  was confirmed as Home before `com.google.android.tvlauncher` was disabled.
- **Remote:** the Netflix key is handled inside `com.mediatek.tv.service`; with Netflix
  disabled it crashes the TV service and the picture and sound sliders stop applying until
  a reboot. Details and the way back:
  [docs/devices/kivi-65u710kb.md](../../docs/devices/kivi-65u710kb.md).
- **Board twin:** the same `bangbae` board as
  [Hitachi 65QLEDSM20](../hitachi-65qledsm20/debloat.txt); that list keeps
  `fusion.android.tv.demo` and `com.mediatek.testpq`, both disabled here. Re-enable
  `fusion.android.tv.demo` first if the Input key or Bluetooth pairing misbehaves.

The list keeps HDMI, the tuner and Live TV, Assistant and the remote mic, Chromecast,
Bluetooth, the on-screen keyboard, GMS/WebView and USB storage. Play Store, YouTube,
Netflix, Prime Video, Play Games and the MediaTek USB player are off by choice.

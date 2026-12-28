# KIVI 65U710KB

- **Model:** KIVI 65U710KB, sold as "KIVI 4K Android TV"; `MTCMSD6886EU_KIVI`, device
  `bangbae`, MediaTek m7322, 1.3 GB RAM.
- **OS:** Android TV 11 (SDK 30), firmware `RTO8.260427.001`, security patch 2025-11-01.
- **Tested:** debloated over ADB on 2026-10-26 and lived with for several weeks, including
  reboots. The list disables 48 packages; nothing is uninstalled. The replacement launcher
  was confirmed as Home before `com.google.android.tvlauncher` was disabled.
- **Sibling:** the same fingerprint and build as
  [KIVI 43U740NB](../kivi-43u740nb/debloat.txt), the conservative list for this firmware. This
  unit goes further and also turns off YouTube, Prime Video, Play Games and the housekeeping
  stubs, so it is its own folder. The six packages the 43-inch list keeps for the Input key,
  Bluetooth pairing and picture settings are off here too, and this set's own **KIVI RC20**
  remote still worked: Input, a Bluetooth remote after a full power cycle, picture settings
  after a reboot and a USB stick. The 43-inch set ships a different remote, so its keep-advice
  is about that remote.
- **Remote:** KIVI RC20. The Netflix key is handled inside `com.mediatek.tv.service`; with Netflix
  turned off it crashes the TV service and the picture and sound sliders stop applying until
  a reboot, so the list leaves Netflix enabled. Details and the way back:
  [docs/devices/kivi-65u710kb.md](../../docs/devices/kivi-65u710kb.md).
- **Board twin:** the same `bangbae` board as
  [Hitachi 65QLEDSM20](../hitachi-65qledsm20/debloat.txt); that list keeps
  `fusion.android.tv.demo` and `com.mediatek.testpq`, neither of which was needed here.

The list keeps HDMI, the tuner and Live TV, Assistant and the remote mic, Chromecast,
Bluetooth, the on-screen keyboard, GMS/WebView, USB storage, the Play Store and Netflix.
YouTube, Prime Video, Play Games and the MediaTek USB player are off by choice.

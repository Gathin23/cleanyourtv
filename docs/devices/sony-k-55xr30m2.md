# Sony K-55XR30M2 (`BRAVIA CT1`): an HDMI-only set, one session

One session on 2026-12-17. This is not an `examples/` entry and not a list to apply: the packages below
were disabled the same day and have not been lived with for days. The set is on the same board as the
[K-55XR35M2](sony-k-55xr35m2.md) and started on the same build, so read that note too.

The owner uses the TV as a display for a streaming box, with a soundbar on eARC: no Google account and no
streaming apps. Several packages below are off for that reason and not because the board requires it.

## Firmware

| Field | Observed value |
|---|---|
| Model in the AirPlay announcement | K-55XR30M2 |
| Android model / device / product | `BRAVIA CT1` / `BRAVIA_CT1` / `BRAVIA_CT1_BR23_M_A` |
| SoC | MediaTek MT9690, `armeabi-v7a` |
| Android / API | 14 / 34 |
| Build at the start | `UKN5.250921.001`, incremental `614020073`, security patch 2026-04-05 |
| Build after the first reboot | `UKN5.250921.001`, incremental `614040041`, security patch 2026-10-05 |

## The first reboot installed a firmware update

The update was already staged. Disabling `com.mediatek.tv.systemupdater` just before the reboot did not
stop it, and `sys.boot.reason` read `reboot,ota` afterwards. Every package disabled before it was still
disabled, the new launcher was still Home, and the saved Wi-Fi network came back.

The new build added `com.audiocn.karaoke.global.micmanager`, `com.loostone.tuning`,
`com.netflix.partner.ncm`, `com.mediatek.tv.hbbtviappservice`, `com.cltv.mal` and `com.cltv.hybrid`. The
last two were disabled by the firmware itself (`lastDisabledCaller: com.mediatek.tv.agent`) and were left
that way. HDMI and eARC work with them off on this set. `com.cltv.mal` stays on the list of packages not to
disable by hand.

Sony's privacy policy screen (`com.mediatek.tv.oneworld.wizardkt`) opened after that boot. The wizard crashed
once when the screen was closed, and Home came back.

## Basic TV mode

Google TV had never been set up. Home was `launcherx`'s `VanillaModeHomeActivity`, which showed "Set up
Google TV" while the TV was online. Netflix, YouTube, YouTube Music, Prime Video, Play Games, the Cast receiver,
`com.google.android.katniss`, `com.sony.dtv.promos`, `com.sony.dtv.sonyselect` and `com.sonypicturescore`
were on the system partition but not installed for user 0, so there was nothing to disable.

## Connecting

USB debugging left port 5555 closed. The Wireless debugging entry could not be used while the TV was on
Ethernet and worked once it was on Wi-Fi. The encrypted connection with `TV_ADB_BINARY`
([tools/native-adb.md](../../tools/native-adb.md)) was enough for the whole session, so 5555 was never
opened. Wireless debugging was off after the reboot and took a new port when it was switched on again.

At the end Wireless debugging and USB debugging were switched off. `tools/adb-closed.py` reported both ports closed, and
5555 still closed after another reboot.

## Home and inputs

`com.google.android.tungsten.setupwraith` was disabled while `launcherx` owned Home, then
`launcher/build-and-install.sh` made the new launcher Home and disabled `launcherx`. It finished on the first
run in that order. The saved Wi-Fi network belonged to `android.uid.system`, so it survived.

The Inputs menu listed HDMI 1 to 4, which are `HW2` to `HW5` of `com.mediatek.external/.HdmiInputService`.
A dock tile can open a port directly. This opens HDMI 4:

```json
"launch_actions": ["com.mediatek.tv.oneworld.tvcenter=input:com.mediatek.external/.HdmiInputService/HW5"]
```

The owner pressed Home, Input, Settings and Volume on the real remote and reported that all four work with no
key helper enabled. The remote's app buttons were not tested. Sound through the eARC soundbar was confirmed
by the owner after the TV was taken off the network.

## What was disabled

Thirty-six packages, all with `pm disable-user --user 0`. One, `com.loostone.tuning`, was enabled and
disabled again to check the undo. Already off at the start: `com.mediatek.dtv.tvinput.isdbtuner`,
`com.mediatek.dtv.tvinput.dvbtuner`, `com.mediatek.opapp` and `com.sony.dtv.b2b.vendorprotocol`.

- **Tracking and ads:** `tv.samba.ssm`, `tv.samba.ssm.ui`, `com.sony.dtv.sambacontrol`,
  `com.google.android.feedback`, `com.android.tv.feedbackconsent`, `com.android.adservices.api`,
  `com.android.federatedcompute.services`, `com.android.ondevicepersonalization.services`,
  `com.google.android.partnersetup`
- **Sony log collector:** `com.sony.dtv.interactivetvutil`. It has action, voice and application log
  services, and its `.logservice.upload.LogService` was running.
- **Demo, promos and help:** `com.mediatek.tv.retaildemo`, `com.sony.dtv.demosupport`,
  `com.sony.dtv.demosystemsupport`, `com.sony.dtv.multiscreendemo`, `com.sony.dtv.sonytab`,
  `android.autoinstalls.config.google.gtvpai`, `com.sony.dtv.smarthelp`, `com.sony.dtv.helpguidecontents`
- **Home:** `com.google.android.tungsten.setupwraith`, `com.google.android.apps.tv.launcherx`,
  `com.mediatek.tv.launcher.partner`
- **Unused on this set:** `com.google.android.syncadapters.calendar`, `com.android.printspooler`,
  `com.android.hotwordenrollment.okgoogle`, `com.android.hotwordenrollment.xgoogle`,
  `com.android.healthconnect.controller`, `com.android.health.connect.backuprestore`,
  `com.netflix.tokenmanager`, `com.netflix.partner.ncm`, `com.sony.dtv.voicesearch`,
  `com.mediatek.dialservice`, `com.audiocn.karaoke.global.micmanager`, `com.loostone.tuning`
- **Screensaver:** `com.google.android.apps.tv.dreamx`, after `screensaver_components` was set to
  `com.android.dreams.basic/.Colors`
- **Firmware updates, off by the owner's choice:** `com.mediatek.tv.systemupdater`,
  `com.sony.gaus.updatecenter`. Leaving them on is the better default, as they carry security fixes.

The three packages from the new build were disabled after the first reboot. The set has been restarted since,
but the disabled list was not read again because debugging was already off.

## Not checked

The remote's app buttons, AirPlay playback, the tuner, and daily use beyond the first day.

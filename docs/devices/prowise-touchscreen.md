# Prowise ProwiseTouchscreen (`Hi3751V811_DMO_SEC`, Android 8.0.0): an observed-state note

From @fadaktv's report in [#5397](https://github.com/Gathin23/cleanyourtv/issues/5397),
2026-12-31. This is **not** a `debloat.txt`: the report answers "Debloat worked, launcher did
not", names no package it disabled, and carries no error output and no screenshot, so there is
nothing [`tools/disable.sh`](../../tools/disable.sh) could apply. It is recorded because the set is
not an Android TV build at all - no Leanback home is installed, and its 106 packages are an AOSP
phone/tablet image on a HiSilicon TV SoC - and because the report carries the whole factory
inventory.

## Identify the firmware

| Field | Reported value |
| --- | --- |
| Model (as reported) | Prowise ProwiseTouchscreen |
| Android / SDK | 8.0.0 / 26 |
| Build | `Hi3751V811_DMO_SEC-eng 8.0.0 OPR6.170623.013 eng.qiqian.20210416.141149 release-keys` |
| Platform (from the build string) | HiSilicon Hi3751V811, board `Hi3751V811_DMO_SEC`, timestamp `20210416.141149` |
| Inventory | 106 packages: 46 maker and Google, 60 Android core; 73 user-installed apps not listed |
| Report | one set, package list sent from the Secreto TV Manager 1.1.0 app |

Nothing on this page was measured here: the report is the only source, and no package state was
read. The report gives no `ro.product.device` or product code beyond the build string, and says
nothing about the network, the ADB connection or how the debloat was applied.

## The build is Android, not Android TV

- **No Android TV or Google TV home is installed.** `com.google.android.apps.tv.launcherx`,
  `com.google.android.tvlauncher`, `com.google.android.leanbacklauncher`,
  `com.google.android.tungsten.setupwraith` and `com.google.android.tvrecommendations` are all
  absent, and there is no `android.autoinstalls.config.*` package. Google's own apps in the list
  are `com.google.android.gms`, `com.google.android.gsf` and `com.android.vending` (the Store).
- **The setup and desktop are Prowise's**: `com.prowise.app.setupwizard` and
  `com.prowise.service.desktop`. The report does not say which package answers HOME; that is the
  first thing to read on the set (below).
- **A full AOSP phone/tablet stack ships**, which no Android TV build has: `com.android.phone`,
  `com.android.server.telecom`, `com.android.mms.service`, `com.android.smspush`,
  `com.android.providers.telephony`, `com.android.providers.blockednumber`,
  `com.android.providers.contacts`, `com.android.providers.calendar`, `com.android.providers.tv`,
  `com.android.camera2`, `com.android.emergency`, `com.android.nfc`, `com.android.printspooler`,
  `com.android.printservice.recommendation`, `com.android.musicfx`,
  `com.android.wallpaper.livepicker`, `com.android.egg`, `com.android.documentsui`,
  `com.android.htmlviewer`, `com.android.settings` and `com.android.tv.quicksettings`;
  `com.android.tv.settings` is absent.
- **The rest of the 46 maker and Google packages** are the Prowise stack (23 packages:
  `com.prowise.service.advancedsettings`, `com.prowise.service.appstore`,
  `com.prowise.service.communicationmanager`, `com.prowise.service.database`,
  `com.prowise.service.desktop`, `com.prowise.service.filemanager`,
  `com.prowise.service.installationmanager`, `com.prowise.service.lift`,
  `com.prowise.service.manualupdates`, `com.prowise.service.messenger`, `com.prowise.service.nfc`,
  `com.prowise.service.notifications`, `com.prowise.service.pronote`,
  `com.prowise.service.quickmenu`, `com.prowise.service.reflect`,
  `com.prowise.service.ssoauthenticator`, `com.prowise.service.touchscreenmanager`,
  `com.prowise.service.webserver`, `com.prowise.pronote`, `com.prowise.reflectserver`,
  `com.prowise.centralkeyboard`, `com.prowise.central.widgets.general` and
  `com.prowise.app.setupwizard`), the Hisilicon TV layer (`com.hisilicon.tvui`,
  `com.hisilicon.tvsetting`, `com.hisilicon.tv.menu`, `com.hisilicon.tv.service`,
  `com.hisilicon.higallery`, `com.hisilicon.miracast`, `com.hisilicon.android.hiRMService`,
  `com.hisilicon.android.music` and `com.hisilicon.android.videoplayer`) and the XBH board layer
  (`com.xbh.xbhserialservice`, `com.xbh.distributor.menu`, `com.xbh.factory.menu`,
  `xbh.platform.middleware` and `touch.xbh.com.serialtouchpanelupgrade`), beside
  `com.huawei.aiservice`, `com.explorer`, `com.svox.pico`, `jp.co.omronsoft.openwnn`,
  `org.chromium.webview_shell`, `android.ext.services` and `android.ext.shared`.

## The factory menu package

`com.xbh.factory.menu` is on the board, beside `com.xbh.distributor.menu`. [PROMPT.md](../../PROMPT.md)
says not to launch a package whose name says factory, production, AT or fac menu, even read-only,
and to read it with `dumpsys package <name>` instead; the examples it names are CVTE's and
MediaTek's, so neither XBH name is covered by the list there. Nothing here says what
`com.xbh.factory.menu` or `com.xbh.distributor.menu` does: neither was started, and this page is
not a recommendation to try.

## The launcher half is not answered by the report

The report says only "Debloat worked, launcher did not", so this page does not guess where it
stopped. Three things known from the repository are what a reader of this unit will want, and none
was confirmed on this set:

- **API 26 is exactly the launcher's floor** (`minSdk 26` in `launcher/app/build.gradle`), so the
  `INSTALL_FAILED_OLDER_SDK` refusal does not apply to this build.
- **None of the five stock-launcher names the install script knows is installed here.**
  `launcher/build-and-install.sh`'s `KNOWN_STOCK_LAUNCHERS` is
  `com.google.android.tvlauncher`, `com.google.android.apps.tv.launcherx`,
  `com.google.android.leanbacklauncher`, `com.mitv.tvhome` and `com.droidlogic.mboxlauncher`; a
  HOME owner on this set would instead be a Prowise package. The script stops on that with
  `Home currently resolves to '<package>', which is not a stock launcher this script knows`,
  prints the HOME candidates and asks for `STOCK_LAUNCHER=<package>` (`-StockLauncher` on the
  `.ps1`) or `STOCK_LAUNCHER=none`; that message and both ways past it are the TROUBLESHOOTING
  bullet for it ([TROUBLESHOOTING.md](../TROUBLESHOOTING.md), "Working on the TV").
- **The report does not say whether the APK was built and `pm install` returned `Success`**,
  whether `cmd package set-home-activity` was run, or whether a stock launcher was disabled.
  "The launcher did not" work covers an install failure, a Home handover that did not stick and
  a launcher that starts and crashes alike.

## What to read on this set

```sh
tools/tv.py 'cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.HOME'
tools/tv.py 'cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME'
tools/tv.py 'getprop ro.product.device; getprop ro.build.version.sdk'
```

and, if the launcher is tried again, the installer's own output. No debloat list has been
validated for this unit; a list for it belongs in `examples/` once someone has applied one and can
say what a reboot brings back. [`tv-list.md`](../workflows/tv-list.md) is how that folder arrives.

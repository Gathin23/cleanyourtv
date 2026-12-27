# Haier MatrixTV CE (`deto`, Android 11 `RTM9.241015.206`): an observed-state note

From @ihimranhossain's report in [#5171](https://github.com/Gathin23/cleanyourtv/issues/5171),
2026-12-22. This is **not** a `debloat.txt`: the report answers "Debloat worked, launcher did not",
names no package it disabled, and carries no error output and no screenshot, so there is nothing
[`tools/disable.sh`](../../tools/disable.sh) could apply. It is recorded because the model string and
device are those of a set this repo already lists on a newer firmware, and because the report carries
that build's factory package list.

## Identify the firmware

| Field | Reported value |
| --- | --- |
| Model (as reported) | Haier MatrixTV CE |
| `ro.product.device` | `deto` |
| Android / SDK | 11 / 30 |
| Build | `RTM9.241015.206` |
| Platform (package names) | MediaTek TV stack with CVTE middleware (`com.cvte.tv.at`, `com.cvte.autobacklight`) |
| Inventory | 130 packages: 71 maker and Google, 59 Android core; 8 user-installed apps not listed |
| Report | one set, package list exported by Tellyscope 0.18.0 |

[`examples/haier-h32s80efx/`](../../examples/haier-h32s80efx/debloat.txt) is the same
`ro.product.model` ("Haier MatrixTV CE") and device `deto` on Google TV 14 (API 34), build
`UKNV.260302.001`; this unit reports Android 11 build `RTM9.241015.206` instead, an older firmware
line. The report does not give the product code, so whether it is the same HRT56EU product as that
folder is not established. Nothing on this page was measured here: the report is the only source, and
no package state was read.

## What the inventory carries

- **Google TV on an Android 11 base, not Android TV.** `com.google.android.apps.tv.launcherx`,
  `com.google.android.apps.tv.dreamx` and `android.autoinstalls.config.google.gtvpai` are present and
  `com.google.android.tvlauncher` is not. None of the Haier-side preloads of the Android TV 11 build
  in [`examples/haier-android-tv-dvb2k/`](../../examples/haier-android-tv-dvb2k/debloat.txt) is here:
  `android.autoinstalls.config.haier.hanyang`, `com.haier.yudee.tv`, `com.haier.sharetv.webview`,
  `com.cvte.haier.tv.appmanager`, `tv.anoki.acr.controller`, `com.google.android.tvrecommendations`
  and `com.google.android.partnersetup` are absent.
- **The stock Home pair the Google TV 14 entry's header discusses** is installed:
  `com.google.android.apps.tv.launcherx` and `com.google.android.tungsten.setupwraith`.
  `com.haier.launcher.haiermatrix` is installed beside them; the Android TV 11 list calls it a Zeasn
  content launcher, not the system Home.
- **The factory apps are the CVTE/Haier set**: `com.cvte.tv.at`, `com.cvte.autobacklight`,
  `com.at.factory.androidtvaidlservice`, `com.at.factory.factorymanager`, `mediatek.factorymenu.ui`,
  and `com.haier.hkcfac` (a global key receiver on the Google TV 14 set's notes). The factory key app
  the Durabrand note and the Haier `dupont` note document is `com.cvte.tv.hkcfac`; this inventory has
  no such package. Do not launch any of them: [TROUBLESHOOTING.md](../TROUBLESHOOTING.md) ("Working
  on the TV") records what opening the production app did to a Haier/CVTE set.
- **The Live TV and input stack** is the one both Haier lists name: `com.mediatek.wwtv.tvcenter`,
  `com.mediatek.wwtv.setupwizard`, `com.mediatek.wwtv.mediaplayer`, `com.mediatek.wwtv.webview`,
  `com.mediatek.tvinput`, `com.mediatek.tv.service`, `com.mediatek.tv.oneworld.tvcenteroverlay`,
  `com.mediatek.overlay.tvcenter`, `com.mediatek.autopair`, `com.mediatek.androidbox`,
  `com.mediatek.network`, `com.mediatek.android.leanbacklauncher.partnercustomizer` and
  `com.mediatek.android.boot.appsplashscreen`.
- **Haier and partner apps**: `com.haier.appmanager.dispatcher`, `com.haier.apps`,
  `com.haier.apps.evoSmart`, `com.haier.oemtabprovider`, `com.haier.tv.hmagicboard`,
  `com.haier.tvhousekeeper`, `com.haier.emanual`, `com.haier.bt_pair_tips`,
  `com.haierubic.usmartdevice`, `it.hon.service` and `it.hon.onboarding`. Preloaded streaming apps:
  `com.netflix.ninja`, `com.google.android.youtube.tv`, `com.google.android.youtube.tvmusic`,
  `com.amazon.amazonvideo.livingroom` and `com.google.android.play.games`.

Of the 14 packages the Google TV 14 list disables, 13 are installed on this unit; only
`com.google.android.videos` is missing. Of the Android TV 11 list's 14, 8 are installed. Whether the
Google TV 14 list's choices hold on `RTM9.241015.206` is untested: the report's own run named no
package.

## The launcher half is not answered by the report

The report says only "Debloat worked, launcher did not", so this page does not guess where it
stopped. Two things measured elsewhere are what a reader of this unit will want, and neither was
confirmed on `RTM9.241015.206`:

- On the Google TV 14 `deto` set, Home goes to `launcherx` at priority 2 and then to
  `setupwraith/.RecoveryActivity` at priority 1, a third-party HOME filter is priority 0, so
  `set-home-activity` alone does nothing, and disabling only that component is refused for the shell
  (that list's header).
- On CVTE boards, marked by any `com.cvte.*` package, the stock launcher stays enabled unless the
  model's own folder disables it; the blank-Home and boot-animation entries in
  [TROUBLESHOOTING.md](../TROUBLESHOOTING.md) are the way back.

## Related units

- [`examples/haier-h32s80efx/`](../../examples/haier-h32s80efx/debloat.txt) - MatrixTV CE, HRT56EU,
  `deto`, Google TV 14 `UKNV.260302.001`, Thailand; the tested list for this model.
- [`examples/haier-android-tv-dvb2k/`](../../examples/haier-android-tv-dvb2k/debloat.txt) -
  HaierATVT56DVB, `broadway`, Android TV 11 `RTMA.250416.179`.
- [`docs/devices/haier-haieratvt32dvb.md`](haier-haieratvt32dvb.md) and
  [`docs/devices/durabrand-durat32isdb.md`](durabrand-durat32isdb.md) - the Haier/CVTE `dupont` board
  notes.

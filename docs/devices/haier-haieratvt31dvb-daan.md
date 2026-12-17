# Haier Android TV PRO (CVTE `daan`, Android 14): the app leaves the Home switch blocked, and what the set carries

Read from the owner's own Clean Your TV report on 2026-12-12 (app 0.4.8, full),
[filed as #4953](https://github.com/Gathin23/cleanyourtv/issues/4953). The report is a read of the
set, not a cleanup: it records no `pm disable-user` attempt, so it carries no refusal and no
persistence evidence, and there is no `examples/` folder for this model.

## Identify the device

| Field | Observed value |
|---|---|
| Retail model | `Haier Android TV PRO`, brand and maker Haier |
| Device / product | device `daan`, product `HaierATVT31DVB` |
| Android / SDK | 14 / 34, build `Haier/HaierATVT31DVB/daan:14/UKNV.260410.001/15184903:user/release-keys` |
| Platform | CVTE middleware (`com.cvte.*`) over MediaTek's TV stack (`com.mediatek.tv.*`, `com.mediatek.wwtv.tvcenter`) |
| Google Play services | present, as the report says |
| Home it came with | Android TV (Leanback) |
| System apps read | 146 |
| Report read on | 2026-12-12 |

The issue's title says Android 16; its own device line says Android 14 (SDK 34) with the build above,
which is what this page records. The title is the only place 16 appears.

## What the app did on this set

- `Profile: brand set Haier` - the brand-level match rather than a per-model profile, so the app had
  nothing recorded to switch off for this build.
- `Home switch: blocked WIZARD_WIFI`, so the handover step did not run. That token is the app's name
  for the case [the Wi-Fi entry in the troubleshooting page](../TROUBLESHOOTING.md) describes: the
  network saved during first-run setup belongs to `com.google.android.tungsten.setupwraith`, and
  disabling that wizard then takes the TV off Wi-Fi. `tools/disable.sh` skips a `setupwraith` line for
  the same reason until the saved network belongs to `android.uid.system`.
- Home resolved to `com.google.android.tvlauncher/.MainActivity` at priority 2. The only other
  claimant in the read is `com.android.tv.settings/.system.FallbackHome` at -1000, which is the
  recovery activity rather than a home screen.
- `com.google.android.feedback` is `disabled-user`, and the report's own line says this app switched
  it off.

## What that means for a list here

- Nothing on this page says which of the 146 packages the set can lose. There is no list, no batch
  applied with screenshots between them, and no reboot check, so the first step on a unit of this
  build is still `dumpsys package <name>` per package, then `pm disable-user --user 0` one at a time.
- The Home slot has nothing usable behind `tvlauncher`: install the launcher, confirm it is Home with
  `dumpsys activity activities | grep mFocusedApp`, and only then disable the stock launcher.
  `tools/disable.sh` already skips a stock-launcher line until that is true.
- The wizard stays on until the saved Wi-Fi is checked with
  `dumpsys wifi | grep -o 'cname=[^ ]*'`. If it names `setupwraith`, forget and re-join the network in
  Settings first, or use Ethernet.

## What the set reports about itself

- Already off when the report was read: `com.haier.apps.evoSmart`, `com.haier.launcher.haiermatrix`
  and `ru.haier.evo`, all `disabled`. The report does not say who disabled them.
- CVTE's middleware: `com.cvte.haier.tv.appmanager`, `com.cvte.r_agent_overlay`, `com.cvte.tv.at`.
- Factory and test packages, which AGENTS.md says never to start, not even to look at:
  `com.cvte.tv.hkcfac`, `com.cvte.tv.fac.aging`, `com.cvte.tv.fac.menu`, `mediatek.factorymenu.ui`,
  `com.at.factory.factorymanager` and `com.at.factory.androidtvaidlservice`. A list leaves every one
  of them alone.
- Haier's own apps: `com.haier.apps`, `com.haier.gamingbar`, `com.haier.tv.hmagicboard`,
  `com.haier.tvhousekeeper`, `com.haierubic.usmartdevice`. The preload configuration is
  `android.autoinstalls.config.haier.hanyang`.
- MediaTek's TV stack: `com.mediatek.tv.service`, `com.mediatek.tvinput`,
  `com.mediatek.wwtv.tvcenter` (the Live TV app on these sets), `com.mediatek.wwtv.mediaplayer`,
  `com.mediatek.wwtv.setupwizard`, `com.mediatek.androidbox`, `com.mediatek.autopair`,
  `com.mediatek.android.leanbacklauncher.partnercustomizer` and
  `com.mediatek.android.tv.globalkeyoverlay`.
- Two names that suggest measurement or FAST channels, both at their default state in this read:
  `tv.anoki.acr.anokiacroptin` (`default`) and `com.cltv.fast` (`enabled`). The report prints no
  version, component or traffic for either, so this page does not claim what they do on this build;
  read `dumpsys package` before a list carries one.
- Also present: `fusion.android.tv.demo` and `com.example.bt_pair_tips`, both `default`, and
  `com.mstar.android.tv.disclaimercustomization`.

## What this note is not

One report taken from the phone app, from the owner's side only; no session on the set from this end,
no package disabled, no reboot, no list. A list for `daan` waits on a unit applying packages in small
batches with a screenshot between them and a reboot check, as
[the TV-list workflow](../workflows/tv-list.md) asks.

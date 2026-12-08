# HD+ IP TV-Stick (SEI Robotics `SEI900HDPLUS`, Android TV 14): no profile in the app, and the Home switch blocked

Read from the owner's own Clean Your TV report on 2026-11-16 (app 0.4.8, full),
[filed as #4056](https://github.com/Gathin23/cleanyourtv/issues/4056). The app matched no profile for the
set and did not take the Home step, and nothing in the report is a disable attempt: this is an
observed-state note, not a list, and no `examples/` folder exists for the box.

## Identify the device

| Field | Observed value |
|---|---|
| Retail model | `HD+ IP TV-Stick`, brand `HD_PLUS` |
| Maker | SEI Robotics, device `SEI900HDPLUS` |
| Platform | Amlogic / Droidlogic (`com.droidlogic.*`, `com.amlogic.tv.overlay.matchcontent`), with SEI's NES middleware (`com.nes.*`) |
| Android / SDK | 14 / 34, build `HD_PLUS/SEI900HDPLUS/SEI900HDPLUS:14/UKG3.250826.001/6974:user/release-keys` |
| Google Play services | present, as the report says |
| Home it came with | Android TV (Leanback) |
| System apps read | 128 |
| Report read on | 2026-11-16 |

## What the app did on this set

- `Profile: none` - its answer for a set it has nothing to switch off. No package is recorded as disabled
  by the app in this read.
- `Home switch: blocked WIZARD_STAYS_ON`, so the handover step did not run.
- Home resolved to `com.google.android.tvlauncher/.MainActivity` at priority 2. The only other claimant in
  the read is `com.android.tv.settings/.system.FallbackHome` at -1000, which is the recovery activity rather
  than a home screen.
- `com.google.android.tungsten.setupwraith` - the setup wizard - is installed and its state is `default`,
  but it answers no HOME activity in this read. The app's token names the wizard; why the app protects it
  is the app's own rule, and the report does not print that reason, so this page does not guess it.

## What that means for a list here

- Nothing on this page says which packages the box can lose. There is no list, and the report contains no
  `pm disable-user` attempt to read a refusal from.
- The `com.nes.*` services put the box in the family of the [eSTREAM4K SEI500L](estream4k-sei500l.md) and the
  [waipu.tv boxes](waipu-tv-stick.md), where every `pm disable-user` answers `This command is illegal!` and
  packages are suspended instead. That is the first thing to try on this build too, one package at a time,
  before a list is written from it.
- The stock Home answers at priority 2 with nothing usable behind it, which is the state in which
  `tools/disable.sh` skips a line that disables the stock launcher until the replacement is Home. A list for
  this box has to be applied after the launcher, not before it.

## What the set reports about itself

- Already off when the report was read: `com.amazon.amazonvideo.livingroom` (`disabled-user`). The report
  does not say who disabled it.
- The preload configuration is SEI's (`android.autoinstalls.config.sei`), and the box carries SEI's own
  apps: `com.nes.blerc`, `com.nes.bugreportsender`, `com.nes.coreservice`,
  `com.nes.leanbacklauncher.partnercustomizer`, `com.nes.remoteota.one`, `com.nes.remoteota.six`,
  `com.nes.remoteota.two` and `com.nes.tvglobalkeyhandler`.
- The operator's own app is `de.hdplus.iptvapp.androidtv`; HDMI and IR are served by
  `com.sei.hdmi.services` and `com.standard.irtvcontrol`.
- Android TV's own stack is there as usual: Play Store (`com.android.vending` in state `enabled`),
  Play services, `com.google.android.katniss`, `com.google.android.tvrecommendations` (also `enabled`),
  `com.google.android.tvsetup.partnercustomizer`, Netflix and its token manager, Play Games, the print
  spooler and `com.google.android.feedback`.

## What this note is not

The report's own reading of the box, once, with no package disabled and no launcher installed. It does not
name the ten other apps the report left unnamed, it does not re-run anything for this page, and it is not a
recommendation for this firmware.

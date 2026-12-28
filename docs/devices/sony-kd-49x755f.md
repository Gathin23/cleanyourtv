# Sony BRAVIA KD-49X755F (`BRAVIA_ATV3_4K_BR`, Android TV 9 `PTT1.190515.001.S52`): a compatibility note, no list

From @6p6xyjmscq-tech's report in [#5111](https://github.com/Gathin23/cleanyourtv/issues/5111),
2026-12-19. This is **not** a tested debloat list: the report says the launcher and the guided
procedure worked on the set, and states in its own words that the packages it disabled, the
post-reboot check and the memory figures after the change were not available. The firmware fields
below are the report's; nothing on this page was measured here.

## Identify the firmware

| Field | Reported value |
|---|---|
| Retail model | Sony BRAVIA KD-49X755F, X750F series, 2018, Brazil |
| Model string | `BRAVIA 4K GB ATV3` |
| Product | `BRAVIA_ATV3_4K_BR` |
| Platform | MediaTek MT5891 |
| Android | Android TV 9 |
| Build | `PTT1.190515.001.S52`, incremental `672101` |
| Android security patch | 2022-01-05 |
| RAM | 1,956 MiB; `MemAvailable` 482 MiB before any change |
| `/data` | 8.2 GB total, 4.9 GB available before any change |

## The tested lists for this product are on a newer build

[`examples/sony-xbr-55x805g-br/`](../../examples/sony-xbr-55x805g-br/debloat.txt) is the other
`BRAVIA_ATV3_4K_BR` entry in `examples/`: a 2019 XBR-55X805G on `PTT1.190515.001.S54` / `672201`, the
S54 build its header shares with [`sony-kd-55xf7596/`](../../examples/sony-kd-55xf7596/debloat.txt)
(`BRAVIA_ATV3_4K_EU`, X75F series) and [`sony-xbr-x805g-sa/`](../../examples/sony-xbr-x805g-sa/debloat.txt).
This report is an S52 unit (`672101`), one build earlier than those, and a 49-inch X755F rather than
the 55-inch X805G. The Taiwan ATV3 note ([`sony-kd-65a8f-tw.md`](sony-kd-65a8f-tw.md),
`BRAVIA_ATV3_4K_TW`) is on S54 `672201` as well. Whether any of those lists behaves the same on
`PTT1.190515.001.S52` is therefore not answered by them, and not by this report either: it names no
package.

## What the report says ran

- The launcher was built from the upstream source at tag `v3.7.0` (commit `e48b61303`) and installed
  over network ADB from Windows; no root and no firmware replaced.
- Before the installation, HOME resolved to `com.google.android.tvlauncher/.MainActivity` at
  priority 2 - the `tvlauncher` priority the ATV3 lists record
  ([`examples/sony-kd-55xf7596/README.md`](../../examples/sony-kd-55xf7596/README.md)). The report
  does not say which activity resolved afterwards, or whether `tvlauncher` was among the packages
  disabled.
- The guided procedure previewed the launcher before changing HOME and used reversible
  `pm disable-user` commands for what the report calls "a conservative subset of the EU X75F and
  Brazilian ATV3 device lists"; Sony and Google functionality and the owner's streaming apps were
  kept.
- The owner confirms the resulting setup works on this model.

## Validation limits

- No package is named and no count of disabled packages is given.
- No post-reboot package readback, no HDMI or tuner playback check, no memory figure after the
  change and no screenshot.
- Nothing here says any existing list is safe or tested on this build; a reader with a KD-49X755F has
  this page for the firmware identity and the launcher result only.
- ADB was used for the setup: turn debugging off and revoke the authorisations when the work is
  finished.

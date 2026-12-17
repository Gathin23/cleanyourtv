# Philips 55PUS7150 (QV151E, Android TV 5.1.1): package-control limits and Home behavior

This is an owner report from one TV, **not a tested debloat list**. The report identifies the set as a Philips
55PUS7150; it does not record a regional suffix. Its software matches the 2015 Philips 55PUK7100/12 documented
in the [related-unit note](philips-55puk7100.md), but results from that set are labeled separately below.

| Field | Observed value |
|---|---|
| Retail model | Philips `55PUS7150` (regional suffix not recorded) |
| Android model / device | `QV151E` / `QV151E` |
| Reported fingerprint | `PHILIPS/QV151E/QV151E:5.1.1/LMY48N/0538219` |
| Android / API | 5.1.1 / 22 (`LMY48N`) |
| Stock Home | `com.google.android.leanbacklauncher` |
| ADB security | `ro.adb.secure=1` |

## What was checked on the 55PUS7150

- `pm disable-user` failed with the same `SecurityException` seen on the related 55PUK7100/12; `pm list
  packages -d` stayed empty.
- The TV had 134 packages total: 118 system and 16 third-party, including SVT Play, Facebook and Philips
  app-store packages named `org.droidtv.nettvapp*`.
- The owner used Settings to disable six background packages and later re-enabled one; each state was checked
  with `pm list packages -d`, and Home remained on `leanbacklauncher`. These historical changes are not
  recommended: they included `com.android.*` packages, which current repository safety rules protect.
- Stock Home recommendation rows came from SVT Play (seven cards, with posters in `dumpsys notification`) and
  `org.droidtv.leanbackcustomizer` (the three-tile App Gallery row). Disabling notifications for SVT Play removed
  its row. The notification control for Philips-signed LeanbackCustomizer was greyed out, as was Disable for
  `nettvrecommender`, `nettvadvert` and `sticker`, so the App Gallery row remained.

Live TV, HDMI inputs and a reboot after these changes were not checked on this 55PUS7150. There was no
multi-day validation. Do not treat this report or the related-unit procedure as a reusable debloat list.

## Limits of the related-unit procedure

The [related Philips 55PUK7100/12 report](philips-55puk7100.md) describes the same QV151E software, but its
step-by-step package-disable procedure is not reproduced here: it includes disabling Android packages that
current repository safety rules protect. Its observations about streaming apps, Live TV, HDMI, remote keys and
other package behavior were not verified on this 55PUS7150.

The reference launcher cannot be installed: Android 5.1.1/API 22 is below its `minSdk` 26. The related
55PUK7100/12 report says FLauncher (`me.efesser.flauncher`, `minSdk` 21) installed and ran there, but could not
become Home; that behavior was not separately checked on the 55PUS7150.

The report did not check Live TV, HDMI, or reboot behavior after its package changes. It also did not check
ADB closure after those changes. When maintenance is finished, turn USB debugging off, revoke authorisations,
reboot, then `tools/venv/bin/python -I tools/adb-closed.py <tv ip>` must report port 5555 closed.

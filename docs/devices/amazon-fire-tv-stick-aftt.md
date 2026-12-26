# Amazon Fire TV Stick AFTT (tank), Fire OS 5.2.9.5: the launcher cannot install and the shell refuses package changes

An owner report on one Fire TV Stick `AFTT` (`tank`), Fire OS 5.2.9.5, Android 5.1.1, from
[#5121](https://github.com/Gathin23/cleanyourtv/issues/5121). **This is not a debloat list.** Both halves of
the project decline on this set - the reference launcher needs Android 8.0 and the ADB shell cannot disable a
package without root - so there is deliberately no `examples/` entry. Every fact below is the reporter's, from
his own session on the stick; nothing here was run or measured with this repo's tools.

## Device identity

| Field | Reported value |
|---|---|
| Model / device | `AFTT` / `tank` (named in the report as the Fire TV Stick, 2nd generation) |
| Fire OS | 5.2.9.5 |
| Android / API | 5.1.1 / 22 |
| RAM | 895 MB |
| Builds tested | `288.6.8.8_user_688805020`, `288.6.8.8_user_688806320` |

## Why there is no list

**The launcher cannot install.** `adb install` of the release APK answers
`Failure [INSTALL_FAILED_OLDER_SDK]`: Android 5.1.1 (API 22) is below the launcher's `minSdk` 26, which is
Android 8.0 ([`launcher/app/build.gradle`](../../launcher/app/build.gradle)) - the report's summary reads
"Android 9", and the floor is 26, not 28.

**`pm disable-user` is refused from the ADB shell.** On this firmware it returns `SecurityException` from the
shell uid, the same refusal a Fire TV Box 2015 (`sloane`, Fire OS 5) hit in
[#577](https://github.com/Gathin23/cleanyourtv/issues/577), where the other package commands did not help
either. That case is the "Every way of disabling a package is refused" bullet under
[Working on the TV](../TROUBLESHOOTING.md#working-on-the-tv) in the troubleshooting page. The reporter's run
changed packages after gaining root, which this project does not use and does not document; with no shell
route without it, no list is published here.

**`cmd` does not exist on Android 5.1**, so `cmd package set-home-activity` cannot be used to make a new
launcher Home. The other Fire OS 5.2.9.5 note here, the
[AFTM (montoya)](amazon-fire-tv-stick-aftm.md), records the same `cmd: not found`.

## Packages the Fire OS 7 list has and this build does not

He adapted the Fire TV Stick Lite (Fire OS 7) list to Fire OS 5 and found these four absent on the stick, named
so the next Fire OS 5 owner does not read them as a mismatch:

- `com.amazon.alexashopping`
- `com.amazon.imdb.tv.android.app`
- `com.amazon.kor.demo`
- `com.imdb.livingroom.firetv`

## What his run saw

His numbers, with root: 51 packages disabled, and `MemAvailable` rising from about 138 MB to about 232 MB on the
895 MB device. Neither figure came through this repo's tools, and neither was measured for this note.

## Alternative launchers he tried

His table of two launchers he installed and used on this set. Both are other projects, neither was tried with
this repo's tools, and neither is recommended here - the reference launcher cannot be installed on API 22 at
all.

| Launcher | Package | Version | Source |
|---|---|---|---|
| Leanback Launcher | `com.amazon.tv.leanbacklauncher` | v1.63 | [tsynik/LeanbackLauncher](https://github.com/tsynik/LeanbackLauncher) |
| Aura TV | `app.aura.home` | v8.0 | [cookedzera/aura-tv](https://github.com/cookedzera/aura-tv) |

## What is not verified here

No ADB session ran for this note: no package was disabled or re-enabled by us, no reboot was checked, and no
list for API 22 was tested. A future `examples/` entry for a Fire OS 5 set would need a shell-side route that
does not exist today; the useful work left on this one is the TV's own privacy toggles and DNS blocking, which
is what the troubleshooting bullet above says for the `sloane` box.

# Philips 24NA-4K (Skyworth SW10_Philips, eleonas), Google TV 14

US set, firmware `UKN7.260716.081`. Debloated with [`debloat.txt`](debloat.txt) and the reference launcher on
2026-11-30, then rebooted twice. In daily use since: as of 2026-12-03 nothing has had to be re-enabled and every
mapped button and app works.

## The remote after launcherx and setupwraith are off

Before any key helper, only volume did anything from Home. The buttons, read with a temporary `Log.d` in
`HomeKeyService.onKeyEvent` (docs/TROUBLESHOOTING.md, the "Which keycode" bullet), with `getevent -lt` names alongside:

| Button | keyCode | scanCode | `getevent -lt` |
|---|---|---|---|
| Input | 6 `KEYCODE_ENDCALL` | 636 | `KEY_PREVIOUS_ELEMENT` |
| Settings (gear) | 83 `KEYCODE_NOTIFICATION` | 204 (`getevent` once printed `KEY_ALL_APPLICATIONS`, 586) | |
| Netflix | 191 `KEYCODE_BUTTON_4` | 187 | `KEY_F17` |
| Daily | 6 `KEYCODE_ENDCALL` | 635 | `KEY_NEXT_ELEMENT` |
| YouTube | 190 `KEYCODE_BUTTON_3` | 651 | `028b` |
| unlabelled button ("app not found") | 6 `KEYCODE_ENDCALL` | 655 | `028f` |
| Tubi | 6 `KEYCODE_ENDCALL` | 609 | |
| Apps | 284 `KEYCODE_ALL_APPS` | 620 | `KEY_NUMERIC_11` |

Four buttons share `KEYCODE_ENDCALL`, so they are told apart by scancode. With
`HOME_KEY_SERVICE=1 INPUT_KEY_SERVICE=1` and this `app_keys`, every mapped button worked on the real remote:

```xml
<item>scan:636:inputs</item>
<item>83:settings</item>
<item>scan:586:settings</item>
<item>191:com.netflix.ninja</item>
<item>190:com.google.android.youtube.tv</item>
<item>scan:609:com.tubitv</item>
<item>284:library</item>
```

`284:library` needs `app_library` on; with it off the Apps button only brings Home forward.

**Volume:** with either helper bound, a held volume key stepped once instead of ramping (the trade in
[`docs/devices/tcl-55p71b-g09-key-repeat.md`](../../docs/devices/tcl-55p71b-g09-key-repeat.md)).
`consume_volume_keys` changed nothing here. `volume_pauses_filter` works: a tap and then a hold ramps up and down,
a single tap moves one step, and the mapped buttons keep working.

## The Input and Daily menu needs setupwraith

The Input and Daily buttons go to `com.smartdevice.global.service` (`SkwGlobalKeyReceiver`), which starts
`com.smartdevice.dailyshortcut/.ui.MainActivity`. With setupwraith disabled that activity finishes at once:

```
E/ActivityThread: Failed to find provider info for com.google.android.tungsten.setupwraith
W/System.err: android.content.pm.PackageManager$NameNotFoundException: com.smartdevice.livetv
```

Re-enabling setupwraith brings its `.RecoveryActivity` back as Home (it outranks the new launcher), and
`pm disable --user 0 com.google.android.tungsten.setupwraith/.RecoveryActivity` is refused from the shell, so this
set cannot have both. Here the launcher's Inputs menu replaces it (`scan:636:inputs` above); Daily is left unmapped.

## Power-on

`logcat -b events | grep wm_set_resumed_activity` after a reboot showed the new launcher, not Live TV, so neither
`power_on_home` nor `boot_to_live_tv` was needed.

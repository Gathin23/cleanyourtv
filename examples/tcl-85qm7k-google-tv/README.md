# TCL 85QM7K (G08_4K_US, Android 12)

Notes from one set, beyond what `debloat.txt` says.

## The phone remote service and TCL's keys

The Google TV remote service (`com.google.android.tv.remote.service`, ports 6466 and 6467) types its key presses
on a virtual input device, `virtual-remote`, whose key layout (`/product/usr/keylayout/virtual-remote.kl`) has no
`MENU`, `INFO`, `GUIDE`, `CHANNEL_UP` or `SETTINGS`. A phone remote that sends those keys gets nothing: `getevent -l`
shows `KEY_MENU`, `KEY_INFO` and `KEY_EPG` arriving, and the window manager logs them as `KEYCODE_UNKNOWN`.
`KEYCODE_TV_INPUT` never reaches the device at all. The D-pad, OK, Back, Home, volume, mute, numbers, media keys and
power work.

The TV's own remote doesn't send those keys to apps either. TCL's window manager catches them and starts a panel
itself, so an app (a launcher, a phone-remote companion) can open the same panels:

| Remote key | What the system does | Start it from an app |
|---|---|---|
| ☰ (scancode 139, keycode 4514) | TCL's quick settings panel | `startService` on `com.android.tv.settings/com.tcl.settings.ShowWindowService`, action `com.tcl.settings.SHOW_WINDOW`, string extra `Type` = `quicksettings` |
| Input (`KEYCODE_TV_INPUT`) | The quick panel, opened on its input list | `startService` on `com.tcl.suspension/.DismissService`, action `com.tcl.quickpanel.show.window`, boolean extra `openInput` = `true` |

Both services are exported with no permission. Over ADB:
`am startservice -a com.tcl.quickpanel.show.window --ez openInput true -n com.tcl.suspension/.DismissService`.
An app targeting Android 11 or later needs `<package>` entries for `com.android.tv.settings` and `com.tcl.suspension`
in its manifest `<queries>`, or the start finds nothing.

The guide that `com.tcl.tv.action.EPG_FVP` opens is the UK Freeview Play one, and showed no channels on this US
set. The US guide is reached only through the Live TV app's own key handling.

## Picture and sound settings

Picture mode, backlight and contrast are in no settings table: they sit behind TCL's private system services
(`tcl_tv_display`, `tcl_mode_manager`). `settings put system tcl_sys_audio_sound_mode` and
`settings put system screen_brightness` were accepted and changed nothing on the TV or in its Settings, so neither
can be changed from an app. Volume and mute can (`AudioManager`, music stream 0 to 100).

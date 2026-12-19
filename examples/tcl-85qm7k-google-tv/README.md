# TCL 85QM7K / 75QM7K (G08_4K_US, Android 12)

Notes from two sets, an 85QM7K and a [75QM7K](#a-second-unit-75qm7k-on-as101), beyond what `debloat.txt` says.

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

## A second unit: 75QM7K on AS101

A 75QM7K on a later build of the same US firmware (`STT2.230203.001 AS101`, against `AS83` above; TCL firmware `V8-0012T02-LF1V235.00170`), with launcherx and
setupwraith disabled and the reference launcher as Home. Its Bluetooth remote's app buttons send TCL keycodes,
which the window manager logs as `handleKeyBeforeQueueing ... keyCode=<n>` in `logcat`:

| Button | Keycode | With no key helper |
|---|---|---|
| Netflix | 4062 | does nothing; an `app_keys` entry answers it from Home |
| Prime Video | 4099 | does nothing; an `app_keys` entry answers it from Home |
| TCL TV | 4184 (scancode 345) | does nothing; an `app_keys` entry answers it from Home |
| Gear | 83 | does nothing; `settings_key_keycodes` `83` opens Settings from Home |
| YouTube | 190 (`KEYCODE_BUTTON_3`) | does nothing: on G08 it is a global key that Android hands to launcherx, so no window sees it ([the G08 US notes](../tcl-g08-us-google-tv/README.md)); Home also answers only keycodes from 1000 up |
| Apple TV, Disney+ | not read | the firmware answers them itself and offers to install the app |
| Input | | TCL's quick panel, as above |

The owner set these in `launcher/app/src/main/res/values/config.xml` before building, with no key helper:
`app_keys` `4062:com.plexapp.android`, `4099:com.stremio.one` and `4184:org.smarttube.stable`, and
`settings_key_keycodes` `83`. All four worked from Home, and holding Volume Up still ramped. The YouTube button would
need `INPUT_KEY_SERVICE=1`, which made held volume move one step per press on another G08 Android 12 set
([the key-repeat note](../../docs/devices/tcl-55p71b-g09-key-repeat.md#a-tcl-g08-on-android-12-and-consume_volume_keys));
it was not measured on this one, and the owner left the button unmapped.

`com.tcl.ttvs`, kept enabled for firmware updates, logs every remote key press: `TTVS_LOG:
KeyDownBehaviorReceiver-BI_Se keyDown：keyString=4184 keyCode=4184 type=IR` for the TCL TV button, which it
labels IR although the remote is paired over Bluetooth. The microphone
started Google Assistant with launcherx disabled, with no change to Microphone access.

# Sony BRAVIA 4K UR3: notes

The list is [`debloat.txt`](debloat.txt); its header names every unit it was applied on. This page holds notes that
do not fit a list header.

## Ninth unit: KD-55XH9505 (XH95 2020, EU)

`BRAVIA_UR3_EU-user 10 QTG3.200305.006.S63 661521` (an older build than the other units), MediaTek mt5893,
32-bit only (`armeabi-v7a`), 2.3 GB RAM with a 100 MB zram swap. The UI runs at 1920x1080 and density 320
(960x540 dp) on the 4K panel. Seen between 2026-11-27 and 2026-12-11, with a launcher built from `launcher/`
plus changes of the owner's own, on the original Bluetooth voice remote ("SONY TV VRC 001"). Each note says how it
was checked: with the real remote, from `logcat` or `dumpsys` output, or only with keys injected over ADB.

### Remote keys: which ones an app can take

`dumpsys window policy` lists the global keys this build sends to a fixed receiver, whatever app is in front:

| Key | Goes to |
|---|---|
| TV | `com.youview.poa` (Freeview Play), `GlobalKeyReceiver` |
| Input | `com.sony.dtv.tvx`, `InputKeyReceiver` |
| REC LIST (`KEYCODE_TV_CONTENTS_MENU`), HDMI 1 to 4 | `com.sony.dtv.tvx`, `GlobalKeyReceiver` |
| Help | Sony's customer support app |
| `KEYCODE_BUTTON_2` to `16` | various Sony receivers (vendor service, Bravia Sync menu, demo, PS Now and others) |

Guide is not in that table, but `dumpsys activity broadcasts history` shows each press arriving as
`android.intent.action.GLOBAL_BUTTON` with `KEYCODE_GUIDE` at `com.youview.poa`, which opens YouView's own screen.
Which file maps it there was not found: the overlays under `/product/overlay` cannot be read without root.
Netflix and Google Play start their apps by name (`com.netflix.action.NETFLIX_KEY_START`, the Play Store's
`TvMainActivity`), and i+ and EXIT arrive as plain keys at the app in front, so none of those can be taken over.
`sendevent` is refused without root, so raw input cannot be faked either.

REC LIST is the exception. Pressed on Home or in an app, the TV app answers it with an implicit
`com.sony.dtv.intent.action.RECORDED_LIST` intent (logged by `ActivityTaskManager` as
`START u0 {act=com.sony.dtv.intent.action.RECORDED_LIST ...} from uid` of `com.sony.dtv.tvx`). Any installed app
can declare that action and receive every press, with no accessibility key filter. This was checked with the
real remote. Two things learned doing it:

- An activity that answers it makes a full-screen video app (SmartTube here) drop into picture-in-picture, because
  starting an activity over it counts as leaving. Reading the `START` line from `logcat` and drawing an
  accessibility overlay instead avoided that.
- With `com.sony.dtv.recapp` disabled and nothing answering the intent, the TV app shows a "Feature not available"
  toast on each press. Settings > Apps > TV > Notifications off sets `com.sony.dtv.tvx` to `importance=NONE`
  in `dumpsys notification`. That costs its "Device guide" notification. Whether the toast then stops was
  not confirmed on its own.
- On an HDMI input the TV app does not send the intent. It logs
  `Tvx-TvPlayer: Receive global key event: code=KEYCODE_TV_CONTENTS_MENU`, passes the key to the HDMI device over
  CEC (`shouldSendTitleListKeyForWatchingCec() ret = true`) and brings itself to the front. An app that needs REC
  LIST there has to read that line.

With `com.youview.poa` disabled, an injected Guide on Home reached the launcher. Whether Guide and TV then do
anything inside other apps was not checked with the real remote.

Any accessibility service that filters key events makes a held key arrive once: held Volume steps once per press
while one is bound, as [TROUBLESHOOTING.md](../../docs/TROUBLESHOOTING.md) describes for other sets. Confirmed here
with the real remote. Keys injected with `adb shell input` skip accessibility filters, so only the real remote
shows it.

### Picture-in-picture

- `am stack resize <stack id> <left> <top> <right> <bottom>` moves or resizes the pinned stack (space-separated;
  commas give a `NumberFormatException`). A new PiP window always opens bottom-right (about `1366 777 1808 1026`)
  first. Parked off-screen (left edge at 1930 or more), the video keeps its sound with no picture.
- SystemUI's own close leaves SmartTube's sound playing. Pausing through the app's media session first stops it.
  Reading other apps' sessions needs a notification listener, which the shell can grant with
  `cmd notification allow_listener <package>/<service>`. SmartTube, Stremio and Spotify publish sessions that
  report position and length and accept seek-to.
- `AccessibilityWindowInfo.isInPictureInPictureMode()` finds the window over Home and over apps, but not over an
  HDMI input, and not while it is parked off-screen. In both cases
  `dumpsys activity activities | grep -c mWindowingMode=pinned` still counted it, while
  `am stack list | grep -c mWindowingMode=pinned` answered 0.
- On an HDMI input, `dumpsys media_session` names `com.sony.dtv.tvx` as the media button session, so a generic
  play or pause key (and `media dispatch play`) goes to the TV app, not to the app in PiP. `cmd media_session`
  has no shell command on this build.
- **PiP does not survive an HDMI input.** With SmartTube playing in PiP, switching to a PS5 on HDMI paused it
  and left its window invisible (`isVisible=false mHasSurface=false`), with
  `[J]TVRemoteServiceAgent: [ANDROID_PIP] pipClosedHandleThread` in `logcat`. Pinning it again with
  `am stack move-top-activity-to-pinned-stack` was undone within milliseconds by
  `com.sony.dtv.pipmonitor.PipMonitor$1.onActivityUnpinned`, followed by `TV_MtkTvConfig: Enter setPipMode:false`.
  PipMonitor is part of `com.sony.dtv.sonysystemservice` (persistent, no component of its own), which the list
  keeps, so this was not taken further. That forced re-pin also left the screen black, with key focus on an
  undrawn SmartTube window. Home, then `am force-stop` of SmartTube, brought the TV back. Don't try it on a set
  someone is using.
- Starting a video on Home while SmartTube played in PiP paused SmartTube and lost the PiP window.

### Standby

- The remote's power key delivers `ACTION_SCREEN_OFF` and `ACTION_SCREEN_ON` to a receiver an app registers at
  runtime. `com.sony.dtv.sonysystemservice` also sends `com.sony.dtv.intent.action.SCREEN_ON`, after which
  `AudioOutputService` logs `SCREEN_ON Detected -> Change speakers`.
- A video left in PiP keeps playing while the TV is in standby. Pausing its media session on `ACTION_SCREEN_OFF`
  stopped it (checked by the owner).
- The Home activity stays resumed through standby: `dumpsys activity activities` showed the launcher as
  `mResumedActivity` across off and on. A launcher with video or music of its own has to stop it on
  `ACTION_SCREEN_OFF` itself. Here, restarting a video wallpaper on the same activity after waking left it
  frozen; recreating the activity on `ACTION_SCREEN_ON` was the workaround tried (not yet confirmed over many days).
- When the system killed the launcher for memory, its accessibility service stayed in
  `enabled_accessibility_services` but `dumpsys accessibility` showed `Bound services:{}`. Deleting and writing that
  setting again bound it. A reinstall or `am force-stop` also leaves it unbound.

### Video and sound

- A 4K 60 fps HEVC clip on a `SurfaceView` (the video plane) plays smoothly. The same clip on a `TextureView`
  rendered 212 frames in 15 s (about 14 fps), with 54% janky frames in `dumpsys gfxinfo`.
- When a video starts playing, sound an app is already playing cuts out for about 0.15 s and comes back about
  10 dB louder. Measured on the launcher's own music when its own video started, with a microphone in the room
  and `logcat` times lined up over several runs. Starting the music after the video avoided it. Other apps were
  not measured.
- A paused app can keep a decoder: Stremio in the background held `OMX.dolby.vision.dvhe.st.decoder`
  (`dumpsys media.resource_manager`), and another app's `MediaPlayer` then failed every clip with
  `(1/-2147479552)` until Stremio was closed.

### ADB and tools

- `pm install` of an APK on `/sdcard` is refused by SELinux (`avc: denied { read } ... tcontext=u:object_r:sdcardfs:s0`,
  "Consider using a file under /data/local/tmp/"). Copy it to `/data/local/tmp` first.
- An app that added the `INTERNET` permission in an update got `SocketException: socket failed: EPERM` on every
  socket until the TV was restarted.
- `screencap` returns an empty file while an HDMI input is on screen (39 of 40 captures were 0 bytes), and once
  while the "Allow USB debugging?" dialog was up.
- `uiautomator dump` fails with `ERROR: could not get idle state.` while anything on screen animates.
- `screenrecord --size 960x540` works, and was used to step through transitions frame by frame.

### Soundbar on eARC

With an eARC soundbar on HDMI 3, `hdmi_control_auto_device_off_enabled` and `hdmi_system_audio_control_enabled`
are 1, and `dumpsys hdmi_control` showed the TV broadcasting `<Standby>` at every power-off. The soundbar did not
switch off with the TV; nothing in the list was involved (no CEC, HDMI or audio package is in it). After
unplugging the soundbar for 30 s, reseating the HDMI cable and setting the soundbar's input to HDMI ARC, it did.
Which of the three did it was not recorded.

# CHiQ AI PONT / Changhong `changi` (Google TV on Android 11): launcher takeover, the gear button and held volume

This is an owner-observed note, **not a tested or reusable debloat list**. Every claim below was observed
on one unit in a single session on 2026-12-21, across two reboots and one owner restart; it has not been
lived with for the several days a list needs. It is the Google TV build of the AI PONT family, so the
Android TV 11 list in `examples/chiq-ai-pont/debloat.txt` (stock `com.google.android.tvlauncher`) does not
apply as it stands: check the build before copying any package decision.

## Observed firmware

| Field | Observed value |
|---|---|
| Android model / manufacturer | `AI PONT` / `Changhong` |
| Brand / product / device | `CHiQ` / `DVB99CQ` / `changi` |
| Android / API | Google TV on Android `11` / `30` |
| Board | `m7332` |
| Build display id | `RTMA.250416.195` |
| RAM | `MemTotal: 1770564 kB` |
| Android display mode | 1920 x 1080, 320 dpi, no overrides |
| Network | Wi-Fi |
| Network ADB | USB debugging alone opens 5555 (`service.adb.tcp.port=5555`, `ro.adb.secure=1`); Wireless debugging was off |
| Stock Home | `com.google.android.apps.tv.launcherx/.home.HomeActivity` (priority 2) |
| Other HOME claimants | `com.google.android.tungsten.setupwraith/.RecoveryActivity` (1), `com.android.tv.settings/.system.FallbackHome` (-1000) |
| Live TV / inputs | `com.mediatek.wwtv.tvcenter`, `com.mediatek.tvinput` |
| Users | 0 (`Owner`) and 10 (`new_user`); `com.smartdevice.global.service` not installed |

Already disabled by the firmware before cleanup: `com.cltv.fast` and `com.google.android.marvin.talkback`.
No Anoki ACR package (`tv.anoki.acr.*`) is installed on this build.

## Same-session package changes

Disabled with `tools/disable.ps1` in three batches, a screenshot after each, then `sync`, a 15 s wait and
a reboot. All stayed disabled after that reboot and after a second one:

```text
com.google.android.partnersetup
android.autoinstalls.config.google.gtvpai
com.google.android.feedback
com.homwee.store
com.homwee.help
com.google.android.videos
com.google.android.youtube.tvmusic
com.google.android.play.games
miada.tv.webbrowser
com.google.android.syncadapters.calendar
com.google.android.apps.tv.dreamx
com.google.android.tungsten.setupwraith
```

`com.google.android.apps.tv.launcherx` was then disabled by `launcher/build-and-install.ps1` once the
reference launcher (3.7) was Home. `com.google.android.apps.mediashell` (Chromecast) was disabled by
mistake and re-enabled the same evening from Settings > Apps > Show system apps; casting from a phone
worked afterwards. Kept on purpose: `com.google.android.katniss`, `com.homwee.multiscreenshare`,
`com.homwee.mmp.screenshare`, `com.homwee.dmt.upgrade`, `com.homwee.upgrade`,
`com.mediatek.android.leanbacklauncher.partnercustomizer` and every `com.mediatek.*` package.
`com.homwee.store` is the retail-demo receiver and service, not the Play Store, as on the Android TV 11 list.

## setupwraith owns the Wi-Fi network saved at first setup

`dumpsys wifi | grep -o 'cname=[^ ]*'` printed `cname=com.google.android.tungsten.setupwraith` before
cleanup. The owner forgot the network and joined it again from Settings > Network & Internet, after which
it read `cname=com.android.tv.settings`, and disabling setupwraith left the TV on Wi-Fi with the same
address. With setupwraith off, the HOME query listed only `launcherx` and `FallbackHome`, and
`build-and-install.ps1` handed Home to the reference launcher with no further step.

## Power-on and Home

After both reboots `logcat -b events` showed `FallbackHome` and then `com.gathin.tvhome/.MainActivity`;
the firmware did not put `com.mediatek.wwtv.tvcenter` on screen by itself, so neither `power_on_home`
nor `boot_to_live_tv` was set. Down from the dock moved one row into the grid, Up twice reached the
top bar, and the Inputs menu listed HDMI 1 to 4, AV (composite) and Live TV. Pressed on the real remote
by the owner with launcherx disabled: Home, Input/Source and the branded app buttons worked.

## The gear button and held volume

The remote's gear button is scancode `0040bf0f` on `MStar Smart TV IR Receiver`, `KEY_HENKAN` in
`getevent -lt`, which the framework delivers as `KEYCODE_SETTINGS` (176): `com.mediatek.tv.service` logs
`HotKey_SettingsAction: delayAction: keycode 176`. With launcherx disabled the press does nothing on screen.

With `HomeKeyService` enabled (`-HomeKeyService`, `key_filter` on, no keycode entries needed) the gear
opened Settings, and Home, Input and the app buttons kept working. The cost was the same as on the TCL G09
in [tcl-55p71b-g09-key-repeat.md](tcl-55p71b-g09-key-repeat.md): a held Volume Up moved one step per press
where it had ramped before. `consume_volume_keys` set to true in `config.xml` did not bring the ramp back
(a single tap stayed one step). `volume_pauses_filter` was not tried. The owner chose the ramp: the
helper was switched off again (`enabled_accessibility_services` deleted, `accessibility_enabled 0`, the
values from the backup), the ramp came back, and the gear button stays dead.

## Reinstalling while the helper is bound restarted system_server

The `consume_volume_keys` rebuild was installed by `build-and-install.ps1 -HomeKeyService` while
`HomeKeyService` was bound. The package replace was followed by a fatal exception in `system_server`
(pid 790), and the UI restarted on its own about 30 s later with a new `system_server`:

```text
E AndroidRuntime: *** FATAL EXCEPTION IN SYSTEM PROCESS: main
E AndroidRuntime: java.util.NoSuchElementException: Death link does not exist
E AndroidRuntime:   at android.os.BinderProxy.unlinkToDeath(Native Method)
E AndroidRuntime:   at com.android.server.accessibility.AbstractAccessibilityServiceConnection.resetLocked(AbstractAccessibilityServiceConnection.java:1182)
E AndroidRuntime:   at com.android.server.accessibility.AccessibilityServiceConnection.binderDied(AccessibilityServiceConnection.java:324)
E AndroidRuntime:   at com.android.server.accessibility.AccessibilityServiceConnection.onServiceConnected(AccessibilityServiceConnection.java:164)
```

The script's own start check timed out during the restart and stopped before its compile and permission
steps, which were run by hand afterwards (`WRITE_SECURE_SETTINGS` was not left granted). The earlier
`-HomeKeyService` install, made while no helper was bound, and the later install with the helper unbound
first both went through without it. Seen once; not reproduced on purpose.

## Closing ADB

The owner revoked the USB debugging authorisations and switched USB debugging off; `tools/adb-closed.py`
reported 5555 refused straight away and again after the owner restarted the TV, and `adb mdns services`
listed no `_adb-tls-connect._tcp`.

## Not checked

HDMI or tuner picture with a source connected, a channel scan, standby and wake, a soundbar or eARC,
the second user profile, and anything over several days.

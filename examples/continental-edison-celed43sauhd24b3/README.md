# Continental Edison CELED43SAUHD24B3

Tested on one Vestel-built set running Android TV 11 / SDK 30, firmware
`RTM7.230903.141`. The initial configuration and reboot checks took place on
2026-11-15. The owner subsequently confirmed that everything continued to work.

## Hardware observed

| Item | Observed value |
|---|---|
| Retail model | Continental Edison CELED43SAUHD24B3 |
| Board / device | BODRUM / finch |
| Platform | MediaTek m7332 |
| CPU | Four ARM Cortex-A53 cores, maximum reported frequency 1.55 GHz |
| GPU | ARM Mali-G52, OpenGL ES 3.2 |
| RAM exposed to Android | 1,405,164 KiB, approximately 1.34 GiB |
| Application ABI | armeabi-v7a |
| Application/data filesystem | Approximately 4 GiB |
| Android UI | 1920 x 1080 at 60 Hz, with a 50 Hz mode also advertised |
| Network | 5 GHz Wi-Fi connection observed |

## Apply and restore

Read `PROMPT.md` and make the required backup before applying the list.

```sh
TV_HOST=<tv ip> tools/disable.sh examples/continental-edison-celed43sauhd24b3/debloat.txt
TV_HOST=<tv ip> tools/restore.sh examples/continental-edison-celed43sauhd24b3/debloat.txt com.google.android.tvlauncher
```

Windows users can use the existing PowerShell twins with the same list and
`-TvHost <tv ip>`. Restoration takes `-Stock com.google.android.tvlauncher`.
Keep the recovery record created by the tools.

The active entries disable Vestel reporting and Google feedback. Google Play Movies
and TV was also disabled on the tested set by choice, and its optional entry is
commented out so each owner can choose whether to keep it.

## Home and HDMI

Stock Home is `com.google.android.tvlauncher`. The replacement tested was the
repository's `com.gathin.tvhome`, built from source.

During handover, `set-home-activity` returned `Success` while stock Home still
resolved. The replacement was started explicitly and checked as the focused
activity before stock Home was disabled through the guarded repository tools.
Home then resolved to the replacement. No safety override was used.

`com.google.android.tungsten.setupwraith` did not appear in the observed HOME
claimant list and stayed enabled.

Keep `com.mediatek.wwtv.tvcenter` enabled because HDMI playback uses it too.
An empty `live_tv_package` launcher setting can hide the Live TV row from Sources
while the HDMI entries remain available.

TV/input middleware, the manufacturer key handler, Bluetooth pairing, keyboard,
Play Store and Play Services, system updates, Chromecast, voice assistant, USB
media player, `fusion.android.tv.demo` and the original Google screensaver stayed
enabled. No accessibility key helper was enabled.

## Verification

- Replacement Home, dock, grid, directional navigation and Sources checked on the TV.
- HDMI 1 opened the TV activity and Home returned to the replacement launcher.
- After a reboot, reporter and feedback stayed disabled, replacement Home resumed,
  and Wi-Fi/ADB returned automatically.
- The owner confirmed Home, Input, Settings, held volume, the application shortcuts
  they use, and Chromecast worked.
- The owner confirmed that AirPlay worked on this TV using the separately installed
  AirPlay receiver (`io.github.jqssun.airplay`).
- After cleanup, the owner paired Bluetooth headphones with the TV and confirmed
  that audio played through them. The owner then selected "Forget" on the TV
  and successfully paired the headphones again.
- Arte video playback was verified, and the original Google screensaver was observed
  running after the changes.
- The owner later reported continued trouble-free operation.

Google Play Movies was disabled after the recorded reboot. Its disabled state was
not separately verified after reboot. HDMI 2/3 playback, HDMI-CEC, tuner playback,
and an actual firmware update were not individually verified.
Network debugging was retained at the owner's request, so closure of ADB was not
verified. Follow `PROMPT.md` to close debugging and verify the ports when finished.

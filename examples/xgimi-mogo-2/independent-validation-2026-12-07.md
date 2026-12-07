# Independent XGIMI MoGo 2 Pro validation

Date: 2026-12-07

## Device

- XGIMI MoGo 2 Pro (model MoGo, device xgimiapollo)
- Android TV 11
- Firmware build: RTT0.211222.001.2.13.192 release-keys
- Native display mode: 1920 × 1080 at 60 Hz

This is an independent test of a second device of the same model family. It supplements the short second-unit test documented in the parent pull request.

## Additional package state

The following packages were disabled for user 0 and verified in the disabled-package inventory after reboot:

- `com.xgimi.burnin`
- `com.xgimi.minitvfactory`
- `com.xgimi.atvwifiverify`
- `com.google.android.partnersetup`
- `com.google.android.onetimeinitializer`
- `com.android.printspooler`
- `com.google.android.syncadapters.calendar`
- `com.google.android.marvin.talkback`
- `com.xgimi.upgrade`
- `com.google.android.katniss`

The first eight overlap with the factory/setup/idle-service groups added by the parent PR. The firmware updater and Assistant were also disabled on this device. These are reversible user-level package deactivations, not uninstallations.

## Assistant and speech recognition

Before deactivation, `com.google.android.katniss` registered the TV's `VoiceInteractionService`, `RecognitionService` and Assistant hotword components.

After disabling the package for user 0 and revoking its `RECORD_AUDIO` permission, querying Android for `android.speech.RecognitionService` returned:

```
No services found
```

This confirms that Katniss no longer registers an Android speech-recognition service on this device. The remote microphone/voice-search function is consequently unavailable.

Google Text-to-Speech (`com.google.android.tts`) remains installed.

## Preserved system components

The following packages were verified enabled:

- Chromecast Built-in: `com.google.android.apps.mediashell`
- Google TV Smart Connect: `com.google.android.apps.nbu.smartconnect.tv`
- XGIMI hardware service: `com.xgimi.xgimiservice`
- XGIMI ToF service: `com.xgimi.tof`
- XGIMI key service: `com.xgimi.misckey`

## Post-reboot memory snapshot

Captured 665 seconds after reboot:

| Metric | Value |
|---|---:|
| Total RAM | 1,959,872 kB |
| MemAvailable | 743,400 kB (~726 MiB) |
| MemFree | 89,080 kB |
| Cached | 785,192 kB |
| Swap total | 262,140 kB |
| Swap free | 257,904 kB |

`MemAvailable` is the useful estimate of memory available to applications; `MemFree` alone excludes reclaimable cache.

## Boot-time caveat

Disabling Katniss removes its Assistant, hotword and speech-recognition components from the active package configuration. This may reduce background work during startup. However, no comparable before/after boot-duration measurement is available, and `dumpsys bootstat` is not exposed on this firmware. A faster boot is therefore not claimed as a measured result.

## Test scope

The package states, default HOME activity, ADB connectivity, preserved package states and absence of registered speech-recognition services were checked after reboot. This snapshot was taken about 11 minutes after reboot; it is not yet a multi-day reliability test. Actual media playback, autofocus and live HDMI picture/sound were not independently benchmarked in this test round.

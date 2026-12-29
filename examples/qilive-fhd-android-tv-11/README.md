# Qilive FHD Android TV

Tested on one Expressluck Smarttech AiPlus2K unit, product `Qilive_FHD_ATV`, device `tamachi`,
MediaTek `m5621`, Android TV 11 (API 30), firmware `RTO3.260823.001`, 32-bit ARM (`armeabi-v7a`)
and about 907 MiB RAM. CleanYourTV 3.5 was installed on 14 November 2026.

## Tested cleanup and follow-up

Only `tv.anoki.acr.controller` (Anoki automatic content recognition) was deliberately disabled.
The original state was recorded by the project's reversible disable workflow. It remained disabled
at the installation reboot, and Home redirect and navigation worked. Automatic Wi-Fi reconnection
was not separately recorded. On 28 December 2026 the owner reported 44 days of normal use since
installation, with no new problems. This is an owner follow-up, not continuous automated monitoring.
The three packages already disabled before the intervention are outside this list.

The stock launcher and setupwraith were kept, as were CVTE and MediaTek TV/input/HDMI services,
remote and Bluetooth, keyboard, Chromecast, streaming apps, Play Store, Play Services and firmware
updates. No factory or test component was opened. See [debloat.txt](debloat.txt) for the reversible
apply and undo commands.

## Read-only follow-up on 28 December 2026

ADB confirmed the same model, device, manufacturer, board, Android version, API, firmware,
security patch (2025-11-01), 32-bit ABI and RAM (929000 KiB). CleanYourTV remained at version
3.5 (version code 14). Anoki was still disabled for user 0, the stock Home and setupwraith were
enabled, and the stock Home still resolved to `com.google.android.tvlauncher/.MainActivity`.
HomeKeyService was enabled and bound, and the three theme settings below matched the installed
configuration. The MediaTek TV/input stack, CVTE components initially enabled, Bluetooth, remote,
keyboard, Play Store, Play Services, Cast, System UI and TV Settings were still enabled.

The disabled-package inventory also contained the three packages already disabled before the
installation and Google Play Games (`com.google.android.play.games`), which had been enabled in
the original snapshot. Two formerly installed apps (`fr.francetv.pluzz` and
`com.google.android.videos`) were absent from the current user-0 inventory. The cause and timing
of these independent changes are unknown; none is part of this debloat list.
No TV settings, package states or app configurations were changed during the follow-up.

## Home and remote behavior

On this CVTE-based firmware, `cmd package set-home-activity` and Android RoleManager did not
actually replace the stock Android TV Home. Keep `com.google.android.tvlauncher` enabled.
The reference launcher's `HomeKeyService` redirected the physical Home button to CleanYourTV,
including after the installation reboot. The working 3.5 theme settings were:

```json
{
  "stock_home_redirect": "com.google.android.tvlauncher",
  "key_filter": true,
  "live_tv_package": "com.mediatek.wwtv.tvcenter"
}
```

With key filtering active, holding volume does not repeat normally; successive short presses
work. The owner accepts this limitation. The original installation and firmware observations are
in [the technical device note](../../docs/devices/qilive-fhd-android-tv-11.md), contributed in #3928.

# JVC UK 4K Android TV: newer-firmware report

A second firmware was checked on 2026-12-13 in a single session. Android reports
`UK 4K Android TV`; the owner confirmed the JVC brand but could not identify the
retail model. This report does not establish that it is another LT-58CA810.

| Field | Observed value |
|---|---|
| Platform | MTC `MTCMSD6886UK` / `sadang`, MediaTek `m7322` |
| Android / SDK | Android TV 11 / 30 |
| Firmware | `RTO8.260819.001`, incremental `16120097` |
| Launcher source tested | `095b71ad`, with device-specific resource configuration only |

The existing [debloat list](debloat.txt) describes earlier firmware. Its full
package set was not applied to this unit, and this is not several days of testing.

## Connection and package changes

USB debugging alone advertised network ADB on port 5555; no separate Wireless
debugging option was found. An on-TV authorization prompt was required. The
initial connection timeout cleared after the owner's Tailscale/network checks;
the exact cause was not isolated.

Only Google Feedback (`com.google.android.feedback`), recommendation rows
(`com.google.android.tvrecommendations`) and the stock Home
(`com.google.android.tvlauncher`) were disabled. These changes survived reboots.
TalkBack was already disabled and was left alone. Streaming apps, Chromecast,
Assistant, Freeview and TV middleware stayed enabled.

Package inspection confirmed that `fusion.android.tv.demo` receives
`TV_INPUT_BUTTON` and `CONNECT_INPUT` and includes Bluetooth accessory pairing;
it stayed enabled. The partner customizer exposes `tvlauncher.widget`, so it
also stayed enabled. Factory/test packages were never opened and were hidden
from the replacement launcher's grid.

## Home handover and power-on

The replacement launcher installed successfully and displayed six dock apps:
Prime Video, Netflix, Disney+, ITVX, BBC iPlayer and Channel 4. The stock Home
had priority 2. `cmd package set-home-activity` reported success while HOME still
resolved to the stock launcher; after confirming the replacement could start,
disabling the stock launcher allowed the replacement to own Home.
`setupwraith` was installed but did not claim HOME and stayed enabled.

Firmware opened `com.mediatek.wwtv.tvcenter` at boot even with the replacement
set as Home. Enabling only `power_on_home` did not redirect it on the tested
reboot, despite HomeKeyService being bound. The working resource settings in
`launcher/app/src/main/res/values/config.xml` were:

```xml
<bool name="power_on_home">true</bool>
<bool name="power_on_home_always">true</bool>
<bool name="boot_to_live_tv">false</bool>
<bool name="key_filter">false</bool>
```

HomeKeyService was enabled with `HOME_KEY_SERVICE=1` when running
`launcher/build-and-install.sh`; InputKeyService was not enabled. On the next
reboot the activity event log showed Live TV first, followed automatically by
`com.gathin.tvhome/.MainActivity` without an injected Home key. The owner also
confirmed persistence after a later restart with debugging off. Cold power
removal was not tested.

## Verification and limits

TV screenshots checked the dock, app grid and Inputs dropdown (HDMI 1-4,
Composite and Live TV). Listing an input is not proof of a live HDMI signal;
physical HDMI playback was not verified. Live TV initially showed No Signal.
The owner reported no failing remote buttons, confirmed held volume still
repeated with the helper enabled, and reported YouTube working after one brief
crash. Every streaming app and Chromecast playback were not individually tested.

A post-boot launcher capture briefly had missing text, then a blank grey frame;
restarting the launcher restored the full UI. Its cause was not isolated, so
longer-term display stability remains unverified. The tested launcher release
build, unit tests and lint passed before the final startup-resource adjustment.

At the end, the owner revoked debugging authorizations and switched debugging
off. `tools/adb-closed.py <tv ip>` confirmed port 5555 refused connections both
before and after the owner's restart. No ADB service was advertised in the
pre-restart discovery check.

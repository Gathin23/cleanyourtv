# eSTREAM4K SEI500L (SEI Robotics, Android TV 10): `pm disable-user` is refused, so the set is suspended

Three units of the same box (two on Wi-Fi, one on Ethernet), one day, [reported in #4861](https://github.com/Gathin23/cleanyourtv/issues/4861).
That is why this is a note and not an `examples/` folder: CONTRIBUTING asks for a few days of living with a
list, and `tools/disable.sh` cannot apply one here anyway - every line of a list is refused, so the packages
below were suspended by hand, one shell call each. The same device was reported once before with ADB never
reached ([#2312](https://github.com/Gathin23/cleanyourtv/issues/2312), same `SEI500L`, same `6945` build).

## Identify the device

| Field | Value |
|---|---|
| Device type | Operator set-top box (the Liberty `+móvil` box), NES middleware |
| Maker | SEI Robotics, device `SEI500L`, hardware Amlogic |
| Android | 10 (SDK 29), build `QTT8.201201.004.6945 release-keys`, security patch 2024-10-05 |
| ABI | 32-bit only (`armeabi-v7a`) |
| Stock Home | `com.tivo.hydra.app/.MainActivity`, which is also the live TV app |
| Units | three, 2026-12-07: two over Wi-Fi, one over Ethernet, all behaving the same way |

## `pm disable-user` is refused

Every `pm disable-user` answers `This command is illegal!`, and uninstalling is worse: `pm uninstall --user 0`
answers `core application` and `pm uninstall` answers `DELETE_FAILED_INTERNAL_ERROR`. It is the same refusal
the [TiVo Stream 4K](../../examples/tivo-stream-4k/README.md), the
[Nokia Streaming Box 8000](../../examples/nokia-streaming-box-8000/README.md) and the
[waipu.tv boxes](waipu-tv-stick.md) give: firmware built on the NES middleware, with the `com.nes.*` services.

What works, per package: `pm suspend --user 0 <pkg>`, `cmd appops set <pkg> RUN_ANY_IN_BACKGROUND ignore` and
`am force-stop <pkg>`. The eleven below stayed suspended through the reboots of that session.

Settings' own Apps > Disable is a second lever, but only for three of them: `com.google.android.videos`,
`com.google.android.play.games` and `com.google.android.youtube.tvmusic` disabled there stay disabled (that
route also removes their updates). The three disabled that way for telemetry - `com.google.android.feedback`,
`com.google.android.tvrecommendations` and `com.google.android.katniss` - came back **enabled** after a boot,
which is why they are in the suspended list instead.

A suspended package still receives boot broadcasts: `com.nes.tvbugtracker` and `katniss`'s `:interactor`
process start again after a reboot. They cannot draw anything, so the suspension holds as far as the screen
is concerned.

## Suspended

| Package | What it is |
|---|---|
| `com.nes.tvbugtracker` | vendor bug tracker (telemetry) |
| `com.google.android.feedback` | Google feedback |
| `com.google.android.tv.bugreportsender` | Google TV bug reports |
| `com.google.android.tvrecommendations` | recommendation rows |
| `android.autoinstalls.config.sei` | carrier preload installs |
| `com.google.android.play.games` | Play Games |
| `com.android.printspooler` | print spooler |
| `com.google.android.youtube.tvmusic` | YouTube Music |
| `com.google.android.katniss` | Assistant; clearing it also cleared `voice_interaction_service` and `voice_recognition_service` |
| `com.google.android.videos` | Play Movies |
| `com.google.android.backdrop` | ambient screensaver; the screensaver was switched to `com.android.dreams.basic/.Colors` first |

The undo is the one the sibling SEI notes use, per package: `pm unsuspend --user 0 <pkg>` and
`cmd appops set <pkg> RUN_ANY_IN_BACKGROUND allow`; `com.google.android.backdrop` also wants the screensaver
pointed back at it.

## Home

`com.tivo.hydra.app` is both the Home screen and the live TV app, so it stays Home: the launcher here is
opened from it rather than replacing it.

The launcher was built from `launcher/` with `STOCK_LAUNCHER=none INPUT_KEY_SERVICE=1`, and `app_keys` set to
`284:library`. `cmd package set-home-activity --user 0 com.tivo.hydra.app/.MainActivity` keeps the
operator app as Home, and the remote's Apps button (scancode 580, which the layout reports as
`KEYCODE_ALL_APPS`, 284) opens the launcher through `InputKeyService`.

`am force-stop com.gathin.tvhome` unbinds `InputKeyService` with it; writing `enabled_accessibility_services`
again brings the service back. `com.nes.coreservice` did **not** remove the launcher across two reboots on
this box, unlike what the TiVo Stream 4K does.

## Kept

Play Store and Play services, the keyboard, Chromecast (`com.google.android.apps.mediashell`), QuickSet/CEC,
remote pairing, both OTA updaters, and `com.tivo.hydra.app` itself.

## What this note is not

The reporter's own run on three units, one day: no several-day list, and none of it was re-run for this page.
It records the refusal and the suspend route for a model that no other page in the tree names.

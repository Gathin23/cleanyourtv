# Tonal

A sound app for Android TV and Google TV: an equaliser drawn over the live spectrum, presets you switch from
the remote, clear voice, bass punch, loudness and volume levelling, a room calibration you run with your phone's
microphone, and a phone page to control it all from the sofa. Built as an add-on for the
[CleanYourTV](https://github.com/Gathin23/cleanyourtv) launcher, where it shows as a card; on any other Android TV
home it is an ordinary app.

Developed at [Kondus00/tonal](https://github.com/Kondus00/tonal); this folder is its copy for CleanYourTV.

![Tonal on a TCL TV](screenshot.jpg)

## What it does

- **Equaliser over the live spectrum.** Ten bands from 31 Hz to 16 kHz, drawn over what is playing right now.
  Focus it and press OK to edit, Left and Right to pick a band, Up and Down to change it, Back when done.
- **Presets.** Standard, Cinema, Music, Deep bass, Dialogue, Night, and two of your own. Editing a built-in preset
  saves the curve as *My 1*, so the built-ins stay as they are.
- **A remote button for presets.** Map a spare remote button (in CleanYourTV, `app_keys`) to
  `io.github.kondus00.tonal/.CycleActivity` and it steps through the presets you picked, with the name shown over
  what plays. Hold OK on a preset to put it on that list. Add `"hold:<keycode>:io.github.kondus00.tonal/.PowerActivity"`
  too, and holding the same button switches the effects off for the TV's own sound, and on again.
- **Clear voice.** Lifts the speech range and pulls quiet dialogue up, without making loud speech louder.
- **Bass punch.** More kick in the 60 to 125 Hz range that soundbars and TV speakers can still play.
- **Loudness.** Light, medium or strong lift of the low and high ends for quiet listening (hold OK to change it).
- **Volume levelling and Night.** A gentle compressor that evens out loud ads and quiet scenes; Night squeezes
  harder and can switch itself on at set hours.
- **Room calibration.** The TV plays pink noise at three places on your sofa while the phone listens, then Tonal
  cuts the room's resonances (boosts at most 4 dB, below 10 kHz where a phone microphone can be trusted). It sits
  as its own layer under the presets, with its own switch.
- **A profile per output.** Soundbar over HDMI ARC, TV speakers, Bluetooth, optical and headphones each keep their
  own preset, curves and room correction, and Tonal switches when the output changes.
- **Compare.** One button for the untouched sound, back to the effect by itself after 15 seconds; on the phone,
  hold to hear the original.
- **Phone page.** Scan the QR code on the TV: the spectrum, the equaliser, presets and switches on your phone, on
  the home network only, behind a code that the TV can renew at any time (open pages then say so). The TV lists the
  phones that are connected.
- **16 languages,** following the TV's language: English, Polish, German, French, Spanish, Italian, Portuguese,
  Dutch, Czech, Slovak, Ukrainian, Russian, Turkish, Swedish, Hungarian and Romanian.

### Measured, not guessed

`/fxtest` on the phone page (HTTPS) plays noise through each effect in turn while the phone records it, and shows
the change per band. On a TCL 55C6K with a Samsung soundbar over HDMI ARC:

| Effect | Bass | Mids | Voice | Highs |
|---|---|---|---|---|
| Deep bass preset | +3.7 dB | +0.8 | −2.3 | −2.0 |
| Loudness, strong | +5.2 dB | +2.7 | −2.5 | +0.6 |
| Clear voice | −2.5 | −2.2 | +3.6 dB | +1.4 |
| Bass punch | +3.8 dB | +1.2 | −0.8 | −1.2 |
| Volume levelling | +1.4 | +4.0 | +5.5 dB | +5.0 |

The TV's own Visualizer reads the mix *before* the effect, so only a real microphone can tell what Tonal does.

## What it cannot do

Tonal works on apps that play through the TV's mixer, such as Spotify and YouTube.

- **HDMI inputs and Live TV** go straight from the input to the speakers in hardware and never pass the mixer.
- **Some video** is decoded by the TV's chip in tunnelled mode (`hw_av_sync`) and skips the mixer too.
- **No virtual surround.** These TVs ship no virtualiser effect, and an app cannot add its own audio processor
  without root. Tonal does not pretend otherwise.
- The equaliser runs on Android's `DynamicsProcessing` on the output mix (session 0). That works on the MediaTek TV
  it was built on; other firmware may ignore effects on session 0.

## Install

You need adb access to the TV (Developer options, USB or network debugging), JDK 17 or newer and the Android SDK
(platform 34, build-tools 34.0.0).

```sh
adb connect <tv ip>
./install.sh            # Windows: .\install.ps1
```

The script builds the app, installs it, grants the spectrum's audio permission and switches on the background
service. Open **Tonal** from the app grid. To remove it: `./install.sh --uninstall`.

In CleanYourTV, Tonal asks once to show its card; answer **Show card**. To put presets on a remote button, add
`"<keycode>:io.github.kondus00.tonal/.CycleActivity"` to `app_keys` in your theme, and
`"hold:<keycode>:io.github.kondus00.tonal/.PowerActivity"` to switch the effects off and on by holding it.

## Permissions

| Permission | Why |
|---|---|
| `MODIFY_AUDIO_SETTINGS` | The equaliser, compressor and limiter on the TV's output mix. |
| `RECORD_AUDIO` | The live spectrum reads the output mix with Android's Visualizer. Nothing is recorded or kept. |
| `INTERNET` | The phone page on the home network (HTTP 8765, HTTPS 8766), only while it is switched on. No internet traffic. |
| Accessibility service | Keeps the effect running in the background and after a reboot. It reads no screen content and takes over no buttons. |

No accounts, no telemetry, no ads. The HTTPS certificate is made on the TV and its key stays in the Android
Keystore; the phone warns once because no authority signed it, and the TV shows its fingerprint so you can check.

## How it works

| File | What it is |
|---|---|
| `SoundEngine.java` | The effect, one `DynamicsProcessing` on session 0: loudness, clear voice and bass punch before a 4-band compressor, then your equaliser curve and the room correction in a 31-band post-EQ, so the compressor never squeezes your curve back, and a limiter. Presets, profiles per output. |
| `FxService.java` | The background service: keeps the effect alive, follows the output and the volume, moves offloaded Dolby audio back through the mixer. |
| `FxActivity.java`, `EqView.java` | The TV screen and the equaliser drawn over the spectrum. |
| `Spectrum.java` | Live spectrum from the output mix. |
| `WebServer.java`, `Tls.java`, `assets/` | The phone page, the room calibration and the effect test, over HTTP and HTTPS. |
| `RoomNoise.java`, `SelfTest.java` | Pink noise for the room calibration and the effect test. |
| `tools/i18n/` | The translations: `python tools/i18n/gen.py app/src/main/res` writes every `strings.xml`. |

## Tested on

TCL 55C6K (device G08, Google TV 14, firmware UTT2.250416.001 AU02), with a Samsung HW-F550 soundbar over HDMI ARC.
Reports from other TVs are welcome in [issues](https://github.com/Kondus00/tonal/issues).

## Credits

The offloaded-audio trick follows [Digital Volume for Android TV](https://github.com/JPabloLazo/android-tv-digital-volume)
(MIT). QR codes by [ZXing](https://github.com/zxing/zxing) (Apache 2.0). Card contract from
[CleanYourTV](https://github.com/Gathin23/cleanyourtv) (MIT). See `NOTICE.md`.

## License

MIT, see `LICENSE`.

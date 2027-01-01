# Phone Remote

Your phone as the TV's remote, with no cloud and no account: arrows and OK, volume, HDMI 1/2/3, the panel's
backlight, typing from the phone in any language, and a switch that opens an AirPlay receiver only when
you want to share a screen. The phone side is a web app the TV serves, in Hebrew, made for an iPhone's Home Screen.

![The home screen with Phone Remote in the dock, second from the right](screenshot.jpg)

The pairing screen itself can't be captured: it shows a code, so it is marked secure.

Made for one board: a Muller TV (CVTE, MediaTek mt5867, Android 11). Keys and typing use plain Android. HDMI
and backlight use that maker's own service and do nothing on other TVs.

## Install

JDK 17 and Android SDK platform 34 with build-tools 34.0.0, as for the launcher. From the repo root, with ADB on:

```bash
TV_HOST=<tv ip> REMOTE_NAME=tv-remote addons/phone-remote/install.sh
```

For screen sharing, also install [AirPlay Receiver](https://github.com/jqssun/android-airplay-server) (open
source). Without it that one button says it couldn't.

Then, on an iPhone:

1. AirDrop `addons/phone-remote/out/<name>.cer` from the Mac. Install it in Settings (Profile Downloaded), then
   switch it on in General > About > Certificate Trust Settings.
2. Open `https://<name>.local:8443` in Safari and add it to the Home Screen.
3. Open Phone Remote on the TV, open the remote from its new icon, and enter the six digits.

Don't send the certificate by a link or a plain web page: whoever can change it on the way can pose as the TV.

## How it is protected

- **Encrypted.** TLS 1.2 or newer. The TV makes its own private key, which never leaves the app. The certificate
  authority the phone trusts can vouch for this one name only, and `install.sh` deletes its key after one use.
- **Paired.** A code exists only while the pairing screen is open, for three minutes; five wrong guesses end
  pairing. The phone gets a random 256-bit token in a cookie scripts can't read; the TV keeps only its hash.
  Disconnect all phones on the TV removes every one.
- **Home network only.** Anything but a private IPv4 address is dropped, as are requests from other sites.
- **Few commands.** A fixed list of keys, and no way to run anything else. Typed text is never stored or logged.
- **Sharing is off** until the phone switches it on, and starts only after the receiver confirms that it will
  ask for a PIN, a new one each time. It goes off after five minutes without a connection, or one
  minute after the last one ends.

## The key helper, and ADB

Android lets only the adb shell press keys in other apps, and stops everything the shell started when ADB goes
off. So the first key switches ADB on and starts a small helper, and two minutes after the last key (or when
sharing ends) the app switches ADB off again. Inputs, backlight and typing into a text field don't need it.

**While ADB is on, port 5555 is open to the home network.** On a TV that doesn't ask to authorise ADB, which
this one doesn't, anyone on that network could use it in that time. The helper itself listens on loopback only,
and the app and the helper prove to each other that they share a secret.

The app also switches off ADB that you switched on yourself, after the same two minutes. To keep it on while you
work on the TV, stop the app first: `am force-stop home.phoneremote`.

## Permissions

| Permission | Why |
|---|---|
| `INTERNET`, `ACCESS_NETWORK_STATE`, `CHANGE_WIFI_MULTICAST_STATE` | To serve the remote on the home network and answer to its `.local` name. It contacts nothing outside. |
| `FOREGROUND_SERVICE`, `RECEIVE_BOOT_COMPLETED` | The remote works after a restart without opening anything. |
| `WRITE_SECURE_SETTINGS` | Granted over ADB by `install.sh`: the phone's keyboard while it types, and ADB on and off around use. |

No telemetry, ads or libraries.

## Limits

- The phone can't switch the TV on if the TV leaves the network in standby.
- iOS doesn't let a web app start screen mirroring: that is done in Control Center.
- This TV's built-in receiver (`com.maxhub.screenshare.server.tv`) takes anyone without a PIN and its maker
  fixed that in the firmware, so it is best kept disabled: `pm disable-user --user 0 com.maxhub.screenshare.server.tv`.
- Apps that draw their own keyboard take Latin letters and digits only.

## Tested on

Muller (CVTE, MediaTek mt5867), Android 11, build `RP1A.200720.011 eng.builde.20220928.192057`, driven by a
computer acting as the paired phone: pairing, Home, arrows, volume, HDMI 1 to 3, backlight down and back, Hebrew
and Latin typing into the Play Store's search, ADB going off two minutes after the last key and coming back with the
next one, and sharing closing when another client stays connected.

Still to check: a real iPhone (installing the certificate, the Home Screen app, a full mirroring session with the
PIN), a restart of the TV, waking from standby, and apps with their own keyboard such as Netflix.

## Maintainer

[@Ofekwece](https://github.com/Ofekwece)
